package filevisuals;

import org.joml.Quaternionf;
import org.joml.Vector3f;

// Анимация моделей: считает, куда сдвинуть и как повернуть каждый кусочек.
// Все координаты в пикселях модели, лицо смотрит в +z, правая сторона это -x.
public final class ModelPose {
    public static final int BODY = 0, LEG_R = 1, LEG_L = 2, ARM_R = 3, ARM_L = 4, HEAD = 5, EXTRA = 6;
    private static final int SANTA = 0, ANIME = 1, SNOWMAN = 2, GHOUL = 3, BEAST = 4;

    // phase и amount: шаги, age: время в тиках, headYaw и headPitch в градусах, swing: взмах рукой от 0 до 1
    public record State(float phase, float amount, float age, float headYaw, float headPitch, float swing,
                        boolean sneaking, boolean airborne) {
    }

    // откуда растут нога, рука, голова и дополнительная часть (мешок или хвостик): x, y, z
    private static final float[][][] PIVOTS = {
            {{2.6f, 5.4f, 0f}, {6.2f, 15.2f, 0f}, {0f, 16.8f, 0f}, {-1.6f, 17f, -6f}},
            {{1.5f, 8.8f, 0f}, {3.2f, 17.1f, 0f}, {0f, 18.4f, 0f}, {0f, 27.6f, -5.2f}},
            {{3f, 3f, 0f}, {5.4f, 15.4f, 0f}, {0f, 18f, 0f}, {0f, 0f, 0f}},
            {{2.2f, 6.6f, 0f}, {5.8f, 15.4f, 0.2f}, {0f, 16f, 1f}, {-4.9f, 10.4f, 3.4f}},
            {{3.3f, 8.4f, 0f}, {7.6f, 18.4f, 0f}, {0f, 19f, 3f}, {0f, 0f, 0f}},
            {{3f, 6.3f, 0f}, {7.4f, 18.4f, 0f}, {0f, 28f, 0f}, {0f, 0f, 0f}},
    };

    // снеговик прыгает, а не шагает
    private static boolean hops(int type) {
        return type == SNOWMAN;
    }

    private static Vector3f pivot(int type, int kind, float side) {
        float[] p = PIVOTS[type][kind];
        return new Vector3f(side == 0 ? p[0] : Math.abs(p[0]) * side, p[1], p[2]);
    }

    private static float clamp(float v, float limit) {
        return Math.max(-limit, Math.min(limit, v));
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    // поворот точки и самого кусочка вокруг оси
    private static void turn(Vector3f point, Quaternionf total, Vector3f pivot, Quaternionf q) {
        point.sub(pivot);
        q.transform(point);
        point.add(pivot);
        Quaternionf next = new Quaternionf(q).mul(total);
        total.set(next.x, next.y, next.z, next.w);
    }

    // corner: угол кусочка, на выходе его новое место. rotation: на выходе поворот
    public static void apply(int type, int group, State s, Vector3f corner, Quaternionf rotation) {
        float walk = Math.min(1f, s.amount());
        float step = sin(s.phase() * 0.6662f);
        float breathe = sin(s.age() * 0.10f);

        if (type == ANIME && group == EXTRA) {
            // хвостик качается, а потом поворачивается вместе с головой
            turn(corner, rotation, pivot(type, 3, 0f),
                    new Quaternionf().rotateZ(sin(s.age() * 0.09f) * 0.05f + step * walk * 0.12f).rotateX(walk * 0.22f));
            group = HEAD;
        }

        if (group == LEG_R || group == LEG_L) {
            float side = group == LEG_R ? -1f : 1f;
            float angle = step * side * walk * 0.85f;
            if (s.airborne()) angle = side * 0.35f;
            if (s.sneaking()) angle -= 0.25f;
            turn(corner, rotation, pivot(type, 0, side), new Quaternionf().rotateX(angle));
            // шагающая нога чуть приподнимается
            corner.y += Math.max(0f, step * side) * walk * 1.2f;
            return;
        }

        if (group == ARM_R || group == ARM_L) {
            float side = group == ARM_R ? -1f : 1f;
            float angle = -step * side * walk * 0.8f + sin(s.age() * 0.067f) * 0.05f;
            float lift = side * (0.06f + breathe * 0.04f);       // руки слегка разведены
            if (s.airborne()) lift = side * 0.9f;
            if (group == ARM_R && s.swing() > 0f) angle -= sin(s.swing() * (float) Math.PI) * 1.7f;
            // стоя на месте, Дед Мороз и маскот иногда машут левой рукой
            float wave = s.age() % 160f;
            if (group == ARM_L && type != BEAST && walk < 0.05f && wave < 40f) {
                float strength = sin(wave / 40f * (float) Math.PI);
                lift = strength * (2.1f + sin(wave * 0.8f) * 0.35f);
            }
            if (type == BEAST) lift *= 0.6f;
            if (type == GHOUL) angle -= 0.22f;                    // когтистые лапы тянутся вперёд
            turn(corner, rotation, pivot(type, 1, side), new Quaternionf().rotateZ(lift).rotateX(angle));
        } else if (group == HEAD) {
            float yawLimit = type == SANTA || type == ANIME || type == BEAST ? 35f : 50f;
            float pitchLimit = type == SANTA || type == ANIME ? 18f : 28f;
            Quaternionf look = new Quaternionf()
                    .rotateY(-rad(clamp(s.headYaw(), yawLimit)))
                    .rotateX(rad(clamp(s.headPitch(), pitchLimit)))
                    .rotateZ(sin(s.age() * 0.05f) * 0.035f);
            turn(corner, rotation, pivot(type, 2, 0f), look);
            corner.y += breathe * 0.18f;
        } else if (group == EXTRA && type == GHOUL) {
            // фонарь на поясе раскачивается
            turn(corner, rotation, pivot(type, 3, 0f),
                    new Quaternionf().rotateZ(sin(s.age() * 0.11f) * 0.1f + step * walk * 0.25f).rotateX(-walk * 0.2f));
        } else if (group == EXTRA) {
            // мешок Деда Мороза подпрыгивает при ходьбе
            turn(corner, rotation, pivot(type, 3, 0f),
                    new Quaternionf().rotateX(-Math.abs(step) * walk * 0.16f - 0.01f * breathe));
        }

        // всё тело: переваливается при ходьбе, подпрыгивает и наклоняется при приседании
        float bounce = Math.abs((float) Math.cos(s.phase() * 0.6662f)) * walk * (hops(type) ? 1.8f : 0.8f);
        float hover = breathe * 0.12f;
        float roll = step * walk * (type == SANTA || type == GHOUL || type == BEAST ? 0.09f : 0.06f);
        Quaternionf lean = new Quaternionf().rotateZ(roll).rotateX((s.sneaking() ? 0.28f : 0f) + walk * 0.06f);
        turn(corner, rotation, new Vector3f(0f, PIVOTS[type][0][1], 0f), lean);
        corner.y += bounce + hover - (s.sneaking() ? 1f : 0f);
    }
}
