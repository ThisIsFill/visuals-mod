#version 330 compatibility
uniform sampler2D gtexture;
uniform sampler2D lightmap;
uniform float alphaTestRef;
in vec2 texUv;
in vec2 lightUv;
in vec4 tint;

/* RENDERTARGETS: 0,1 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;

void main() {
    vec4 color = texture(gtexture, texUv) * tint;
    if (color.a < alphaTestRef) discard;
    color *= texture(lightmap, lightUv);
    outColor = color;
    // r: сколько света неба (по нему видно, где крыша)
    outData = vec4(clamp((lightUv.y - 0.03125) * 1.0667, 0.0, 1.0), 0.0, 0.0, 1.0);
}
