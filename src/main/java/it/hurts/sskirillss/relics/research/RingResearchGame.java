package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import it.hurts.sskirillss.relics.api.research.ResearchGameContext;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.world.phys.Vec2;

import java.util.ArrayList;
import java.util.List;

public class RingResearchGame implements ResearchGame {
    public static List<Vec2> getRings(ResearchData research, RingBoard board) {
        var saved = research.getGameProgress();
        var count = board.stars().size();

        if (saved.isEmpty() || saved.getFirst() != count)
            return board.initial();

        var rings = new ArrayList<Vec2>(count);

        for (var i = 0; i < count; i++)
            rings.add(new Vec2(saved.get(1 + i * 2), saved.get(2 + i * 2)));

        return rings;
    }

    public static int getHint(ResearchData research) {
        var hints = research.getGameState().hints();

        return hints.isEmpty() ? -1 : hints.getFirst();
    }

    @Override
    public List<Integer> getAvailableHints(ResearchData research) {
        var board = RingBoard.get(research.getTemplate());
        var rings = getRings(research, board);
        var active = getHint(research);

        if (active >= 0)
            rings = board.applyHint(rings, active);

        var hints = new ArrayList<Integer>();

        for (var hint = board.suggest(rings); hint >= 0; hint = board.suggest(rings)) {
            hints.add(hint);
            rings = board.applyHint(rings, hint);
        }

        return hints;
    }

    @Override
    public boolean isHintActive(ResearchData research) {
        return getHint(research) >= 0;
    }

    @Override
    public boolean isAvailable(ResearchGameContext context) {
        return RingBoard.isAvailable(context.template());
    }

    @Override
    public boolean prepare(ResearchGameContext context) {
        return RingBoard.get(context.template()) != null;
    }

    @Override
    public void handleAction(ResearchData research, List<Integer> input) {
        if (input.size() != 3)
            return;

        var board = RingBoard.get(research.getTemplate());
        var rings = getRings(research, board);
        var index = input.getFirst();
        var x = input.get(1);
        var y = input.getLast();

        if (index < 0 || index >= rings.size() || x < 0 || x >= ResearchTemplate.CARD_WIDTH * ResearchTemplate.CARD_SCALE
                || y < 0 || y >= ResearchTemplate.CARD_HEIGHT * ResearchTemplate.CARD_SCALE)
            return;

        var move = board.place(rings, index, new Vec2(x, y));

        if (move.blocked() || rings.get(index).equals(move.rings().get(index)))
            return;

        if (board.solved(move.rings())) {
            research.revealStars();

            return;
        }

        var progress = new ArrayList<Integer>(1 + rings.size() * 2);

        progress.add(rings.size());

        for (var ring : move.rings()) {
            progress.add((int) ring.x);
            progress.add((int) ring.y);
        }

        var hint = board.updateHint(move.rings(), getHint(research), research.getGameState().guided());

        research.setGameProgress(progress, hint < 0 ? List.of() : List.of(hint));
    }

    @Override
    public double getProgress(ResearchData research) {
        if (research.getGameProgress().isEmpty())
            return 0D;

        var board = RingBoard.get(research.getTemplate());

        return Math.max(0D, 1D - (double) board.remaining(getRings(research, board)) / board.remaining(board.initial()));
    }
}
