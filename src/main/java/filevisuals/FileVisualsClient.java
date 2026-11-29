package filevisuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.EnumSet;

public class FileVisualsClient implements ClientModInitializer {
    public static KeyBinding openKey;
    public static boolean zooming = false;

    private final EnumSet<Module> held = EnumSet.noneOf(Module.class);
    private boolean sprintForced = false;
    private StatusEffectInstance brightEffect;
    private long lastTap = 0;
    private boolean pointHeld = false;

    @Override
    public void onInitializeClient() {
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.filevisuals.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.create(Identifier.of("filevisuals", "main"))));

        HudElementRegistry.addLast(Identifier.of("filevisuals", "hud"),
                (context, tickCounter) -> Hud.render(context));

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        while (openKey.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new MenuScreen());
        }
        zooming = false;
        Team.tick(client);
        Winter.tick(client);
        if (client.player == null) {
            brightEffect = null;
            return;
        }
        Config config = Config.get();

        // Бинды функций работают только в игре, не в чате и не в меню
        for (Module m : Module.values()) {
            boolean down = client.currentScreen == null && m.key() >= 0
                    && InputUtil.isKeyPressed(client.getWindow(), m.key());
            if (m == Module.ZOOM) {
                zooming = down && m.enabled();   // зум, пока клавиша зажата
            } else if (down && !held.contains(m)) {
                m.toggle();
            }
            if (down) held.add(m); else held.remove(m);
        }

        // Бинд метки
        boolean pointDown = client.currentScreen == null && config.pointKey >= 0
                && InputUtil.isKeyPressed(client.getWindow(), config.pointKey);
        if (pointDown && !pointHeld) Waypoints.place();
        pointHeld = pointDown;

        // Auto Sprint
        if (Module.AUTO_SPRINT.enabled() && client.currentScreen == null && client.options.forwardKey.isPressed()) {
            client.options.sprintKey.setPressed(true);
            sprintForced = true;
        } else if (sprintForced) {
            client.options.sprintKey.setPressed(false);
            sprintForced = false;
        }

        // FullBright: ночное зрение только на твоей стороне
        if (Module.FULL_BRIGHT.enabled()) {
            if (!client.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
                brightEffect = new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, false, false);
                client.player.addStatusEffect(brightEffect);
            }
        } else if (brightEffect != null) {
            // убираем только свой эффект, настоящее зелье не трогаем
            if (client.player.getStatusEffect(StatusEffects.NIGHT_VISION) == brightEffect) {
                client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
            brightEffect = null;
        }

        // Tape Mouse: клики левой кнопкой. По игрокам не кликает.
        if (Module.TAPE_MOUSE.enabled() && client.currentScreen == null
                && !(client.targetedEntity instanceof PlayerEntity)) {
            long now = Util.getMeasuringTimeMs();
            if (now - lastTap >= (long) (config.tapeDelay * 1000)) {
                lastTap = now;
                KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(client.options.attackKey));
            }
        }
    }
}
