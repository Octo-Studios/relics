#version 150

#moj_import <relics:glow.glsl>

uniform float Falloff;
uniform float PixelSize;

in vec2 local;
in float phaseOffset;
flat in float halfSpan;
flat in vec4 tint;

out vec4 fragColor;

void main() {
    vec2 offset = vec2(max(abs(local.x) - halfSpan, 0.0), local.y);

    if (PixelSize > 0.0)
        offset = round(offset / PixelSize) * PixelSize;

    float radius = length(offset);

    if (radius >= 1.0)
        discard;

    float phase = glowPhase(phaseOffset);
    float wave = 0.1 * sin(phase);
    float glow = glowIntensity(pow(radius / (1.0 + wave), Falloff));
    fragColor = vec4(tint.rgb, tint.a * glow * glowBrightness(phase, wave));
}
