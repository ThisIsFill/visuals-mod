package filevisuals;

import net.minecraft.client.gui.DrawContext;

public final class Crosshair {
    public static final String[] STYLES = {"Cross", "Dot", "Circle"};
    public static final String[] COLOR_NAMES = {"White", "Green", "Red", "Cyan", "Yellow", "Pink"};
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF55FF77, 0xFFFF5555, 0xFF55E0FF, 0xFFFFE055, 0xFFFF77CC};

    public static void draw(DrawContext ctx) {
        Config c = Config.get();
        int x = ctx.getScaledWindowWidth() / 2, y = ctx.getScaledWindowHeight() / 2;
        int color = COLORS[Math.floorMod(c.crossColor, COLORS.length)];
        int size = Math.round(c.crossSize);
        switch (Math.floorMod(c.crossStyle, STYLES.length)) {
            case 0 -> {
                ctx.fill(x - size - 2, y, x - 1, y + 1, color);
                ctx.fill(x + 2, y, x + size + 3, y + 1, color);
                ctx.fill(x, y - size - 2, x + 1, y - 1, color);
                ctx.fill(x, y + 2, x + 1, y + size + 3, color);
            }
            case 1 -> UI.round(ctx, x - size / 2 - 1, y - size / 2 - 1, size / 2 * 2 + 2, size / 2 * 2 + 2, size / 2 + 1, color);
            default -> {
                int r = size + 1;
                for (int a = 0; a < 360; a += 6) {
                    int px = x + (int) Math.round(Math.cos(Math.toRadians(a)) * r);
                    int py = y + (int) Math.round(Math.sin(Math.toRadians(a)) * r);
                    ctx.fill(px, py, px + 1, py + 1, color);
                }
            }
        }
    }
}
