package it.hurts.sskirillss.relics.client.screen.description.research.widgets;

import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.client.screen.description.relic.widgets.BookmarkWidget;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.ResearchTranslations;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

public class ResearchTabWidget extends BookmarkWidget {
    private final boolean instructions;

    public ResearchTabWidget(AbilityResearchScreen screen, int x, int y, boolean instructions) {
        super(x, y, screen);

        this.instructions = instructions;
    }

    @Override
    public void onPress() {
        if (!isLocked())
            ((AbilityResearchScreen) getScreen()).setShowingInstructions(instructions);
    }

    @Override
    public boolean isLocked() {
        return ((AbilityResearchScreen) getScreen()).isShowingInstructions() == instructions;
    }

    @Override
    public String getId() {
        return instructions ? "ability_description" : "research_goal";
    }

    @Override
    public String getKey() {
        return ResearchTranslations.sharedKey(instructions ? "tab.instructions" : "tab.goal");
    }

    @Override
    public void onHovered(GuiGraphics graphics, int mouseX, int mouseY) {
        var title = Component.translatable(getKey()).withStyle(ChatFormatting.BOLD);

        DescriptionUtils.drawActionTooltip(graphics, minecraft.font, List.of(title), getX() + width + 1, mouseY);
    }
}
