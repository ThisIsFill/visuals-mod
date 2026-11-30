package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

public final class Friends {
    public static boolean has(String nick) {
        return Config.get().friends.stream().anyMatch(nick::equalsIgnoreCase);
    }

    public static void add(String nick) {
        if (nick.isEmpty() || has(nick)) return;
        Config.get().friends.add(nick);
        Config.save();
        Hud.notify(nick + " добавлен в друзья.");
    }

    // игроки с этого сервера, которых ещё нет в друзьях
    public static List<String> online() {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<String> out = new ArrayList<>();
        if (mc.getNetworkHandler() == null) return out;
        String me = mc.getSession().getUsername();
        for (PlayerListEntry entry : mc.getNetworkHandler().getListedPlayerListEntries()) {
            String nick = entry.getProfile().name();
            // в списке серверов бывают строки-украшения, они не похожи на ник
            if (nick.matches("[A-Za-z0-9_]{3,16}") && !nick.equalsIgnoreCase(me) && !has(nick)) out.add(nick);
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    // бинд: добавляет игрока, на которого ты смотришь вблизи
    public static void addTargeted(MinecraftClient mc) {
        if (mc.targetedEntity instanceof PlayerEntity p && !p.isInvisible()) {
            String nick = p.getName().getString();
            if (has(nick)) Hud.notify(nick + " уже в друзьях.");
            else add(nick);
        } else {
            Hud.notify("Наведи прицел на игрока рядом.");
        }
    }
}
