package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

// Расчёт полёта по правилам обычной игры: до первого блока на пути
public final class Flight {
    public record Path(List<Vec3d> points, boolean landed) {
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

    // arrow: стрела или трезубец. Иначе брошенный предмет (жемчуг, снежок): у него другой порядок расчёта
    public static Path simulate(float tickDelta, double speed, double gravity, boolean arrow, boolean addPlayerSpeed) {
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
        List<Vec3d> points = new ArrayList<>();
        Vec3d at = new Vec3d(x, y, z);
        points.add(at);
        for (int tick = 0; tick < 200; tick++) {
            if (!arrow) {
                vy -= gravity;
                vx *= DRAG;
                vy *= DRAG;
                vz *= DRAG;
            }
            x += vx;
            y += vy;
            z += vz;
            if (arrow) {
                vx *= DRAG;
                vy *= DRAG;
                vz *= DRAG;
                vy -= gravity;
            }
            Vec3d next = new Vec3d(x, y, z);
            HitResult hit = blockBetween(at, next);
            if (hit.getType() != HitResult.Type.MISS) {
                points.add(hit.getPos());
                return new Path(points, true);
            }
            points.add(next);
            at = next;
            if (y < eye.y - 160) break;
        }
        return new Path(points, false);
    }
}
