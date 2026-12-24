package it.hurts.sskirillss.relics.client.screen.description.research.misc;

import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayList;
import java.util.Random;

public record CrossroadsClues(Clue column, Clue row) {
    public static final int SIZE = 8 * ResearchTemplate.CARD_SCALE;
    private static final int MIN_CENTER_DISTANCE = 7 * ResearchTemplate.CARD_SCALE;

    public static CrossroadsClues create(Vec2 star, long seed) {
        var random = new Random(seed);
        var width = ResearchTemplate.CARD_WIDTH * ResearchTemplate.CARD_SCALE;
        var height = ResearchTemplate.CARD_HEIGHT * ResearchTemplate.CARD_SCALE;
        var left = Mth.clamp((int) star.x - SIZE / 2, 0, width - SIZE);
        var top = Mth.clamp((int) star.y - SIZE / 2, 0, height - SIZE);

        return new CrossroadsClues(
                new Clue(left, offset(random, star.y, height), (int) star.x - left),
                new Clue(offset(random, star.x, width), top, (int) star.y - top)
        );
    }

    private static int offset(Random random, float target, int length) {
        var options = new ArrayList<Integer>();

        for (var start = 0; start <= length - SIZE; start += ResearchTemplate.CARD_SCALE)
            if (Math.abs(start + SIZE / 2 - target) >= MIN_CENTER_DISTANCE)
                options.add(start);

        return options.get(random.nextInt(options.size()));
    }

    public record Clue(int x, int y, int tick) {
        public Vec2 center() {
            return new Vec2(x + SIZE / 2F, y + SIZE / 2F);
        }
    }
}
