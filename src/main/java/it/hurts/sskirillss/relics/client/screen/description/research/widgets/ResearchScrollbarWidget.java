package it.hurts.sskirillss.relics.client.screen.description.research.widgets;

import it.hurts.sskirillss.relics.client.screen.description.general.widgets.base.AbstractScrollbarWidget;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

public class ResearchScrollbarWidget extends AbstractScrollbarWidget {
    private int limit;
    private double dragOffset;

    public ResearchScrollbarWidget(int x, int y) {
        super(x - 1, y, 0);

        visible = false;
    }

    public void setLimit(int overflow) {
        limit = Math.max(0, overflow);
        visible = limit > 0;

        if (!visible)
            prevScrollPosition = scrollPosition = scrollVelocity = 0D;
    }

    public double getOffset(float partialTick) {
        return getScrollPosition(partialTick) * limit;
    }

    public void scroll(double amount) {
        scrollBy(amount, limit);
    }

    private double sliderTop(double position) {
        return getY() + position * (height - SLIDER_HEIGHT);
    }

    private boolean isOnSlider(double offset) {
        var padding = (sliderScaleY() - 1F) * SLIDER_HEIGHT / 2F;

        return offset >= -padding && offset < SLIDER_HEIGHT + padding;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var top = sliderTop(getScrollPosition(partialTick));

        renderSlider(graphics, getX(), top + SLIDER_HEIGHT / 2D, isHovered(), isHovered() && isOnSlider(mouseY - top));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !isMouseOver(mouseX, mouseY))
            return false;

        var position = getScrollPosition(RenderUtils.getPartialTick(false));
        dragOffset = mouseY - sliderTop(position);
        var grabbed = isOnSlider(dragOffset);

        scrollVelocity = 0D;
        prevScrollPosition = scrollPosition = position;

        if (!grabbed) {
            dragOffset = SLIDER_HEIGHT / 2D;
            onDrag(mouseX, mouseY, 0, 0);
        }

        return true;
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        scrollVelocity = 0D;
        scrollPosition = Math.clamp((mouseY - getY() - dragOffset) / (height - SLIDER_HEIGHT), 0D, 1D);
    }
}
