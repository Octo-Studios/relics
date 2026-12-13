#version 150

uniform float Time;
uniform vec3 Offset;
uniform float HurtIntensity;
uniform float Radius;
uniform vec2 GridStep;
uniform vec3 BackgroundColor;
uniform vec3 NebulaPrimary;
uniform vec3 NebulaSecondary;
uniform vec3 NebulaAccent;
uniform vec3 NebulaGlow;
uniform vec3 DustColor;
uniform vec3 HurtWeights;
uniform vec3 GridLower;
uniform vec3 GridUpper;
uniform vec3 GridHighlight;

in vec3 direction;

out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;

    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);

    f = f * f * (3.0 - 2.0 * f);

    float a = mix(hash(i + vec3(0.0, 0.0, 0.0)), hash(i + vec3(1.0, 0.0, 0.0)), f.x);
    float b = mix(hash(i + vec3(0.0, 1.0, 0.0)), hash(i + vec3(1.0, 1.0, 0.0)), f.x);
    float c = mix(hash(i + vec3(0.0, 0.0, 1.0)), hash(i + vec3(1.0, 0.0, 1.0)), f.x);
    float d = mix(hash(i + vec3(0.0, 1.0, 1.0)), hash(i + vec3(1.0, 1.0, 1.0)), f.x);

    return mix(mix(a, b, f.y), mix(c, d, f.y), f.z);
}

float fbm(vec3 p) {
    float value = 0.0;
    float amplitude = 0.5;

    for (int i = 0; i < 5; i++) {
        value += amplitude * noise(p);
        p = p * 2.03 + vec3(1.7, 9.2, 3.1);
        amplitude *= 0.5;
    }

    return value;
}

vec3 shell(vec3 ray) {
    const float resolution = 320.0;
    float projection = dot(Offset, ray);
    float distance = sqrt(projection * projection + Radius * Radius - dot(Offset, Offset)) - projection;
    vec3 point = (Offset + distance * ray) / Radius;
    float range = distance / Radius;
    float proximity = clamp(1.2 - range / 1.3, 0.18, 1.0);
    float pulse = 0.83 + 0.17 * sin(Time * 1.4 + Radius * (point.x * 0.15 - point.y * 0.45));

    float c = cos(Time * 0.03);
    float s = sin(Time * 0.03);
    point.xz = mat2(c, -s, s, c) * point.xz;

    float side = max(max(abs(point.x), abs(point.z)), abs(point.y));
    vec3 face = point * (resolution / side);
    float detail = smoothstep(0.125, 0.875, range);
    vec3 pixel = normalize(mix(round(face * 8.0) / 8.0, round(face), detail));
    float horizontal = length(pixel.xz);
    float longitude = horizontal == 0.0 ? 0.0 : atan(pixel.z, pixel.x);
    vec2 angles = vec2(longitude, atan(pixel.y, horizontal));
    vec2 offset = abs(angles - round(angles / GridStep) * GridStep);
    vec2 delta = offset * vec2(horizontal, 1.0) * resolution;
    float width = max(0.125, range);

    vec2 nearNode = 1.0 - 2.0 * offset.yx / GridStep.yx;
    vec2 strand = delta / (width * (1.0 + 0.7 * nearNode));
    float line = min(strand.x, strand.y);
    float center = 1.0 - smoothstep(0.2, 0.8, line);
    bool parallel = strand.y < strand.x;
    float thread = center * (abs(angles.y) < GridStep.y * 0.5 && parallel ? 0.38 : 0.29);
    thread *= mix(0.75, 1.2, parallel ? nearNode.y : nearNode.x);
    thread += 0.11 * exp2(-line);

    float nodeDistance = round(delta.x / width) + round(delta.y / width);
    float node = 1.0 - smoothstep(0.6, 3.0, nodeDistance);
    float glint = 1.0 - smoothstep(0.0, 1.5, nodeDistance);
    float light = 0.8 + 0.2 * sin(Time * 1.8 + pixel.y * 15.0 + pixel.x * 14.0);

    vec3 tint = mix(GridLower, GridUpper, point.y * 0.5 + 0.5);

    return tint * thread * (0.12 + 0.57 * proximity) * pulse
         + (tint * node * 0.55 + GridHighlight * glint * 0.32) * light * proximity;
}

void main() {
    vec3 d = normalize(direction);
    vec3 p = d * 2.2 + Offset * 0.015;
    vec3 drift = vec3(Time * 0.012, Time * 0.008, -Time * 0.01);

    vec3 warp = vec3(
        fbm(p + drift),
        fbm(p + vec3(5.2, 1.3, 8.1) - drift),
        fbm(p + vec3(2.7, 6.4, 1.9))
    );

    float n = fbm(p + warp * 1.6 + drift);

    float t = d.y * 2.2 + 0.25 * sin(d.x * 3.0 + Time * 0.05);
    float band = exp(-t * t);
    float density = smoothstep(0.35, 0.95, n) * (0.35 + 0.9 * band);

    vec3 color = mix(NebulaPrimary, NebulaSecondary, warp.x);
    color = mix(color, NebulaAccent, smoothstep(0.5, 0.9, warp.y) * 0.8);

    vec3 result = BackgroundColor + color * density * (1.1 - 0.2 * density);

    result += NebulaGlow * density * density * density * 0.35;
    result = mix(result, vec3(0.12 + dot(result, HurtWeights), result.g * 0.3, result.r * 0.2), HurtIntensity);

    float dust = noise(d * 180.0);

    result += DustColor * smoothstep(0.93, 1.0, dust) * 0.5 * (0.6 + 0.4 * sin(Time * 2.0 + dust * 60.0));

    fragColor = vec4(result + shell(d), 1.0);
}
