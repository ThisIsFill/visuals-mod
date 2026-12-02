package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Вкладка Models. Модель вместо игрока видна только на твоём экране.
public final class Cosmetics {
    // в игре остались только эти три модели
    public static final int[] ALLOWED = {0, 2, 4};

    public static boolean allowed(int type) {
        for (int a : ALLOWED) if (a == type) return true;
        return false;
    }

    public static final String[] NAMES = {"Дед Мороз", "Аниме девочка", "Снеговик", "Гуль", "Бледный монстр", "Пачка чипсов"};
    private static final double RANGE = 48 * 48;
    private static final float SCALE = 0.95f;

    private record Worn(int type, List<DisplayEntity.BlockDisplayEntity> parts) {
    }

    private static final Map<UUID, Worn> worn = new HashMap<>();
    private static ClientWorld world;

    private static ModelData.Part[] data(int type) {
        return switch (type) {
            case 1 -> ModelData.ANIME;
            case 2 -> ModelData.SNOWMAN;
            case 3 -> ModelData.GHOUL;
            case 4 -> ModelData.BEAST;
            case 5 -> ModelData.CHIPS;
            default -> ModelData.SANTA;
        };
    }

    // бледный монстр крупнее остальных
    private static float scale(int type) {
        return type == 4 ? 1.2f : SCALE;
    }

    private static int[] groups(int type) {
        return switch (type) {
            case 1 -> ModelData.ANIME_GROUPS;
            case 2 -> ModelData.SNOWMAN_GROUPS;
            case 3 -> ModelData.GHOUL_GROUPS;
            case 4 -> ModelData.BEAST_GROUPS;
            case 5 -> ModelData.CHIPS_GROUPS;
            default -> ModelData.SANTA_GROUPS;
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
        int type = allowed(Config.get().modelType) ? Config.get().modelType : 0;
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
                current = new Worn(type, Props.model(world, p.getX(), p.getY(), p.getZ(), data(type), scale(type)));
                worn.put(p.getUuid(), current);
            }
            Props.place(current.parts(), p.getX(), p.getY(), p.getZ(), p.bodyYaw);
            if (!mc.isPaused() && Config.get().modelAnimation) {
                // повторяем движения игрока: шаги, голову, взмах рукой, прыжок и приседание
                ModelPose.State state = new ModelPose.State(
                        p.limbAnimator.getAnimationProgress(), p.limbAnimator.getSpeed(), p.age,
                        MathHelper.wrapDegrees(p.headYaw - p.bodyYaw), p.getPitch(), p.getHandSwingProgress(1f),
                        p.isSneaking(), !p.isOnGround() && !p.getAbilities().flying);
                Props.pose(current.parts(), data(type), groups(type), type, state, scale(type));
            } else if (!Config.get().modelAnimation) {
                Props.pose(current.parts(), data(type), groups(type), type, null, scale(type));   // стоит смирно
            }
        }
        worn.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) return false;
            Props.remove(world, entry.getValue().parts());
            return true;
        });
    }
}
