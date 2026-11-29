#!/usr/bin/env python3
"""Сервер связи для вкладки Team в FileVisuals. Нужен только Python 3.10+.

Запуск:  python team_server.py ПАРОЛЬ [порт]
Пересылает координаты и метки только тем, кто принял приглашение в группу.
Ничего не сохраняет на диск. Соединение не шифруется: не используй здесь пароли от игры.
"""
import asyncio
import hmac
import json
import re
import sys
import time

NICK = re.compile(r"^[A-Za-z0-9_.\-]{1,16}$")
MAX_CLIENTS = 100


class Hub:
    def __init__(self, password):
        self.password = password
        self.clients = {}  # (сервер mc, ник в нижнем регистре) -> Client
        self.open_connections = 0

    async def handle(self, reader, writer):
        client = None
        self.open_connections += 1
        try:
            if self.open_connections > MAX_CLIENTS:
                return
            hello = await asyncio.wait_for(self.read(reader), 10)
            if not hello or hello.get("t") != "hello":
                return
            if not hmac.compare_digest(str(hello.get("key", "")).encode(), self.password.encode()):
                await asyncio.sleep(2)  # замедляет подбор пароля
                send(writer, t="error", msg="Неверный пароль группы")
                return
            nick, mc = str(hello.get("nick", "")), str(hello.get("mc", ""))[:100]
            if not NICK.match(nick):
                send(writer, t="error", msg="Неподходящий ник")
                return
            if (mc, nick.lower()) in self.clients:
                send(writer, t="error", msg="Этот ник уже подключён")
                return
            client = Client(nick, mc, writer)
            self.clients[(mc, nick.lower())] = client
            send(writer, t="ok")
            window, count = time.monotonic(), 0
            while True:
                message = await self.read(reader)
                if message is None:
                    break
                now = time.monotonic()
                if now - window > 1:
                    window, count = now, 0
                count += 1
                if count > 20:  # защита от спама
                    break
                self.process(client, message)
        except (asyncio.TimeoutError, ConnectionError, ValueError):
            pass
        finally:
            self.open_connections -= 1
            if client:
                self.leave(client)
                del self.clients[(client.mc, client.nick.lower())]
                for other in self.clients.values():
                    other.invited_by.discard(client)
            writer.close()

    @staticmethod
    async def read(reader):
        line = await reader.readline()
        if not line:
            return None
        data = json.loads(line)
        return data if isinstance(data, dict) else None

    def find(self, client, nick):
        return self.clients.get((client.mc, str(nick).lower()))

    def process(self, client, m):
        kind = m.get("t")
        if kind == "invite":
            target = self.find(client, m.get("to", ""))
            if target is None or target is client:
                send(client.writer, t="info", msg="Игрок не подключён или на другом сервере.")
            elif target in client.group:
                send(client.writer, t="info", msg="Он уже в твоей группе.")
            else:
                target.invited_by.add(client)
                send(target.writer, t="invite", **{"from": client.nick})
                send(client.writer, t="info", msg="Запрос отправлен.")
        elif kind in ("accept", "decline"):
            host = self.find(client, m.get("from", ""))
            if host is None or host not in client.invited_by:
                return
            client.invited_by.discard(host)
            if kind == "decline":
                send(host.writer, t="info", msg=client.nick + " отклонил запрос.")
                return
            self.leave(client)
            host.group.add(client)
            client.group = host.group
            self.update(host.group)
        elif kind == "leave":
            self.leave(client)
        elif kind in ("pos", "point"):
            try:
                data = {k: int(m[k]) for k in ("x", "y", "z")}
            except (KeyError, TypeError, OverflowError, ValueError):
                return
            data["dim"] = str(m.get("dim", ""))[:64]
            if kind == "point":
                data["name"] = str(m.get("name", ""))[:24]
            self.relay(client, kind, data)
        elif kind in ("nopos", "nopoint"):
            self.relay(client, kind, {})

    @staticmethod
    def relay(client, kind, data):
        for other in client.group:
            if other is not client:
                send(other.writer, t=kind, **data, **{"from": client.nick})

    def leave(self, client):
        old = client.group
        if len(old) < 2:
            return
        old.discard(client)
        client.group = {client}
        send(client.writer, t="team", members=[])
        self.update(old)

    @staticmethod
    def update(group):
        for member in group:
            send(member.writer, t="team", members=sorted(o.nick for o in group if o is not member))


class Client:
    def __init__(self, nick, mc, writer):
        self.nick, self.mc, self.writer = nick, mc, writer
        self.group = {self}
        self.invited_by = set()

    # объекты сравниваются по самим себе


def send(writer, **message):
    if writer.is_closing():
        return
    if writer.transport.get_write_buffer_size() > 65536:
        writer.close()
        return
    writer.write((json.dumps(message, ensure_ascii=False) + "\n").encode())


async def main(password, port):
    hub = Hub(password)
    server = await asyncio.start_server(hub.handle, "0.0.0.0", port, limit=4096)
    print(f"Сервер связи запущен, порт {port}. Закрыть: Ctrl+C", flush=True)
    async with server:
        await server.serve_forever()


if __name__ == "__main__":
    if len(sys.argv) < 2 or len(sys.argv[1]) < 6:
        sys.exit("Запуск: python team_server.py ПАРОЛЬ(от 6 символов) [порт]")
    try:
        asyncio.run(main(sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 25580))
    except KeyboardInterrupt:
        pass
