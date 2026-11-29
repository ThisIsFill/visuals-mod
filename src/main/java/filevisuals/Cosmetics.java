package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Вкладка Models. Модель вместо игрока видна только на твоём экране.
public final class Cosmetics {
    public static final String[] NAMES = {"Дед Мороз", "День матери", "Маскот FV"};
    private static final double RANGE = 48 * 48;

    private record Worn(int type, List<DisplayEntity.BlockDisplayEntity> parts) {
    }

    private static final Map<UUID, Worn> worn = new HashMap<>();
    private static ClientWorld world;

    private static ModelData.Part[] data(int type) {
        return switch (type) {
            case 1 -> ModelData.MOTHERS_DAY;
            case 2 -> ModelData.MASCOT;
            default -> ModelData.SANTA;
        };
    }

    // скрыт ли обычный вид этого игрока
    public static boolean replaces(UUID id) {
        return worn.containsKey(id);
    }

    private static boolean wants(MinecraftClient mc, PlayerEntity p) {
        Config c = Config.get();
        // невидимых и наблюдателей не трогаем: модель выдала бы их
        if (!p.isAlive() || p.isInvisible() || p.isSpectator()) return false;
        if (p == mc.player) return c.models && !mc.options.getPerspective().isFirstPerson();
        if (!c.modelsFriends || Boost.hidesPlayers() || p.squaredDistanceTo(mc.player) > RANGE) return false;
        String name = p.getName().getString();
        return c.friends.stream().anyMatch(name::equalsIgnoreCase);
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != world) {
            worn.clear();   // старый мир забрал свои объекты
            world = mc.world;
        }
        if (world == null || mc.player == null) return;
        int type = Math.floorMod(Config.get().modelType, NAMES.length);
        Set<UUID> seen = new HashSet<>();
        for (PlayerEntity p : world.getPlayers()) {
            if (!wants(mc, p)) continue;
            seen.add(p.getUuid());
            Worn current = worn.get(p.getUuid());
            if (current != null && current.type() != type) {
                Props.remove(world, current.parts());
                current = null;
            }
            if (current == null) {
                current = new Worn(type, Props.model(world, p.getX(), p.getY(), p.getZ(), data(type), 0.95f));
                worn.put(p.getUuid(), current);
            }
            double lower = p.isSneaking() ? -0.2 : 0;
            Props.place(current.parts(), p.getX(), p.getY() + lower, p.getZ(), p.bodyYaw);
        }
        worn.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) return false;
            Props.remove(world, entry.getValue().parts());
            return true;
        });
    }
}
