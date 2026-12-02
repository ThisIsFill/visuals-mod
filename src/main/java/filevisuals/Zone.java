package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

// Zone: круг или квадрат вокруг тебя на земле. Цвет меняется, когда внутри оказывается игрок, которого ты видишь.
// Линии: 9 колец с просветами. Заливка: сплошная.
public final class Zone {
    public static final String[] SHAPES = {"Круг", "Квадрат"}, STYLES = {"Заливка", "9 линий"};
    private static final int LINES = 9, FILL = 26;

    private static boolean inside(MinecraftClient mc, Vec3d centre, double radius, boolean square, float tickDelta) {
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive() || p.isSpectator() || p.isInvisible() || p.isInvisibleTo(mc.player)) continue;
            Vec3d at = p.getLerpedPos(tickDelta);
            double dx = at.x - centre.x, dz = at.z - centre.z;
            boolean in = square ? Math.abs(dx) <= radius && Math.abs(dz) <= radius : dx * dx + dz * dz <= radius * radius;
            if (in && Math.abs(at.y - centre.y) <= 3 && mc.player.canSee(p)) return true;
        }
        return false;
    }

    private static void ring(WorldLines lines, Vec3d centre, double size, boolean square, int thickness, int color, int steps) {
        if (square) lines.square(centre, size, thickness, color); else lines.circle(centre, size, thickness, color, steps);
    }

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Module.ZONE.enabled() || !mc.options.getPerspective().isFirstPerson()) return;
        Config c = Config.get();
        boolean square = c.zoneShape == 1;
        Vec3d centre = mc.player.getLerpedPos(tickDelta).add(0, 0.06, 0);
        boolean someone = inside(mc, centre, c.zoneRadius, square, tickDelta);
        int rgb = Config.rgb(someone ? c.zoneAlert : c.zoneIdle) & 0xFFFFFF;
        WorldLines lines = new WorldLines(ctx, tickDelta);
        if (c.zoneStyle == 0) {
            int color = (0x58 << 24) | rgb;
            for (int i = 1; i <= FILL; i++) ring(lines, centre, c.zoneRadius * i / FILL, square, 2, color, 40);
            ring(lines, centre, c.zoneRadius, square, 2, (0xF0 << 24) | rgb, 72);
        } else {
            int color = (0xE8 << 24) | rgb;
            for (int i = 1; i <= LINES; i++) ring(lines, centre, c.zoneRadius * i / LINES, square, 2, color, 72);
        }
    }
}
