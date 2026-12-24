package it.hurts.sskirillss.relics.client.screen.description.research.widgets;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.client.screen.base.ITickingWidget;
import it.hurts.sskirillss.relics.client.screen.description.general.widgets.base.AbstractDescriptionWidget;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.particles.ResearchParticleData;
import it.hurts.sskirillss.relics.client.screen.utils.ParticleStorage;
import it.hurts.sskirillss.relics.items.relics.base.data.research.StarData;
import it.hurts.sskirillss.relics.utils.data.AnimationData;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.util.Mth;

import java.awt.*;

public class StarWidget extends AbstractDescriptionWidget implements ITickingWidget {
    public static final int FRAME_SIZE = 17;
    public static final AnimationData ANIMATION = AnimationData.construct(136, FRAME_SIZE, 2);
    public static final int REVEAL_TIME_MS = 250;

    private final AbilityResearchScreen screen;
    private final StarData star;

    @Getter
    private final int totalCount;

    private long flashTime;

    @Setter
    private long revealTime;

    public StarWidget(int x, int y, AbilityResearchScreen screen, StarData star, int totalCount) {
        super(x, y, FRAME_SIZE, FRAME_SIZE);

        this.screen = screen;
        this.star = star;
        this.totalCount = totalCount;
    }

    @Override
    public boolean isLocked() {
        return screen.stack.getItem() instanceof IRelicItem && screen.getResearch().isResearched();
    }

    public void flash() {
        flashTime = Util.getMillis();
    }

    public float getFlash() {
        return Math.max(0F, 1F - (Util.getMillis() - flashTime) / 250F);
    }

    public float getRevealProgress() {
        if (revealTime == 0L)
            return 1F;

        return (float) Mth.smoothstep(Mth.clamp((Util.getMillis() - revealTime) / (float) REVEAL_TIME_MS, 0F, 1F));
    }

    public float getOpacity() {
        return alpha * getRevealProgress();
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
        var reveal = getOpacity();

        if (reveal == 0F)
            return;

        this.isHovered = guiGraphics.containsPointInScissor(pMouseX, pMouseY)
                && pMouseX >= this.getX()
                && pMouseY >= this.getY()
                && pMouseX < this.getX() + this.width
                && pMouseY < this.getY() + this.height;

        var index = star.getIndex();

        var player = minecraft.player;

        if (player == null)
            return;

        var poseStack = guiGraphics.pose();

        poseStack.pushPose();

        var time = player.tickCount + pPartialTick + index * 100F;
        var connectedCount = screen.getOccupiedConnectionsCount(index);
        var flash = getFlash();

        var highlighted = connectedCount > 0 || flash > 0F || alpha == 1F && Math.hypot(pMouseX - getX() - 9, pMouseY - getY() - 9) < 18;

        if (screen.shouldShowConnections(index, highlighted)) {
            poseStack.pushPose();

            RenderSystem.enableBlend();

            poseStack.translate(getX() + 9, getY() + 9, 0);

            drawConnections(poseStack, time, connectedCount, totalCount, reveal);

            RenderSystem.disableBlend();

            poseStack.popPose();
        }

        {
            poseStack.pushPose();

            var color = (float) (1.1F + Math.sin(time) * 0.2F) + flash;

            RenderSystem.setShaderColor(color, color, color, reveal);

            RenderSystem.enableBlend();

            poseStack.translate(getX() + 9, getY() + 9, 0);
            poseStack.mulPose(Axis.ZN.rotationDegrees((time * 0.75F) * (index % 2 == 0 ? 1 : -1)));

            GUIRenderer.begin(DescriptionTextures.RESEARCH_STAR, poseStack)
                    .patternSize(FRAME_SIZE, FRAME_SIZE)
                    .scale((float) (1F + Math.sin(time * 0.5F) * 0.1F) + flash * 0.5F)
                    .animation(ANIMATION)
                    .end();

            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

            RenderSystem.disableBlend();

            poseStack.popPose();
        }

        poseStack.popPose();
    }

    public static void drawConnections(PoseStack pose, float time, int connectedCount, int totalCount, float reveal) {
        var angle = time * 0.05F;
        var radius = (float) (8 + Math.sin(time * 0.1F));
        var angleStep = (float) (2 * Math.PI / totalCount);

        for (var i = 0; i < totalCount; i++) {
            var color = (float) (0.25F + Math.sin((time + i * 10) * 0.25F) * 0.5F);

            if (i < connectedCount)
                RenderSystem.setShaderColor(0.25F, 1F + color, 1F, reveal);
            else
                RenderSystem.setShaderColor(1F + color, 1F + color, 1F + color, reveal);

            var currentAngle = angle + i * angleStep;

            GUIRenderer.begin(DescriptionTextures.RESEARCH_DOT, pose)
                    .pos((float) (radius * Math.cos(currentAngle)), (float) (radius * Math.sin(currentAngle)))
                    .end();
        }

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    @Override
    public void onTick() {
        var random = minecraft.player.getRandom();

        if (minecraft.player.tickCount % 5 == 0 && getOpacity() == 1F) {
            ParticleStorage.addParticle(screen, new ResearchParticleData(new Color(100 + random.nextInt(150), random.nextInt(25), 200 + random.nextInt(50)),
                    getX() + random.nextFloat() * width, getY() + random.nextFloat() * height, 1F + (random.nextFloat() * 0.25F), 10 + random.nextInt(30), 0.01F));
        }
    }

    @Override
    public void playDownSound(SoundManager handler) {

    }
}