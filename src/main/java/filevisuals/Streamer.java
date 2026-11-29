package filevisuals;

import net.minecraft.client.MinecraftClient;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Streamer {
    private static final String HIDDEN = "НЕ ПОДГЛЯДЫВАТЬ";
    private static final Pattern SECRET = Pattern.compile(
            "^\\s*/(register|reg|login|l|changepassword|changepass|cp)\\s+(?=\\S)", Pattern.CASE_INSENSITIVE);

    // Возвращает то, что показать вместо куска строки, или null, если прятать не надо
    public static String mask(String full, String part, int firstIndex) {
        if (!Module.STREAMER.enabled() || !Config.get().hidePassword) return null;
        Matcher m = SECRET.matcher(full);
        if (!m.find()) return null;
        int secretAt = m.end();
        if (firstIndex + part.length() <= secretAt) return part;
        if (firstIndex <= secretAt) return part.substring(0, secretAt - firstIndex) + HIDDEN;
        return "";
    }

    public static String replaceNick(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getSession() == null || !Module.STREAMER.enabled() || !Config.get().hideNick) return text;
        String nick = mc.getSession().getUsername();
        return nick.isEmpty() || !text.contains(nick) ? text : text.replace(nick, Config.get().fakeNick);
    }
}
