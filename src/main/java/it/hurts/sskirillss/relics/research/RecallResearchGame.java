package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class RecallResearchGame implements ResearchGame {
    public static final int SAMPLE_SIZE = 10;
    private static final int TOLERANCE = 3;

    public enum Stage {
        STUDY, QUESTION, MISSED
    }

    public record Round(Stage stage, Integer target, List<Integer> found, ScanSample miss) {
        private void save(ResearchData research) {
            var progress = new ArrayList<Integer>();

            progress.add(stage.ordinal());
            progress.add(target);

            if (miss != null) {
                progress.add(-1);
                progress.add(miss.x());
                progress.add(miss.y());
            }

            progress.addAll(found);

            research.setGameProgress(progress);
        }
    }

    public static Round getRound(ResearchData research) {
        var progress = research.getGameProgress();

        if (progress.isEmpty())
            return new Round(Stage.STUDY, null, List.of(), null);

        var stage = Stage.values()[progress.getFirst()];
        var target = progress.get(1);
        var miss = stage == Stage.MISSED && progress.size() > 2 && progress.get(2) == -1
                ? new ScanSample(target, progress.get(3), progress.get(4), SAMPLE_SIZE) : null;

        return new Round(stage, target, progress.subList(miss == null ? 2 : 5, progress.size()), miss);
    }

    @Override
    public void handleAction(ResearchData research, List<Integer> input) {
        var round = getRound(research);

        if (round.stage() != Stage.QUESTION) {
            if (input.isEmpty())
                ask(research, round.found(), round.target());

            return;
        }

        var guess = ScanSample.fromInput(input, round.target(), SAMPLE_SIZE);

        if (guess == null)
            return;

        var sample = ScanSample.get(research, round.target(), SAMPLE_SIZE);

        if (!sample.matches(guess, TOLERANCE)) {
            new Round(Stage.MISSED, round.target(), round.found(), guess).save(research);

            return;
        }

        var found = new ArrayList<>(round.found());

        revealSample(research, sample, found);

        if (found.size() == research.getTemplate().getStars().size())
            research.revealStars();
        else
            ask(research, found, null);
    }

    private void revealSample(ResearchData research, ScanSample sample, List<Integer> found) {
        var stars = research.getTemplate().getStars();
        var target = stars.get(sample.star()).getPos();
        var center = sample.center();

        found.add(sample.star());

        stars.values().stream()
                .filter(star -> !found.contains(star.getIndex()))
                .filter(star -> star.getPos().distanceToSqr(center) <= Mth.square(SAMPLE_SIZE / 2F - 1F))
                .sorted(Comparator.comparingDouble(star -> star.getPos().distanceToSqr(target)))
                .limit(2)
                .forEach(star -> found.add(star.getIndex()));
    }

    private void ask(ResearchData research, List<Integer> found, Integer previous) {
        if (research.getGameState().guided()) {
            var target = previous != null ? previous : research.getStarOrder().stream().filter(id -> !found.contains(id)).findFirst().orElseThrow();

            new Round(Stage.QUESTION, target, found, null).save(research);

            return;
        }

        var remaining = new ArrayList<>(research.getTemplate().getStars().keySet());

        remaining.removeAll(found);

        if (remaining.size() > 1)
            remaining.remove(previous);

        var target = remaining.get(ThreadLocalRandom.current().nextInt(remaining.size()));

        new Round(Stage.QUESTION, target, found, null).save(research);
    }

    @Override
    public List<Integer> getAvailableHints(ResearchData research) {
        var round = getRound(research);

        if (round.stage() != Stage.QUESTION)
            return List.of();

        var found = new ArrayList<>(round.found());
        var hints = new ArrayList<Integer>();
        var order = research.getStarOrder();

        order.addFirst(round.target());

        for (var target : order) {
            if (found.contains(target))
                continue;

            hints.add(target);
            revealSample(research, ScanSample.get(research, target, SAMPLE_SIZE), found);
        }

        hints.removeAll(research.getGameState().hints());

        return hints;
    }

    @Override
    public boolean isHintActive(ResearchData research) {
        var round = getRound(research);

        return round.stage() == Stage.QUESTION && research.getGameState().hints().contains(round.target());
    }

    @Override
    public double getProgress(ResearchData research) {
        return (double) getRound(research).found().size() / research.getTemplate().getStars().size();
    }
}
