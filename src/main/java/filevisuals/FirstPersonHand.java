package filevisuals;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;

// Пока включена модель, пустая рука от первого лица выглядит как рука этой модели
public final class FirstPersonHand {
    // true: нарисовали свою руку, обычную рисовать не нужно
    public static boolean render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, boolean right) {
        Config c = Config.get();
        if (!c.models) return false;
        ModelData.Part[] hand = ModelData.HANDS[Math.floorMod(c.modelType, ModelData.HANDS.length)];
        float side = right ? 1f : -1f;
        float centre = right ? -6f : 6f;    // там же, где обычная рука игрока
        for (ModelData.Part p : hand) {
            matrices.push();
            matrices.translate((centre + p.x() * side - p.w() / 2) / 16f, p.y() / 16f, (p.z() - p.d() / 2) / 16f);
            matrices.scale(p.w() / 16f, p.h() / 16f, p.d() / 16f);
            queue.submitBlock(matrices, p.block().getDefaultState(), light, OverlayTexture.DEFAULT_UV, 0);
            matrices.pop();
        }
        return true;
    }
}
