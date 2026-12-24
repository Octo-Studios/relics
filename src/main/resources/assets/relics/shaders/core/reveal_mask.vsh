#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ScanClosure;

out vec2 local;
flat out vec2 radii;
flat out float span;
flat out float slope;
flat out float shape;
flat out vec3 closure;

void main() {
    int corner = gl_VertexID % 4;

    if (Position.z < 0.0) {
        shape = Position.z;
        vec2 point = vec2(corner < 2 ? Position.x : UV0.x, corner == 0 || corner == 3 ? Position.y : UV0.y);
        gl_Position = ProjMat * ModelViewMat * vec4(point, 0.0, 1.0);
        return;
    }

    shape = Color.b;
    vec2 start = Position.xy;
    closure = vec3(ScanClosure.xy - start, ScanClosure.z * (1.0 - Color.a));
    vec2 axis = UV0 - start;
    span = length(axis);
    radii = Position.z * Color.rg;
    float delta = radii.y - radii.x;

    if (span <= abs(delta)) {
        if (delta > 0.0)
            start = UV0;

        radii = vec2(max(radii.x, radii.y));
        span = 0.0;
        slope = 0.0;
        axis = vec2(1.0, 0.0);
    } else {
        axis /= span;
        slope = delta / sqrt(span * span - delta * delta);
    }

    float padding = max(radii.x, radii.y) + 12.0;
    local = vec2(corner < 2 ? -padding : span + padding, corner == 0 || corner == 3 ? -padding : padding);
    vec2 point = start + axis * local.x + vec2(-axis.y, axis.x) * local.y;

    gl_Position = ProjMat * ModelViewMat * vec4(point, 0.0, 1.0);
}
