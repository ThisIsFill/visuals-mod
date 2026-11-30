package filevisuals.mixin;

import filevisuals.FirstPersonHand;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public class HandMixin {
    @Inject(method = "renderRightArm", at = @At("HEAD"), cancellable = true, require = 0)
    private void filevisuals$right(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skin,
                                   boolean sleeve, CallbackInfo ci) {
        if (FirstPersonHand.render(matrices, queue, light, true)) ci.cancel();
    }

    @Inject(method = "renderLeftArm", at = @At("HEAD"), cancellable = true, require = 0)
    private void filevisuals$left(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skin,
                                  boolean sleeve, CallbackInfo ci) {
        if (FirstPersonHand.render(matrices, queue, light, false)) ci.cancel();
    }
}
