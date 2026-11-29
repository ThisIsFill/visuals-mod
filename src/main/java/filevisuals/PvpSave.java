package filevisuals;

import filevisuals.mixin.BossBarAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

// Защищает от случайного выхода во время PvP
public final class PvpSave {
    private static final long COMBAT_MS = 30_000;
    private static long hitAt = -COMBAT_MS;
    private static final Set<ClickableWidget> locked = new HashSet<>();

    public static void startCombat() {
        hitAt = Util.getMeasuringTimeMs();
    }

    // PvP: полоска сверху с "PVP"/"ПВП" или недавний удар (30 секунд)
    public static boolean inCombat() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return false;
        for (ClientBossBar bar : ((BossBarAccessor) mc.inGameHud.getBossBarHud()).filevisuals$bossBars().values()) {
            String text = bar.getName().getString().toLowerCase(Locale.ROOT);
            if (text.contains("pvp") || text.contains("пвп")) return true;
        }
        return Util.getMeasuringTimeMs() - hitAt < COMBAT_MS;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.player == null) {
            hitAt = -COMBAT_MS;
            return;
        }
        if (mc.player.hurtTime > 0 && mc.player.getRecentDamageSource() != null
                && mc.player.getRecentDamageSource().getAttacker() instanceof PlayerEntity other && other != mc.player) {
            startCombat();
        }
    }

    public static boolean allowCommand(String command) {
        if (!Module.PVP_SAVE.enabled()) return true;
        String name = command.trim().toLowerCase(Locale.ROOT).split("\\s+")[0];
        name = name.substring(name.indexOf(':') + 1);   // /essentials:suicide тоже считается
        if (name.equals("suicide") || name.equals("hub") && inCombat()) {
            Hud.notify("PvP Save: команда /" + name + " заблокирована.");
            return false;
        }
        return true;
    }

    // В бою кнопка выхода в меню паузы не нажимается
    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof GameMenuScreen)) return;
            locked.clear();
            ScreenEvents.afterTick(screen).register(current -> {
                boolean block = Module.PVP_SAVE.enabled() && inCombat();
                String leave = Text.translatable("menu.disconnect").getString();
                String back = Text.translatable("menu.returnToMenu").getString();
                for (ClickableWidget widget : Screens.getButtons(current)) {
                    String label = widget.getMessage().getString();
                    if (block && widget.active && (label.equals(leave) || label.equals(back))) {
                        widget.active = false;
                        locked.add(widget);
                    } else if (!block && locked.remove(widget)) {
                        widget.active = true;
                    }
                }
            });
        });
    }
}
