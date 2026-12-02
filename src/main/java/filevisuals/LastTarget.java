package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;

import java.util.UUID;

// Игрок, которого ты бил последним, и игрок под прицелом. Невидимые не показываются.
public final class LastTarget {
    private static UUID last;
    private static long hitAt;

    public static void hit(PlayerEntity p) {
        last = p.getUuid();
        hitAt = Util.getMeasuringTimeMs();
    }

    private static boolean shown(MinecraftClient mc, PlayerEntity p) {
        return p != null && p != mc.player && p.isAlive() && !p.isSpectator() && !p.isInvisible()
                && !p.isInvisibleTo(mc.player);
    }

    // под прицелом, иначе тот, кого ударили в последние 8 секунд
    public static PlayerEntity aimed() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return null;
        if (mc.targetedEntity instanceof PlayerEntity p && shown(mc, p)) return p;
        return recent();
    }

    public static PlayerEntity recent() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || last == null || Util.getMeasuringTimeMs() - hitAt > 8000) return null;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p.getUuid().equals(last)) return shown(mc, p) ? p : null;
        }
        return null;
    }
}
