package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

public final class Hud {
    private static final long NOTE_MS = 2500;
    private static String note = "";
    private static long noteAt = -NOTE_MS;

    public static void notify(String text) {
        note = text;
        noteAt = Util.getMeasuringTimeMs();
    }

    // Мини-меню: 0 = информация, 1 = бинды, 2 = координаты, 3 = цель
    public static final int PANELS = 4;

    // Первая строка каждого списка это заголовок. Пустой список = не показывать.
    private static List<String> lines(int panel, boolean editing) {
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
                if (m.key() >= 0) out.add(m.title + "  [" + Keys.name(m.key()) + "]");
            }
            if (Config.get().pointKey >= 0) out.add("Метка  [" + Keys.name(Config.get().pointKey) + "]");
        } else if (panel == 2) {
            out.add("Координаты");
            if (mc.player != null) {
                out.add("X: " + mc.player.getBlockX() + "  Y: " + mc.player.getBlockY() + "  Z: " + mc.player.getBlockZ());
            }
        } else if (editing) {
            out.add("Ник игрока");
            out.add("♥ 20 / 20");
        }
        return out;
    }

    // Игрок под прицелом. Невидимых не показываем совсем, чтобы не выдавать их.
    private static PlayerEntity target() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.targetedEntity instanceof PlayerEntity p && !p.isInvisible() && !p.isInvisibleTo(mc.player)) return p;
        return null;
    }

    private static boolean visible(int panel) {
        return panel == 3 ? Module.TARGET_HUD.enabled() : Module.HUD.enabled();
    }

    public static int[] pos(int panel) {
        Config c = Config.get();
        return switch (panel) {
            case 0 -> new int[]{c.infoX, c.infoY};
            case 1 -> new int[]{c.bindsX, c.bindsY};
            case 2 -> new int[]{c.coordsX, c.coordsY};
            default -> new int[]{c.targetX, c.targetY};
        };
    }

    public static void setPos(int panel, int x, int y) {
        Config c = Config.get();
        switch (panel) {
            case 0 -> { c.infoX = x; c.infoY = y; }
            case 1 -> { c.bindsX = x; c.bindsY = y; }
            case 2 -> { c.coordsX = x; c.coordsY = y; }
            default -> { c.targetX = x; c.targetY = y; }
        }
    }

    public static int[] size(int panel, boolean editing) {
        List<String> lines = panel == 3 && !editing ? targetLines() : lines(panel, editing);
        int w = 70;
        for (String s : lines) w = Math.max(w, UI.width(s));
        return new int[]{w + 16, lines.size() * 12 + 11};
    }

    private static List<String> targetLines() {
        List<String> out = new ArrayList<>();
        PlayerEntity p = target();
        if (p != null) {
            out.add(p.getName().getString());
            out.add("♥ " + (int) Math.ceil(p.getHealth()) + " / " + (int) Math.ceil(p.getMaxHealth()));
        }
        return out;
    }

    public static void drawPanels(DrawContext ctx, boolean editing) {
        // клампим по краям экрана
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        for (int p = 0; p < PANELS; p++) {
            if (!editing && !visible(p)) continue;
            List<String> lines = p == 3 && !editing ? targetLines() : lines(p, editing);
            if (lines.isEmpty()) continue;
            int[] size = size(p, editing), at = pos(p);
            int x = Math.max(0, Math.min(at[0], sw - size[0])), y = Math.max(0, Math.min(at[1], sh - size[1]));
            UI.panel(ctx, x, y, size[0], size[1], 7, UI.BG);
            for (int i = 0; i < lines.size(); i++) {
                UI.text(ctx, lines.get(i), x + 8, y + 6 + i * 12 + (i > 0 ? 3 : 0), i == 0 ? UI.TEXT : 0xFFB9B9C1);
            }
            if (lines.size() > 1) ctx.fill(x + 6, y + 18, x + size[0] - 6, y + 19, UI.LINE);
        }
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        Winter.drawBlizzard(ctx);   // под всеми мини-меню
        if (!(mc.currentScreen instanceof HudEditScreen)) {
            Waypoints.render(ctx);
            drawPanels(ctx, false);
        }
        if (Util.getMeasuringTimeMs() - noteAt < NOTE_MS) {
            int w = UI.width(note) + 16, cx = ctx.getScaledWindowWidth() / 2, y = ctx.getScaledWindowHeight() / 2 + 18;
            UI.panel(ctx, cx - w / 2, y, w, 18, 6, UI.BG);
            UI.center(ctx, note, cx, y + 5, UI.TEXT);
        }
    }
}
