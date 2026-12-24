package it.hurts.sskirillss.relics.api.research;

import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import net.minecraft.sounds.SoundEvent;

import javax.annotation.Nullable;
import java.util.List;

public interface ResearchGame {
    int DEFAULT_HINT_COST = 50;

    void handleAction(ResearchData research, List<Integer> input);

    @Nullable
    default SoundEvent getActionSound(ResearchData research, List<Integer> previousProgress) {
        return null;
    }

    default boolean isAvailable(ResearchGameContext context) {
        return true;
    }

    default boolean prepare(ResearchGameContext context) {
        return true;
    }

    default double getProgress(ResearchData research) {
        return 0D;
    }

    default List<Integer> getAvailableHints(ResearchData research) {
        return List.of();
    }

    default boolean isHintActive(ResearchData research) {
        return false;
    }

    default int getHintCost() {
        return DEFAULT_HINT_COST;
    }
}
