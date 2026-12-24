package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.ResearchFog.ClosingOpening;
import it.hurts.sskirillss.relics.client.screen.description.research.particles.ResearchParticleData;
import it.hurts.sskirillss.relics.client.screen.utils.ParticleStorage;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.BACKGROUND_LEFT;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.BACKGROUND_TOP;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.CARD_HEIGHT;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.CARD_WIDTH;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.INK_FADE_MS;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.drawPanelQuad;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.PAGE_TOP;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.SCROLL_HEIGHT;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.SCROLL_LEFT;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.SCROLL_TOP;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.SCROLL_U;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.SCROLL_V;
import static it.hurts.sskirillss.relics.client.screen.description.research.ResearchScroll.SCROLL_WIDTH;

@OnlyIn(Dist.CLIENT)
final class ResearchTransitions {
    private static final int SCROLL_BURN_MS = 1500;
    private static final float SCROLL_BURN_RADIUS = 75F;
    private static final float SCROLL_BURN_MARGIN = 15F;
    private static final Vector4f PAPER_BURN_STYLE = new Vector4f(0.65F, 0.45F, 3.5F, 1F);
    private static final Vector4f BURN_DELAY = new Vector4f(0F, 5F, 10F, 15F);

    private final List<PaperWindow> drawnWindows = new ArrayList<>();
    private boolean emitWindowEmbers;
    private PageTexture card;
    PageTexture previousCard;
    long cardFadeStart;
    final List<ClosingOpening> previousOpenings = new ArrayList<>();
    private PageTexture scroll;
    private WindowFade windowFade;
    private BurningPage burningPage;

    boolean hasCard() {
        return card != null;
    }

    boolean hasScroll() {
        return scroll != null;
    }

    boolean isChangingSamples() {
        return windowFade != null;
    }

    void captureCard(int left, int top) {
        card = capture(card, left, top, CARD_WIDTH, CARD_HEIGHT);
    }

    void startCardFade(ClosingOpening opening) {
        var buffer = previousCard;
        previousCard = card;
        card = buffer;
        cardFadeStart = opening.start();
        previousOpenings.add(opening);
    }

    void startWindowFade(boolean sequential, long start, int duration) {
        clearWindowFade();

        var end = start + duration;

        windowFade = new WindowFade(scroll, List.copyOf(drawnWindows), Math.max(start, end - INK_FADE_MS), end, sequential);
        scroll = null;
    }

    void burnScroll(RandomSource random) {
        clearScroll();
        burningPage = new BurningPage(scroll, Util.getMillis(), random);
        scroll = null;
    }

    void update(long now) {
        if (previousCard != null && now - cardFadeStart >= INK_FADE_MS) {
            previousCard.release();
            previousCard = null;
            previousOpenings.clear();
        }

        if (windowFade != null && now >= windowFade.end)
            clearWindowFade();

        if (burningPage != null && now - burningPage.start >= SCROLL_BURN_MS)
            clearBurningPage();
    }

    private void clearWindowFade() {
        if (windowFade != null) {
            windowFade.texture.release();
            windowFade = null;
        }
    }

    private void clearBurningPage() {
        if (burningPage != null) {
            burningPage.texture.release();
            burningPage = null;
        }
    }

    void clearScroll() {
        drawnWindows.clear();
        clearWindowFade();
        clearBurningPage();
    }

    void release() {
        clearScroll();

        if (previousCard != null)
            previousCard.release();

        if (card != null)
            card.release();

        if (scroll != null)
            scroll.release();
    }

    void tick(AbilityResearchScreen screen) {
        emitWindowEmbers = burningPage == null && windowFade == null;

        if (burningPage == null)
            return;

        var random = Minecraft.getInstance().player.getRandom();

        for (var i = 0; i < 24; i++) {
            var px = random.nextInt(SCROLL_WIDTH);
            var py = random.nextInt(SCROLL_HEIGHT);

            if (Math.abs(burningPage.edgeDistance(px, py)) < 2F)
                spawnEmber(screen, screen.x + SCROLL_LEFT + px, screen.y + SCROLL_TOP + py);
        }
    }

    private void spawnWindowEmber(AbilityResearchScreen screen, int left, int top, int width, int height) {
        var random = Minecraft.getInstance().player.getRandom();
        var side = random.nextInt(SCROLL_WIDTH + SCROLL_HEIGHT);

        if (side >= width + height)
            return;

        var horizontal = side < width;
        var along = random.nextFloat() * 2F - 1F;
        var halfWidth = width / 2F;
        var halfHeight = height / 2F;
        var edge = (horizontal ? halfHeight : halfWidth) + 1F;

        if (random.nextBoolean())
            edge = -edge;

        spawnEmber(screen, left + halfWidth + (horizontal ? halfWidth * along : edge), top + halfHeight + (horizontal ? edge : halfHeight * along));
    }

    private void spawnEmber(AbilityResearchScreen screen, float x, float y) {
        var color = new Color(255, 100 + Minecraft.getInstance().player.getRandom().nextInt(90), 25);

        ParticleStorage.addParticle(screen, new ResearchParticleData(color, x, y, 1F, 12, 0.08F));
    }

    void beginScroll() {
        drawnWindows.clear();
        RelicsCoreShaders.REVEAL_SHADER.safeGetUniform("BurnStyle").set(PAPER_BURN_STYLE);
    }

    void renderScroll(AbilityResearchScreen screen, GuiGraphics graphics, int windowTop, int contentBottom, long now) {
        var left = screen.x + SCROLL_LEFT;
        var top = screen.y + SCROLL_TOP;

        emitWindowEmbers = false;
        graphics.flush();

        if (windowFade != null)
            renderWindowFade(screen, graphics, windowTop, contentBottom, now);

        scroll = capture(scroll, left, top, SCROLL_WIDTH, SCROLL_HEIGHT);

        if (burningPage != null)
            renderBurningPage(graphics, left, top, now);
    }

    private void renderBurningPage(GuiGraphics graphics, int left, int top, long now) {
        var progress = (now - burningPage.start) / (float) SCROLL_BURN_MS;

        var shader = RelicsCoreShaders.REVEAL_SHADER;

        burningPage.radius = Mth.lerp(progress, -12F, SCROLL_BURN_RADIUS);

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, burningPage.texture.id);
        shader.safeGetUniform("BurnDelay").set(BURN_DELAY);
        shader.safeGetUniform("PageBurn").set((float) SCROLL_WIDTH, (float) SCROLL_HEIGHT, burningPage.radius);
        shader.safeGetUniform("BurnX").set(burningPage.burnX);
        shader.safeGetUniform("BurnY").set(burningPage.burnY);
        drawPanelQuad(graphics.pose(), left, top, SCROLL_WIDTH, SCROLL_HEIGHT, 1F, 0F);
        shader.safeGetUniform("PageBurn").set(0F, 0F, 0F);
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();

        graphics.blit(DescriptionTextures.RESEARCH_BACKGROUND, left, top, SCROLL_U, SCROLL_V, 1, 4, 246, 176);
        graphics.blit(DescriptionTextures.RESEARCH_BACKGROUND, left, top + 47, SCROLL_U, SCROLL_V + 47, 1, 54, 246, 176);
    }

    private void renderWindowFade(AbilityResearchScreen screen, GuiGraphics graphics, int top, int contentBottom, long now) {
        var progress = Math.max(0L, now - windowFade.start) / (float) (windowFade.end - windowFade.start);
        var opening = (float) Mth.smoothstep(windowFade.sequential ? Math.max(0F, 2F * progress - 1F) : progress);
        var closing = (float) Mth.smoothstep(windowFade.sequential ? Math.max(0F, 1F - 2F * progress) : 1F - progress);

        renderWindows(screen, graphics, drawnWindows, PAGE_TOP, contentBottom, opening);

        if (windowFade.sequential) {
            if (closing > 0F) {
                drawnWindows.clear();
                drawnWindows.addAll(windowFade.windows);
            }

            drawnWindows.replaceAll(window -> window.scaled(Math.max(opening, closing)));
        }

        if (closing == 0F)
            return;

        var shader = RelicsCoreShaders.REVEAL_SHADER;

        shader.setSampler("PreviousPage", windowFade.texture.id);
        shader.safeGetUniform("PreviousScroll").set((float) SCROLL_U, (float) SCROLL_V, (float) SCROLL_WIDTH, (float) SCROLL_HEIGHT);
        renderWindows(screen, graphics, windowFade.windows, top, contentBottom, closing);
        shader.safeGetUniform("PreviousScroll").set(0F, 0F, 0F, 0F);
        shader.setSampler("PreviousPage", null);
    }

    private void renderWindows(AbilityResearchScreen screen, GuiGraphics graphics, List<PaperWindow> windows, int top, int contentBottom, float progress) {
        for (var window : windows) {
            var windowLeft = screen.x + window.left;
            var start = Math.max(window.top, top);
            var end = Math.min(window.top + window.height, Math.min(window.bottom, contentBottom));

            if (start >= end)
                continue;

            graphics.enableScissor(windowLeft, screen.y + start, windowLeft + window.width, screen.y + end);
            RenderSystem.disableDepthTest();

            renderWindow(screen, graphics.pose(), window, window.open * progress);
            RenderSystem.enableDepthTest();
            graphics.disableScissor();
        }
    }

    void drawBurnedWindow(AbilityResearchScreen screen, PoseStack pose, int left, int top, int width, int height, int padding, int contentBottom) {
        var window = new PaperWindow(left - screen.x - padding, top - screen.y - padding, width + padding * 2, height + padding * 2, padding, contentBottom, 1F);

        drawnWindows.add(window);
        renderWindow(screen, pose, window, 1F);

        if (emitWindowEmbers && windowFade == null && top >= screen.y + PAGE_TOP && top + height <= screen.y + contentBottom)
            spawnWindowEmber(screen, left, top, width, height);
    }

    private void renderWindow(AbilityResearchScreen screen, PoseStack pose, PaperWindow window, float open) {
        var shader = RelicsCoreShaders.REVEAL_SHADER;
        var windowOpen = shader.safeGetUniform("WindowOpen");

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, DescriptionTextures.RESEARCH_BACKGROUND);
        shader.safeGetUniform("BurnRect").set(window.left - BACKGROUND_LEFT, window.top - BACKGROUND_TOP, (float) window.width, (float) window.height);
        shader.safeGetUniform("BurnPadding").set((float) window.padding);
        windowOpen.set(open);
        drawPanelQuad(pose, screen.x + window.left, screen.y + window.top, window.width, window.height, 1F, 0F);
        windowOpen.set(1F);
        shader.safeGetUniform("BurnRect").set(0F, 0F, 0F, 0F);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    private PageTexture capture(PageTexture target, int left, int top, int areaWidth, int areaHeight) {
        var minecraft = Minecraft.getInstance();
        var scale = (int) minecraft.getWindow().getGuiScale();
        var width = areaWidth * scale;
        var height = areaHeight * scale;

        if (target == null || target.width != width || target.height != height) {
            if (target != null)
                target.release();

            target = new PageTexture(width, height);
        }

        GlStateManager._bindTexture(target.id);
        GlStateManager._glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, left * scale,
                minecraft.getMainRenderTarget().height - top * scale - height, width, height);
        GlStateManager._bindTexture(0);

        return target;
    }

    record PageTexture(int id, int width, int height) {
        private PageTexture(int width, int height) {
            this(TextureUtil.generateTextureId(), width, height);

            TextureUtil.prepareImage(NativeImage.InternalGlFormat.RGB, id, width, height);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        }

        private void release() {
            TextureUtil.releaseTextureId(id);
        }
    }

    private static class BurningPage {
        private final PageTexture texture;
        private final long start;
        private final Vector4f burnX = new Vector4f();
        private final Vector4f burnY = new Vector4f();
        private float radius;

        private BurningPage(PageTexture texture, long start, RandomSource random) {
            this.texture = texture;
            this.start = start;

            var quadrants = Util.toShuffledList(IntStream.range(0, 4), random);
            var halfWidth = SCROLL_WIDTH / 2F;
            var halfHeight = SCROLL_HEIGHT / 2F;
            var maxOffset = SCROLL_BURN_RADIUS - SCROLL_BURN_MARGIN - (float) Math.hypot(halfWidth / 2F, halfHeight / 2F);

            for (var i = 0; i < quadrants.size(); i++) {
                var quadrant = quadrants.getInt(i);
                var angle = random.nextFloat() * Mth.TWO_PI;
                var offset = Mth.sqrt(random.nextFloat()) * (maxOffset - BURN_DELAY.get(i));

                burnX.setComponent(i, (quadrant % 2 + 0.5F) * halfWidth + Mth.cos(angle) * offset);
                burnY.setComponent(i, (quadrant / 2 + 0.5F) * halfHeight + Mth.sin(angle) * offset);
            }
        }

        private float edgeDistance(float x, float y) {
            var distance = Float.POSITIVE_INFINITY;

            for (var i = 0; i < 4; i++) {
                var dx = x - burnX.get(i);
                var dy = y - burnY.get(i);

                distance = Math.min(distance, Mth.sqrt(dx * dx + dy * dy) + BURN_DELAY.get(i));
            }

            return distance - radius;
        }
    }

    private record PaperWindow(int left, int top, int width, int height, int padding, int bottom, float open) {
        private PaperWindow scaled(float factor) {
            return new PaperWindow(left, top, width, height, padding, bottom, open * factor);
        }
    }

    private record WindowFade(PageTexture texture, List<PaperWindow> windows, long start, long end, boolean sequential) {
    }
}
