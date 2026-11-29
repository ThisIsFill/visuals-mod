package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

// Общий стиль: свой шрифт Inter, скруглённые тёмные панели
public final class UI {
    public static final int BG = 0xF2141416, SIDE = 0xF21A1A1D, CARD = 0xFF1D1D21, ITEM = 0xFF28282D,
            LINE = 0xFF2E2E34, TEXT = 0xFFE8E8EC, GRAY = 0xFF8B8B94, ACCENT = 0xFFD8D8DE;

    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("filevisuals", "ui")));
    private static final Style ICONS = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("filevisuals", "icons")));

    public static MutableText styled(String s) {
        return Text.literal(s).setStyle(FONT);
    }

    public static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(styled(s));
    }

    public static String trim(String s, int max) {
        if (width(s) <= max) return s;
        while (!s.isEmpty() && width(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    public static void text(DrawContext ctx, String s, int x, int y, int color) {
        ctx.drawText(MinecraftClient.getInstance().textRenderer, styled(s), x, y, color, false);
    }

    public static void center(DrawContext ctx, String s, int x, int y, int color) {
        text(ctx, s, x - width(s) / 2, y, color);
    }

    private static final Style LOGO = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("filevisuals", "logo")));

    public static void logo(DrawContext ctx, int x, int y) {
        ctx.drawText(MinecraftClient.getInstance().textRenderer, Text.literal("\ue100").setStyle(LOGO), x, y, 0xFFFFFFFF, false);
    }

    public static void icon(DrawContext ctx, int index, int x, int y, int color) {
        Text t = Text.literal(String.valueOf((char) (0xE000 + index))).setStyle(ICONS);
        ctx.drawText(MinecraftClient.getInstance().textRenderer, t, x, y, color, false);
    }

    public static void round(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        ctx.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            ctx.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            ctx.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    public static void panel(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        round(ctx, x, y, w, h, r, LINE);
        round(ctx, x + 1, y + 1, w - 2, h - 2, r - 1, color);
    }
}
