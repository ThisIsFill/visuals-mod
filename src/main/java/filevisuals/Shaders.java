package filevisuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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
            new Pack("Галактический шейдер", "FileVisuals Galaxy", "filevisuals-galaxy"),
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
        return active().toLowerCase(Locale.ROOT).replace("_", "").contains(pack.search());
    }

    // свой шейдер лежит внутри мода и копируется в shaderpacks
    private static boolean installGalaxy() {
        Path folder = FabricLoader.getInstance().getGameDir().resolve("shaderpacks");
        try (InputStream in = Shaders.class.getResourceAsStream("/galaxy/FileVisuals-Galaxy.zip")) {
            if (in == null) return false;
            Files.createDirectories(folder);
            Path target = folder.resolve("FileVisuals-Galaxy.zip");
            if (!Files.exists(target)) Files.copy(in, target);
            return true;
        } catch (IOException e) {
            System.err.println("FileVisuals: " + e);
            return false;
        }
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
        if (enable && pack.search().equals("filevisuals-galaxy") && !installGalaxy()) {
            Hud.notify("Не удалось добавить шейдер в shaderpacks.");
            return;
        }
        String file = enable ? find(pack) : null;
        if (enable && file == null) {
            Hud.notify("Положи " + pack.name() + " в папку shaderpacks.");
            return;
        }
        try {
            Object config = config();
            if (enable) config.getClass().getMethod("setShaderPackName", String.class).invoke(config, file);
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, enable);
            config.getClass().getMethod("save").invoke(config);
            iris().getMethod("reload").invoke(null);
            Hud.notify(enable ? "Включён " + pack.title().toLowerCase(Locale.ROOT) + "." : "Шейдер выключен.");
        } catch (ReflectiveOperationException e) {
            System.err.println("FileVisuals: ошибка Iris: " + e);
            Hud.notify("Не получилось. Включи шейдер через настройки Iris.");
        }
        checkedAt = -5000;
    }
}
