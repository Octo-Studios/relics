package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import net.minecraft.sounds.SoundEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public abstract class SequentialResearchGame implements ResearchGame {
    public static List<Integer> getRemaining(ResearchData research) {
        if (research.isResearched() || research.getComponent().isStarsFound())
            return List.of();

        var order = research.getStarOrder();

        order.removeAll(research.getGameProgress());

        return order;
    }

    protected void revealStar(ResearchData research, List<Integer> remaining) {
        if (remaining.size() == 1) {
            research.revealStars();

            return;
        }

        var progress = new ArrayList<>(research.getGameProgress());

        progress.add(remaining.getFirst());

        research.setGameProgress(progress);
    }

    @Override
    @Nullable
    public SoundEvent getActionSound(ResearchData research, List<Integer> previousProgress) {
        return research.getComponent().isStarsFound() || research.getGameProgress().size() > previousProgress.size()
                ? RelicsSounds.CONNECT_STARS.get() : null;
    }

    @Override
    public double getProgress(ResearchData research) {
        var stars = research.getTemplate().getStars();
        var found = research.getGameProgress();

        return (double) stars.keySet().stream().filter(found::contains).count() / stars.size();
    }

    @Override
    public List<Integer> getAvailableHints(ResearchData research) {
        var remaining = getRemaining(research);

        if (!remaining.isEmpty())
            remaining.removeAll(research.getGameState().hints());

        return remaining;
    }

    @Override
    public boolean isHintActive(ResearchData research) {
        var remaining = getRemaining(research);

        return !remaining.isEmpty() && research.getGameState().hints().contains(remaining.getFirst());
    }
}
