package it.hurts.sskirillss.relics.client.screen.description.research;

import it.hurts.sskirillss.relics.research.ConstellationStage;
import net.minecraft.resources.ResourceLocation;

public class ResearchTranslations {
    private static final String ROOT = "relics.description.ability.research.";

    public static String gamePrefix(ResourceLocation game) {
        return game.equals(ConstellationStage.ID) ? ROOT + "constellation" : game.getNamespace() + ".description.ability.research." + game.getPath();
    }

    public static String gameKey(String prefix, String path) {
        return prefix + "." + path;
    }

    public static String sharedKey(String path) {
        return ROOT + path;
    }
}
