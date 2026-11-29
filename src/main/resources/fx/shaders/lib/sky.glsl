// Галактическое небо FileVisuals. Направления заданы в координатах мира.
const vec3 HOLE_DIR = vec3(0.7399, 0.4439, 0.5055);
const vec3 SUN_DIR  = vec3(-0.8018, 0.2673, -0.5345);

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}
float fvNoise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash13(i), hash13(i + vec3(1,0,0)), f.x),
                   mix(hash13(i + vec3(0,1,0)), hash13(i + vec3(1,1,0)), f.x), f.y),
               mix(mix(hash13(i + vec3(0,0,1)), hash13(i + vec3(1,0,1)), f.x),
                   mix(hash13(i + vec3(0,1,1)), hash13(i + vec3(1,1,1)), f.x), f.y), f.z);
}
float fbm(vec3 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) { v += a * fvNoise(p); p = p * 2.03 + 7.1; a *= 0.5; }
    return v;
}
float stars(vec3 d, float scale, float amount, float time) {
    vec3 p = d * scale;
    vec3 cell = floor(p);
    float r = hash13(cell);
    if (r < 1.0 - amount) return 0.0;
    vec3 offset = vec3(hash13(cell + 1.7), hash13(cell + 4.3), hash13(cell + 8.9)) * 0.5 + 0.25;
    float dist = length(p - cell - offset);
    float twinkle = 0.75 + 0.25 * sin(time * 1.7 + r * 900.0);
    return smoothstep(0.22, 0.0, dist) * twinkle;
}

vec3 background(vec3 d, float time) {
    float up = clamp(d.y, -1.0, 1.0);
    vec3 col = mix(vec3(0.115, 0.045, 0.200), vec3(0.018, 0.008, 0.055), smoothstep(-0.05, 0.75, up));
    // туманности и полоса галактики
    vec3 axis = normalize(vec3(0.35, 0.80, -0.48));
    float band = exp(-pow(dot(d, axis) * 2.6, 2.0));
    float n = fbm(d * 3.2 + vec3(0.0, time * 0.004, 0.0));
    float m = fbm(d * 6.5 + n * 2.0);
    col += vec3(0.42, 0.10, 0.62) * pow(max(n - 0.30, 0.0) * 1.9, 2.0) * (0.45 + band);
    col += vec3(0.08, 0.20, 0.55) * pow(max(m - 0.42, 0.0) * 2.2, 2.0) * band;
    col += vec3(0.75, 0.30, 0.65) * band * pow(m, 3.0) * 0.9;
    col *= 1.0 - 0.45 * band * smoothstep(0.52, 0.75, fbm(d * 9.0 + 3.0)); // тёмная пыль
    float s = stars(d, 90.0, 0.045, time) + 0.7 * stars(d, 180.0, 0.05, time) + band * 0.5 * stars(d, 300.0, 0.12, time);
    col += vec3(0.85, 0.86, 1.0) * s;
    return col;
}

// ---------- Custom Sky ----------
vec3 auroraSky(vec3 d, float time) {
    vec3 col = mix(vec3(0.020, 0.075, 0.110), vec3(0.003, 0.010, 0.032), smoothstep(0.0, 0.7, d.y));
    col += vec3(0.85, 0.90, 1.0) * (stars(d, 110.0, 0.05, time) + 0.6 * stars(d, 220.0, 0.05, time));
    if (d.y > 0.02) {
        vec2 p = d.xz / (d.y + 0.22);
        for (int i = 0; i < 3; i++) {
            float k = float(i);
            float wave = fbm(vec3(p * 0.55 + k * 3.1, time * 0.035));
            float curtain = exp(-pow((p.y + sin(p.x * 1.3 + wave * 4.0 + time * 0.12 + k) * 0.7 - k * 1.1 + 0.8) * 2.3, 2.0));
            float rays = 0.45 + 0.9 * fbm(vec3(p.x * 7.0 + wave * 3.0, k, time * 0.18));
            vec3 tint = mix(vec3(0.08, 0.95, 0.48), vec3(0.45, 0.22, 0.95), k * 0.45);
            col += tint * curtain * rays * smoothstep(0.02, 0.28, d.y) * 0.55;
        }
    }
    return col;
}

vec3 sunsetSky(vec3 d, float time) {
    vec3 sunDir = normalize(vec3(-0.92, 0.09, -0.38));
    float h = clamp(d.y, 0.0, 1.0);
    vec3 col = mix(vec3(1.00, 0.50, 0.28), vec3(0.82, 0.30, 0.48), smoothstep(0.0, 0.22, h));
    col = mix(col, vec3(0.16, 0.17, 0.45), smoothstep(0.18, 0.75, h));
    float sd = max(dot(d, sunDir), 0.0);
    col += vec3(1.0, 0.65, 0.30) * pow(sd, 24.0) * 0.5;
    col = mix(col, vec3(1.0, 0.92, 0.68), smoothstep(0.9988, 0.9992, sd));
    if (d.y > 0.01) {
        vec2 p = d.xz / (d.y + 0.16);
        float cloud = smoothstep(0.48, 0.78, fbm(vec3(p.x * 0.55 + time * 0.006, p.y * 1.5, 1.0)));
        vec3 lit = mix(vec3(0.42, 0.18, 0.38), vec3(1.0, 0.62, 0.42), pow(sd, 3.0));
        col = mix(col, lit, cloud * 0.75 * smoothstep(0.01, 0.12, d.y));
    }
    return col;
}

vec3 starrySky(vec3 d, float time) {
    vec3 col = mix(vec3(0.035, 0.065, 0.140), vec3(0.004, 0.008, 0.030), smoothstep(0.0, 0.7, d.y));
    float band = exp(-pow(dot(d, normalize(vec3(0.5, 0.65, -0.57))) * 3.4, 2.0));
    col += vec3(0.16, 0.20, 0.36) * band * fbm(d * 7.0);
    col += vec3(0.92, 0.94, 1.0) * (1.2 * stars(d, 70.0, 0.035, time) + stars(d, 150.0, 0.06, time) + band * stars(d, 280.0, 0.14, time));
    // падающая звезда раз в несколько секунд
    float turn = floor(time / 5.0), age = fract(time / 5.0) * 4.0;
    if (age < 1.0) {
        vec3 from = normalize(vec3(hash13(vec3(turn)) - 0.5, 0.65, hash13(vec3(turn + 7.0)) - 0.5));
        vec3 move = normalize(cross(from, vec3(0.3, 1.0, 0.2)));
        for (int i = 0; i < 14; i++) {
            vec3 at = normalize(from + move * (age * 0.45 - float(i) * 0.007));
            col += vec3(0.9, 0.95, 1.0) * smoothstep(0.999992, 0.999998, dot(d, at)) * (1.0 - float(i) / 14.0) * (1.0 - age);
        }
    }
    return col;
}

// зимнее небо: светлые сумерки, мягкое сияние и звёзды
vec3 winterSky(vec3 d, float time) {
    float h = clamp(d.y, 0.0, 1.0);
    vec3 col = mix(vec3(0.66, 0.72, 0.84), vec3(0.34, 0.46, 0.70), smoothstep(0.0, 0.30, h));
    col = mix(col, vec3(0.10, 0.16, 0.36), smoothstep(0.28, 0.9, h));
    if (d.y > 0.02) {
        vec2 p = d.xz / (d.y + 0.2);
        float cloud = smoothstep(0.45, 0.85, fbm(vec3(p * 0.9 + time * 0.012, 2.0)));
        col = mix(col, vec3(0.70, 0.75, 0.86), cloud * 0.6 * smoothstep(0.02, 0.2, d.y));
        float curtain = exp(-pow((p.y + sin(p.x * 1.4 + time * 0.1) * 0.6 + 1.0) * 2.2, 2.0));
        col += vec3(0.10, 0.55, 0.45) * curtain * (0.4 + fbm(vec3(p.x * 6.0, 1.0, time * 0.15))) * smoothstep(0.1, 0.4, d.y) * (1.0 - cloud) * 0.7;
    }
    col += vec3(0.9, 0.95, 1.0) * stars(d, 130.0, 0.03, time) * smoothstep(0.3, 0.7, d.y);
    vec3 moon = normalize(vec3(-0.45, 0.55, 0.70));
    float md = max(dot(d, moon), 0.0);
    col += vec3(1.0, 0.97, 0.90) * smoothstep(0.99955, 0.99972, md) + vec3(0.35, 0.42, 0.58) * pow(md, 90.0) * 0.55;
    return col;
}

vec3 galaxySky(vec3 d, float time) {
    // чёрная дыра: своя система координат на небе
    vec3 right = normalize(cross(HOLE_DIR, vec3(0.0, 1.0, 0.0)));
    vec3 upv = cross(right, HOLE_DIR);
    float front = dot(d, HOLE_DIR);
    vec2 q = vec2(dot(d, right), dot(d, upv)) / max(front, 0.05);
    float r = length(q);
    const float R = 0.115;
    // гравитационная линза: свет изгибается около дыры
    vec3 bent = d;
    if (front > 0.0) {
        float pull = 0.014 / max(r, R) * smoothstep(0.8, 0.15, r);
        bent = normalize(d + (HOLE_DIR - d * front) * -pull * 3.0);
    }
    vec3 col = background(bent, time);

    if (front > 0.3) {
        // наклонённый аккреционный диск
        float c = cos(0.22), s = sin(0.22);
        vec2 t = mat2(c, -s, s, c) * q;
        vec2 e = vec2(t.x, t.y * 4.6);
        float er = length(e), ang = atan(e.y, e.x);
        float swirl = fbm(vec3(cos(ang - time * 0.35 + er * 14.0) * 2.5, sin(ang - time * 0.35 + er * 14.0) * 2.5, er * 28.0));
        float disk = smoothstep(R * 1.18, R * 1.55, er) * smoothstep(R * 3.9, R * 1.9, er) * (0.45 + 1.1 * swirl);
        vec3 hot = mix(vec3(1.0, 0.86, 0.78), vec3(0.62, 0.20, 0.95), smoothstep(R * 1.4, R * 3.2, er));
        hot *= 1.0 + 0.45 * clamp(-t.x / (R * 3.0), -1.0, 1.0);

        col += vec3(0.45, 0.14, 0.75) * exp(-max(r - R, 0.0) * 11.0) * 0.55;
        float back = step(0.0, t.y);             // дальняя половина диска прячется за дырой
        float shadow = smoothstep(R * 1.015, R * 0.985, r);
        col += hot * disk * back * 1.35;
        // изогнутое изображение диска над и под дырой
        float arc = exp(-pow((r - R * 1.30) / (R * 0.16), 2.0)) * (0.35 + 0.65 * smoothstep(-R, R, t.y));
        col += mix(vec3(1.0, 0.72, 0.62), vec3(0.70, 0.30, 1.0), 0.4) * arc * (0.55 + 0.6 * swirl);
        col = mix(col, vec3(0.0), shadow);
        col += vec3(1.0, 0.88, 0.95) * exp(-pow((r - R * 1.045) / (R * 0.030), 2.0));
        col = mix(col, col + hot * disk * 1.5, 1.0 - back); // ближняя половина поверх дыры
    }

    // далёкое солнце на другой стороне
    float sd = max(dot(d, SUN_DIR), 0.0);
    col += vec3(1.0, 0.93, 0.82) * smoothstep(0.99935, 0.99965, sd) * 1.4;
    col += vec3(1.0, 0.62, 0.55) * pow(sd, 900.0) * 0.75;
    col += vec3(0.75, 0.32, 0.70) * pow(sd, 60.0) * 0.38;
    col += vec3(0.35, 0.12, 0.45) * pow(sd, 8.0) * 0.30;
    return col;
}
