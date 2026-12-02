package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SnowballItem;
import net.minecraft.item.TridentItem;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Locale;

// Линия будущего полёта. Только рисует: прицел и стрельбу не трогает.
public final class Trajectory {
    public static final String[] NAMES = {"Bow", "Crossbow", "Trident", "Ender Pearl", "Snowball"};

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Module.TRAJECTORY.enabled() || !mc.options.getPerspective().isFirstPerson()) return;
        Flight.Path path = current(mc, tickDelta);
        if (path == null) return;
        Config c = Config.get();
        int color = (0xE6 << 24) | (Config.rgb(c.trajColor) & 0xFFFFFF);
        int hitColor = path.entity() ? 0xE6FF4040 : color;
        WorldLines lines = new WorldLines(ctx, tickDelta);
        List<Vec3d> points = path.points();
        // самое начало пути не рисуем: оно прямо перед камерой и закрывало бы обзор
        for (int i = 2; i < points.size(); i++) lines.line(points.get(i - 1), points.get(i), c.trajThick, color);
        if (path.landed() && c.trajMarker) {
            Vec3d end = path.end();
            lines.circle(end, 0.35, 2, hitColor);
            lines.line(new Vec3d(end.x - 0.2, end.y, end.z), new Vec3d(end.x + 0.2, end.y, end.z), 1, hitColor);
            lines.line(new Vec3d(end.x, end.y, end.z - 0.2), new Vec3d(end.x, end.y, end.z + 0.2), 1, hitColor);
        }
        if (path.landed() && c.trajTime) {
            String text = String.format(Locale.ROOT, "%.1f с", path.ticks() / 20.0) + (path.entity() ? " · цель" : "");
            lines.label(text, path.end().add(0, 0.7, 0), hitColor);
        }
    }

    private static Flight.Path current(MinecraftClient mc, float tickDelta) {
        boolean[] on = Config.get().trajectory;
        // лук и трезубец: пока натягиваешь или замахиваешься
        if (mc.player.isUsingItem()) {
            ItemStack used = mc.player.getActiveItem();
            if (used.getItem() instanceof BowItem) {
                float pull = BowItem.getPullProgress(mc.player.getItemUseTime());
                return on[0] && pull >= 0.1f ? Flight.simulate(tickDelta, 3.0 * pull, 0.05, true) : null;
            }
            if (used.getItem() instanceof TridentItem) {
                return on[2] && mc.player.getItemUseTime() >= 10 ? Flight.simulate(tickDelta, 2.5, 0.05, true) : null;
            }
        }
        for (ItemStack stack : new ItemStack[]{mc.player.getMainHandStack(), mc.player.getOffHandStack()}) {
            if (stack.getItem() instanceof CrossbowItem && on[1] && CrossbowItem.isCharged(stack)) {
                return Flight.simulate(tickDelta, 3.15, 0.05, true);
            }
            if (stack.getItem() instanceof EnderPearlItem && on[3]
                    || stack.getItem() instanceof SnowballItem && on[4]) {
                return Flight.simulate(tickDelta, 1.5, 0.03, true);
            }
        }
        return null;
    }
}
