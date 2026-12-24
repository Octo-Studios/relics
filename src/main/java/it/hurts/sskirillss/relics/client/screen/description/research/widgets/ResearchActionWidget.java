package it.hurts.sskirillss.relics.client.screen.description.research.widgets;

import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.client.screen.base.IHoverableWidget;
import it.hurts.sskirillss.relics.client.screen.description.general.widgets.base.AbstractDescriptionWidget;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

abstract class ResearchActionWidget extends AbstractDescriptionWidget implements IHoverableWidget {
    protected final AbilityResearchScreen screen;

    protected ResearchActionWidget(int x, int y, AbilityResearchScreen screen) {
        super(x, y, 22, 25);

        this.screen = screen;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var x = getX();
        var y = getY();

        GUIRenderer.begin(DescriptionTextures.HINT_BUTTON, graphics.pose())
                .anchor(SpriteAnchor.TOP_LEFT)
                .pos(x, y)
                .end();

        if (isHovered())
            graphics.blit(DescriptionTextures.HINT_OUTLINE, x - 1, y - 1, 0, 0, 24, 27, 24, 27);
    }

    protected abstract List<MutableComponent> buildDescription();

    protected void addExperienceCost(List<MutableComponent> entries, String key, long cost) {
        if (cost == 0)
            return;

        var hasExperience = cost <= EntityUtils.getPlayerTotalExperience(minecraft.player);
        var levels = hasExperience ? EntityUtils.calculateExperienceLevelLoss(minecraft.player, cost) : EntityUtils.getLevelFromTotalExperience(cost);

        entries.add(Component.literal(" "));
        entries.add(Component.translatable("relics.description.general.cost.title").append(":").withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE));
        entries.add(Component.literal("   ● ")
                .append(Component.translatable(key, cost, levels)
                        .withColor(hasExperience ? DescriptionUtils.POSITIVE_COLOR(true) : DescriptionUtils.NEGATIVE_COLOR(true))));
    }

    @Override
    public void onHovered(GuiGraphics graphics, int mouseX, int mouseY) {
        if (screen.stack.getItem() instanceof IRelicItem)
            DescriptionUtils.drawActionTooltip(graphics, minecraft.font, buildDescription(), getX() + width + 1, mouseY);
    }
}
