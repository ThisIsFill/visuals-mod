package filevisuals;

import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class Keys {
    public static String name(int key) {
        if (key < 0) return "---";
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) return "RShift";
        return InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }
}
