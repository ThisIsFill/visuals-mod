package filevisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Config {
    public Map<String, Boolean> enabled = new HashMap<>();
    public Map<String, Integer> keys = new HashMap<>();   // -1 = клавиша не назначена
    public float tapeDelay = 1.0f, zoomStrength = 0.6f, crossSize = 4f;
    public int crossStyle = 0, crossColor = 0;
    public int infoX = 6, infoY = 6, bindsX = 6, bindsY = 80, coordsX = 6, coordsY = 170, targetX = 250, targetY = 170;

    public boolean hideNick = true, hidePassword = true;
    public String fakeNick = "Streamer";
    public Boost.Saved boostSaved;

    public List<Waypoint> waypoints = new ArrayList<>();
    public int pointKey = 66; // B
    public List<String> friends = new ArrayList<>();

    public boolean winter = false, winterCover = true, winterRussian = false, winterBlizzard = true, winterSound = true;
    public float winterFlakes = 60, winterFog = 4, winterSanta = 2, winterSnowmen = 2;

    public List<Command> commands = new ArrayList<>();

    // настройки своего шейдера FileVisuals-FX
    public int skyStyle = 0;   // 1 галактика, 2 сияние, 3 закат, 4 звёзды
    public boolean floorShimmer = false, floorRain = false, floorIce = false;
    public String shimmerColor = "A659FF";

    public int stretch = 0;            // растянутый экран
    public int killEffect = 0;         // 0 выкл, 1 дрон, 2 луч солнца, 3 шаровая молния

    public boolean winterShowSanta = true, winterShowSnowmen = true;
    // что убирает Boost FPS
    public boolean noTotem = false, noFog = true, noWeather = true, noPlayers = false, noMobs = false, noSunMoon = false;
    // вкладка Models
    public boolean models = false, modelsFriends = false;
    public int modelType = 0;
    public boolean modelAnimation = true;
    public int friendKey = -1;

    public String relayAddress = "", groupLogin = "", groupPassword = "";
    // выключено, пока игрок сам не включит
    public boolean shareCoords = false, sharePoints = false;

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
            instance.winterFlakes = Math.clamp(instance.winterFlakes, 1f, 100f);
            instance.winterFog = Math.clamp(instance.winterFog, 1f, 10f);
            instance.winterSanta = Math.clamp(instance.winterSanta, 1f, 10f);
            instance.winterSnowmen = Math.clamp(instance.winterSnowmen, 1f, 10f);
            instance.crossSize = Math.clamp(instance.crossSize, 1f, 10f);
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
        Boost.restore();
        Config old = get();
        instance = new Config();
        instance.waypoints = old.waypoints;   // метки и друзей не удаляем
        instance.friends = old.friends;
        instance.commands = old.commands;
        save();
    }
}
