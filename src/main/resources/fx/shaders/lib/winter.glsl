// Новогодний шейдер: снег на всех открытых блоках, снегопад, метель и туман
uniform sampler2D colortex1;
uniform ivec2 eyeBrightnessSmooth;

vec3 snowCover(vec3 color, vec3 world, vec3 normal, vec2 screen) {
#if SNOW_COVER
    float open = smoothstep(0.80, 0.93, texture(colortex1, screen).r);
    if (open <= 0.0) return color;
    vec3 at = world + cameraPosition;
    float drift = fbm(vec3(at.xz * 0.35, 0.3));
    // сверху снег лежит плотно, на боках только лёгкий иней
    float top = smoothstep(0.45, 0.80, normal.y + (drift - 0.5) * 0.25);
    float frost = (1.0 - top) * smoothstep(-0.3, 0.2, normal.y) * smoothstep(0.45, 0.75, fbm(at * 2.3)) * 0.35;
    float light = dot(color, vec3(0.299, 0.587, 0.114));
    // рельеф берётся из текстуры блока, поэтому форма остаётся видна
    vec3 snow = mix(vec3(0.66, 0.74, 0.90), vec3(0.97, 0.98, 1.0), clamp(light * 1.5 + drift * 0.45, 0.0, 1.0));
    snow *= clamp(0.58 + dot(skyColor, vec3(0.33)) * 0.55 + light * 0.25, 0.55, 1.0);
#if RUSSIAN_SNOW
    // русский снег: местами серый и чёрный, с грязными крапинками
    float dirty = smoothstep(0.50, 0.72, fbm(vec3(at.xz * 0.16, 9.0)));
    float grime = smoothstep(0.35, 0.72, fbm(vec3(at.xz * 2.6, 4.0)));
    snow = mix(snow, mix(vec3(0.46, 0.43, 0.40), vec3(0.15, 0.13, 0.12), grime), dirty * (0.45 + 0.4 * grime));
#endif
    float spark = step(0.996, hash13(floor(at * 22.0))) * pow(0.5 + 0.5 * sin(frameTimeCounter * 2.2 + dot(floor(at * 22.0), vec3(1.3, 2.1, 3.7))), 10.0);
    snow += spark * 0.55 * (1.0 - smoothstep(6.0, 20.0, length(world)));
    color = mix(color, snow, open * clamp(top * 0.95 + frost, 0.0, 1.0));
#endif
    return color;
}

vec3 winterAir(vec3 color, vec3 dir, float dist) {
    // туман от 1 (еле заметный) до 10 (густой)
    float thick = mix(0.0016, 0.022, (float(WINTER_FOG) - 1.0) / 9.0);
    float fog = 1.0 - exp(-max(dist - 6.0, 0.0) * thick);
    float outside = float(eyeBrightnessSmooth.y) / 240.0;
    vec3 haze = mix(vec3(0.66, 0.72, 0.84), vec3(0.30, 0.38, 0.55), clamp(dir.y * 1.5, 0.0, 1.0))
              * clamp(0.55 + dot(skyColor, vec3(0.33)) * 0.7, 0.5, 1.0);
    return mix(color, haze, clamp(fog, 0.0, 0.88) * mix(0.35, 1.0, outside));
}

// снежинки на разной глубине: за стенами их не видно
vec3 snowfall(vec3 color, vec3 dir, float dist, float time) {
    float outside = smoothstep(0.35, 0.8, float(eyeBrightnessSmooth.y) / 240.0);
    if (outside <= 0.0) return color;
    float amount = float(SNOW_AMOUNT) / 100.0;
    float storm = float(BLIZZARD);
    float flat_ = max(length(dir.xz), 0.25);
    float angle = atan(dir.z, dir.x) / 6.2831853 + 0.5;
    float total = 0.0;
    for (int i = 0; i < 7; i++) {
        float depth = 2.2 * pow(1.48, float(i));
        if (depth > dist) break;
        float columns = floor(6.2831853 * depth / 0.55);
        float gust = sin(time * 0.7 + float(i)) * 0.25;
        vec2 p = vec2(angle * columns, dir.y / flat_ * depth / 0.55);
        p.x += time * (0.25 + storm * (5.5 + gust * 4.0)) + float(i) * 13.7;
        p.y += time * (1.5 + storm * 1.7) + sin(p.x * 0.6 + time) * 0.18;
        vec2 cell = floor(p);
        vec2 key = vec2(mod(cell.x, columns), cell.y);
        float chance = hash13(vec3(key, float(i) + 1.0));
        if (chance > 0.04 + amount * 0.40 + storm * 0.30) continue;
        vec2 centre = vec2(hash13(vec3(key, 11.0)), hash13(vec3(key, 23.0))) * 0.6 + 0.2;
        vec2 off = fract(p) - centre;
        off.x /= 1.0 + storm * 2.2;     // в метель снежинки вытягиваются по ветру
        total += smoothstep(0.11, 0.025, length(off)) * (1.0 - float(i) * 0.09);
    }
    return mix(color, vec3(0.96, 0.98, 1.0), clamp(total, 0.0, 1.0) * outside * 0.85);
}
