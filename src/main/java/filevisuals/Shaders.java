package filevisuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.util.Util;
import java.util.Locale;
import java.util.stream.Stream;

// Включает шейдерпаки из папки shaderpacks через мод Iris.
// Iris вызывается через reflection, поэтому без него FileVisuals тоже запускается.
public final class Shaders {
    public record Pack(String title, String name, String search) {
    }

    public static final Pack[] PACKS = {
            new Pack("Средний шейдер", "deathlyhallows", "deathlyhallows"),
            new Pack("Хороший шейдер", "Sundial-Lite", "sundial"),
            new Pack("Красивый шейдер", "Lumenite", "lumenite"),
            new Pack("Галактический шейдер", "FileVisuals Galaxy", "filevisuals-fx"),
    };

    private static String active = "";
    private static long checkedAt = -5000;

    public static boolean hasIris() {
        return FabricLoader.getInstance().isModLoaded("iris");
    }

    private static Class<?> iris() throws ClassNotFoundException {
        return Class.forName("net.irisshaders.iris.Iris");
    }

    private static Object config() throws ReflectiveOperationException {
        return iris().getMethod("getIrisConfig").invoke(null);
    }

    // имя включённого пака или пустая строка
    public static String active() {
        long now = System.currentTimeMillis();
        if (now - checkedAt > 1000) {
            checkedAt = now;
            active = "";
            if (hasIris()) {
                try {
                    Object config = config();
                    if ((boolean) config.getClass().getMethod("areShadersEnabled").invoke(config)) {
                        Object name = config.getClass().getMethod("getShaderPackName").invoke(config);
                        active = ((java.util.Optional<?>) name).map(Object::toString).orElse("");
                    }
                } catch (ReflectiveOperationException e) {
                    System.err.println("FileVisuals: не удалось спросить Iris: " + e);
                }
            }
        }
        return active;
    }

    public static boolean isActive(Pack pack) {
        if (pack.search().equals("filevisuals-fx")) return fxActive() && Config.get().skyStyle == 1;
        return active().toLowerCase(Locale.ROOT).replace("_", "").contains(pack.search());
    }

    private static String find(Pack pack) {
        Path folder = FabricLoader.getInstance().getGameDir().resolve("shaderpacks");
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.toLowerCase(Locale.ROOT).replace("_", "").contains(pack.search()))
                    .filter(n -> !n.endsWith(".txt"))
                    .sorted().reduce((a, b) -> b).orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    public static void toggle(Pack pack) {
        if (!hasIris()) {
            Hud.notify("Нужен мод Iris.");
            return;
        }
        boolean enable = !isActive(pack);
        if (pack.search().equals("filevisuals-fx")) {
            setSky(enable ? 1 : 0);
            return;
        }
        String file = enable ? find(pack) : null;
        if (enable && file == null) {
            Hud.notify("Нет файла " + pack.name() + ". Нажми «Открыть папку».");
            return;
        }
        if (enable && Config.get().winter) {
            Config.get().winter = false;
            if (Config.get().skyStyle == 5) Config.get().skyStyle = 0;
        }
        if (use(file)) {
            Hud.notify(enable ? "Включён " + pack.title().toLowerCase(Locale.ROOT) + "." : "Шейдер выключен.");
        }
    }

    // найден ли файл пака в папке shaderpacks этой игры
    public static boolean installed(Pack pack) {
        return pack.search().equals("filevisuals-fx") || find(pack) != null;
    }

    public static Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("shaderpacks");
    }

    public static void openFolder() {
        try {
            Files.createDirectories(folder());
            Util.getOperatingSystem().open(folder());
        } catch (IOException e) {
            Hud.notify("Не удалось открыть папку.");
        }
    }

    // ---------- «Меньше лагов» для чужих шейдеров ----------

    // Включает у Lumenite его собственный самый лёгкий профиль. Второе нажатие возвращает настройки.
    public static void lessLag() {
        if (!hasIris()) {
            Hud.notify("Нужен мод Iris.");
            return;
        }
        String file = find(PACKS[2]);
        if (file == null) {
            Hud.notify("Сначала положи Lumenite в shaderpacks.");
            return;
        }
        Path settings = folder().resolve(file + ".txt");
        Path backup = folder().resolve(file + ".fv-backup");
        try {
            boolean restore = Files.exists(backup);
            if (restore) {
                if (Files.size(backup) == 0) Files.deleteIfExists(settings);
                else Files.copy(backup, settings, StandardCopyOption.REPLACE_EXISTING);
                Files.delete(backup);
            } else {
                String options = LagProfile.read(folder().resolve(file));
                if (options.isEmpty()) {
                    Hud.notify("В этом Lumenite нет лёгкого профиля.");
                    return;
                }
                if (Files.exists(settings)) Files.copy(settings, backup);
                else Files.createFile(backup);
                Files.writeString(settings, options);
            }
            if (active().equals(file)) use(file);
            Hud.notify(restore ? "Настройки Lumenite возвращены." : "Lumenite: включён лёгкий профиль.");
        } catch (IOException e) {
            System.err.println("FileVisuals: " + e);
            Hud.notify("Не удалось изменить настройки шейдера.");
        }
    }

    // file = null: выключить шейдеры
    private static boolean use(String file) {
        boolean ok = true;
        try {
            Object config = config();
            if (file != null) config.getClass().getMethod("setShaderPackName", String.class).invoke(config, file);
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, file != null);
            config.getClass().getMethod("save").invoke(config);
            iris().getMethod("reload").invoke(null);
        } catch (ReflectiveOperationException e) {
            System.err.println("FileVisuals: ошибка Iris: " + e);
            Hud.notify("Не получилось. Включи шейдер через настройки Iris.");
            ok = false;
        }
        checkedAt = -5000;
        return ok;
    }

    // ---------- свой шейдер: галактика и атмосферный пол ----------

    private static final String FX = "FileVisuals-FX";
    private static final String[] FX_FILES = {"composite.vsh", "composite.fsh", "final.vsh", "final.fsh", "lib/sky.glsl",
            "lib/winter.glsl"};
    // только для новогоднего режима: они передают шейдеру, где блок стоит под открытым небом
    private static final String[] WINTER_FILES = winterFiles();

    private static String[] winterFiles() {
        String[] kinds = {"terrain", "water", "entities", "block"};
        String[] out = new String[kinds.length * 2];
        for (int i = 0; i < kinds.length; i++) {
            out[i * 2] = "gbuffers_" + kinds[i] + ".vsh";
            out[i * 2 + 1] = "gbuffers_" + kinds[i] + ".fsh";
        }
        return out;
    }

    private static void copy(String resource, Path target) throws IOException {
        try (InputStream in = Shaders.class.getResourceAsStream(resource)) {
            if (in == null) throw new IOException("нет файла " + resource);
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static boolean fxActive() {
        return active().equals(FX);
    }

    private static void clearFx() {
        Config c = Config.get();
        c.skyStyle = 0;
        c.floorShimmer = c.floorRain = c.floorIce = false;
    }

    // новогодний режим: вместе с Iris включает свой зимний шейдер
    public static void toggleWinter() {
        Config c = Config.get();
        c.winter = !c.winter;
        Hud.notify((c.winter ? "Вы включили функцию " : "Вы выключили функцию ") + "Новогодний шейдер.");
        if (!hasIris()) {
            if (c.winter) Hud.notify("Без Iris будет только простая метель.");
            return;
        }
        if (c.winter) {
            clearFx();
            c.skyStyle = 5;
            applyFx();
        } else if (c.skyStyle == 5) {
            c.skyStyle = 0;
            applyFx();
        }
    }

    public static void setSky(int style) {
        if (!hasIris()) {
            Hud.notify("Для неба нужен мод Iris.");
            return;
        }
        if (!fxActive()) clearFx();
        if (style != 0) Config.get().winter = false;
        Config.get().skyStyle = style;
        applyFx();
    }

    // какой пол переключить: 1 переливание, 2 после дождя, 3 лёд
    public static void toggleFloor(int kind) {
        if (!hasIris()) {
            Hud.notify("Для пола нужен мод Iris.");
            return;
        }
        Config c = Config.get();
        if (!fxActive()) clearFx();
        if (c.skyStyle == 5) {      // на снегу пол не рисуется
            c.skyStyle = 0;
            c.winter = false;
        }
        if (kind == 1) {
            c.floorShimmer = !c.floorShimmer;
        } else if (kind == 2) {
            c.floorRain = !c.floorRain;
            c.floorIce = false;       // дождь и лёд вместе нельзя
        } else {
            c.floorIce = !c.floorIce;
            c.floorRain = false;
        }
        applyFx();
    }

    private static void writeFx(Config c) throws IOException {
        int color = 0xA659FF;
        if (c.shimmerColor.matches("[0-9a-fA-F]{6}")) color = Integer.parseInt(c.shimmerColor, 16);
        String options = "#define SKY_STYLE " + c.skyStyle + "\n"
                + "#define FLOOR_SHIMMER " + (c.floorShimmer ? 1 : 0) + "\n"
                + "#define FLOOR_MODE " + (c.floorRain ? 1 : c.floorIce ? 2 : 0) + "\n"
                + String.format(Locale.ROOT, "#define SHIMMER_COLOR vec3(%.3f, %.3f, %.3f)\n",
                ((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f)
                + "#define SNOW_COVER " + (c.winterCover ? 1 : 0) + "\n"
                + "#define RUSSIAN_SNOW " + (c.winterRussian ? 1 : 0) + "\n"
                + "#define BLIZZARD " + (c.winterBlizzard ? 1 : 0) + "\n"
                + "#define SNOW_AMOUNT " + Math.clamp(Math.round(c.winterFlakes), 1, 100) + "\n"
                + "#define WINTER_FOG " + Math.clamp(Math.round(c.winterFog), 1, 10) + "\n";
        // своё небо прячет обычные солнце, луну и облака
        String properties = c.skyStyle > 0 ? "clouds=off\nsun=false\nmoon=false\nstars=false\n" : "";
        Path shaders = folder().resolve(FX).resolve("shaders");
        Files.createDirectories(shaders.resolve("lib"));
        for (String name : FX_FILES) copy("/fx/shaders/" + name, shaders.resolve(name));
        for (String name : WINTER_FILES) {
            if (c.skyStyle == 5) copy("/fx/winter/" + name, shaders.resolve(name));
            else Files.deleteIfExists(shaders.resolve(name));
        }
        Files.writeString(shaders.resolve("lib/options.glsl"), options);
        Files.writeString(shaders.resolve("shaders.properties"), properties);
    }

    private static boolean refreshed = false;

    // Файлы пака лежат на диске и сами не меняются после обновления мода.
    // Поэтому один раз за запуск переписываем их, а включённый пак перезагружаем.
    public static void refresh() {
        if (refreshed || !hasIris()) return;
        refreshed = true;
        Config c = Config.get();
        if (!Files.isDirectory(folder().resolve(FX))) return;
        if (c.skyStyle == 0 && !c.floorShimmer && !c.floorRain && !c.floorIce) {
            if (fxActive()) use(null);
            return;
        }
        try {
            writeFx(c);
        } catch (IOException e) {
            System.err.println("FileVisuals: " + e);
            return;
        }
        if (fxActive()) use(FX);
    }

    // пишет настройки в свой шейдерпак и перезагружает его
    public static void applyFx() {
        Config c = Config.get();
        Config.save();
        if (c.skyStyle == 0 && !c.floorShimmer && !c.floorRain && !c.floorIce) {
            if (fxActive() && use(null)) Hud.notify("Шейдер выключен.");
            return;
        }
        try {
            writeFx(c);
        } catch (IOException e) {
            System.err.println("FileVisuals: " + e);
            Hud.notify("Не удалось записать шейдер.");
            return;
        }
        if (use(FX)) Hud.notify("Шейдер FileVisuals обновлён.");
    }
}
