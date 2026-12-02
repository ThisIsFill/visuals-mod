package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Vec3d;

// Рисует линии, которые выглядят стоящими в мире: точки переводятся на экран. Только вид от первого лица.
public final class WorldLines {
    private final DrawContext ctx;
    private final Vec3d eye, forward, right, up;
    private final double focal, stretch;
    private final int width, height;

    public WorldLines(DrawContext ctx, float tickDelta) {
        this.ctx = ctx;
        MinecraftClient mc = MinecraftClient.getInstance();
        width = ctx.getScaledWindowWidth();
        height = ctx.getScaledWindowHeight();
        eye = mc.player.getCameraPosVec(tickDelta);
        double yaw = Math.toRadians(mc.gameRenderer.getCamera().getYaw());
        double pitch = Math.toRadians(mc.gameRenderer.getCamera().getPitch());
        forward = look(yaw, pitch);
        right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));
        up = right.crossProduct(forward);
        double fov = mc.options.getFov().getValue();
        if (FileVisualsClient.zooming) fov *= 1 - 0.9 * Config.get().zoomStrength;
        focal = (height / 2.0) / Math.tan(Math.toRadians(fov) / 2);
        stretch = Stretch.factor();
    }

    // направление взгляда, углы в радианах
    public static Vec3d look(double yaw, double pitch) {
        return new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }

    // точка относительно камеры: вправо, вверх, вперёд
    private double[] local(Vec3d p) {
        Vec3d d = new Vec3d(p.x - eye.x, p.y - eye.y, p.z - eye.z);
        return new double[]{d.dotProduct(right), d.dotProduct(up), d.dotProduct(forward)};
    }

    private double[] screen(double[] v) {
        return new double[]{width / 2.0 + v[0] / v[2] * focal * stretch, height / 2.0 - v[1] / v[2] * focal};
    }

    // часть отрезка за спиной отрезается
    public void line(Vec3d from, Vec3d to, int thickness, int color) {
        double near = 0.2;
        double[] a = local(from), b = local(to);
        if (a[2] < near && b[2] < near) return;
        if (a[2] < near || b[2] < near) {
            double t = (near - a[2]) / (b[2] - a[2]);
            double[] cut = {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, near};
            if (a[2] < near) a = cut; else b = cut;
        }
        double[] s = screen(a), e = screen(b);
        if (clip(s, e)) stroke(s[0], s[1], e[0], e[1], thickness, color);
    }

    // обрезает отрезок краями экрана (алгоритм Лианга и Барского)
    private boolean clip(double[] s, double[] e) {
        double dx = e[0] - s[0], dy = e[1] - s[1], from = 0, to = 1;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {s[0] + 4, width + 4 - s[0], s[1] + 4, height + 4 - s[1]};
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) return false;
                continue;
            }
            double t = q[i] / p[i];
            if (p[i] < 0) from = Math.max(from, t); else to = Math.min(to, t);
        }
        if (from > to) return false;
        double x = s[0], y = s[1];
        s[0] = x + dx * from;
        s[1] = y + dy * from;
        e[0] = x + dx * to;
        e[1] = y + dy * to;
        return true;
    }

    private void stroke(double x1, double y1, double x2, double y2, int thickness, int color) {
        int length = (int) Math.ceil(Math.hypot(x2 - x1, y2 - y1));
        if (length <= 0) return;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((float) x1, (float) y1);
        ctx.getMatrices().rotate((float) Math.atan2(y2 - y1, x2 - x1));
        ctx.fill(0, -thickness / 2, length, thickness - thickness / 2, color);
        ctx.getMatrices().popMatrix();
    }

    // точка на экране или null, если она за спиной
    public double[] project(Vec3d p) {
        double[] v = local(p);
        if (v[2] < 0.2) return null;
        return screen(v);
    }

    // подпись у точки мира
    public void label(String text, Vec3d p, int color) {
        double[] s = project(p);
        if (s == null || s[0] < 0 || s[1] < 0 || s[0] > width || s[1] > height) return;
        int w = UI.width(text) + 8;
        UI.round(ctx, (int) s[0] - w / 2, (int) s[1] - 7, w, 14, 4, 0xB0141416);
        UI.center(ctx, text, (int) s[0], (int) s[1] - 4, color);
    }

    // горизонтальный квадрат
    public void square(Vec3d centre, double half, int thickness, int color) {
        Vec3d a = new Vec3d(centre.x - half, centre.y, centre.z - half), b = new Vec3d(centre.x + half, centre.y, centre.z - half),
                c = new Vec3d(centre.x + half, centre.y, centre.z + half), d = new Vec3d(centre.x - half, centre.y, centre.z + half);
        line(a, b, thickness, color);
        line(b, c, thickness, color);
        line(c, d, thickness, color);
        line(d, a, thickness, color);
    }

    // горизонтальный круг
    public void circle(Vec3d centre, double radius, int thickness, int color) {
        circle(centre, radius, thickness, color, 72);
    }

    public void circle(Vec3d centre, double radius, int thickness, int color, int steps) {
        Vec3d last = new Vec3d(centre.x + radius, centre.y, centre.z);
        for (int i = 1; i <= steps; i++) {
            double a = Math.PI * 2 * i / steps;
            Vec3d next = new Vec3d(centre.x + Math.cos(a) * radius, centre.y, centre.z + Math.sin(a) * radius);
            line(last, next, thickness, color);
            last = next;
        }
    }
}
