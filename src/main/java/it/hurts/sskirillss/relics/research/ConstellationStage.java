package it.hurts.sskirillss.relics.research;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConstellationStage implements ResearchGame {
    public static final ConstellationStage INSTANCE = new ConstellationStage();
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "gesture");

    private ConstellationStage() {
    }

    @Override
    public void handleAction(ResearchData research, List<Integer> stars) {
        if (stars.size() != 2)
            return;

        var pattern = research.getTemplate().getLinks();
        var from = Math.min(stars.getFirst(), stars.getLast());
        var to = Math.max(stars.getFirst(), stars.getLast());

        if (!ResearchData.hasLink(pattern, from, to))
            return;

        var links = research.getCorrectLinks();

        if (ResearchData.hasLink(links, from, to))
            return;

        links.put(from, to);

        if (links.size() == pattern.size())
            research.complete();
        else
            research.setLinks(links);
    }

    @Override
    public double getProgress(ResearchData research) {
        var schema = research.getTemplate().getLinks();

        return schema.isEmpty() ? 0D : (double) research.getCorrectLinks().size() / schema.size();
    }

    @Override
    public List<Integer> getAvailableHints(ResearchData research) {
        var links = research.getLinks();
        var remaining = new LinkedHashMap<Integer, Integer>();

        for (var entry : research.getTemplate().getLinks().entries()) {
            var from = entry.getKey();
            var to = entry.getValue();

            if (ResearchData.hasLink(links, from, to))
                continue;

            remaining.merge(from, 1, Integer::sum);
            remaining.merge(to, 1, Integer::sum);
        }

        remaining.keySet().removeAll(research.getGameState().hints());

        return remaining.entrySet().stream()
                .sorted(Map.Entry.<Integer, Integer>comparingByValue().reversed())
                .map(Map.Entry::getKey)
                .toList();
    }
}
