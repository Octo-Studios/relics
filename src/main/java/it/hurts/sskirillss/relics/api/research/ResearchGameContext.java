package it.hurts.sskirillss.relics.api.research;

import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record ResearchGameContext(ResourceLocation gameId, ResourceLocation relicId, String ability, ResearchTemplate template, List<Integer> progress) {
    public ResearchGameContext {
        progress = List.copyOf(progress);
    }
}
