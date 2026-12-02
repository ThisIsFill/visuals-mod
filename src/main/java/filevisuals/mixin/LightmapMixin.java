package filevisuals.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import filevisuals.Module;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// FullBright: таблица освещения целиком заливается белым. Никакого цветного оттенка.
@Mixin(LightmapTextureManager.class)
public class LightmapMixin {
    @Shadow
    @Final
    private GpuTexture glTexture;

    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void filevisuals$fullBright(float tickProgress, CallbackInfo ci) {
        // с шейдером-небом свет мира ночной, и земля выходит чёрной: тогда тоже всё освещаем
        boolean skyShader = filevisuals.Config.get().skyStyle >= 1 && filevisuals.Config.get().skyStyle <= 4
                && filevisuals.Shaders.fxActive();
        if (Module.FULL_BRIGHT.enabled() || skyShader) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(glTexture, -1);
        }
    }
}
