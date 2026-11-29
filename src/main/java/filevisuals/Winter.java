package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

// Новогодний режим: звук, снеговики и Дед Мороз. Снег, метель и туман рисует шейдер FileVisuals.
// Без Iris остаются метель на экране, частицы и простой туман.
public final class Winter {
    private static final int SNOWMAN_CHUNKS = 3, MAX_SNOWMEN = 16, SANTA_TICKS = 500;
    private static final Random RANDOM = new Random();

    private static final class Santa {
        List<DisplayEntity.BlockDisplayEntity> parts;
        double x, y, z, dx;
        int age;
    }

    private static final Map<String, List<DisplayEntity.BlockDisplayEntity>> snowmen = new HashMap<>();
    private static final List<Santa> santas = new ArrayList<>();
    private static ClientWorld world;
    private static BlizzardSound sound;
    private static int ticks = 0, santaTimer = 1000;
    private static double flakes = 0;
    private static float storm = 0f;
    private static long lastFrame = 0;

    public static boolean usesShader() {
        return Shaders.fxActive() && Config.get().skyStyle == 5;
    }

    public static float fog(float vanilla, float part) {
        Config c = Config.get();
        if (!c.winter || usesShader() || MinecraftClient.getInstance().world == null) return vanilla;
        float end = 160f - (Math.min(10f, c.winterFog) - 1f) * 15f;
        return Math.min(vanilla, end * part);
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != world) {
            snowmen.clear();
            santas.clear();
            world = mc.world;
            santaTimer = 1000;
        }
        Config c = Config.get();
        boolean on = c.winter && mc.player != null && world != null;
        soundTick(mc, on && c.winterSound);
        if (!on) {
            clearSnowmen();
            clearSantas();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        if (!usesShader()) particles(mc, c);
        if (c.winterShowSanta) santa(mc, c); else clearSantas();
        if (!c.winterShowSnowmen) clearSnowmen();
        else if (ticks % 20 == 0) updateSnowmen(mc, c);
    }

    private static void soundTick(MinecraftClient mc, boolean wanted) {
        if (wanted && (sound == null || !mc.getSoundManager().isPlaying(sound))) {
            if (sound != null && ticks % 40 != 0) return;
            sound = new BlizzardSound();
            mc.getSoundManager().play(sound);
        } else if (!wanted && sound != null) {
            mc.getSoundManager().stop(sound);
            sound = null;
        }
    }

    // запасной вариант без шейдера
    private static void particles(MinecraftClient mc, Config c) {
        flakes += Math.round(c.winterFlakes) / 100.0 * 6;
        while (flakes >= 1) {
            flakes--;
            double x = mc.player.getX() + RANDOM.nextDouble() * 24 - 12;
            double z = mc.player.getZ() + RANDOM.nextDouble() * 24 - 12;
            double y = mc.player.getY() + 1 + RANDOM.nextDouble() * 7;
            if (y < world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z))) continue;
            world.addParticleClient(ParticleTypes.SNOWFLAKE, true, true, x, y, z, c.winterBlizzard ? 0.35 : 0, -0.08, 0.05);
        }
    }

    public static void drawBlizzard(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Config c = Config.get();
        long now = Util.getMeasuringTimeMs();
        float passed = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (!c.winter || usesShader() || mc.player == null || mc.world == null) {
            storm = 0f;
            return;
        }
        boolean outside = c.winterBlizzard && mc.player.getEyePos().y >= mc.world.getTopY(
                Heightmap.Type.MOTION_BLOCKING, mc.player.getBlockX(), mc.player.getBlockZ());
        storm = Math.clamp(storm + (outside ? passed : -passed) * 1.5f, 0f, 1f);
        if (storm <= 0f) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float time = (now % 1_000_000L) / 1000f;
        ctx.fill(0, 0, w, h, (int) (26 * storm) << 24 | 0xDCE8F5);
        for (int i = 0; i < 300; i++) {
            Random r = new Random(i * 7919L);
            float depth = r.nextFloat(), speed = 90 + depth * 330;
            int x = (int) ((r.nextFloat() * (w + 40) + time * speed) % (w + 40)) - 20;
            int y = (int) ((r.nextFloat() * (h + 40) + time * speed * 0.42f) % (h + 40)) - 20;
            int color = (int) ((70 + 165 * depth) * storm) << 24 | 0xFFFFFF;
            ctx.fill(x, y, x + 2 + (int) (depth * 3), y + (depth > 0.9f ? 2 : 1), color);
        }
    }

    // ---------- снеговики ----------

    private static void updateSnowmen(MinecraftClient mc, Config c) {
        int perChunk = Math.round(c.winterSnowmen);
        Set<String> wanted = new HashSet<>();
        int cx = mc.player.getBlockX() >> 4, cz = mc.player.getBlockZ() >> 4, added = 0;
        // от ближних чанков к дальним, всего не больше MAX_SNOWMEN ради FPS
        for (int ring = 0; ring <= SNOWMAN_CHUNKS && wanted.size() < MAX_SNOWMEN; ring++) {
            for (int x = cx - ring; x <= cx + ring; x++) {
                for (int z = cz - ring; z <= cz + ring; z++) {
                    if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) != ring || !world.isChunkLoaded(x, z)) continue;
                    Random place = new Random(x * 341873128712L + z * 132897987541L);
                    for (int i = 0; i < perChunk && wanted.size() < MAX_SNOWMEN; i++) {
                        int bx = x * 16 + place.nextInt(16), bz = z * 16 + place.nextInt(16);
                        float yaw = place.nextFloat() * 360;
                        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
                        if (!world.getBlockState(new BlockPos(bx, y - 1, bz)).isOpaqueFullCube()) continue;
                        String key = bx + " " + y + " " + bz;
                        wanted.add(key);
                        if (snowmen.containsKey(key) || added >= 4) continue;
                        added++;
                        List<DisplayEntity.BlockDisplayEntity> body =
                                Props.model(world, bx + 0.5, y, bz + 0.5, ModelData.SNOWMAN, 0.9f);
                        Props.place(body, bx + 0.5, y, bz + 0.5, yaw);
                        snowmen.put(key, body);
                    }
                }
            }
        }
        snowmen.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey())) return false;
            Props.remove(world, entry.getValue());
            return true;
        });
    }

    private static void clearSnowmen() {
        if (world != null) snowmen.values().forEach(list -> Props.remove(world, list));
        snowmen.clear();
    }

    // ---------- Дед Мороз в санях ----------

    private static void santa(MinecraftClient mc, Config c) {
        santaTimer += Math.round(c.winterSanta);
        if (santaTimer >= 1200 && santas.size() < 2) {
            santaTimer = 0;
            Santa s = new Santa();
            boolean east = RANDOM.nextBoolean();
            s.dx = east ? 0.28 : -0.28;
            s.x = mc.player.getX() - s.dx * SANTA_TICKS / 2;
            s.y = mc.player.getY() + 22 + RANDOM.nextInt(6);
            s.z = mc.player.getZ() + RANDOM.nextInt(31) - 15;
            s.parts = Props.model(world, s.x, s.y, s.z, ModelData.SLEIGH, 1.5f);
            Props.place(s.parts, s.x, s.y, s.z, east ? -90 : 90);
            santas.add(s);
        }
        for (Iterator<Santa> it = santas.iterator(); it.hasNext(); ) {
            Santa s = it.next();
            if (++s.age > SANTA_TICKS) {
                Props.remove(world, s.parts);
                it.remove();
                continue;
            }
            s.x += s.dx;
            double y = s.y + Math.sin(s.age / 15.0) * 0.8;
            Props.place(s.parts, s.x, y, s.z, s.dx > 0 ? -90 : 90);
            // волшебный след за санями
            for (int i = 0; i < 3; i++) {
                world.addParticleClient(ParticleTypes.END_ROD, true, true, s.x - Math.signum(s.dx) * (2 + i),
                        y + RANDOM.nextDouble(), s.z + RANDOM.nextGaussian() * 0.4, 0, -0.03, 0);
            }
        }
    }

    private static void clearSantas() {
        if (world != null) santas.forEach(s -> Props.remove(world, s.parts));
        santas.clear();
    }
}
