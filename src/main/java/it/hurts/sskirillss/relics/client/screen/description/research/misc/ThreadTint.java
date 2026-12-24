package it.hurts.sskirillss.relics.client.screen.description.research.misc;

public record ThreadTint(float error, float opacity) {
    public static final ThreadTint NORMAL = new ThreadTint(0F, 1F);
    public static final ThreadTint BROKEN = new ThreadTint(1F, 1F);
}
