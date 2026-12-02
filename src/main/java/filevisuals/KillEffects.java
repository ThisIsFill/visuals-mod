package filevisuals;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

// Красивые эффекты после убийства. Только картинка и звук у тебя, урона они не наносят.
public final class KillEffects {
    public static final String[] NAMES = {"Выключено", "Дрон", "Луч солнца", "Шаровая молния"};
    private static final long ATTACK_MEMORY = 200;   // 10 секунд после твоего удара
    private static final Random RANDOM = new Random();

    private static final Map<UUID, Long> attacked = new HashMap<>();
    private static final Map<UUID, Vec3d> lastSeen = new HashMap<>();
    private static final List<Effect> effects = new ArrayList<>();
    private static ClientWorld world;
    private static long ticks = 0;

    private static final class Effect {
        int type, age;
        Vec3d target, from;
        final List<DisplayEntity.BlockDisplayEntity> main = new ArrayList<>(), extra = new ArrayList<>();
    }

    public static void hit(PlayerEntity victim) {
        attacked.put(victim.getUuid(), ticks);
        lastSeen.put(victim.getUuid(), new Vec3d(victim.getX(), victim.getY(), victim.getZ()));
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != world) {
            effects.clear();
            attacked.clear();
            lastSeen.clear();
            world = mc.world;
        }
        if (world == null || mc.player == null || mc.isPaused()) return;
        ticks++;
        // убийство: игрок, которого ты недавно бил, умер или сразу пропал из мира (на серверах так бывает часто)
        if (!attacked.isEmpty()) {
            java.util.Set<UUID> present = new java.util.HashSet<>();
            for (PlayerEntity p : world.getPlayers()) {
                present.add(p.getUuid());
                Long at = attacked.get(p.getUuid());
                if (at == null) continue;
                lastSeen.put(p.getUuid(), new Vec3d(p.getX(), p.getY(), p.getZ()));
                if (ticks - at <= ATTACK_MEMORY && (p.isDead() || p.getHealth() <= 0)) {
                    attacked.remove(p.getUuid());
                    play(Config.get().killEffect, lastSeen.remove(p.getUuid()));
                }
            }
            for (Iterator<Map.Entry<UUID, Long>> it = attacked.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Long> entry = it.next();
                if (ticks - entry.getValue() > ATTACK_MEMORY) {
                    it.remove();
                    lastSeen.remove(entry.getKey());
                } else if (!present.contains(entry.getKey()) && ticks - entry.getValue() <= 100 && lastSeen.get(entry.getKey()) != null) {
                    // пропал меньше чем через 5 секунд после твоего удара
                    play(Config.get().killEffect, lastSeen.remove(entry.getKey()));
                    it.remove();
                }
            }
        }
        for (Iterator<Effect> it = effects.iterator(); it.hasNext(); ) {
            Effect e = it.next();
            e.age++;
            boolean done = switch (e.type) {
                case 1 -> drone(e);
                case 2 -> beam(e);
                default -> ball(e);
            };
            if (done) {
                Props.remove(world, e.main);
                Props.remove(world, e.extra);
                it.remove();
            }
        }
    }

    // кнопка "Показать": эффект в 8 блоках перед тобой
    public static void preview() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        double yaw = Math.toRadians(mc.gameRenderer.getCamera().getYaw());
        world = mc.world;
        play(Config.get().killEffect, new Vec3d(mc.player.getX() - Math.sin(yaw) * 8, mc.player.getY(),
                mc.player.getZ() + Math.cos(yaw) * 8));
    }

    private static void play(int type, Vec3d target) {
        if (type < 1 || type > 3 || effects.size() >= 4) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        Effect e = new Effect();
        e.type = type;
        e.target = target;
        if (type == 1) {
            e.from = target.add(18, 13, 10);
            droneModel(e);
            sound(target, "block.beacon.activate", 1f, 1.8f);
        } else if (type == 2) {
            sunBeam(e);
            sound(target, "block.beacon.power_select", 1.5f, 0.7f);
        } else {
            e.from = mc.player.getEyePos().add(0, 1.5, 0);
            ballModel(e);
            sound(e.from, "block.respawn_anchor.charge", 1f, 1.4f);
        }
        effects.add(e);
    }

    private static void part(List<DisplayEntity.BlockDisplayEntity> list, Vec3d at, Block block,
                             float x, float y, float z, float sx, float sy, float sz) {
        list.add(Props.spawn(world, at.x, at.y, at.z, block, new Vector3f(x, y, z), new Quaternionf(),
                new Vector3f(sx, sy, sz)));
    }

    private static void move(List<DisplayEntity.BlockDisplayEntity> list, Vec3d to) {
        for (DisplayEntity.BlockDisplayEntity d : list) d.setPosition(to.x, to.y, to.z);
    }

    private static void particles(ParticleEffect type, Vec3d at, int count, double spread, double speed) {
        for (int i = 0; i < count; i++) {
            world.addParticleClient(type, true, true,
                    at.x + RANDOM.nextGaussian() * spread, at.y + RANDOM.nextGaussian() * spread,
                    at.z + RANDOM.nextGaussian() * spread, RANDOM.nextGaussian() * speed,
                    RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed);
        }
    }

    private static void sound(Vec3d at, String name, float volume, float pitch) {
        world.playSoundClient(at.x, at.y, at.z, SoundEvent.of(Identifier.of("minecraft", name)),
                SoundCategory.PLAYERS, volume, pitch, false);
    }

    private static void explode(Vec3d at) {
        particles(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
        particles(ParticleTypes.FLAME, at, 90, 0.4, 0.22);
        particles(ParticleTypes.LARGE_SMOKE, at, 60, 0.7, 0.06);
        sound(at, "entity.generic.explode", 2f, 0.9f);
    }

    // ---------- дрон ----------

    private static void droneModel(Effect e) {
        List<DisplayEntity.BlockDisplayEntity> m = e.main;
        part(m, e.from, Blocks.GRAY_CONCRETE, -0.45f, 0, -0.45f, 0.9f, 0.28f, 0.9f);       // корпус
        part(m, e.from, Blocks.BLACK_CONCRETE, -0.28f, 0.28f, -0.28f, 0.56f, 0.14f, 0.56f);
        part(m, e.from, Blocks.BLACK_CONCRETE, -1.15f, 0.10f, -0.07f, 2.3f, 0.08f, 0.14f); // балки
        part(m, e.from, Blocks.BLACK_CONCRETE, -0.07f, 0.10f, -1.15f, 0.14f, 0.08f, 2.3f);
        for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            float x = side[0] * 1.15f, z = side[1] * 1.15f;
            part(m, e.from, Blocks.IRON_BLOCK, x - 0.09f, 0.15f, z - 0.09f, 0.18f, 0.2f, 0.18f);  // мотор
            part(m, e.from, Blocks.LIGHT_GRAY_STAINED_GLASS, x - 0.5f, 0.36f, z - 0.5f, 1f, 0.03f, 1f); // винт
        }
        part(m, e.from, Blocks.REDSTONE_BLOCK, -0.08f, 0.08f, 0.45f, 0.16f, 0.12f, 0.08f); // огонёк
        part(m, e.from, Blocks.SEA_LANTERN, -0.12f, -0.14f, -0.12f, 0.24f, 0.14f, 0.24f);
    }

    // камикадзе: заходит сбоку, зависает, прицеливается и сам влетает в цель
    private static boolean drone(Effect e) {
        Vec3d aim = e.target.add(0, 1, 0);
        Vec3d wait = e.target.add(7, 7, 3);
        Vec3d at;
        if (e.age <= 30) {
            double t = e.age / 30.0, smooth = t * t * (3 - 2 * t);
            at = e.from.add(wait.subtract(e.from).multiply(smooth));
        } else if (e.age <= 42) {
            at = wait.add(0, Math.sin(e.age * 0.9) * 0.15, 0);
            if (e.age % 4 == 0) sound(at, "block.note_block.bit", 1.2f, 2.0f);
        } else {
            double t = Math.min(1.0, (e.age - 42) / 14.0);
            at = wait.add(aim.subtract(wait).multiply(t * t * t));   // разгоняется
            particles(ParticleTypes.FLAME, at, 4, 0.12, 0.01);
            particles(ParticleTypes.LARGE_SMOKE, at, 2, 0.1, 0.01);
        }
        // нос повёрнут к цели
        float yaw = (float) Math.toDegrees(Math.atan2(-(aim.x - at.x), aim.z - at.z));
        Props.place(e.main, at.x, at.y, at.z, yaw);
        if (e.age % 5 == 0 && e.age < 56) sound(at, "entity.bee.loop_aggressive", 0.8f, e.age > 42 ? 2.0f : 1.6f);
        if (e.age < 56) return false;
        Props.remove(world, e.main);
        explode(aim);
        // обломки разлетаются
        particles(ParticleTypes.ELECTRIC_SPARK, aim, 60, 0.3, 0.7);
        particles(ParticleTypes.CAMPFIRE_COSY_SMOKE, aim, 18, 0.5, 0.04);
        return true;
    }

    // ---------- луч солнца ----------

    private static Vec3d sunDirection() {
        if (Shaders.fxActive() && Config.get().skyStyle == 1) return new Vec3d(-0.8018, 0.2673, -0.5345);
        // обычное солнце: на рассвете на востоке, в полдень вверху
        double angle = (world.getTimeOfDay() % 24000) / 24000.0 * Math.PI * 2;
        double height = Math.sin(angle);
        return height < 0.15 ? new Vec3d(0, 1, 0) : new Vec3d(Math.cos(angle), height, 0).normalize();
    }

    private static void sunBeam(Effect e) {
        Vec3d dir = sunDirection();
        e.from = e.target.add(0, 0.5, 0);
        Quaternionf turn = new Quaternionf().rotationTo(0f, 1f, 0f, (float) dir.x, (float) dir.y, (float) dir.z);
        for (Object[] layer : new Object[][]{{Blocks.SEA_LANTERN, 0.22f}, {Blocks.YELLOW_STAINED_GLASS, 0.6f},
                {Blocks.ORANGE_STAINED_GLASS, 0.95f}}) {
            float width = (float) layer[1];
            Vector3f offset = turn.transform(new Vector3f(-width / 2, 0, -width / 2));
            e.extra.add(Props.spawn(world, e.from.x, e.from.y, e.from.z, (Block) layer[0], offset,
                    new Quaternionf(turn), new Vector3f(width, 70f, width)));
        }
    }

    private static boolean beam(Effect e) {
        Vec3d dir = sunDirection();
        if (e.age <= 12) particles(ParticleTypes.END_ROD, e.from.add(dir.multiply((12 - e.age) * 3.0)), 14, 0.25, 0.02);
        if (e.age == 3) explode(e.from);
        if (e.age < 30) particles(ParticleTypes.END_ROD, e.from, 8, 0.4, 0.16);
        if (e.age == 30) Props.remove(world, e.extra);
        return e.age >= 40;
    }

    // ---------- шаровая молния ----------

    private static void ballModel(Effect e) {
        List<DisplayEntity.BlockDisplayEntity> m = e.main;
        part(m, e.from, Blocks.SEA_LANTERN, -0.25f, -0.25f, -0.25f, 0.5f, 0.5f, 0.5f);
        part(m, e.from, Blocks.LIGHT_BLUE_STAINED_GLASS, -0.45f, -0.3f, -0.3f, 0.9f, 0.6f, 0.6f);
        part(m, e.from, Blocks.LIGHT_BLUE_STAINED_GLASS, -0.3f, -0.45f, -0.3f, 0.6f, 0.9f, 0.6f);
        part(m, e.from, Blocks.LIGHT_BLUE_STAINED_GLASS, -0.3f, -0.3f, -0.45f, 0.6f, 0.6f, 0.9f);
    }

    private static boolean ball(Effect e) {
        Vec3d end = e.target.add(0, 1, 0);
        if (e.age <= 30) {
            double t = e.age / 30.0;
            Vec3d at = e.from.add(end.subtract(e.from).multiply(t * t)).add(0, Math.sin(t * Math.PI) * 2.5, 0);
            move(e.main, at);
            particles(ParticleTypes.ELECTRIC_SPARK, at, 10, 0.35, 0.12);
        }
        if (e.age == 30) {
            Props.remove(world, e.main);
            particles(ParticleTypes.ELECTRIC_SPARK, end, 160, 0.5, 0.9);
            particles(ParticleTypes.END_ROD, end, 40, 0.2, 0.25);
            sound(end, "entity.lightning_bolt.impact", 2f, 1.2f);
            sound(end, "entity.lightning_bolt.thunder", 1f, 1.5f);
        }
        return e.age >= 36;
    }
}
