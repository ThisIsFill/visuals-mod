package filevisuals;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

// Свои конфиги и коды для друзей. Сохраняются только настройки.
// Метки, друзья, команды на клавишах и данные группы никуда не попадают.
public final class ConfigStore {
    // shared: конфиг пришёл по коду друга
    public record Profile(String name, boolean shared, JsonObject data) {
    }

    public static final int MAX_NAME = 24;
    private static final String PREFIX = "FV1:";
    private static final int MAX_CODE = 20_000, MAX_JSON = 65_536;
    private static final Gson GSON = new Gson();

    // это можно передать другу. Всё, чего нет в списке, из кода не берётся
    private static final String[] SHARED = {"tapeDelay", "zoomStrength", "crossSize", "crossStyle", "crossColor",
            "infoX", "infoY", "bindsX", "bindsY", "coordsX", "coordsY", "targetX", "targetY",
            "winter", "winterCover", "winterRussian", "winterBlizzard", "winterSound", "winterFlakes", "winterFog",
            "winterSanta", "winterSnowmen", "winterShowSanta", "winterShowSnowmen",
            "skyStyle", "floorShimmer", "floorRain", "floorIce", "shimmerColor", "stretch", "killEffect",
            "noTotem", "noFog", "noWeather", "noPlayers", "noMobs", "noSunMoon",
            "models", "modelsFriends", "modelType", "modelAnimation", "ftRadius", "ftLanding", "trajectory",
            "pvpCamera", "pvpFov", "pvpNoDistortion", "pvpArmor", "pvpItems", "pvpEffects", "pvpKeys",
            "pvpHitMarker", "pvpLowHealth", "armorX", "armorY", "stockX", "stockY", "effectsX", "effectsY",
            "keysX", "keysY"};
    // только в своих конфигах: клавиши и скрытие ника
    private static final String[] OWN = {"keys", "pointKey", "friendKey", "hideNick", "hidePassword", "fakeNick"};
    // эти функции чужой конфиг не включает и не выключает
    private static final Set<String> NOT_SHARED = Set.of("TAPE_MOUSE", "STREAMER");

    private static List<Profile> cache;

    private static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("filevisuals-configs");
    }

    private static Path file(String name) {
        return folder().resolve("cfg_" + name + ".json");
    }

    // в названии только буквы, цифры, пробел, _ и -, поэтому оно годится и для имени файла
    public static String clean(String name) {
        String s = name.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        return s.length() > MAX_NAME ? s.substring(0, MAX_NAME).trim() : s;
    }

    public static List<Profile> list() {
        if (cache != null) return cache;
        List<Profile> out = new ArrayList<>();
        if (Files.isDirectory(folder())) {
            try (Stream<Path> files = Files.list(folder())) {
                for (Path path : files.toList()) {
                    String fileName = path.getFileName().toString();
                    if (!fileName.startsWith("cfg_") || !fileName.endsWith(".json")) continue;
                    try {
                        JsonObject o = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8))
                                .getAsJsonObject();
                        String name = clean(fileName.substring(4, fileName.length() - 5));
                        if (!name.isEmpty()) {
                            out.add(new Profile(name, o.get("shared").getAsBoolean(), o.get("data").getAsJsonObject()));
                        }
                    } catch (IOException | RuntimeException e) {
                        System.err.println("FileVisuals: конфиг " + fileName + " повреждён: " + e);
                    }
                }
            } catch (IOException e) {
                System.err.println("FileVisuals: " + e);
            }
        }
        out.sort(Comparator.comparing(p -> p.name().toLowerCase()));
        cache = out;
        return out;
    }

    public static Profile find(String name) {
        for (Profile p : list()) if (p.name().equalsIgnoreCase(name)) return p;
        return null;
    }

    private static boolean write(Profile p) {
        JsonObject o = new JsonObject();
        o.addProperty("shared", p.shared());
        o.add("data", p.data());
        try {
            Files.createDirectories(folder());
            Files.writeString(file(p.name()), GSON.toJson(o), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            System.err.println("FileVisuals: не удалось сохранить конфиг: " + e);
            return false;
        } finally {
            cache = null;
        }
    }

    // сохраняет нынешние настройки. Одинаковое название перезаписывается
    public static Profile save(String wanted) {
        String name = clean(wanted);
        if (name.isEmpty()) return null;
        Profile old = find(name);
        if (old != null) name = old.name();
        Config current = Config.get();
        JsonObject all = GSON.toJsonTree(current).getAsJsonObject();
        JsonObject data = new JsonObject();
        for (String key : SHARED) data.add(key, all.get(key));
        for (String key : OWN) data.add(key, all.get(key));
        JsonObject enabled = new JsonObject();
        for (Module m : Module.values()) enabled.addProperty(m.name(), m.enabled());
        data.add("enabled", enabled);
        Profile p = new Profile(name, false, data);
        return write(p) ? p : null;
    }

    public static void delete(Profile p) {
        try {
            Files.deleteIfExists(file(p.name()));
        } catch (IOException e) {
            System.err.println("FileVisuals: не удалось удалить конфиг: " + e);
        }
        cache = null;
    }

    // только разрешённые для передачи настройки
    private static JsonObject shareable(JsonObject data) {
        JsonObject out = new JsonObject();
        for (String key : SHARED) if (data.has(key)) out.add(key, data.get(key));
        JsonObject enabled = new JsonObject();
        if (data.has("enabled") && data.get("enabled").isJsonObject()) {
            JsonObject from = data.get("enabled").getAsJsonObject();
            for (Module m : Module.values()) {
                if (!NOT_SHARED.contains(m.name()) && from.has(m.name())) enabled.add(m.name(), from.get(m.name()));
            }
        }
        out.add("enabled", enabled);
        return out;
    }

    public static String code(Profile p) {
        JsonObject o = new JsonObject();
        o.addProperty("name", p.name());
        o.add("data", shareable(p.data()));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream zip = new GZIPOutputStream(bytes)) {
            zip.write(GSON.toJson(o).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);   // запись в память не ломается
        }
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
    }

    // читает код друга и сохраняет как новый конфиг. Настройки не меняются, пока не нажать «Применить».
    // null: это не код FileVisuals или он обрезан
    public static Profile importCode(String text) {
        if (text == null) return null;
        String s = text.replaceAll("\\s", "");
        if (!s.startsWith(PREFIX) || s.length() > MAX_CODE) return null;
        try {
            byte[] packed = Base64.getUrlDecoder().decode(s.substring(PREFIX.length()));
            byte[] json;
            try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
                json = zip.readNBytes(MAX_JSON + 1);
            }
            if (json.length > MAX_JSON) return null;
            JsonObject o = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject data = shareable(o.get("data").getAsJsonObject());
            merge(new Config(), data, true);      // проверка: значения должны читаться
            String base = clean(o.get("name").getAsString());
            if (base.isEmpty()) base = "Конфиг друга";
            String name = base;
            // свои конфиги чужим кодом не перезаписываются
            for (int i = 2; find(name) != null; i++) {
                String suffix = " " + i;
                name = base.substring(0, Math.min(base.length(), MAX_NAME - suffix.length())).trim() + suffix;
            }
            Profile p = new Profile(name, true, data);
            return write(p) ? p : null;
        } catch (IOException | RuntimeException | StackOverflowError e) {
            System.err.println("FileVisuals: плохой код конфига: " + e);
            return null;
        }
    }

    // настройки base, поверх которых положен конфиг
    private static Config merge(Config base, JsonObject data, boolean shared) {
        JsonObject all = GSON.toJsonTree(base).getAsJsonObject();
        for (String key : SHARED) if (data.has(key)) all.add(key, data.get(key));
        if (!shared) for (String key : OWN) if (data.has(key)) all.add(key, data.get(key));
        Config next = GSON.fromJson(all, Config.class);
        next.sanitize();
        if (data.has("enabled") && data.get("enabled").isJsonObject()) {
            JsonObject enabled = data.get("enabled").getAsJsonObject();
            for (Module m : Module.values()) {
                if (shared && NOT_SHARED.contains(m.name())) continue;
                JsonElement value = enabled.get(m.name());
                if (value != null) next.enabled.put(m.name(), value.getAsBoolean());
            }
        }
        return next;
    }

    public static boolean apply(Profile p) {
        boolean boosted = Module.BOOST_FPS.enabled();
        if (boosted) Boost.restore();     // сначала вернуть графику, какой она была
        boolean smooth = Module.SMOOTH_PVP.enabled();
        if (smooth) SmoothPvp.restore();
        Config next;
        try {
            next = merge(Config.get(), p.data(), p.shared());
        } catch (RuntimeException e) {
            System.err.println("FileVisuals: " + e);
            if (boosted) Boost.apply();
            if (smooth) SmoothPvp.apply();
            return false;
        }
        Config.replace(next);
        if (Module.BOOST_FPS.enabled()) Boost.apply();
        if (Module.SMOOTH_PVP.enabled()) SmoothPvp.apply();
        Config.save();
        boolean wantsShader = next.skyStyle > 0 || next.floorShimmer || next.floorRain || next.floorIce;
        if (Shaders.hasIris() && (wantsShader || Shaders.fxActive())) Shaders.applyFx();
        return true;
    }

    // что внутри конфига, строками для меню
    public static List<String> describe(Profile p) {
        List<String> out = new ArrayList<>();
        Config c;
        try {
            c = merge(new Config(), p.data(), p.shared());
        } catch (RuntimeException e) {
            out.add("Конфиг повреждён.");
            return out;
        }
        List<String> on = new ArrayList<>();
        for (Module m : Module.values()) {
            if (c.enabled.getOrDefault(m.name(), m == Module.ZOOM || m == Module.HUD)) on.add(m.title);
        }
        out.add("Включено: " + (on.isEmpty() ? "ничего" : String.join(", ", on)));
        String[] skies = {"обычное", "Galaxy", "Aurora", "Sunset", "Starry Night", "новогоднее"};
        out.add("Небо: " + skies[c.skyStyle]);
        List<String> floor = new ArrayList<>();
        if (c.floorShimmer) floor.add("переливание");
        if (c.floorRain) floor.add("после дождя");
        if (c.floorIce) floor.add("лёд");
        out.add("Пол: " + (floor.isEmpty() ? "обычный" : String.join(", ", floor)));
        out.add("Новогодний режим: " + (c.winter ? "да" : "нет"));
        out.add("Экран: " + Stretch.NAMES[c.stretch]);
        out.add("Эффект убийства: " + KillEffects.NAMES[c.killEffect]);
        out.add("Модель: " + (c.models ? Cosmetics.NAMES[c.modelType] : "выключена"));
        if (c.enabled.getOrDefault(Module.BOOST_FPS.name(), false)) {
            List<String> gone = new ArrayList<>();
            if (c.noTotem) gone.add("тотемы");
            if (c.noFog) gone.add("туман");
            if (c.noWeather) gone.add("погоду");
            if (c.noPlayers) gone.add("игроков");
            if (c.noMobs) gone.add("мобов");
            if (c.noSunMoon) gone.add("солнце и луну");
            if (!gone.isEmpty()) out.add("Boost убирает: " + String.join(", ", gone));
        }
        return out;
    }
}
