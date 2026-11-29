package filevisuals;

import net.minecraft.client.MinecraftClient;

// Растянутая картинка мира, как при другом разрешении. Меню и HUD не меняются.
public final class Stretch {
    public static final String[] NAMES = {"Обычный", "16:10", "4:3", "5:4", "1:1"};
    private static final float[] ASPECT = {0f, 1.6f, 4f / 3f, 1.25f, 1f};

    // во сколько раз растянуть мир по горизонтали
    public static float factor() {
        int mode = Math.floorMod(Config.get().stretch, NAMES.length);
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
        if (mode == 0 || w <= 0 || h <= 0) return 1f;
        return Math.max(1f, ((float) w / h) / ASPECT[mode]);
    }
}
