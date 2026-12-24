package it.hurts.sskirillss.relics.init;

import it.hurts.sskirillss.relics.api.research.ResearchGame;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.GestureResearchScreen;
import it.hurts.sskirillss.relics.research.ConstellationStage;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

public class RelicsResearchScreens {
    private static final Map<ResourceLocation, BiFunction<AbilityDescriptionScreen, String, ? extends AbilityResearchScreen>> SCREENS = new ConcurrentHashMap<>();

    public static void register(ResearchGame game, BiFunction<AbilityDescriptionScreen, String, ? extends AbilityResearchScreen> factory) {
        var id = RelicsRegistries.RESEARCH_GAME_REGISTRY.getKey(game);

        if (id == null)
            throw new IllegalArgumentException("Unregistered research game " + game);

        if (SCREENS.putIfAbsent(id, factory) != null)
            throw new IllegalStateException("Duplicate research screen for " + id);
    }

    public static void validate() {
        var games = RelicsRegistries.RESEARCH_GAME_REGISTRY.keySet();

        var missing = games.stream().filter(id -> !SCREENS.containsKey(id)).sorted().toList();

        if (!missing.isEmpty())
            throw new IllegalStateException("Missing research screens for " + missing);
    }

    public static AbilityResearchScreen create(ResourceLocation id, AbilityDescriptionScreen screen, String ability) {
        if (id.equals(ConstellationStage.ID))
            return new GestureResearchScreen(screen, ability);

        return SCREENS.get(id).apply(screen, ability);
    }
}
