package filevisuals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Связь с твоим сервером связи (team_server.py). Подключается только по кнопке.
public final class Team {
    public static String status = "Не подключено";
    public static final List<String> members = new ArrayList<>();
    public static final Set<String> invites = new LinkedHashSet<>();
    public static final Map<String, String> positions = new LinkedHashMap<>();

    private static volatile Connection current;
    private static boolean wasSharing = false;
    private static int ticks = 0;
    private static String joinedServer = "";

    private static final class Connection {
        final Socket socket = new Socket();
        // отдельный поток для отправки, чтобы игра не зависала
        final ExecutorService sender = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "filevisuals-send");
            t.setDaemon(true);
            return t;
        });
        volatile OutputStream out;

        void send(JsonObject message) {
            if (sender.isShutdown()) return;
            sender.execute(() -> {
                try {
                    if (out != null) {
                        out.write((message + "\n").getBytes(StandardCharsets.UTF_8));
                        out.flush();
                    }
                } catch (IOException e) {
                    close();
                }
            });
        }

        void close() {
            sender.shutdown();
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    public static boolean connected() {
        return current != null;
    }

    public static void connect() {
        MinecraftClient mc = MinecraftClient.getInstance();
        disconnect();
        String[] address = Config.get().relayAddress.trim().split(":");
        int port;
        try {
            port = address.length > 1 ? Integer.parseInt(address[1]) : 25580;
        } catch (NumberFormatException e) {
            status = "Неверный порт";
            return;
        }
        if (address.length == 0 || address[0].isEmpty()) {
            status = "Впиши адрес сервера связи";
            return;
        }
        JsonObject hello = message("hello");
        hello.addProperty("nick", mc.getSession().getUsername());
        joinedServer = Waypoints.server();
        hello.addProperty("mc", joinedServer);
        hello.addProperty("key", Config.get().relayPassword);

        Connection c = new Connection();
        current = c;
        status = "Подключение...";
        String host = address[0];
        Thread reader = new Thread(() -> {
            try {
                c.socket.connect(new InetSocketAddress(host, port), 5000);
                c.out = c.socket.getOutputStream();
                c.send(hello);
                BufferedReader in = new BufferedReader(new InputStreamReader(c.socket.getInputStream(), StandardCharsets.UTF_8));
                String line;
                while ((line = in.readLine()) != null) {
                    JsonElement parsed = JsonParser.parseString(line);
                    mc.execute(() -> {
                        if (current == c) receive(parsed.getAsJsonObject());
                    });
                }
            } catch (Exception ignored) {
                // статус обновится ниже
            }
            c.close();
            mc.execute(() -> {
                if (current == c) {
                    current = null;
                    clear();
                    if (status.equals("Подключено") || status.equals("Подключение...")) status = "Нет связи с сервером";
                }
            });
        }, "filevisuals-read");
        reader.setDaemon(true);
        reader.start();
    }

    public static void disconnect() {
        Connection c = current;
        current = null;
        if (c != null) c.close();
        clear();
        status = "Не подключено";
    }

    private static void clear() {
        members.clear();
        invites.clear();
        positions.clear();
        Waypoints.TEAM.clear();
        wasSharing = false;
    }

    private static JsonObject message(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("t", type);
        return o;
    }

    private static void send(JsonObject o) {
        Connection c = current;
        if (c != null) c.send(o);
    }

    public static void invite(String nick) {
        if (!connected()) {
            Hud.notify("Сначала подключись во вкладке Team.");
            return;
        }
        JsonObject o = message("invite");
        o.addProperty("to", nick.trim());
        send(o);
    }

    public static void answer(String from, boolean accept) {
        JsonObject o = message(accept ? "accept" : "decline");
        o.addProperty("from", from);
        send(o);
        invites.remove(from);
    }

    public static void leave() {
        send(message("leave"));
    }

    public static void sendPoint(Waypoint w) {
        if (members.isEmpty()) return;
        JsonObject o = message("point");
        o.addProperty("name", w.name);
        o.addProperty("x", w.x);
        o.addProperty("y", w.y);
        o.addProperty("z", w.z);
        o.addProperty("dim", w.dim);
        send(o);
    }

    public static void stopSharingPoints() {
        send(message("nopoint"));
    }

    public static void tick(MinecraftClient mc) {
        if (!connected()) return;
        // вышел с этого сервера Minecraft: отключаемся
        if (mc.player == null || !Waypoints.server().equals(joinedServer)) {
            disconnect();
            return;
        }
        if (++ticks % 20 != 0) return;
        if (Config.get().shareCoords && !members.isEmpty()) {
            JsonObject o = message("pos");
            o.addProperty("x", mc.player.getBlockX());
            o.addProperty("y", mc.player.getBlockY());
            o.addProperty("z", mc.player.getBlockZ());
            o.addProperty("dim", Waypoints.dimension());
            send(o);
            wasSharing = true;
        } else if (wasSharing) {
            send(message("nopos"));
            wasSharing = false;
        }
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsString() : "";
    }

    private static void receive(JsonObject o) {
        String from = str(o, "from");
        switch (str(o, "t")) {
            case "ok" -> status = "Подключено";
            case "error" -> {
                status = str(o, "msg");
                Hud.notify(status);
            }
            case "invite" -> {
                invites.add(from);
                Hud.notify(from + " зовёт тебя в Team.");
            }
            case "info" -> Hud.notify(str(o, "msg"));
            case "team" -> {
                members.clear();
                o.getAsJsonArray("members").forEach(m -> members.add(m.getAsString()));
                positions.keySet().retainAll(members);
                Waypoints.TEAM.keySet().retainAll(members);
            }
            case "pos" -> positions.put(from, o.get("x").getAsInt() + " " + o.get("y").getAsInt() + " "
                    + o.get("z").getAsInt() + shortDim(str(o, "dim")));
            case "nopos" -> positions.remove(from);
            case "point" -> {
                Waypoints.TEAM.put(from, new Waypoint(from + ": " + str(o, "name"), o.get("x").getAsInt(),
                        o.get("y").getAsInt(), o.get("z").getAsInt(), str(o, "dim"), joinedServer));
                Hud.notify(from + " поставил метку.");
            }
            case "nopoint" -> Waypoints.TEAM.remove(from);
            default -> {
            }
        }
    }

    private static String shortDim(String dim) {
        if (dim.endsWith("the_nether")) return " (Nether)";
        if (dim.endsWith("the_end")) return " (End)";
        return "";
    }
}
