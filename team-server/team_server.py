#!/usr/bin/env python3
"""Сервер связи для вкладки Team в FileVisuals. Нужен только Python 3.10+.

Запуск:  python team_server.py
Пересылает координаты и метки только участникам группы с тем же логином и паролем.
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
MAX_ROOMS = 30
MAX_IN_ROOM = 10


class Hub:
    def __init__(self):
        self.clients = set()
        self.rooms = {}  # логин в нижнем регистре -> Room
        self.open_connections = 0

    def enter(self, hello, writer):
        """Возвращает (клиент, None) или (None, текст ошибки)."""
        nick, mc = str(hello.get("nick", "")), str(hello.get("mc", ""))[:100]
        login = str(hello.get("login", "")).strip().lower()
        password = str(hello.get("password", ""))
        if not NICK.match(nick):
            return None, "Неподходящий ник"
        if not 1 <= len(login) <= 24 or not 1 <= len(password) <= 64:
            return None, "Нужны логин и пароль группы"
        room = self.rooms.get(login)
        if hello.get("mode") == "create":
            if room:
                return None, "Такой логин уже занят"
            if len(self.rooms) >= MAX_ROOMS:
                return None, "Слишком много групп"
            room = self.rooms[login] = Room(login, password)
        elif not room or not hmac.compare_digest(room.password.encode(), password.encode()):
            return None, "Неверный логин или пароль"
        if len(room.members) >= MAX_IN_ROOM:
            return None, "Группа заполнена"
        if any(m.nick.lower() == nick.lower() and m.mc == mc for m in room.members):
            return None, "Этот ник уже в группе"
        client = Client(nick, mc, writer, room)
        room.members.add(client)
        self.clients.add(client)
        return client, None

    def remove(self, client):
        self.clients.discard(client)
        room = client.room
        room.members.discard(client)
        if not room.members:
            self.rooms.pop(room.login, None)  # пустая группа удаляется
        else:
            self.update(room)

    async def handle(self, reader, writer):
        client = None
        self.open_connections += 1
        try:
            if self.open_connections > MAX_CLIENTS:
                return
            hello = await asyncio.wait_for(self.read(reader), 10)
            if not hello or hello.get("t") != "hello":
                return
            client, error = self.enter(hello, writer)
            if error:
                await asyncio.sleep(2)  # замедляет подбор пароля
                send(writer, t="error", msg=error)
                return
            send(writer, t="ok")
            self.update(client.room)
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
                self.remove(client)
            writer.close()

    @staticmethod
    async def read(reader):
        line = await reader.readline()
        if not line:
            return None
        data = json.loads(line)
        return data if isinstance(data, dict) else None

    def process(self, client, m):
        kind = m.get("t")
        if kind in ("pos", "point"):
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
    def peers(client):
        # данные видят только участники той же группы на том же сервере Minecraft
        return [o for o in client.room.members if o is not client and o.mc == client.mc]

    def relay(self, client, kind, data):
        for other in self.peers(client):
            send(other.writer, t=kind, **data, **{"from": client.nick})

    def update(self, room):
        for member in room.members:
            send(member.writer, t="team", members=sorted(o.nick for o in self.peers(member)))


class Room:
    def __init__(self, login, password):
        self.login, self.password = login, password
        self.members = set()


class Client:
    def __init__(self, nick, mc, writer, room):
        self.nick, self.mc, self.writer, self.room = nick, mc, writer, room


def send(writer, **message):
    if writer.is_closing():
        return
    if writer.transport.get_write_buffer_size() > 65536:
        writer.close()
        return
    writer.write((json.dumps(message, ensure_ascii=False) + "\n").encode())


async def main(port):
    hub = Hub()
    server = await asyncio.start_server(hub.handle, "0.0.0.0", port, limit=4096)
    print(f"Сервер связи запущен, порт {port}. Закрыть: Ctrl+C", flush=True)
    async with server:
        await server.serve_forever()


if __name__ == "__main__":
    try:
        asyncio.run(main(int(sys.argv[1]) if len(sys.argv) > 1 else 25580))
    except KeyboardInterrupt:
        pass
