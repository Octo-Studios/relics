package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.api.research.ResearchGameContext;
import it.hurts.sskirillss.relics.handlers.CacheHandler;
import it.hurts.sskirillss.relics.items.relics.base.data.research.StarData;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class ShardResearchGame extends SequentialResearchGame {
    private static final Map<PlanKey, List<Round>> PLANS = CacheHandler.createTemplateCache();

    private record PlanKey(long layoutId, long seed, List<Integer> progress) {
    }

    public record Round(List<Integer> stars) {
        public int id() {
            return stars.getLast();
        }

        public int hintId() {
            return stars.getFirst();
        }
    }

    @Override
    public boolean isAvailable(ResearchGameContext context) {
        return context.template().getStars().size() >= 2;
    }

    public static List<Round> rounds(ResearchData research) {
        var component = research.getComponent();

        if (component.isStarsFound() || component.isResearched())
            return List.of();

        var template = research.getTemplate();
        var key = new PlanKey(template.getLayoutId(), research.getGameSeed(), research.getGameProgress());

        return PLANS.computeIfAbsent(key, plan -> planRounds(research.getStarOrder(), template.getStars(), plan));
    }

    private static List<Round> planRounds(List<Integer> remaining, Map<Integer, StarData> stars, PlanKey plan) {
        remaining.removeAll(plan.progress());

        if (remaining.size() == 1) {
            var end = remaining.getFirst();
            var start = plan.progress().stream()
                    .max(Comparator.comparingInt(index -> distance(stars.get(index), stars.get(end))))
                    .orElseThrow();

            return List.of(new Round(List.of(start, end)));
        }

        var rounds = new ArrayList<Round>();

        while (!remaining.isEmpty()) {
            if (remaining.size() == 5) {
                var pair = lastPair(remaining, stars, plan.seed());

                rounds.add(pair);
                remaining.removeAll(pair.stars());
            } else
                rounds.add(takeRound(remaining, stars));
        }

        return List.copyOf(rounds);
    }

    private static Round takeRound(List<Integer> remaining, Map<Integer, StarData> stars) {
        var via = remaining.size() == 3 ? remaining.stream()
                .min(Comparator.comparingInt(index -> remaining.stream()
                        .mapToInt(other -> distance(stars.get(index), stars.get(other))).sum()))
                .orElseThrow() : null;

        if (via != null)
            remaining.remove(via);

        var start = takeStar(remaining, stars, null);
        var end = takeStar(remaining, stars, start);

        return new Round(via == null ? List.of(start, end) : List.of(start, via, end));
    }

    private static Round lastPair(List<Integer> remaining, Map<Integer, StarData> stars, long seed) {
        var triple = new ArrayList<>(remaining);
        var pair = takeRound(triple, stars);
        var best = deviation(remaining, stars, pair, seed);

        if (best <= ShardGrid.STEP_TOLERANCE)
            return pair;

        var start = pair.stars().getFirst();
        var end = pair.stars().getLast();

        for (var kept : List.of(end, start)) {
            for (var index : triple) {
                if (near(stars.get(kept), stars.get(index)))
                    continue;

                var candidate = new Round(kept.equals(end) ? List.of(index, end) : List.of(start, index));
                var deviation = deviation(remaining, stars, candidate, seed);

                if (deviation >= best)
                    continue;

                best = deviation;
                pair = candidate;

                if (best == 0)
                    return pair;
            }
        }

        return pair;
    }

    private static int deviation(List<Integer> remaining, Map<Integer, StarData> stars, Round pair, long seed) {
        var rest = new ArrayList<>(remaining);

        rest.removeAll(pair.stars());

        return Math.max(ShardGrid.deviation(stars, pair, seed), ShardGrid.deviation(stars, takeRound(rest, stars), seed));
    }

    private static int takeStar(List<Integer> remaining, Map<Integer, StarData> stars, Integer start) {
        var chosen = remaining.stream()
                .filter(index -> start == null || !near(stars.get(index), stars.get(start)))
                .max(Comparator.comparingLong(index -> remaining.stream()
                        .filter(other -> near(stars.get(index), stars.get(other))).count()))
                .orElse(remaining.getFirst());

        remaining.remove(chosen);

        return chosen;
    }

    private static boolean near(StarData a, StarData b) {
        return Mth.square(a.getX() - b.getX()) + Mth.square(a.getY() - b.getY()) < Mth.square(ShardGrid.STEP);
    }

    private static int distance(StarData a, StarData b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY());
    }

    @Override
    public void handleAction(ResearchData research, List<Integer> input) {
        var rounds = rounds(research);

        if (rounds.isEmpty() || input.isEmpty())
            return;

        var round = rounds.getFirst();

        if (input.getFirst() != round.id() || !ShardGrid.get(research, round).accepts(input.subList(1, input.size())))
            return;

        if (rounds.size() == 1) {
            research.revealStars();

            return;
        }

        var found = new ArrayList<>(research.getGameProgress());

        found.addAll(round.stars());

        research.setGameProgress(found);
    }

    @Override
    public List<Integer> getAvailableHints(ResearchData research) {
        var hinted = research.getGameState().hints();

        return rounds(research).stream()
                .map(Round::hintId)
                .filter(id -> !hinted.contains(id))
                .toList();
    }

    @Override
    public boolean isHintActive(ResearchData research) {
        var rounds = rounds(research);

        return !rounds.isEmpty() && research.getGameState().hints().contains(rounds.getFirst().hintId());
    }
}
