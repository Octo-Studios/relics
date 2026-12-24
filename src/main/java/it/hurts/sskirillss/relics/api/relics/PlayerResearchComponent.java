package it.hurts.sskirillss.relics.api.relics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

@Getter
@Builder(toBuilder = true)
@EqualsAndHashCode
public class PlayerResearchComponent {
    private final Map<String, ResearchComponent> research;

    public PlayerResearchComponent(Map<String, ResearchComponent> research) {
        this.research = new HashMap<>(research);
    }

    public void setResearch(String key, ResearchComponent component) {
        if (component.equals(ResearchComponent.EMPTY))
            research.remove(key);
        else
            research.put(key, component);
    }

    public static final Codec<PlayerResearchComponent> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.unboundedMap(Codec.STRING, ResearchComponent.CODEC)
                            .optionalFieldOf("research", Map.of())
                            .forGetter(PlayerResearchComponent::getResearch)
            ).apply(instance, PlayerResearchComponent::new)
    );
}
