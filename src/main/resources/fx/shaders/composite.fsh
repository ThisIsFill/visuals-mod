#version 330 compatibility
uniform sampler2D colortex0;
uniform sampler2D depthtex0;
uniform sampler2D depthtex1;   // глубина без воды и стекла
uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferModelView;
uniform mat4 gbufferModelViewInverse;
uniform vec3 cameraPosition;
uniform vec3 skyColor;
uniform float frameTimeCounter;
uniform int isEyeInWater;
uniform float far;
in vec2 uv;

#include "/lib/options.glsl"
#include "/lib/sky.glsl"
#if SKY_STYLE == 5
#include "/lib/winter.glsl"
#endif

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

vec3 viewAt(vec2 p, float depth) {
    vec4 v = gbufferProjectionInverse * vec4(vec3(p, depth) * 2.0 - 1.0, 1.0);
    return v.xyz / v.w;
}

vec3 customSky(vec3 dir) {
#if SKY_STYLE == 1
    return galaxySky(dir, frameTimeCounter);
#elif SKY_STYLE == 2
    return auroraSky(dir, frameTimeCounter);
#elif SKY_STYLE == 3
    return sunsetSky(dir, frameTimeCounter);
#elif SKY_STYLE == 5
    return winterSky(dir, frameTimeCounter);
#else
    return starrySky(dir, frameTimeCounter);
#endif
}

vec3 skyIn(vec3 dir) {
#if SKY_STYLE > 0
    return customSky(dir);
#else
    return skyColor * mix(1.15, 0.85, clamp(dir.y, 0.0, 1.0));
#endif
}

// отражение: идём по лучу и ищем то, что уже нарисовано на экране
vec3 reflection(vec3 start, vec3 viewDir, vec3 worldDir) {
    float step = 0.25;
    vec3 p = start;
    for (int i = 0; i < 40; i++) {
        p += viewDir * step;
        step *= 1.13;
        vec4 clip = gbufferProjection * vec4(p, 1.0);
        if (clip.w <= 0.0) break;
        vec2 s = clip.xy / clip.w * 0.5 + 0.5;
        if (s.x < 0.0 || s.x > 1.0 || s.y < 0.0 || s.y > 1.0) break;
        float d = texture(depthtex0, s).r;
        if (d >= 1.0 || d <= 0.56) continue;
        float behind = viewAt(s, d).z - p.z;
        if (behind > 0.0 && behind < step * 1.6 + 0.3) return texture(colortex0, s).rgb;
    }
    return skyIn(worldDir);
}

float ripple(vec2 at, float time) {
    vec2 cell = floor(at);
    float result = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            vec2 c = cell + vec2(x, y);
            float h = hash13(vec3(c, 3.0));
            vec2 centre = c + vec2(h, hash13(vec3(c, 9.0)));
            float age = fract(time * 0.45 + h);
            float ring = length(at - centre) - age * 0.8;
            result += sin(ring * 45.0) * exp(-ring * ring * 260.0) * (1.0 - age);
        }
    }
    return result;
}

// расстояние до края ячейки: из него получаются трещины во льду
float cracks(vec2 at) {
    vec2 cell = floor(at);
    float first = 9.0, second = 9.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            vec2 c = cell + vec2(x, y);
            vec2 point = c + vec2(hash13(vec3(c, 1.0)), hash13(vec3(c, 2.0)));
            float d = length(at - point);
            if (d < first) { second = first; first = d; } else if (d < second) second = d;
        }
    }
    return second - first;
}

vec3 floorEffect(vec3 color, vec3 view, vec3 world, vec3 normal) {
    // только горизонтальные поверхности ниже глаз
    float mask = smoothstep(0.92, 0.98, normal.y) * smoothstep(-0.7, -1.2, world.y)
               * (1.0 - smoothstep(64.0, 110.0, length(world)));
    if (mask <= 0.0 || isEyeInWater != 0) return color;
    vec2 at = (world + cameraPosition).xz;
    vec3 incoming = normalize(world);
    float fresnel = pow(1.0 - clamp(-incoming.y, 0.0, 1.0), 3.0);

#if FLOOR_MODE == 1
    // после дождя: мокрая тёмная земля, лужи, капли и отражения
    float puddle = smoothstep(0.46, 0.58, fbm(vec3(at * 0.23, 0.5)));
    float wave = ripple(at * 1.6, frameTimeCounter) * puddle;
    vec3 n = normalize(vec3(wave * 0.07, 1.0, wave * 0.05));
    vec3 r = reflect(incoming, n);
    vec3 mirror = reflection(view, normalize(mat3(gbufferModelView) * r), r);
    vec3 wet = pow(max(color, 0.0), vec3(1.10)) * mix(0.94, 0.78, puddle);
    float amount = mix(0.08 + 0.32 * fresnel, 0.42 + 0.52 * fresnel, puddle);
    color = mix(color, mix(wet, mirror, amount), mask);
    color += vec3(0.55, 0.65, 0.75) * wave * 0.07 * mask;
#elif FLOOR_MODE == 2
    // лёд: лёгкий голубой оттенок, тонкие трещины и искры. Текстуры блоков остаются видны
    float bumps = fbm(vec3(at * 1.4, 2.0)) - 0.5;
    vec3 n = normalize(vec3(bumps * 0.05, 1.0, bumps * 0.04));
    vec3 r = reflect(incoming, n);
    vec3 mirror = reflection(view, normalize(mat3(gbufferModelView) * r), r);
    vec3 ice = color * vec3(0.84, 1.00, 1.18) + vec3(0.030, 0.070, 0.115);
    ice = mix(ice, mirror, 0.07 + 0.35 * fresnel);
    vec2 bent = at + vec2(fbm(vec3(at * 1.3, 4.0)), fbm(vec3(at * 1.3, 11.0))) * 0.55;
    float line = 1.0 - smoothstep(0.0, 0.025, cracks(bent * 0.62));
    ice += vec3(0.65, 0.85, 1.0) * line * 0.24 * (1.0 - smoothstep(20.0, 55.0, length(world)));
    float spark = step(0.9975, hash13(vec3(floor(at * 16.0), 5.0)));
    ice += spark * pow(0.5 + 0.5 * sin(frameTimeCounter * 2.4 + dot(floor(at * 16.0), vec2(1.7, 2.9)) + incoming.x * 20.0), 8.0) * 0.4;
    color = mix(color, ice, mask);
#endif

#if FLOOR_SHIMMER
    // переливание: цветные волны плавно бегут по полу
    float flow = fbm(vec3(at * 0.30, frameTimeCounter * 0.10));
    float wavy = pow(0.5 + 0.5 * sin(flow * 15.0 + (at.x + at.y) * 0.45 - frameTimeCounter * 1.3), 3.0);
    vec3 second = mix(SHIMMER_COLOR, vec3(1.0), 0.45);
    vec3 tint = mix(SHIMMER_COLOR, mix(SHIMMER_COLOR, second, 0.55), 0.5 + 0.5 * sin(flow * 9.0 + frameTimeCounter * 0.5));
    color = mix(color, color * (0.55 + tint * 0.85), mask * 0.65);
    color += tint * wavy * mask * 0.38;
#endif
    return color;
}

void main() {
    vec3 color = texture(colortex0, uv).rgb;
    float depth = texture(depthtex0, uv).r;
    vec3 view = viewAt(uv, depth);
    vec3 world = mat3(gbufferModelViewInverse) * view;
    vec3 dir = normalize(world);
    // нормаль считается по соседним пикселям
    vec3 cross1 = cross(dFdx(view), dFdy(view));
    vec3 normal = mat3(gbufferModelViewInverse) * normalize(cross1 + vec3(0.0, 0.0, 1e-9));

    if (depth >= 1.0) {
#if SKY_STYLE > 0
        if (isEyeInWater == 0) color = customSky(dir);
#endif
    } else if (depth > 0.56 && texture(depthtex1, uv).r - depth < 1e-7) {
        // руку не трогаем; воду и стекло тоже: если глубины различаются, перед нами они
#if SKY_STYLE == 1
        float light = dot(color, vec3(0.299, 0.587, 0.114));
        color *= mix(vec3(0.97, 0.92, 1.08), vec3(1.03, 0.99, 1.03), smoothstep(0.15, 0.75, light));
        // тени подсветлены, чтобы всё было хорошо видно
        color = pow(max(color, 0.0), vec3(0.84)) + vec3(0.025, 0.012, 0.045) * (1.0 - light);
#endif
#if SKY_STYLE == 5
        color = snowCover(color, world, normal, uv);
        if (isEyeInWater == 0) color = winterAir(color, dir, length(world));
#endif
#if FLOOR_SHIMMER || FLOOR_MODE > 0
        color = floorEffect(color, view, world, normal);
#endif
#if SKY_STYLE == 1
        if (isEyeInWater == 0) {
            float fog = smoothstep(far * 0.70, far * 1.05, length(world)) * 0.75;
            vec3 haze = vec3(0.17, 0.09, 0.28) + vec3(0.30, 0.12, 0.28) * pow(max(dot(dir, SUN_DIR), 0.0), 6.0);
            color = mix(color, haze, fog);
        }
#endif
    }
#if SKY_STYLE == 5
    if (isEyeInWater == 0 && depth > 0.56) {
        color = snowfall(color, dir, depth >= 1.0 ? 1000.0 : length(world), frameTimeCounter);
    }
#endif
    outColor = vec4(color, 1.0);
}
