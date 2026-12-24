package it.hurts.sskirillss.relics.client.screen.description.general.widgets.base;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.base.ITickingWidget;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public abstract class AbstractScrollbarWidget extends AbstractDescriptionWidget implements ITickingWidget {
    private static final ResourceLocation SLIDER = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/scroll_bar_slider.png");
    private static final ResourceLocation SELECTION = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "textures/gui/description/general/scroll_bar_slider_selection.png");
    protected static final int SLIDER_WIDTH = 10;
    protected static final int SLIDER_HEIGHT = 12;
    private static final double FRICTION = 0.5D;

    protected double scrollPosition;
    protected double prevScrollPosition;
    protected double scrollVelocity;

    protected AbstractScrollbarWidget(int x, int y, int height) {
        super(x, y, SLIDER_WIDTH, height);
    }

    protected void scrollBy(double amount, double overflow) {
        var unit = (minecraft.font.lineHeight + 2) / 2D;

        scrollVelocity -= unit / Math.max(1D, overflow) * amount;
    }

    @Override
    public void onTick() {
        prevScrollPosition = scrollPosition;
        scrollPosition += scrollVelocity;
        scrollVelocity *= FRICTION;

        if (Math.abs(scrollVelocity) < 0.0005D || scrollPosition < 0D || scrollPosition > 1D)
            scrollVelocity = 0D;

        scrollPosition = Math.clamp(scrollPosition, 0D, 1D);
    }

    public double getScrollPosition(float partialTick) {
        return Mth.lerp(partialTick, prevScrollPosition, scrollPosition);
    }

    private float sliderStretch() {
        return (float) Math.min(Math.abs(prevScrollPosition - scrollPosition) * 1.1F, 0.35F);
    }

    protected float sliderScaleY() {
        return 1F + sliderStretch() * 2.5F;
    }

    protected void renderSlider(GuiGraphics graphics, int left, double centerY, boolean highlight, boolean selected) {
        var pose = graphics.pose();
        var brightness = highlight ? (float) (1D + Math.sin(System.currentTimeMillis() * 0.01D) * 0.1D) : 1F;

        pose.pushPose();
        pose.translate(left + SLIDER_WIDTH / 2F, centerY, 0D);
        pose.scale(1F - sliderStretch(), sliderScaleY(), 1F);

        GUIRenderer.begin(SLIDER, pose)
                .color(brightness, brightness, brightness, 1F)
                .anchor(SpriteAnchor.CENTER)
                .end();

        if (selected)
            GUIRenderer.begin(SELECTION, pose)
                    .anchor(SpriteAnchor.CENTER)
                    .end();

        pose.popPose();
    }
}
