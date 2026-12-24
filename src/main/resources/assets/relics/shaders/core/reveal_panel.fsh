#version 150

uniform sampler2D Sampler0;
uniform sampler2D FogSampler;
uniform sampler2D GarnetSampler;
uniform sampler2D PreviousPage;
uniform sampler2D ClosingMask;
uniform float Time;
uniform float Garnet;
uniform float Closing;
uniform vec4 PreviousScroll;
uniform vec4 BurnRect;
uniform float BurnPadding;
uniform float WindowOpen;
uniform vec3 PageBurn;
uniform vec4 BurnStyle;
uniform vec4 BurnX;
uniform vec4 BurnY;
uniform vec4 BurnDelay;

in vec2 texCoord0;
out vec4 fragColor;

const vec3 CHARRED_PAPER = vec3(0.10, 0.025, 0.01);

float hash(vec2 point) {
    vec3 p = fract(point.xyx * vec3(0.10, 0.11, 0.13));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec2 point) {
    vec2 cell = floor(point);
    vec2 f = smoothstep(0.0, 1.0, fract(point));
    float top = mix(hash(cell), hash(cell + vec2(1.0, 0.0)), f.x);
    float bottom = mix(hash(cell + vec2(0.0, 1.0)), hash(cell + 1.0), f.x);

    return mix(top, bottom, f.y);
}

float distanceAt(sampler2D field, ivec2 pixel, ivec2 size) {
    return (0.5 - texelFetch(field, clamp(pixel, ivec2(0), size - 1), 0).r) * 24.0;
}

vec3 fogAt(vec2 uv, float wave, float edge) {
    vec3 fog = wave <= 0.0
        ? texelFetch(GarnetSampler, ivec2(uv * vec2(textureSize(GarnetSampler, 0))), 0).rgb
        : texelFetch(FogSampler, ivec2(uv * vec2(textureSize(FogSampler, 0))), 0).rgb;

    if (edge == 0.0)
        return fog;

    vec3 tint = round(edge * 255.0) == 221.0 ? vec3(20, 8, 38) : vec3(108, 82, 155);
    return mix(fog, tint / 255.0, edge);
}

vec2 edgeNoise(vec2 p) {
    float cloud = noise(vec2(p.x + 0.3 * p.y, p.y) / 12.0 + Time * vec2(0.15, -0.10));
    float curl = noise(p / 5.0 + 1.5 * cloud + Time * vec2(-0.25, 0.20));
    float spark = noise(p / vec2(4.0, 8.0) + vec2(curl, Time * 0.7));
    float turbulence = (cloud - 0.5) * 4.0 + (curl - 0.5) * 2.5 + (spark - 0.5) * 2.0;

    return vec2(turbulence, smoothstep(0.3, 0.85, spark));
}

vec3 shadeEdge(vec3 surface, float d, float light, float strength, bool warm, bool front) {
    float rim = 1.0 - smoothstep(0.0, 1.5 + 2.5 * light, d);
    float glint = light * (1.0 - smoothstep(0.5, 1.5, d));
    float shadow = 1.0 - smoothstep(0.0, 3.5, abs(d - 3.5));

    if (BurnRect.z > 0.0 || PageBurn.x > 0.0) {
        vec3 ash = mix(CHARRED_PAPER, surface, smoothstep(1.5, 5.0, d));
        vec3 coal = mix(vec3(0.16, 0.01, 0.0), vec3(1.0, 0.24, 0.02), light);

        return ash * (1.0 - 0.66 * shadow) + coal * rim + vec3(0.60, 0.65, 0.18) * glint;
    }

    vec3 glow = warm ? mix(vec3(0.49, 0.055, 0.25), vec3(0.88, 0.27, 0.49), light)
                     : mix(vec3(0.28, 0.06, 0.52), vec3(0.46, 0.32, 0.95), light);
    vec3 core = front ? vec3(0.38, 0.76, 0.40) : vec3(0.30, 0.52, 0.65);

    return surface * (1.0 - 0.55 * shadow * strength) + (glow * rim + core * glint) * strength;
}

vec4 burnPaper() {
    bool page = PageBurn.x > 0.0;
    bool closing = PreviousScroll.z > 0.0;
    vec2 size = page ? PageBurn.xy : BurnRect.zw;
    vec2 local = vec2(texCoord0.x, 1.0 - texCoord0.y) * size;
    vec2 pixel = floor(local);
    vec2 p = BurnRect.xy + pixel;
    float width = 7.0 / BurnStyle.x;
    float d;

    if (page) {
        vec4 dx = pixel.x + 0.5 - BurnX;
        vec4 dy = pixel.y + 0.5 - BurnY;
        vec4 distanceToFire = sqrt(dx * dx + dy * dy) + BurnDelay;
        d = min(min(distanceToFire.x, distanceToFire.y), min(distanceToFire.z, distanceToFire.w)) - PageBurn.z;
        d += (noise((pixel + vec2(BurnX.x, BurnY.x)) / vec2(12.0, 18.0)) - 0.5) * 12.0;
    } else {
        vec2 inset = vec2(BurnPadding);

        if (WindowOpen < 1.0) {
            vec2 center = size * 0.5;
            float fibers = (noise(p / 7.0) - 0.5) * 6.0 + (noise(p / 2.0) - 0.5) * 2.0;
            float travel = 4.0 * WindowOpen * (1.0 - WindowOpen);
            inset = min(center, mix(center, inset, WindowOpen) + fibers * travel);
        }

        vec2 closest = clamp(pixel + 0.5, inset, size - inset);
        d = distance(pixel + 0.5, closest);
        float padding = BurnPadding * WindowOpen;

        if (d >= padding) {
            if (closing)
                discard;

            return vec4(texelFetch(Sampler0, ivec2(p), 0).rgb, 1.0);
        }

        if (d == 0.0) {
            if (!closing)
                discard;

            vec2 uv = (BurnRect.xy + local - PreviousScroll.xy) / PreviousScroll.zw;
            return vec4(texture(PreviousPage, vec2(uv.x, 1.0 - uv.y)).rgb, 1.0);
        }

        vec2 contour = BurnRect.xy + closest;
        float spread = mix(noise(contour / 6.0), noise(contour / 2.0), 0.35);
        float reach = padding * 0.4 * smoothstep(0.2, 0.8, spread);
        d = (d - reach) * width / (padding - reach);
    }

    float glow = BurnStyle.z;

    if (d < -5.0 - glow)
        discard;

    vec3 paper = page ? texture(Sampler0, texCoord0).rgb : texelFetch(Sampler0, ivec2(p), 0).rgb;

    if (d >= 5.0 + width)
        return vec4(paper, 1.0);

    vec2 edge = edgeNoise(p);
    float jitter = edge.x + hash(p) - 0.5;
    d += page ? jitter : jitter * (1.0 - smoothstep(width * 0.5, width, d));

    if (page && d <= -glow)
        discard;

    float heat = mix(BurnStyle.y, 1.0, edge.y);
    float scorch = max(d, 0.0) * BurnStyle.x;
    vec3 color = shadeEdge(paper, scorch, heat, 1.0, true, false);
    color += vec3(0.5, 0.25, 0.04) * BurnStyle.w * (1.0 - smoothstep(0.0, 1.5, abs(d)));

    float alpha = d < 0.0 ? smoothstep(-glow, 0.0, d) : 1.0;

    if (!page)
        return vec4(mix(CHARRED_PAPER, color, alpha), 1.0);

    return vec4(color, alpha);
}

float edgeDistance(sampler2D field, ivec2 pixel, ivec2 size, float d, out vec2 gradient) {
    float left = distanceAt(field, pixel - ivec2(1, 0), size);
    float right = distanceAt(field, pixel + ivec2(1, 0), size);
    float up = distanceAt(field, pixel + ivec2(0, 1), size);
    float down = distanceAt(field, pixel - ivec2(0, 1), size);
    gradient = vec2(right - left, down - up);
    return (4.0 * d + left + right + up + down) / 8.0;
}

void main() {
    if (BurnRect.z > 0.0 || PageBurn.x > 0.0) {
        fragColor = burnPaper();
        return;
    }

    ivec2 size = textureSize(Sampler0, 0);
    ivec2 pixel = clamp(ivec2(texCoord0 * vec2(size)), ivec2(0), size - 1);
    vec4 mask = texelFetch(Sampler0, pixel, 0);
    vec2 p = vec2(pixel.x, size.y - 1 - pixel.y);
    float d = (0.5 - mask.r) * 24.0;
    float wave = (0.5 - max(mask.b, Garnet)) * 24.0;

    if (d < -5.0)
        discard;

    vec2 old = Closing > 0.0 ? texelFetch(ClosingMask, pixel, 0).rg : vec2(0.0);
    float oldDistance = (0.5 - old.r) * 24.0;

    if (min(d, oldDistance) >= 10.0 && abs(wave) >= 10.0) {
        fragColor = vec4(fogAt((p + 0.5) / vec2(size), wave, mask.a), 1.0);
        return;
    }

    vec2 edge = edgeNoise(p);
    vec2 gradient;
    d = edgeDistance(Sampler0, pixel, size, d, gradient) + edge.x * mask.g;
    wave += edge.x;

    if (d <= 0.0)
        discard;

    if (oldDistance < 10.0) {
        vec2 oldGradient;
        oldDistance = edgeDistance(ClosingMask, pixel, size, oldDistance, oldGradient) + edge.x * old.g;

        if (oldDistance <= 0.0) {
            fragColor = vec4(texture(PreviousPage, texCoord0).rgb, 1.0);
            return;
        }

        if (oldDistance < d) {
            d = oldDistance;
            gradient = oldGradient;
            mask.g = old.g;
        }
    }

    float push = 3.0 * mask.g * (1.0 - smoothstep(0.0, 10.0, d));
    vec2 shifted = p - round(gradient * push / max(2.0, length(gradient)));
    vec2 uv = (clamp(shifted, vec2(0.0), vec2(size - 1)) + 0.5) / vec2(size);
    vec3 fog = fogAt(uv, wave, mask.a);

    bool front = abs(wave) < d;
    bool warm = front || wave <= 0.0;
    float strength = front ? 1.0 : mask.g;

    fragColor = vec4(shadeEdge(fog, min(d, abs(wave)), edge.y, strength, warm, front), 1.0);
}
