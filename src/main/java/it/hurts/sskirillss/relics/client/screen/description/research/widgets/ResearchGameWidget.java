package it.hurts.sskirillss.relics.client.screen.description.research.widgets;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.base.IHoverableWidget;
import it.hurts.sskirillss.relics.client.screen.description.general.widgets.base.AbstractDescriptionWidget;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.ResearchTranslations;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public class ResearchGameWidget extends AbstractDescriptionWidget implements IHoverableWidget {
    private final AbilityResearchScreen screen;
    private final int step;
    private final ResourceLocation arrow;
    private final ResourceLocation outline;
    private final ResourceLocation game;

    public ResearchGameWidget(int x, int y, AbilityResearchScreen screen, int step, ResourceLocation game) {
        super(x, y, 9, 22);

        this.screen = screen;
        this.step = step;
        this.game = game;

        var path = "textures/gui/description/research/game_arrow_" + (step > 0 ? "right" : "left");

        this.arrow = ResourceLocation.fromNamespaceAndPath(Relics.MODID, path + ".png");
        this.outline = ResourceLocation.fromNamespaceAndPath(Relics.MODID, path + "_outline.png");
    }

    @Override
    public void onPress() {
        screen.requestGameChange(step);
    }

    @Override
    public void onHovered(GuiGraphics graphics, int mouseX, int mouseY) {
        var label = DescriptionUtils.tooltipLabel(ResearchTranslations.sharedKey(step < 0 ? "change_game.previous" : "change_game.next"));
        var title = Component.translatableWithFallback(ResearchTranslations.gamePrefix(game) + ".title", game.getPath());

        DescriptionUtils.drawActionTooltip(graphics, minecraft.font, List.of(label.append(title)), getX() + width + 1, mouseY);
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.blit(arrow, getX(), getY(), 0, 0, width, height, width, height);

        if (isHovered())
            guiGraphics.blit(outline, getX(), getY(), 0, 0, width, height, width, height);
    }
}
