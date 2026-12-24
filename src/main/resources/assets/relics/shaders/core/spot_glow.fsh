#version 150

#moj_import <relics:glow.glsl>

uniform float Bloom;
uniform float Radius;
uniform int LayerCount;
uniform vec4 StartColor;
uniform vec4 EndColor;

in vec2 texCoord0;
flat in vec2 pixelCenter;
flat in vec4 layerColor;
flat in int layerIndex;
flat in float layerScale;
flat in float phaseOffset;
out vec4 fragColor;

const float PI = 3.14159265;

void main() {
    vec2 offset = floor(texCoord0 + 0.5 - pixelCenter) + pixelCenter;
    float radius = length(offset) * 16.0 / Radius;

    if (radius >= 16.0)
        discard;

    float angle = radius > 0.0 ? atan(offset.y, offset.x) : 0.0;
    float phase = glowPhase(phaseOffset);
    float wave = 0.064 * sin(3.0 * angle - phase + 0.18 * radius)
               + 0.042 * sin(5.0 * angle + phase * 0.73 - 0.24 * radius);

    float spread = 16.0 * (1.0 + 0.1 * Bloom) * layerScale * (1.0 + wave);
    float glow = glowIntensity(radius / spread) / (float(LayerCount) * layerScale * layerScale);
    float halo = mix(glow, 1.0 - exp(-10.5 * glow), Bloom) * glowBrightness(phase, wave);
    halo *= 1.0 - Bloom * smoothstep(13.0, 16.0, radius);

    vec3 color = mix(layerColor.rgb, vec3(1.0), Bloom * min(0.65, halo * halo * 0.78));
    float alpha = min(1.0, halo * layerColor.a * (1.0 - 0.15 * StartColor.a));
    fragColor = vec4(color, alpha);

    if (StartColor.a == 0.0 || layerIndex != LayerCount - 1)
        return;

    float rotation = angle - Time * 0.37;
    float ray = round(rotation * 4.0 / PI);
    float side = abs(sin(rotation - ray * PI / 4.0)) * radius;
    float reach = 12.8 + (1.0 - 2.0 * mod(ray, 2.0)) * (1.2 + 0.64 * sin(Time * 2.3 + phaseOffset));
    float width = 1.28 * (1.0 - smoothstep(5.0, reach + 2.0, radius)) + 0.35;
    float fade = smoothstep(reach - 2.3, reach + 0.65, radius);
    float beam = smoothstep(2.5, 5.8, radius) * (1.0 - fade) * (1.0 - smoothstep(width - 0.38, width + 0.52, side));
    float core = (1.0 - smoothstep(0.0, width + 0.14, side)) * (1.0 - smoothstep(8.0, reach + 1.0, radius));
    vec3 tint = mix(EndColor.rgb, StartColor.rgb, 0.65);
    vec3 rayColor = mix(tint, mix(StartColor.rgb, vec3(1.0), 0.7), core);

    float rayAlpha = beam * StartColor.a;

    if (rayAlpha > 0.0) {
        fragColor.a = mix(alpha, 1.0, rayAlpha);
        fragColor.rgb = mix(color, rayColor, rayAlpha / fragColor.a);
    }
}
