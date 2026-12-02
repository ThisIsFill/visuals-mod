package filevisuals.mixin;

import filevisuals.HitLog;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Запоминает, кто и с какого расстояния ударил тебя в ближнем бою
@Mixin(ClientPlayNetworkHandler.class)
public class DamageMixin {
    @Inject(method = "onEntityDamage", at = @At("TAIL"), require = 0)
    private void filevisuals$damage(EntityDamageS2CPacket packet, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        // пакет урона разобран, а твой hurtTime только что стал максимальным: значит, ударили тебя
        if (mc.world == null || mc.player == null || mc.player.hurtTime < 9) return;
        DamageSource source = packet.createDamageSource(mc.world);
        // стрелы и снаряды не считаются: у них дистанция другая
        if (source.getAttacker() != null && source.getAttacker() == source.getSource()) {
            HitLog.record(source.getAttacker());
        }
    }
}
