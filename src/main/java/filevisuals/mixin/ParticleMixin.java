package filevisuals.mixin;

import filevisuals.Boost;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleManager.class)
public class ParticleMixin {
    @Inject(method = "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;I)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void filevisuals$noTotemBurst(Entity entity, ParticleEffect effect, int age, CallbackInfo ci) {
        if (effect.getType() == ParticleTypes.TOTEM_OF_UNDYING && Boost.hidesTotem()) ci.cancel();
    }

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void filevisuals$noTotemParticle(ParticleEffect effect, double x, double y, double z, double vx, double vy,
                                             double vz, CallbackInfoReturnable<Particle> cir) {
        if (effect.getType() == ParticleTypes.TOTEM_OF_UNDYING && Boost.hidesTotem()) cir.setReturnValue(null);
    }
}
