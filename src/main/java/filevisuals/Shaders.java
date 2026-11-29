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
    private static final String[] FX_FILES = {"composite.vsh", "composite.fsh", "final.vsh", "final.fsh", "lib/sky.glsl"};

    public static boolean fxActive() {
        return active().equals(FX);
    }

    private static void clearFx() {
        Config c = Config.get();
        c.skyStyle = 0;
        c.floorShimmer = c.floorRain = c.floorIce = false;
    }

    public static void setSky(int style) {
        if (!hasIris()) {
            Hud.notify("Для неба нужен мод Iris.");
            return;
        }
        if (!fxActive()) clearFx();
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

    // пишет настройки в свой шейдерпак и перезагружает его
    public static void applyFx() {
        Config c = Config.get();
        Config.save();
        if (c.skyStyle == 0 && !c.floorShimmer && !c.floorRain && !c.floorIce) {
            if (fxActive() && use(null)) Hud.notify("Шейдер выключен.");
            return;
        }
        int color = 0xA659FF;
        if (c.shimmerColor.matches("[0-9a-fA-F]{6}")) color = Integer.parseInt(c.shimmerColor, 16);
        String options = "#define SKY_STYLE " + c.skyStyle + "\n"
                + "#define FLOOR_SHIMMER " + (c.floorShimmer ? 1 : 0) + "\n"
                + "#define FLOOR_MODE " + (c.floorRain ? 1 : c.floorIce ? 2 : 0) + "\n"
                + String.format(Locale.ROOT, "#define SHIMMER_COLOR vec3(%.3f, %.3f, %.3f)\n",
                ((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f);
        // своё небо прячет обычные солнце, луну и облака
        String properties = c.skyStyle > 0 ? "clouds=off\nsun=false\nmoon=false\nstars=false\n" : "";
        Path shaders = folder().resolve(FX).resolve("shaders");
        try {
            Files.createDirectories(shaders.resolve("lib"));
            for (String name : FX_FILES) {
                try (InputStream in = Shaders.class.getResourceAsStream("/fx/shaders/" + name)) {
                    if (in == null) throw new IOException("нет файла " + name);
                    Files.copy(in, shaders.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            Files.writeString(shaders.resolve("lib/options.glsl"), options);
            Files.writeString(shaders.resolve("shaders.properties"), properties);
        } catch (IOException e) {
            System.err.println("FileVisuals: " + e);
            Hud.notify("Не удалось записать шейдер.");
            return;
        }
        if (use(FX)) Hud.notify("Шейдер FileVisuals обновлён.");
    }
}
