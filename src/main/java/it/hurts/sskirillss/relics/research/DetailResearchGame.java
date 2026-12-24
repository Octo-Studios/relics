package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;

import java.util.List;

public class DetailResearchGame extends SequentialResearchGame {
    public static final int SAMPLE_SIZE = 6;

    @Override
    public void handleAction(ResearchData research, List<Integer> input) {
        var remaining = getRemaining(research);

        if (remaining.isEmpty())
            return;

        var guess = ScanSample.fromInput(input, remaining.getFirst(), SAMPLE_SIZE);

        if (guess != null && guess.equals(ScanSample.get(research, guess.star(), SAMPLE_SIZE)))
            revealStar(research, remaining);
    }
}
