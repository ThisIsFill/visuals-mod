package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Расчёт полёта по правилам обычной игры: до первого блока или существа на пути
public final class Flight {
    // ticks: через сколько тиков долетит (20 тиков = 1 секунда)
    public record Path(List<Vec3d> points, boolean landed, boolean entity, double ticks) {
        public Vec3d end() {
            return points.get(points.size() - 1);
        }
    }

    private static final double DRAG = 0.99;

    public static HitResult blockBetween(Vec3d from, Vec3d to) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player));
    }

    // ближайшее существо на отрезке: [расстояние, x, y, z] или null
    private static double[] entityBetween(MinecraftClient mc, Vec3d from, Vec3d to, boolean any) {
        double best = Double.MAX_VALUE;
        double[] found = null;
        Box area = new Box(from.x, from.y, from.z, to.x, to.y, to.z).expand(2.0);
        for (LivingEntity e : mc.world.getEntitiesByClass(LivingEntity.class, area,
                x -> x != mc.player && x.isAlive() && !x.isSpectator())) {
            Optional<Vec3d> hit = e.getBoundingBox().expand(0.3).raycast(from, to);
            if (hit.isEmpty()) continue;
            double d = hit.get().squaredDistanceTo(from);
            if (d < best) {
                best = d;
                found = new double[]{Math.sqrt(d), hit.get().x, hit.get().y, hit.get().z};
            }
        }
        return found;
    }

    // Стрела, трезубец и брошенный предмет двигаются одинаково: шаг, сопротивление 0.99, потом гравитация.
    public static Path simulate(float tickDelta, double speed, double gravity, boolean addPlayerSpeed) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Vec3d eye = mc.player.getCameraPosVec(tickDelta);
        Vec3d look = WorldLines.look(Math.toRadians(mc.gameRenderer.getCamera().getYaw()),
                Math.toRadians(mc.gameRenderer.getCamera().getPitch()));
        double x = eye.x, y = eye.y - 0.1, z = eye.z;
        double vx = look.x * speed, vy = look.y * speed, vz = look.z * speed;
        if (addPlayerSpeed) {
            Vec3d own = mc.player.getVelocity();
            vx += own.x;
            vz += own.z;
            if (!mc.player.isOnGround()) vy += own.y;
        }
        boolean entities = Config.get().trajEntities;
        List<Vec3d> points = new ArrayList<>();
        Vec3d at = new Vec3d(x, y, z);
        points.add(at);
        for (int tick = 0; tick < 200; tick++) {
            Vec3d next = new Vec3d(x + vx, y + vy, z + vz);
            double length = Math.max(1e-6, next.distanceTo(at));
            HitResult block = blockBetween(at, next);
            double blockDistance = block.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : block.getPos().distanceTo(at);
            double[] body = entities ? entityBetween(mc, at, next, true) : null;
            if (body != null && body[0] <= blockDistance) {
                points.add(new Vec3d(body[1], body[2], body[3]));
                return new Path(points, true, true, tick + body[0] / length);
            }
            if (block.getType() != HitResult.Type.MISS) {
                points.add(block.getPos());
                return new Path(points, true, false, tick + blockDistance / length);
            }
            points.add(next);
            at = next;
            x += vx;
            y += vy;
            z += vz;
            vx *= DRAG;
            vy = vy * DRAG - gravity;
            vz *= DRAG;
            if (y < eye.y - 160) break;
        }
        return new Path(points, false, false, points.size() - 1);
    }
}
