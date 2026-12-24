uniform float Time;

float glowPhase(float offset) {
    return Time * 1.35 + offset;
}

float glowBrightness(float phase, float wave) {
    return 0.93 + 0.06 * sin(phase) + wave;
}

float glowIntensity(float r) {
    return exp(-6.4 * r) * (1.0 - smoothstep(0.75, 1.0, r));
}
