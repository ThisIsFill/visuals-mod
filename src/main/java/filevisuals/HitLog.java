package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

// На каком расстоянии тебя ударили. Хитбокс обычного игрока достаёт примерно на 3 блока,
// заметно больше значит увеличенный хитбокс или reach. Из-за пинга цифры приблизительные.
public final class HitLog {
    public record Entry(String name, double distance, long at) {
    }

    public static final double NORMAL = 3.3;
    private static final List<Entry> entries = new ArrayList<>();

    public static void record(Entity attacker) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(attacker instanceof PlayerEntity) || mc.player == null) return;
        Box box = mc.player.getBoundingBox();
        Vec3d eye = attacker.getEyePos();
        double dx = Math.max(Math.max(box.minX - eye.x, 0), eye.x - box.maxX);
        double dy = Math.max(Math.max(box.minY - eye.y, 0), eye.y - box.maxY);
        double dz = Math.max(Math.max(box.minZ - eye.z, 0), eye.z - box.maxZ);
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance > 12) return;   // слишком далеко: это не удар по тебе
        long now = Util.getMeasuringTimeMs();
        if (!entries.isEmpty() && now - entries.get(0).at() < 150) return;   // один удар - одна запись
        entries.add(0, new Entry(attacker.getName().getString(), distance, now));
        while (entries.size() > 4) entries.remove(entries.size() - 1);
    }

    // свежие записи, не старше 20 секунд
    public static List<Entry> recent() {
        long now = Util.getMeasuringTimeMs();
        entries.removeIf(e -> now - e.at() > 20_000);
        return entries;
    }

    public static void clear() {
        entries.clear();
    }
}
