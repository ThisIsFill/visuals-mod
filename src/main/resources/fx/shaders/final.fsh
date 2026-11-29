#version 330 compatibility
uniform sampler2D colortex0;
uniform float viewWidth;
uniform float viewHeight;
in vec2 uv;
layout(location = 0) out vec4 outColor;

void main() {
    vec3 color = texture(colortex0, uv).rgb;
    // мягкое свечение вокруг ярких мест
    vec3 glow = vec3(0.0);
    vec2 px = vec2(1.0 / viewWidth, 1.0 / viewHeight);
    for (int i = 0; i < 24; i++) {
        float a = float(i) * 2.39996;
        float radius = 2.0 + float(i) * 0.9;
        vec3 s = texture(colortex0, uv + vec2(cos(a), sin(a)) * radius * px * viewHeight / 720.0).rgb;
        glow += max(s - 0.62, 0.0);
    }
    color += glow / 24.0 * 0.85;
    vec2 c = uv - 0.5;
    color *= 1.0 - dot(c, c) * 0.35;
    outColor = vec4(color, 1.0);
}
