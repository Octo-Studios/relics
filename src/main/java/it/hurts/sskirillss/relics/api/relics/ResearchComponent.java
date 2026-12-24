package it.hurts.sskirillss.relics.api.relics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.hurts.sskirillss.relics.api.research.ResearchGameState;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

@Getter
@AllArgsConstructor
@Builder(toBuilder = true)
@EqualsAndHashCode
public class ResearchComponent {
    private final Map<String, List<Integer>> links;
    private final boolean researched;
    private final boolean lockOpen;
    @Builder.Default
    private final Map<ResourceLocation, ResearchGameState> games = Map.of();
    private final boolean starsFound;
    @Builder.Default
    private final List<ResourceLocation> gameHistory = List.of();
    private final int gameIndex;
    private final long layoutId;

    public ResearchGameState getGameState(ResourceLocation game) {
        return games.getOrDefault(game, ResearchGameState.EMPTY);
    }

    public static final ResearchComponent EMPTY = ResearchComponent.builder().links(Map.of()).build();

    public static final Codec<ResearchComponent> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.unboundedMap(Codec.STRING, Codec.list(Codec.INT))
                            .optionalFieldOf("links", Map.of())
                            .forGetter(ResearchComponent::getLinks),
                    Codec.BOOL
                            .optionalFieldOf("researched", false)
                            .forGetter(ResearchComponent::isResearched),
                    Codec.BOOL.optionalFieldOf("lock_open", false).forGetter(ResearchComponent::isLockOpen),
                    Codec.unboundedMap(ResourceLocation.CODEC, ResearchGameState.CODEC).optionalFieldOf("games", Map.of()).forGetter(ResearchComponent::getGames),
                    Codec.BOOL.optionalFieldOf("stars_found", false).forGetter(ResearchComponent::isStarsFound),
                    ResourceLocation.CODEC.listOf().optionalFieldOf("game_history", List.of()).forGetter(ResearchComponent::getGameHistory),
                    Codec.INT.optionalFieldOf("game_index", 0).forGetter(ResearchComponent::getGameIndex),
                    Codec.LONG.optionalFieldOf("layout_id", 0L).forGetter(ResearchComponent::getLayoutId)
            ).apply(instance, ResearchComponent::new)
    );
}
