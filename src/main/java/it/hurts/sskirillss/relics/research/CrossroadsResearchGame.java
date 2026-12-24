package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

public class CrossroadsResearchGame extends SequentialResearchGame {
    public static final int TOLERANCE = 11;

    private static List<Integer> getGroup(ResearchData research, List<Integer> remaining) {
        var stars = research.getTemplate().getStars();
        var target = stars.get(remaining.getFirst()).getPos();

        return remaining.stream()
                .filter(index -> stars.get(index).getPos().distanceToSqr(target) <= Mth.square(16F / ResearchTemplate.CARD_SCALE))
                .limit(3)
                .toList();
    }

    @Override
    public void handleAction(ResearchData research, List<Integer> input) {
        var remaining = getRemaining(research);

        if (remaining.isEmpty() || input.size() != 3 || !remaining.getFirst().equals(input.getFirst()))
            return;

        var x = input.get(1);
        var y = input.getLast();

        if (x < 0 || x >= ResearchTemplate.CARD_WIDTH * ResearchTemplate.CARD_SCALE
                || y < 0 || y >= ResearchTemplate.CARD_HEIGHT * ResearchTemplate.CARD_SCALE)
            return;

        var stars = research.getTemplate().getStars();
        var target = stars.get(remaining.getFirst()).getPos().scale(ResearchTemplate.CARD_SCALE);

        if (Math.abs(x - target.x) > TOLERANCE || Math.abs(y - target.y) > TOLERANCE)
            return;

        var found = new ArrayList<>(research.getGameProgress());

        found.addAll(getGroup(research, remaining));

        if (found.size() == stars.size())
            research.revealStars();
        else
            research.setGameProgress(found);
    }

    @Override
    public List<Integer> getAvailableHints(ResearchData research) {
        var remaining = getRemaining(research);
        var hints = new ArrayList<Integer>();

        while (!remaining.isEmpty()) {
            hints.add(remaining.getFirst());
            remaining.removeAll(getGroup(research, remaining));
        }

        hints.removeAll(research.getGameState().hints());

        return hints;
    }
}
