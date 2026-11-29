#version 330 compatibility
out vec2 texUv;
out vec2 lightUv;
out vec4 tint;
void main() {
    gl_Position = ftransform();
    texUv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lightUv = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    tint = gl_Color;
}
