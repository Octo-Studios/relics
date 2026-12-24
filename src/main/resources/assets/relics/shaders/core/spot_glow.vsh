#version 150

in vec3 Position;
in vec2 UV0;
in ivec2 UV2;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int LayerCount;

out vec2 texCoord0;
flat out vec2 pixelCenter;
flat out vec4 layerColor;
flat out int layerIndex;
flat out float layerScale;
flat out float phaseOffset;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    layerColor = Color;
    pixelCenter = 0.5 - fract(vec2(UV2) * 0.5);
    layerIndex = gl_VertexID / 4 % LayerCount;
    layerScale = layerIndex == 0 ? 1.0 : pow(0.7, float(layerIndex) / float(LayerCount - 1));
    phaseOffset = UV0.x + float(layerIndex) * 2.4;

    int corner = gl_VertexID % 4;
    vec2 direction = vec2(corner == 1 || corner == 2 ? 1.0 : -1.0, corner < 2 ? 1.0 : -1.0);
    texCoord0 = direction * UV0.y * 16.0;
}
