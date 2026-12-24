#version 150

in vec2 local;
flat in vec2 radii;
flat in float span;
flat in float slope;
flat in float shape;
flat in vec3 closure;

out vec4 fragColor;

void main() {
    if (shape < 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, -shape / 255.0);
        return;
    }

    if (shape == 1.0) {
        float wave = length(local) - radii.x;
        fragColor = vec4(0.0, 0.0, 0.5 - wave / 24.0, 0.0);
        return;
    }

    float t = span > 0.0 ? clamp((local.x + abs(local.y) * slope) / span, 0.0, 1.0) : 0.0;
    float radius = mix(radii.x, radii.y, t);
    float d;

    if (shape > 0.0) {
        float cornerRadius = radius * shape;
        vec2 offset = abs(local) - (radius - cornerRadius);
        d = length(max(offset, 0.0)) + min(max(offset.x, offset.y), 0.0) - cornerRadius;

        if (closure.z > 0.0)
            d = max(d, length(local - closure.xy) - closure.z);
    } else {
        d = length(local - vec2(t * span, 0.0)) - radius;
    }

    float strength = min(radius / 8.0, 1.0) * (1.0 - smoothstep(0.0, 12.0, d));

    fragColor = vec4(0.5 - d / 24.0, strength, 0.0, 0.0);
}
