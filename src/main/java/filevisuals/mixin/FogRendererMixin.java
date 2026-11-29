package filevisuals.mixin;

import filevisuals.Boost;
import filevisuals.Winter;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Новогодний туман. Он только приближает туман и никогда не отодвигает обычный.
@Mixin(FogRenderer.class)
public class FogRendererMixin {
    private static final String TARGET = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V";

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float filevisuals$envStart(float value) {
        return Winter.fog(value, 0.15f);
    }

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float filevisuals$envEnd(float value) {
        return Winter.fog(value, 1f);
    }

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float filevisuals$distanceStart(float value) {
        return Boost.hidesFog() ? 1_000_000f : Winter.fog(value, 0.15f);
    }

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float filevisuals$distanceEnd(float value) {
        return Boost.hidesFog() ? 1_000_001f : Winter.fog(value, 1f);
    }
}
