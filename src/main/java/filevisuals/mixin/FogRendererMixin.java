package filevisuals.mixin;

import filevisuals.Boost;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Только убирает туман (Boost FPS). Свой туман мод больше не добавляет:
// из-за него вдалеке всё заливало одним цветом.
@Mixin(FogRenderer.class)
public class FogRendererMixin {
    private static final String TARGET = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V";

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float filevisuals$distanceStart(float value) {
        return Boost.hidesFog() ? 1_000_000f : value;
    }

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float filevisuals$distanceEnd(float value) {
        return Boost.hidesFog() ? 1_000_001f : value;
    }
}
