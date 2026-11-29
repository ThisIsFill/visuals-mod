package filevisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    // -1 = клавиша не назначена
    public boolean tapeMouse = false, autoSprint = false, fullBright = false, zoom = true, hud = true;
    public int tapeMouseKey = -1, autoSprintKey = -1, fullBrightKey = -1, zoomKey = 67 /* C */, hudKey = -1;
    public float tapeDelay = 1.0f, zoomStrength = 0.6f;
    public int infoX = 4, infoY = 4, bindsX = 4, bindsY = 70, coordsX = 4, coordsY = 150;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("filevisuals.json");
    }

    public static Config get() {
        if (instance == null) {
            try {
                instance = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Config.class);
            } catch (Exception ignored) {
                // файла ещё нет или он повреждён
            }
            if (instance == null) instance = new Config();
            instance.tapeDelay = Math.clamp(instance.tapeDelay, 0.1f, 10f);
            instance.zoomStrength = Math.clamp(instance.zoomStrength, 0.1f, 1f);
        }
        return instance;
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(get()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.err.println("FileVisuals: не удалось сохранить настройки: " + e);
        }
    }

    public static void reset() {
        instance = new Config();
        save();
    }
}
