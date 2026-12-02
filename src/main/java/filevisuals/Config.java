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

    public boolean winter = false, winterCover = false, winterRussian = false, winterBlizzard = true, winterSound = true;
    public float winterFlakes = 60, winterFog = 1, winterSanta = 2, winterSnowmen = 2;

    // FT Helper: радиус в блоках и где центр (false: вокруг тебя, true: где упадёт)
    public float[] ftRadius = {10, 3, 3, 10, 7, 5};
    public boolean[] ftLanding = {false, false, false, false, true, true};
    // Trajectory: лук, арбалет, трезубец, эндер-жемчуг, снежок
    public boolean[] trajectory = {true, true, true, true, true};

    // Smooth PvP
    public boolean pvpCamera = true, pvpFov = true, pvpNoDistortion = true, pvpArmor = true, pvpItems = true,
            pvpEffects = true, pvpKeys = true, pvpHitMarker = true, pvpLowHealth = true;
    // большое число = прижать к правому или нижнему краю
    public int armorX = 10000, armorY = 40, stockX = 10000, stockY = 108, effectsX = 10000, effectsY = 176,
            keysX = 10000, keysY = 10000;
    public SmoothPvp.Saved pvpSaved;
    // удар: подсветка оружия на панели предметов
    public boolean pvpHitWeapon = true;
    public String hitColor = "FF3030";
    // мини-меню HUD
    public boolean hudMusic = true, hudTargetEffects = true, hudHits = true;
    public int musicX = 10000, musicY = 4, tfxX = 150, tfxY = 6, hitsX = 150, hitsY = 90;
    // Trajectory
    public String trajColor = "FFFFFF";
    public int trajThick = 1;
    public boolean trajMarker = true, trajTime = true, trajEntities = true;
    // FT Helper: сколько секунд держится трапка и пласт, таймер вкл/выкл
    public float[] ftDuration = {15, 15, 15, 15, 15, 15};
    public boolean ftTimer = true;
    // Zone
    public int zoneShape = 0, zoneStyle = 0;
    public float zoneRadius = 4;
    public String zoneIdle = "FFFFFF", zoneAlert = "FF3030";
    // музыка
    public float musicVolume = 0.5f;
    public boolean musicShuffle = false, musicRepeat = false;
    public String musicPlaylist = "";

    public int version = 0;           // для переноса настроек из старых версий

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

    // шесть цифр цвета, иначе запасной
    static String hex(String value, String fallback) {
        return value != null && value.matches("[0-9a-fA-F]{6}") ? value.toUpperCase() : fallback;
    }

    public static int rgb(String hex) {
        return 0xFF000000 | Integer.parseInt(hex, 16);
    }

    private static float range(float value, float min, float max, float fallback) {
        return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    // всё, что пришло из файла или чужого кода, приводится к допустимым значениям
    void sanitize() {
        Config fresh = new Config();
        if (enabled == null) enabled = new HashMap<>();
        if (keys == null) keys = new HashMap<>();
        enabled.values().removeIf(java.util.Objects::isNull);
        keys.values().removeIf(java.util.Objects::isNull);
        if (waypoints == null) waypoints = new ArrayList<>();
        if (friends == null) friends = new ArrayList<>();
        if (commands == null) commands = new ArrayList<>();
        tapeDelay = range(tapeDelay, 0.1f, 10f, 1f);
        zoomStrength = range(zoomStrength, 0.1f, 1f, 0.6f);
        crossSize = range(crossSize, 1f, 10f, 4f);
        winterFlakes = range(winterFlakes, 1f, 100f, 60f);
        winterFog = range(winterFog, 1f, 10f, 1f);
        winterSanta = range(winterSanta, 1f, 10f, 2f);
        winterSnowmen = range(winterSnowmen, 1f, 10f, 2f);
        crossStyle = Math.floorMod(crossStyle, Crosshair.STYLES.length);
        crossColor = Math.floorMod(crossColor, Crosshair.COLOR_NAMES.length);
        skyStyle = Math.clamp(skyStyle, 0, 5);
        stretch = Math.floorMod(stretch, Stretch.NAMES.length);
        killEffect = Math.floorMod(killEffect, KillEffects.NAMES.length);
        modelType = Math.floorMod(modelType, Cosmetics.NAMES.length);
        if (floorRain) floorIce = false;
        if (shimmerColor == null || !shimmerColor.matches("[0-9a-fA-F]{0,6}")) shimmerColor = fresh.shimmerColor;
        if (fakeNick == null) fakeNick = fresh.fakeNick;
        if (fakeNick.length() > 16) fakeNick = fakeNick.substring(0, 16);
        if (ftRadius == null || ftRadius.length != 6) ftRadius = fresh.ftRadius;
        for (int i = 0; i < ftRadius.length; i++) ftRadius[i] = range(ftRadius[i], 1f, 30f, 5f);
        if (ftLanding == null || ftLanding.length != 6) ftLanding = fresh.ftLanding;
        if (trajectory == null || trajectory.length != 5) trajectory = fresh.trajectory;
        if (ftDuration == null || ftDuration.length != 6) ftDuration = fresh.ftDuration;
        for (int i = 0; i < ftDuration.length; i++) ftDuration[i] = range(ftDuration[i], 1f, 120f, 15f);
        trajColor = hex(trajColor, "FFFFFF");
        zoneIdle = hex(zoneIdle, "FFFFFF");
        zoneAlert = hex(zoneAlert, "FF3030");
        hitColor = hex(hitColor, "FF3030");
        trajThick = Math.clamp(trajThick, 1, 3);
        zoneShape = Math.floorMod(zoneShape, 2);
        zoneStyle = Math.floorMod(zoneStyle, 2);
        zoneRadius = range(zoneRadius, 1f, 30f, 4f);
        musicVolume = range(musicVolume, 0f, 1f, 0.5f);
        if (musicPlaylist == null || musicPlaylist.length() > 40) musicPlaylist = "";
        if (!Cosmetics.allowed(modelType)) modelType = 0;
    }

    static void replace(Config next) {
        instance = next;
    }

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
            if (instance.version < 213) {
                // один раз выключаем то, из-за чего было плохо видно блоки
                instance.winterCover = false;
                instance.winterFog = 1;
                instance.version = 213;
            }
            instance.sanitize();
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
        SmoothPvp.restore();
        Config old = get();
        instance = new Config();
        instance.waypoints = old.waypoints;   // метки и друзей не удаляем
        instance.friends = old.friends;
        instance.commands = old.commands;
        instance.version = old.version;
        save();
    }
}
