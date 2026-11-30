package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Waypoints {
    // Метки тиммейтов не сохраняются в файл. Ключ: ник владельца.
    public static final java.util.Map<String, Waypoint> TEAM = new java.util.LinkedHashMap<>();

    public static String server() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.getCurrentServerEntry() == null ? "singleplayer"
                : mc.getCurrentServerEntry().address.trim().toLowerCase(Locale.ROOT);
    }

    public static String dimension() {
        return MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();
    }

    // Метки для текущего сервера и измерения
    public static List<Waypoint> here() {
        List<Waypoint> out = new ArrayList<>();
        if (MinecraftClient.getInstance().world == null) return out;
        String server = server(), dim = dimension();
        for (Waypoint w : Config.get().waypoints) {
            if (server.equals(w.server) && dim.equals(w.dim)) out.add(w);
        }
        for (Waypoint w : TEAM.values()) {
            if (dim.equals(w.dim)) out.add(w);
        }
        return out;
    }

    // Ставит метку на блок, на который смотришь. Если блок слишком далеко, на твоё место.
    public static void place() {
        MinecraftClient mc = MinecraftClient.getInstance();
        HitResult hit = mc.player.raycast(256, 1f, false);
        Vec3d at = hit.getType() == HitResult.Type.MISS
                ? new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ()) : hit.getPos();
        int number = 1;
        for (Waypoint w : Config.get().waypoints) if (server().equals(w.server)) number++;
        add("Точка " + number, (int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z));
    }

    // метка по введённым координатам. Пустой Y: берётся твоя высота
    public static boolean addTyped(String name, String x, String y, String z) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return false;
        try {
            int px = Integer.parseInt(x.trim()), pz = Integer.parseInt(z.trim());
            int py = y.trim().isEmpty() ? mc.player.getBlockY() : Integer.parseInt(y.trim());
            int number = 1;
            for (Waypoint w : Config.get().waypoints) if (server().equals(w.server)) number++;
            add(name.trim().isEmpty() ? "Точка " + number : name.trim(), px, py, pz);
            return true;
        } catch (NumberFormatException e) {
            Hud.notify("Впиши числа в X и Z.");
            return false;
        }
    }

    private static void add(String name, int x, int y, int z) {
        Waypoint point = new Waypoint(name, x, y, z, dimension(), server());
        Config.get().waypoints.add(point);
        Config.save();
        Hud.notify("Поставлена метка " + point.name + ".");
        if (Config.get().sharePoints) Team.sendPoint(point);
    }

    private static String distance(Waypoint w) {
        MinecraftClient mc = MinecraftClient.getInstance();
        double dx = w.x + 0.5 - mc.player.getX(), dy = w.y - mc.player.getY(), dz = w.z + 0.5 - mc.player.getZ();
        return Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz)) + " м";
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        List<Waypoint> list = here();
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();

        // Список сверху по центру (до 4 меток, новые первыми)
        int y = 6;
        for (int i = list.size() - 1; i >= 0 && i >= list.size() - 4; i--) {
            Waypoint w = list.get(i);
            String line = w.name + "   " + w.x + " " + w.y + " " + w.z + "   " + distance(w);
            int width = UI.width(line) + 16;
            UI.panel(ctx, (sw - width) / 2, y, width, 17, 6, UI.BG);
            UI.center(ctx, line, sw / 2, y + 4, UI.TEXT);
            y += 19;
        }

        // Подпись в самом мире, там где стоит метка
        if (!mc.options.getPerspective().isFirstPerson()) return;
        Vec3d eye = mc.player.getEyePos();
        double yaw = Math.toRadians(mc.gameRenderer.getCamera().getYaw());
        double pitch = Math.toRadians(mc.gameRenderer.getCamera().getPitch());
        Vec3d forward = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3d up = right.crossProduct(forward);
        double fov = mc.options.getFov().getValue();
        if (FileVisualsClient.zooming) fov *= 1 - 0.9 * Config.get().zoomStrength;
        double focal = (sh / 2.0) / Math.tan(Math.toRadians(fov) / 2);
        for (Waypoint w : list) {
            Vec3d d = new Vec3d(w.x + 0.5 - eye.x, w.y + 1.2 - eye.y, w.z + 0.5 - eye.z);
            double depth = d.dotProduct(forward);
            if (depth < 0.1) continue;
            int x = (int) (sw / 2.0 + d.dotProduct(right) / depth * focal * Stretch.factor());
            int py = (int) (sh / 2.0 - d.dotProduct(up) / depth * focal);
            if (x < 0 || x > sw || py < 0 || py > sh) continue;
            String label = w.name + " · " + distance(w);
            int width = UI.width(label) + 10;
            UI.round(ctx, x - width / 2, py - 17, width, 14, 5, 0xB0141416);
            UI.center(ctx, label, x, py - 14, UI.TEXT);
            UI.round(ctx, x - 2, py - 2, 5, 5, 2, 0xFFFFFFFF);
        }
    }
}
