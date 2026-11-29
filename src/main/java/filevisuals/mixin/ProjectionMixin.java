package filevisuals.mixin;

import filevisuals.Stretch;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class ProjectionMixin {
    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"))
    private void filevisuals$stretch(float fovDegrees, CallbackInfoReturnable<Matrix4f> cir) {
        float factor = Stretch.factor();
        if (factor != 1f) cir.getReturnValue().m00(cir.getReturnValue().m00() * factor);
    }
}
