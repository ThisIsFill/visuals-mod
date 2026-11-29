package filevisuals.mixin;

import filevisuals.Boost;
import filevisuals.Cosmetics;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderManager.class)
public class EntityHideMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
    private <E extends Entity> void filevisuals$hide(E entity, Frustum frustum, double x, double y, double z,
                                                     CallbackInfoReturnable<Boolean> cir) {
        if (Boost.hides(entity) || Cosmetics.replaces(entity.getUuid())) cir.setReturnValue(false);
    }
}
