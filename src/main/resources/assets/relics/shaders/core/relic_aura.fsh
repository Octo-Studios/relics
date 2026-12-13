#version 150

uniform sampler2D Sampler0;
uniform float Time;
uniform float Phase;
uniform int LayerCount;
uniform vec4 StartColor;
uniform vec4 EndColor;
uniform int Flawless;

in vec2 texCoord0;
flat in vec4 layerColor;
flat in int layerIndex;
flat in float layerScale;
out vec4 fragColor;

const float PI = 3.14159265;

float starGlow(vec2 offset) {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 pos = clamp((vec2(16.5, 15.5) + offset) * size / 32.0 - 0.5, vec2(0.0), size - 2.0);
    ivec2 pixel = ivec2(pos);
    vec2 f = fract(pos);

    float top = mix(texelFetch(Sampler0, pixel, 0).a, texelFetch(Sampler0, pixel + ivec2(1, 0), 0).a, f.x);
    float bottom = mix(texelFetch(Sampler0, pixel + ivec2(0, 1), 0).a, texelFetch(Sampler0, pixel + ivec2(1, 1), 0).a, f.x);

    return mix(top, bottom, f.y);
}

void main() {
    vec2 offset = floor(texCoord0 * 32.0) - 15.5;

    if (Flawless == 0)
        offset /= 0.75;

    float radius = length(offset);

    if (radius >= 16.0)
        discard;

    float angle = atan(offset.y, offset.x);
    float phase = Time * 1.35 + Phase + float(layerIndex) * 2.4;
    float wave = 0.064 * sin(3.0 * angle - phase + 0.18 * radius)
               + 0.042 * sin(5.0 * angle + phase * 0.73 - 0.24 * radius);
    float glow = starGlow(offset / (1.1 * layerScale * (1.0 + wave)));
    glow /= float(LayerCount) * layerScale * layerScale;
    float halo = (1.0 - exp(-10.5 * glow)) * (0.93 + 0.06 * sin(phase) + wave) * (1.0 - smoothstep(13.0, 16.0, radius));
    vec3 color = mix(layerColor.rgb, vec3(1.0), min(0.65, halo * halo * 0.78));
    float alpha = min(1.0, halo * layerColor.a * (Flawless == 1 ? 0.85 : 1.0));

    fragColor = vec4(color * alpha, alpha);

    if (Flawless == 0 || layerIndex != LayerCount - 1)
        return;

    float rotation = angle - Time * 0.37;
    float ray = round(rotation * 4.0 / PI);
    float side = abs(sin(rotation - ray * PI / 4.0)) * radius;
    float reach = 12.8 + (1.0 - 2.0 * mod(ray, 2.0)) * (1.2 + 0.64 * sin(Time * 2.3));
    float width = 1.28 * (1.0 - smoothstep(5.0, reach + 2.0, radius)) + 0.35;
    float fade = smoothstep(reach - 2.3, reach + 0.65, radius);
    float beam = smoothstep(2.5, 5.8, radius) * (1.0 - fade) * (1.0 - smoothstep(width - 0.38, width + 0.52, side));
    float core = (1.0 - smoothstep(0.0, width + 0.14, side)) * (1.0 - smoothstep(8.0, reach + 1.0, radius));
    vec3 tint = mix(EndColor.rgb, StartColor.rgb, 0.65);
    vec3 rayColor = mix(tint, mix(StartColor.rgb, vec3(1.0), 0.7), core);

    fragColor = mix(fragColor, vec4(rayColor, 1.0), beam * StartColor.a);
}
