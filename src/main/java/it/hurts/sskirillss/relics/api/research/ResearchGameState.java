package it.hurts.sskirillss.relics.api.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

public record ResearchGameState(List<Integer> progress, List<Integer> hints, boolean guided) {
    public static final ResearchGameState EMPTY = new ResearchGameState(List.of(), List.of(), false);
    public static final Codec<ResearchGameState> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.listOf().optionalFieldOf("progress", List.of()).forGetter(ResearchGameState::progress),
                    Codec.INT.listOf().optionalFieldOf("hints", List.of()).forGetter(ResearchGameState::hints),
                    Codec.BOOL.optionalFieldOf("guided", false).forGetter(ResearchGameState::guided)
            ).apply(instance, ResearchGameState::new)
    );

    public ResearchGameState {
        progress = List.copyOf(progress);
        hints = List.copyOf(hints);
    }
}
