package filevisuals.mixin;

import filevisuals.Config;
import filevisuals.FileVisualsClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void filevisuals$zoom(CallbackInfoReturnable<Float> cir) {
        if (FileVisualsClient.zooming) {
            // 0.1 = слабое приближение, 1.0 = самое сильное
            cir.setReturnValue(cir.getReturnValueF() * (1f - 0.9f * Config.get().zoomStrength));
        }
    }
}
