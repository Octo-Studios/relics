package it.hurts.sskirillss.relics.client.screen.description.general.widgets;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.base.IScrollableWidget;
import it.hurts.sskirillss.relics.client.screen.description.general.widgets.base.AbstractScrollbarWidget;
import it.hurts.sskirillss.relics.client.screen.description.relic.widgets.DescriptionContainerWidget;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class ScrollbarWidget extends AbstractScrollbarWidget {
    private final IScrollableWidget container;

    private boolean dragging = false;
    private double dragOffsetY = 0.0;

    private static final int SLIDER_OFFSET_X = -1;
    private static final int TOP_TRACK_HEIGHT = 57;
    private static final int TOP_SLIDER_OFFSET_Y = 6;
    private static final int TOP_BAR_OFFSET_Y = -20;

    private final ResourceLocation texture;
    private final int trackHeight;
    private final int sliderOffsetY;
    private final int textureOffsetY;
    private final boolean useContainerHeight;

    public ScrollbarWidget(int x, int y, IScrollableWidget container) {
        this(x, y, container, ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/top_scroll_bar.png"),
                TOP_TRACK_HEIGHT, TOP_SLIDER_OFFSET_Y, TOP_BAR_OFFSET_Y, false);
    }

    protected ScrollbarWidget(int x, int y, IScrollableWidget container, ResourceLocation texture, int trackHeight, int sliderOffsetY, int textureOffsetY, boolean useContainerHeight) {
        super(x, y, trackHeight);

        this.container = container;
        this.texture = texture;
        this.trackHeight = trackHeight;
        this.sliderOffsetY = sliderOffsetY;
        this.textureOffsetY = textureOffsetY;
        this.useContainerHeight = useContainerHeight;
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        GUIRenderer.begin(this.texture, guiGraphics.pose())
                .pos(this.getX(), this.getY() + this.textureOffsetY)
                .anchor(SpriteAnchor.TOP_LEFT)
                .end();

        if (!isLocked()) {
            var usableTrackHeight = trackHeight - SLIDER_HEIGHT - 4;
            var sliderY = getY() + sliderOffsetY + Math.round(getScrollPosition(RenderUtils.getPartialTick(false)) * usableTrackHeight);

            renderSlider(guiGraphics, getX() + SLIDER_OFFSET_X, sliderY, ((AbstractWidget) container).isHovered(), isHoveringSlider(mouseX, mouseY));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.isLocked() || button != GLFW.GLFW_MOUSE_BUTTON_LEFT || (!isMouseOver(mouseX, mouseY) && !isHoveringSlider(mouseX, mouseY)))
            return false;

        this.dragOffsetY = this.isHoveringSlider(mouseX, mouseY) ? mouseY - this.getSliderDragAnchorY() : SLIDER_HEIGHT / 2D;
        this.dragging = true;

        this.updateScrollPositionFromMouse(mouseX, mouseY);

        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.isLocked() || !dragging || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return false;

        this.scrollVelocity = 0D;

        this.updateScrollPositionFromMouse(mouseX, mouseY);

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.isLocked() || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return false;

        if (dragging) {
            dragging = false;

            return true;
        }

        return false;
    }

    private void updateScrollPositionFromMouse(double mouseX, double mouseY) {
        var trackStartY = this.getY() + this.sliderOffsetY;
        var usableTrackHeight = this.trackHeight - SLIDER_HEIGHT - 4;
        var relativeY = (mouseY - dragOffsetY) - trackStartY;

        this.scrollPosition = Math.clamp(relativeY / usableTrackHeight, 0, 1);
    }

    public boolean isHoveringSlider(double mouseX, double mouseY) {
        var sliderTop = this.useContainerHeight ? this.getSliderCenterY() - SLIDER_HEIGHT / 2D : this.getSliderTopY();
        var hoverY = this.useContainerHeight ? mouseY : mouseY + this.sliderOffsetY;

        return mouseX >= this.getX() + SLIDER_OFFSET_X
                && mouseX <= this.getX() + SLIDER_OFFSET_X + SLIDER_WIDTH
                && hoverY >= sliderTop
                && hoverY <= sliderTop + SLIDER_HEIGHT;
    }

    private double getSliderTopY() {
        return this.getSliderCenterY();
    }

    private double getSliderDragAnchorY() {
        return this.useContainerHeight ? this.getSliderCenterY() : this.getSliderTopY();
    }

    private double getSliderCenterY() {
        var usableTrackHeight = this.trackHeight - SLIDER_HEIGHT - 4;

        return this.getY() + this.sliderOffsetY + (this.scrollPosition * usableTrackHeight);
    }

    @Override
    public boolean isLocked() {
        var unit = (this.minecraft.font.lineHeight + 2) / 2F;
        var threshold = this.useContainerHeight ? container.getContainerHeight() : DescriptionContainerWidget.MAX_LINES * unit;

        return container.getContentHeight() <= threshold;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.isLocked() || (!isMouseOver(mouseX, mouseY) && !((AbstractWidget) container).isHovered()))
            return false;

        var unit = (this.minecraft.font.lineHeight + 2) / 2F;
        var threshold = this.useContainerHeight ? container.getContainerHeight() : DescriptionContainerWidget.MAX_LINES * unit;
        var extraHeight = container.getContentHeight() - threshold;

        scrollBy(scrollY, extraHeight);

        return true;
    }
}
