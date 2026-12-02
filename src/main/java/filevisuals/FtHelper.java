package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SnowballItem;
import net.minecraft.util.Util;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// FT Helper: радиус спецпредмета, который держишь в руке. Белый: никого, красный: внутри игрок.
// После использования показывает, сколько ещё действует предмет.
public final class FtHelper {
    public static final String[] NAMES = {"Дезориентация", "Трапка", "Пласт", "Явная пыль",
            "Снежок заморозка", "Огненный шар"};
    private static final int WHITE = 0xF0FFFFFF, RED = 0xF0FF3838;

    // запущенный таймер: где стоит предмет и когда закончится
    private record Timer(int item, Vec3d centre, long start) {
    }

    private static final List<Timer> timers = new ArrayList<>();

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
            Flight.Path path = Flight.simulate(tickDelta, 1.5, 0.03, true);
            return path.landed() ? path.end() : null;
        }
        // остальное считаем летящим прямо, туда, куда смотришь
        Vec3d eye = mc.player.getCameraPosVec(tickDelta);
        Vec3d look = WorldLines.look(Math.toRadians(mc.gameRenderer.getCamera().getYaw()),
                Math.toRadians(mc.gameRenderer.getCamera().getPitch()));
        HitResult hit = Flight.blockBetween(eye, eye.add(look.x * 64, look.y * 64, look.z * 64));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getPos();
    }

    private static int itemOf(ItemStack stack) {
        return stack == null || stack.isEmpty() ? -1 : match(stack.getName().getString());
    }

    // вызывается, когда ты используешь предмет (правая кнопка)
    public static void used(ItemStack stack) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int item = itemOf(stack);
        if (item < 0 || !Module.FT_HELPER.enabled() || !Config.get().ftTimer || mc.player == null || mc.world == null) return;
        // повторное нажатие в ту же секунду не считается
        long now = Util.getMeasuringTimeMs();
        for (Timer t : timers) if (t.item() == item && now - t.start() < 1000) return;
        Config c = Config.get();
        Vec3d centre = c.ftLanding[item] ? landing(mc, stack, 1f) : mc.player.getLerpedPos(1f);
        if (centre == null) return;
        timers.add(new Timer(item, centre, now));
        while (timers.size() > 6) timers.remove(0);
    }

    private static void drawRing(DrawContext ctx, WorldLines lines, Vec3d centre, double radius, int color) {
        lines.circle(centre.add(0, 0.08, 0), radius, 2, color);
    }

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Module.FT_HELPER.enabled()) return;
        Config c = Config.get();
        boolean first = mc.options.getPerspective().isFirstPerson();
        long now = Util.getMeasuringTimeMs();
        WorldLines lines = first ? new WorldLines(ctx, tickDelta) : null;
        // таймеры уже использованных предметов
        timers.removeIf(t -> now - t.start() > c.ftDuration[t.item()] * 1000L);
        for (Timer t : timers) {
            double radius = c.ftRadius[t.item()];
            boolean inside = seenInside(mc, t.centre(), radius, tickDelta);
            int color = inside ? RED : WHITE;
            if (lines != null) {
                drawRing(ctx, lines, t.centre(), radius, color);
                double left = c.ftDuration[t.item()] - (now - t.start()) / 1000.0;
                lines.label(NAMES[t.item()] + " " + String.format(Locale.ROOT, "%.1f", left) + " с",
                        t.centre().add(0, 1.2, 0), color);
            }
        }
        // радиус предмета в руке
        ItemStack stack = mc.player.getMainHandStack();
        int item = itemOf(stack);
        if (item < 0) {
            stack = mc.player.getOffHandStack();
            item = itemOf(stack);
        }
        if (item < 0) return;
        double radius = c.ftRadius[item];
        Vec3d centre = c.ftLanding[item] ? landing(mc, stack, tickDelta) : mc.player.getLerpedPos(tickDelta);
        if (centre == null) return;
        boolean inside = seenInside(mc, centre, radius, tickDelta);
        int color = inside ? RED : WHITE;
        if (lines != null) drawRing(ctx, lines, centre, radius, color);
        String label = NAMES[item] + " · " + Math.round(radius) + " бл." + (inside ? " · игрок в радиусе" : "");
        int cx = ctx.getScaledWindowWidth() / 2, y = ctx.getScaledWindowHeight() - 78;
        int w = UI.width(label) + 14;
        UI.round(ctx, cx - w / 2, y, w, 15, 5, 0xB0141416);
        UI.center(ctx, label, cx, y + 3, color);
    }
}
