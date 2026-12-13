#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int LayerCount;

out vec2 texCoord0;
flat out vec4 layerColor;
flat out int layerIndex;
flat out float layerScale;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord0 = UV0;
    layerColor = Color;
    layerIndex = gl_VertexID / 4;
    layerScale = pow(0.7, float(layerIndex) / float(max(1, LayerCount - 1)));
}
