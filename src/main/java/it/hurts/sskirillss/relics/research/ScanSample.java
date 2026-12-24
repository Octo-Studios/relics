package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import javax.annotation.Nullable;
import java.util.List;

public record ScanSample(int star, int x, int y, int size) {
    public static ScanSample get(ResearchData research, int index, int size) {
        var star = research.getTemplate().getStars().get(index);

        return centered(index, star.getX(), star.getY(), size);
    }

    public static ScanSample centered(int star, int centerX, int centerY, int size) {
        var x = Mth.clamp(centerX - size / 2, 0, ResearchTemplate.CARD_WIDTH - size);
        var y = Mth.clamp(centerY - size / 2, 0, ResearchTemplate.CARD_HEIGHT - size);

        return new ScanSample(star, x, y, size);
    }

    @Nullable
    public static ScanSample fromInput(List<Integer> input, int star, int size) {
        if (input.size() != 3 || input.getFirst() != star)
            return null;

        var x = input.get(1);
        var y = input.getLast();

        if (x < 0 || x > ResearchTemplate.CARD_WIDTH - size || y < 0 || y > ResearchTemplate.CARD_HEIGHT - size)
            return null;

        return new ScanSample(star, x, y, size);
    }

    public Vec2 center() {
        return new Vec2(x + size / 2F, y + size / 2F);
    }

    public boolean matches(ScanSample other, int tolerance) {
        return Mth.square(x - other.x) + Mth.square(y - other.y) <= Mth.square(tolerance);
    }
}
