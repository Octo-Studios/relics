#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float Opacity;

out vec2 local;
out float phaseOffset;
flat out float halfSpan;
flat out vec4 tint;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    phaseOffset = UV0.x;
    local = vec2(UV0.y, gl_VertexID % 4 < 2 ? 1.0 : -1.0);
    halfSpan = max(abs(local.x) - 1.0, 0.0);
    tint = vec4(Color.rgb, Color.a * Opacity);
}
