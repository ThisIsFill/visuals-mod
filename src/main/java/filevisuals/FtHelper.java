package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SnowballItem;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

// FT Helper: радиус спецпредмета, который держишь в руке. Белый: никого, красный: внутри игрок.
public final class FtHelper {
    public static final String[] NAMES = {"Дезориентация", "Трапка", "Пласт", "Явная пыль",
            "Снежок заморозка", "Огненный шар"};
    private static final int WHITE = 0xF0FFFFFF, RED = 0xF0FF3838;

    // номер предмета по его названию или -1
    public static int match(String name) {
        String s = name.replaceAll("§.", "").toLowerCase(Locale.ROOT).replace('ё', 'е');
        if (s.contains("дезориент")) return 0;
        if (s.contains("трапк")) return 1;
        if (s.contains("пласт") && !s.contains("пластин") && !s.contains("пластик")) return 2;
        if (s.contains("явная пыль")) return 3;
        if (s.contains("заморозк")) return 4;
        if (s.contains("огненн") && s.contains("шар")) return 5;
        return -1;
    }

    // Считаются только те, кого ты и так видишь: иначе красный цвет выдавал бы
    // невидимых и тех, кто стоит за стеной
    private static boolean seenInside(MinecraftClient mc, Vec3d centre, double radius, float tickDelta) {
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive() || p.isSpectator() || p.isInvisible()
                    || p.isInvisibleTo(mc.player)) continue;
            Vec3d at = p.getLerpedPos(tickDelta);
            double dx = at.x - centre.x, dy = at.y - centre.y, dz = at.z - centre.z;
            if (dx * dx + dz * dz <= radius * radius && Math.abs(dy) <= radius && mc.player.canSee(p)) return true;
        }
        return false;
    }

    // где окажется брошенный предмет
    private static Vec3d landing(MinecraftClient mc, ItemStack stack, float tickDelta) {
        if (stack.getItem() instanceof SnowballItem || stack.getItem() instanceof EnderPearlItem) {
            Flight.Path path = Flight.simulate(tickDelta, 1.5, 0.03, false, true);
            return path.landed() ? path.end() : null;
        }
        // остальное считаем летящим прямо, туда, куда смотришь
        Vec3d eye = mc.player.getCameraPosVec(tickDelta);
        Vec3d look = WorldLines.look(Math.toRadians(mc.gameRenderer.getCamera().getYaw()),
                Math.toRadians(mc.gameRenderer.getCamera().getPitch()));
        HitResult hit = Flight.blockBetween(eye, eye.add(look.x * 64, look.y * 64, look.z * 64));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getPos();
    }

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Module.FT_HELPER.enabled()) return;
        ItemStack stack = mc.player.getMainHandStack();
        int item = stack.isEmpty() ? -1 : match(stack.getName().getString());
        if (item < 0) {
            stack = mc.player.getOffHandStack();
            item = stack.isEmpty() ? -1 : match(stack.getName().getString());
        }
        if (item < 0) return;
        Config c = Config.get();
        double radius = c.ftRadius[item];
        Vec3d centre = c.ftLanding[item] ? landing(mc, stack, tickDelta) : mc.player.getLerpedPos(tickDelta);
        if (centre == null) return;
        boolean inside = seenInside(mc, centre, radius, tickDelta);
        int color = inside ? RED : WHITE;
        if (mc.options.getPerspective().isFirstPerson()) {
            WorldLines lines = new WorldLines(ctx, tickDelta);
            lines.circle(centre.add(0, 0.08, 0), radius, 2, color);
        }
        String label = NAMES[item] + " · " + Math.round(radius) + " бл." + (inside ? " · игрок в радиусе" : "");
        int cx = ctx.getScaledWindowWidth() / 2, y = ctx.getScaledWindowHeight() - 78;
        int w = UI.width(label) + 14;
        UI.round(ctx, cx - w / 2, y, w, 15, 5, 0xB0141416);
        UI.center(ctx, label, cx, y + 3, color);
    }
}
