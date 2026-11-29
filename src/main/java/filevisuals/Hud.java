package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

public final class Hud {
    private static final long NOTE_MS = 2000;
    private static String note = "";
    private static long noteAt = -NOTE_MS;

    public static void notify(String text) {
        note = text;
        noteAt = Util.getMeasuringTimeMs();
    }

    // Три мини-меню: 0 = информация, 1 = бинды, 2 = координаты
    public static List<String> lines(int panel) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<String> out = new ArrayList<>();
        if (panel == 0) {
            int ping = 0;
            if (mc.player != null && mc.getNetworkHandler() != null) {
                PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                if (entry != null) ping = entry.getLatency();
            }
            out.add("Вы играете с FileVisuals");
            out.add("Fps - " + mc.getCurrentFps());
            out.add("Ping - " + ping);
            out.add("Аккаунт - " + mc.getSession().getUsername());
        } else if (panel == 1) {
            out.add("Binds");
            for (Module m : Module.values()) {
                if (m.key() >= 0) out.add(m.title + " [" + Keys.name(m.key()) + "]");
            }
        } else {
            out.add("Координаты");
            if (mc.player != null) {
                out.add("X: " + mc.player.getBlockX() + " Y: " + mc.player.getBlockY() + " Z: " + mc.player.getBlockZ());
            }
        }
        return out;
    }

    public static int[] pos(int panel) {
        Config c = Config.get();
        if (panel == 0) return new int[]{c.infoX, c.infoY};
        if (panel == 1) return new int[]{c.bindsX, c.bindsY};
        return new int[]{c.coordsX, c.coordsY};
    }

    public static void setPos(int panel, int x, int y) {
        Config c = Config.get();
        if (panel == 0) { c.infoX = x; c.infoY = y; }
        else if (panel == 1) { c.bindsX = x; c.bindsY = y; }
        else { c.coordsX = x; c.coordsY = y; }
    }

    public static int[] size(int panel) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        List<String> lines = lines(panel);
        int w = 0;
        for (String s : lines) w = Math.max(w, font.getWidth(s));
        return new int[]{w + 10, lines.size() * 11 + 7};
    }

    public static void drawPanels(DrawContext ctx) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        for (int p = 0; p < 3; p++) {
            int[] at = pos(p), size = size(p);
            ctx.fill(at[0], at[1], at[0] + size[0], at[1] + size[1], 0xC00B0B0D);
            List<String> lines = lines(p);
            for (int i = 0; i < lines.size(); i++) {
                ctx.drawText(font, lines.get(i), at[0] + 5, at[1] + 5 + i * 11, 0xFFFFFFFF, true);
            }
        }
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        if (Config.get().hud && !(mc.currentScreen instanceof HudEditScreen)) drawPanels(ctx);
        if (Util.getMeasuringTimeMs() - noteAt < NOTE_MS) {
            ctx.drawCenteredTextWithShadow(mc.textRenderer, note,
                    ctx.getScaledWindowWidth() / 2, ctx.getScaledWindowHeight() / 2 + 18, 0xFFFFFFFF);
        }
    }
}
