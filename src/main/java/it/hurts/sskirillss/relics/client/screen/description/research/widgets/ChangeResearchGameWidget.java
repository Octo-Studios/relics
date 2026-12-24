package it.hurts.sskirillss.relics.client.screen.description.research.widgets;

import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.ResearchTranslations;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

public class ChangeResearchGameWidget extends ResearchActionWidget {
    private final long remaining;
    private final int cost;

    public ChangeResearchGameWidget(int x, int y, AbilityResearchScreen screen, long remaining) {
        super(x, y, screen);

        this.remaining = remaining;

        cost = screen.getResearch().getGameChangePlayerExperienceCost();
    }

    @Override
    public boolean isLocked() {
        return remaining == 0 || EntityUtils.getPlayerTotalExperience(minecraft.player) < cost;
    }

    @Override
    public void onPress() {
        if (!isLocked())
            screen.requestGameChange(0);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);

        graphics.blit(remaining == 0 ? DescriptionTextures.CHANGE_GAME_BROKEN : DescriptionTextures.CHANGE_GAME, getX() + 2, getY() + 1, 0, 0, 18, 20, 18, 20);
    }

    @Override
    protected List<MutableComponent> buildDescription() {
        var entries = new ArrayList<MutableComponent>();

        entries.add(Component.translatable(ResearchTranslations.sharedKey("change_game.title")).withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE));
        entries.add(Component.literal(" "));
        entries.add(Component.translatable(ResearchTranslations.sharedKey(remaining == 0 ? "change_game.exhausted" : "change_game.description")));
        entries.add(Component.translatable(ResearchTranslations.sharedKey("change_game.history")));

        if (remaining > 0) {
            entries.add(Component.literal(" "));
            entries.add(Component.translatable(ResearchTranslations.sharedKey("change_game.remaining"), remaining));

            addExperienceCost(entries, ResearchTranslations.sharedKey("change_game.cost"), cost);
        }

        return entries;
    }
}
