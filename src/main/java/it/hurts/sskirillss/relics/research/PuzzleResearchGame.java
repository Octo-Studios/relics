package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.StarData;
import net.minecraft.sounds.SoundEvent;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class PuzzleResearchGame implements ResearchGame {
    public static final List<Integer> SOLVED = List.of(0, 1, 2, 3, 4, 5);
    public static final int TILE_COUNT = SOLVED.size();
    public static final int TILE_WIDTH = ResearchTemplate.CARD_WIDTH / 2;
    private static final int MIN_START_MOVES = 5;
    private static final int MAX_START_MOVES = 6;
    private static final List<List<Integer>> STARTS = new ArrayList<>();
    private static final Map<List<Integer>, Integer> DISTANCES = new HashMap<>();

    static {
        var queue = new ArrayDeque<List<Integer>>();

        DISTANCES.put(SOLVED, 0);
        queue.add(SOLVED);

        while (!queue.isEmpty()) {
            var order = queue.remove();
            var distance = DISTANCES.get(order);

            if (distance >= MIN_START_MOVES && distance <= MAX_START_MOVES && countPlaced(order) == 0)
                STARTS.add(List.copyOf(order));

            for (var first = 0; first < TILE_COUNT; first++) {
                for (var second = first + 1; second < TILE_COUNT; second++) {
                    if (!areAdjacent(first, second))
                        continue;

                    var next = new ArrayList<>(order);

                    Collections.swap(next, first, second);

                    if (DISTANCES.putIfAbsent(next, distance + 1) == null)
                        queue.add(next);
                }
            }
        }
    }

    public static int rowTop(int row) {
        return Math.round(row * ResearchTemplate.CARD_HEIGHT / 3F);
    }

    public static boolean areAdjacent(int first, int second) {
        return first >= 0 && first < TILE_COUNT && second >= 0 && second < TILE_COUNT
                && Math.abs(first % 2 - second % 2) + Math.abs(first / 2 - second / 2) == 1;
    }

    private static int requiredTiles(StarData star) {
        var mask = 0;

        for (var i = 0; i < TILE_COUNT; i++) {
            var x = i % 2 * TILE_WIDTH;
            var row = i / 2;

            if (star.getX() >= x && star.getX() <= x + TILE_WIDTH
                    && star.getY() >= rowTop(row) && star.getY() <= rowTop(row + 1))
                mask |= 1 << i;
        }

        return mask;
    }

    private static int placedTiles(List<Integer> order) {
        var mask = 0;

        for (var i = 0; i < order.size(); i++)
            if (order.get(i) == i)
                mask |= 1 << i;

        return mask;
    }

    public static boolean isRevealed(StarData star, List<Integer> order) {
        var required = requiredTiles(star);

        return (placedTiles(order) & required) == required;
    }

    public static int countPlaced(List<Integer> order) {
        return Integer.bitCount(placedTiles(order));
    }

    public static List<Integer> getOrder(ResearchData research) {
        if (research.isResearched() || research.getComponent().isStarsFound())
            return SOLVED;

        var saved = research.getGameProgress();

        return saved.isEmpty() ? STARTS.get(new Random(research.getGameSeed()).nextInt(STARTS.size())) : saved;
    }

    public static int getHint(ResearchData research) {
        var hints = research.getGameState().hints();

        return hints.isEmpty() ? -1 : hints.getFirst();
    }

    @Override
    public void handleAction(ResearchData research, List<Integer> input) {
        if (input.size() != 2)
            return;

        var first = input.getFirst();
        var second = input.getLast();

        if (!areAdjacent(first, second))
            return;

        var order = new ArrayList<>(getOrder(research));

        Collections.swap(order, first, second);

        if (order.equals(SOLVED)) {
            research.revealStars();

            return;
        }

        var state = research.getGameState();
        var hints = state.hints().size();

        if (state.guided())
            hints = DISTANCES.get(order);
        else if (hints > 0 && state.hints().getFirst() == Math.min(first, second) * TILE_COUNT + Math.max(first, second))
            hints = 0;

        research.setGameProgress(order, getHints(research.getTemplate(), order, hints));
    }

    @Override
    @Nullable
    public SoundEvent getActionSound(ResearchData research, List<Integer> previousProgress) {
        var order = getOrder(research);

        for (var star : research.getTemplate().getStars().values())
            if (isRevealed(star, order) && !isRevealed(star, previousProgress))
                return RelicsSounds.CONNECT_STARS.get();

        return null;
    }

    @Override
    public double getProgress(ResearchData research) {
        return (double) countPlaced(getOrder(research)) / TILE_COUNT;
    }

    @Override
    public List<Integer> getAvailableHints(ResearchData research) {
        var order = getOrder(research);
        var moves = getHints(research.getTemplate(), order, DISTANCES.get(order));

        return moves.subList(research.getGameState().hints().size(), moves.size());
    }

    @Override
    public boolean isHintActive(ResearchData research) {
        return !research.getGameState().hints().isEmpty();
    }

    private static List<Integer> getHints(ResearchTemplate pattern, List<Integer> order, int count) {
        if (count == 0)
            return List.of();

        var current = new ArrayList<>(order);
        var moves = new ArrayList<Integer>(count);

        while (moves.size() < count) {
            var move = nextMove(pattern, current);

            moves.add(move);
            Collections.swap(current, move / TILE_COUNT, move % TILE_COUNT);
        }

        return moves;
    }

    private static int nextMove(ResearchTemplate pattern, List<Integer> order) {
        var distance = DISTANCES.get(order);
        var placed = placedTiles(order);
        var best = -1;
        var keepsTiles = false;
        var mostStars = -1;
        var mostTiles = -1;

        for (var first = 0; first < TILE_COUNT; first++) {
            for (var second = first + 1; second < TILE_COUNT; second++) {
                if (!areAdjacent(first, second))
                    continue;

                Collections.swap(order, first, second);

                var closer = DISTANCES.get(order) < distance;
                var next = placedTiles(order);

                Collections.swap(order, first, second);

                var keeps = (placed & next) == placed;

                if (!closer || keepsTiles && !keeps)
                    continue;

                var stars = 0;
                var tiles = Integer.bitCount(next);

                for (var star : pattern.getStars().values()) {
                    var required = requiredTiles(star);

                    if ((next & required) == required)
                        stars++;
                }

                if (keeps == keepsTiles && (stars < mostStars || stars == mostStars && tiles <= mostTiles))
                    continue;

                best = first * TILE_COUNT + second;
                keepsTiles = keeps;
                mostStars = stars;
                mostTiles = tiles;
            }
        }

        return best;
    }
}
