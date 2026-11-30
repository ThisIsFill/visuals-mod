package filevisuals.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.class)
public interface DisplayInvoker {
    @Invoker("setTransformation")
    void filevisuals$setTransformation(AffineTransformation transformation);

    // плавный переход между позами
    @Invoker("setInterpolationDuration")
    void filevisuals$setInterpolationDuration(int ticks);

    @Invoker("setStartInterpolation")
    void filevisuals$setStartInterpolation(int ticks);
}
