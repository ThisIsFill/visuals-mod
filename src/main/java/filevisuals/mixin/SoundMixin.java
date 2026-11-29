package filevisuals.mixin;

import filevisuals.Boost;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundSystem.class)
public class SoundMixin {
    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void filevisuals$noTotemSound(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
        if (Boost.hidesTotem() && sound.getId().getPath().equals("item.totem.use")) {
            // берём значение по имени, чтобы сборка не зависела от названия константы
            for (SoundSystem.PlayResult result : SoundSystem.PlayResult.values()) {
                if (result.toString().startsWith("NOT")) cir.setReturnValue(result);
            }
        }
    }
}
