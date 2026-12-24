package it.hurts.sskirillss.relics.client.screen.description.research.misc;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

public record ResearchLink(int from, int to, Vec2 start, Vec2 end) {
    public Vec2 chord(float progress) {
        return new Vec2(Mth.lerp(progress, start.x, end.x), Mth.lerp(progress, start.y, end.y));
    }

    public float length() {
        return Mth.sqrt(start.distanceToSqr(end));
    }

    public boolean connects(int first, int second) {
        return from == first && to == second || from == second && to == first;
    }
}
