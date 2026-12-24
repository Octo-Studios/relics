package it.hurts.sskirillss.relics.client.screen.description.relic.widgets;

import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.client.screen.description.base.DescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.misc.TextJustificator;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import it.hurts.sskirillss.relics.utils.data.GUIScissors;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.List;

public class RelicDescriptionContainerWidget extends DescriptionContainerWidget {
    public RelicDescriptionContainerWidget(DescriptionScreen screen) {
        super(screen);
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var player = this.minecraft.player;
        var stack = this.getScreen().getStack();

        if (stack == null || !(stack.getItem() instanceof IRelicItem relic) || player == null)
            return;

        var poseStack = guiGraphics.pose();

        GUIScissors.begin(this.getX(), this.getY(), this.getWidth(), this.getHeight() + 1);

        poseStack.pushPose();

        poseStack.scale(0.5F, 0.5F, 0.5F);

        var lineOffset = this.minecraft.font.lineHeight + 1;
        var lines = getLines();

        var scroll = getScrollbar();

        if (scroll != null) {
            var offset = scroll.getScrollPosition(RenderUtils.getPartialTick(false));

            poseStack.translate(0, -(offset * ((lines.size() - DescriptionContainerWidget.MAX_LINES) * (lineOffset))), 0);
        }

        TextJustificator.renderJustifiedDescriptionWithStatBoxes(guiGraphics, (getX() + 7) * 2, getY() * 2, minecraft.font, lines);

        poseStack.popPose();

        GUIScissors.end();
    }

    @Override
    public int getContentHeight() {
        return (int) (getLines().size() * (this.minecraft.font.lineHeight + 1) / 2F);
    }

    private List<TextJustificator.LayoutLine> getLines() {
        var item = BuiltInRegistries.ITEM.getKey(getScreen().getStack().getItem()).getPath();

        return TextJustificator.justifyStyledText(minecraft.font, Component.translatable("relics.description." + item + ".description"), 320);
    }
}
