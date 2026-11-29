package filevisuals;

import filevisuals.mixin.BlockDisplayInvoker;
import filevisuals.mixin.DisplayInvoker;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

// Новогодний режим. Всё рисуется только у тебя: на сервер ничего не отправляется.
// Фигуры сделаны из "блочных дисплеев": у них нет столкновений и по ним нельзя ударить.
public final class Winter {
    private static final int MAX_NEW_PER_PASS = 120;
    private static final int COVER_RADIUS = 10, SNOWMAN_CHUNKS = 2, SANTA_TICKS = 400;
    private static final Random RANDOM = new Random();

    // кусок фигуры: смещение, размер и блок
    private record Part(float x, float y, float z, float sx, float sy, float sz, Block block) {
    }

    private static final class Santa {
        final List<DisplayEntity.BlockDisplayEntity> entities = new ArrayList<>();
        double x, y, z, dx;
        int age;
    }

    private static final Map<String, List<DisplayEntity.BlockDisplayEntity>> cover = new HashMap<>();
    private static final Map<String, List<DisplayEntity.BlockDisplayEntity>> snowmen = new HashMap<>();
    private static final List<Santa> santas = new ArrayList<>();
    private static ClientWorld world;
    private static BlizzardSound sound;
    private static int nextId = -1_000_000, ticks = 0, builtSnowmen = -1, santaTimer = 0;
    private static boolean builtRussian = false;
    private static double flakes = 0;

    public static float fog(float vanilla, float part) {
        Config c = Config.get();
        if (!c.winter || c.winterFog < 1 || MinecraftClient.getInstance().world == null) return vanilla;
        float end = 160f - (Math.min(10f, c.winterFog) - 1f) * 15f;   // 1 = 160 блоков, 10 = 25 блоков
        return Math.min(vanilla, end * part);
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != world) {
            // сменился мир: старые объекты исчезли вместе с ним
            cover.clear();
            snowmen.clear();
            santas.clear();
            world = mc.world;
            santaTimer = 0;
        }
        Config c = Config.get();
        boolean on = c.winter && mc.player != null && world != null;
        soundTick(mc, on && c.winterSound);
        if (!on) {
            removeAll();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        snow(mc, c);
        santa(mc, c);
        if (ticks % 10 == 0) {
            if (builtSnowmen != Math.round(c.winterSnowmen)) {
                clear(snowmen);
                builtSnowmen = Math.round(c.winterSnowmen);
            }
            if (builtRussian != c.winterRussian) {
                clear(cover);
                builtRussian = c.winterRussian;
            }
            updateCover(mc, c);
            updateSnowmen(mc);
        }
    }

    private static float storm = 0f;
    private static long lastFrame = 0;

    // Метель на экране: белая дымка и летящий снег. Под крышей плавно стихает.
    public static void drawBlizzard(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Config c = Config.get();
        long now = Util.getMeasuringTimeMs();
        float passed = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        boolean outside = c.winter && c.winterBlizzard && mc.player != null && mc.world != null
                && mc.player.getEyePos().y >= mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING,
                mc.player.getBlockX(), mc.player.getBlockZ());
        storm = Math.clamp(storm + (outside ? passed : -passed) * 1.5f, 0f, 1f);
        if (storm <= 0f || !c.winter) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float time = (now % 1_000_000L) / 1000f;
        float gust = 0.75f + 0.25f * (float) Math.sin(time * 0.9f);   // порывы ветра
        ctx.fill(0, 0, w, h, (int) (34 * storm * gust) << 24 | 0xDCE8F5);
        for (int i = 0; i < 520; i++) {
            Random r = new Random(i * 7919L);
            float depth = r.nextFloat();   // дальние мельче и медленнее
            float speed = 90 + depth * 330;
            float x = (r.nextFloat() * (w + 40) + time * speed + (float) Math.sin(time * 2.6f + i) * 5) % (w + 40) - 20;
            float y = (r.nextFloat() * (h + 40) + time * speed * 0.42f + (float) Math.sin(time * 1.7f + i * 2) * 7) % (h + 40) - 20;
            int length = 1 + (int) (depth * depth * 7 * gust);
            int size = depth > 0.9f ? 2 : 1;
            int color = (int) ((70 + 165 * depth) * storm) << 24 | 0xFFFFFF;
            // хвост наклонён по ветру
            for (int k = 0; k < length; k += 2) {
                int px = (int) x - k, py = (int) y - k * 2 / 5;
                ctx.fill(px, py, px + 2, py + size, color);
            }
        }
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

    private static void snow(MinecraftClient mc, Config c) {
        // снежинки: ровно столько новых в минуту, сколько выбрано
        flakes += Math.round(c.winterFlakes) / 1200.0;
        while (flakes >= 1) {
            flakes--;
            flake(mc, 7, 0.0);
        }
        // метель: крупные хлопья рядом. true, true = видны и при минимуме частиц
        if (c.winterBlizzard) {
            for (int i = 0; i < 12; i++) flake(mc, 16, 0.35);
        }
    }

    private static void flake(MinecraftClient mc, double radius, double wind) {
        double x = mc.player.getX() + (RANDOM.nextDouble() * 2 - 1) * radius;
        double z = mc.player.getZ() + (RANDOM.nextDouble() * 2 - 1) * radius;
        double y = mc.player.getY() + 1 + RANDOM.nextDouble() * 6;
        // под крышей снег не идёт
        if (y < world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z))) return;
        world.addParticleClient(ParticleTypes.SNOWFLAKE, true, true, x, y, z, wind, -0.08, wind * 0.4);
    }

    private static DisplayEntity.BlockDisplayEntity spawn(double x, double y, double z, Part part) {
        DisplayEntity.BlockDisplayEntity e = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
        e.setId(nextId--);
        e.setPosition(x, y, z);
        BlockState state = part.block().getDefaultState();
        ((BlockDisplayInvoker) e).filevisuals$setBlockState(state);
        ((DisplayInvoker) e).filevisuals$setTransformation(new AffineTransformation(
                new Vector3f(part.x(), part.y(), part.z()), new Quaternionf(),
                new Vector3f(part.sx(), part.sy(), part.sz()), new Quaternionf()));
        world.addEntity(e);
        return e;
    }

    // высота поверхности или null, если там нельзя ничего поставить
    private static Integer surface(int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return null;
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        return world.getBlockState(new BlockPos(x, y - 1, z)).isOpaqueFullCube() ? y : null;
    }

    private static void updateCover(MinecraftClient mc, Config c) {
        Set<String> wanted = new HashSet<>();
        int px = mc.player.getBlockX(), pz = mc.player.getBlockZ(), added = 0;
        if (c.winterCover) {
            for (int x = px - COVER_RADIUS; x <= px + COVER_RADIUS; x++) {
                for (int z = pz - COVER_RADIUS; z <= pz + COVER_RADIUS; z++) {
                    Integer y = surface(x, z);
                    if (y == null) continue;
                    String key = x + " " + y + " " + z;
                    wanted.add(key);
                    if (cover.containsKey(key) || added >= MAX_NEW_PER_PASS) continue;
                    added++;
                    // "русский снег": местами тёмные грязные пятна
                    long patch = new Random(Math.floorDiv(x, 3) * 341873128712L + Math.floorDiv(z, 3) * 132897987541L).nextInt(100);
                    Block block = c.winterRussian && patch < 18
                            ? (patch < 7 ? Blocks.BLACK_CONCRETE_POWDER : Blocks.GRAY_CONCRETE_POWDER)
                            : Blocks.SNOW_BLOCK;
                    cover.put(key, List.of(spawn(x, y, z, new Part(0, 0.002f, 0, 1, 0.03f, 1, block))));
                }
            }
        }
        removeUnwanted(cover, wanted);
    }

    private static final Part[] SNOWMAN = {
            new Part(-0.45f, 0f, -0.45f, 0.9f, 0.75f, 0.9f, Blocks.SNOW_BLOCK),
            new Part(-0.32f, 0.75f, -0.32f, 0.64f, 0.55f, 0.64f, Blocks.SNOW_BLOCK),
            new Part(-0.25f, 1.3f, -0.25f, 0.5f, 0.5f, 0.5f, Blocks.CARVED_PUMPKIN),
    };

    private static void updateSnowmen(MinecraftClient mc) {
        Set<String> wanted = new HashSet<>();
        int cx = mc.player.getBlockX() >> 4, cz = mc.player.getBlockZ() >> 4, added = 0;
        for (int x = cx - SNOWMAN_CHUNKS; x <= cx + SNOWMAN_CHUNKS; x++) {
            for (int z = cz - SNOWMAN_CHUNKS; z <= cz + SNOWMAN_CHUNKS; z++) {
                // место зависит только от чанка, поэтому снеговики не прыгают
                Random place = new Random(x * 341873128712L + z * 132897987541L);
                for (int i = 0; i < builtSnowmen; i++) {
                    int bx = x * 16 + place.nextInt(16), bz = z * 16 + place.nextInt(16);
                    Integer y = surface(bx, bz);
                    if (y == null) continue;
                    String key = x + " " + z + " " + i + " " + y;
                    wanted.add(key);
                    if (snowmen.containsKey(key) || added >= MAX_NEW_PER_PASS / 3) continue;
                    added++;
                    List<DisplayEntity.BlockDisplayEntity> body = new ArrayList<>();
                    for (Part part : SNOWMAN) body.add(spawn(bx + 0.5, y, bz + 0.5, part));
                    snowmen.put(key, body);
                }
            }
        }
        removeUnwanted(snowmen, wanted);
    }

    // сани, Дед Мороз с мешком и два оленя. Летят вдоль оси X, нос в сторону +X.
    private static final Part[] SLEIGH = {
            new Part(-1.2f, 0f, -0.7f, 2.4f, 0.25f, 1.4f, Blocks.DARK_OAK_PLANKS),
            new Part(-1.2f, 0.25f, -0.7f, 0.3f, 0.8f, 1.4f, Blocks.RED_CONCRETE),
            new Part(-0.5f, 0.25f, -0.35f, 0.7f, 0.9f, 0.7f, Blocks.RED_WOOL),
            new Part(-0.4f, 1.15f, -0.25f, 0.5f, 0.5f, 0.5f, Blocks.TERRACOTTA),
            new Part(0.05f, 0.95f, -0.2f, 0.15f, 0.35f, 0.4f, Blocks.WHITE_WOOL),
            new Part(-0.4f, 1.65f, -0.25f, 0.5f, 0.3f, 0.5f, Blocks.RED_WOOL),
            new Part(-1.05f, 0.25f, -0.4f, 0.55f, 0.7f, 0.8f, Blocks.BROWN_WOOL),
            new Part(2.6f, 0.3f, -0.55f, 1.1f, 0.6f, 0.4f, Blocks.BROWN_WOOL),
            new Part(3.6f, 0.75f, -0.5f, 0.4f, 0.4f, 0.3f, Blocks.BROWN_WOOL),
            new Part(2.6f, 0.3f, 0.15f, 1.1f, 0.6f, 0.4f, Blocks.BROWN_WOOL),
            new Part(3.6f, 0.75f, 0.2f, 0.4f, 0.4f, 0.3f, Blocks.BROWN_WOOL),
            new Part(1.2f, 0.45f, -0.03f, 1.4f, 0.05f, 0.06f, Blocks.GOLD_BLOCK),
    };

    private static void santa(MinecraftClient mc, Config c) {
        // N раз в минуту
        santaTimer += Math.round(c.winterSanta);
        if (santaTimer >= 1200) {
            santaTimer -= 1200;
            Santa s = new Santa();
            boolean east = RANDOM.nextBoolean();
            s.dx = east ? 0.3 : -0.3;
            s.x = mc.player.getX() - s.dx * SANTA_TICKS / 2;
            s.y = mc.player.getY() + 28 + RANDOM.nextInt(8);
            s.z = mc.player.getZ() + RANDOM.nextInt(41) - 20;
            for (Part p : SLEIGH) {
                // если летит на запад, зеркалим фигуру по X
                Part turned = east ? p : new Part(-p.x() - p.sx(), p.y(), p.z(), p.sx(), p.sy(), p.sz(), p.block());
                s.entities.add(spawn(s.x, s.y, s.z, turned));
            }
            santas.add(s);
        }
        for (Iterator<Santa> it = santas.iterator(); it.hasNext(); ) {
            Santa s = it.next();
            s.age++;
            if (s.age > SANTA_TICKS) {
                remove(s.entities);
                it.remove();
                continue;
            }
            s.x += s.dx;
            double y = s.y + Math.sin(s.age / 15.0) * 0.8;
            for (DisplayEntity.BlockDisplayEntity e : s.entities) e.setPosition(s.x, y, s.z);
        }
    }

    private static void remove(List<DisplayEntity.BlockDisplayEntity> list) {
        if (world == null) return;
        for (Entity e : list) world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
    }

    private static void removeUnwanted(Map<String, List<DisplayEntity.BlockDisplayEntity>> map, Set<String> wanted) {
        map.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey())) return false;
            remove(entry.getValue());
            return true;
        });
    }

    private static void clear(Map<String, List<DisplayEntity.BlockDisplayEntity>> map) {
        removeUnwanted(map, Set.of());
    }

    private static void removeAll() {
        if (cover.isEmpty() && snowmen.isEmpty() && santas.isEmpty()) return;
        clear(cover);
        clear(snowmen);
        for (Santa s : santas) remove(s.entities);
        santas.clear();
    }
}
