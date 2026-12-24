package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.StarWidget;
import it.hurts.sskirillss.relics.client.screen.utils.ScreenUtils;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
public record ResearchGuide(AbilityResearchScreen screen, GuiGraphics graphics, float time) {
    public static final int LOOP_DURATION = 3500;
    static final int INSET_X = ResearchScroll.BURN_PADDING;
    static final int INSET_Y = 2;
    private static final int WIDTH = ResearchScroll.PAGE_WIDTH;
    public static final int CONTENT_WIDTH = WIDTH - INSET_X * 2;
    public static final int CONTENT_HEIGHT = 33;
    private static final int HEIGHT = CONTENT_HEIGHT + INSET_Y * 2;
    private static final int BACKDROP_SCALE = 4;
    private static final int BACKDROP_X = (ResearchTemplate.CARD_WIDTH * BACKDROP_SCALE - WIDTH) / 2 + INSET_X;
    private static final int BACKDROP_Y = 47;

    public float progress(float start, float end) {
        return (float) Mth.smoothstep(Mth.clamp((time - start) / (end - start), 0F, 1F));
    }

    public void cursor(float x, float y, boolean pressed) {
        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(x, y, 0F);
        RenderSystem.enableBlend();

        if (pressed)
            graphics.blit(DescriptionTextures.RESEARCH_GUIDE_MOUSE, 0, 0, 0, 0, 12, 12, 12, 12);
        else
            graphics.blit(DescriptionTextures.RESEARCH_GUIDE_CURSOR, 0, 0, 0, 0, 8, 12, 8, 12);

        pose.popPose();
    }

    public void star(int x, int y) {
        star(x, y, 1F);
    }

    public void star(int x, int y, float reveal) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1F, 1F, 1F, reveal);
        blitStar(DescriptionTextures.RESEARCH_STAR, x, y, 17);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    void blitStar(ResourceLocation texture, int x, int y, int size) {
        var frame = (int) (time * 10) % 8;

        graphics.blit(texture, x - size / 2, y - size / 2, 0, frame * size, size, size, size, size * 8);
    }

    public float starReveal(float start) {
        return progress(start, start + StarWidget.REVEAL_TIME_MS / 1000F);
    }

    public void frame(int x, int y, int width, int height) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        ScreenUtils.drawNineSlice(graphics, DescriptionTextures.RESEARCH_SAMPLE_FRAME, x - 1, y - 1, width + 2, height + 2, 4);
    }

    public void corners(float centerX, float centerY, float radiusX, float radiusY, int color) {
        screen.drawCorners(graphics.pose(), centerX, centerY, radiusX, radiusY, color, DescriptionTextures.RESEARCH_GUIDE_CORNER, 4);
    }

    public void card(int x, int y, int width, int height) {
        frame(x, y, width, height);
        graphics.blit(screen.cardTexture, x, y, width, height, 0, 0, ResearchTemplate.CARD_WIDTH, ResearchTemplate.CARD_HEIGHT,
                ResearchTemplate.CARD_WIDTH, ResearchTemplate.CARD_HEIGHT);
    }

    public void card(int x, int y, Consumer<BufferBuilder> shapes) {
        card(x, y, ResearchTemplate.CARD_WIDTH, ResearchTemplate.CARD_HEIGHT);
        fog(x, y, ResearchTemplate.CARD_WIDTH, ResearchTemplate.CARD_HEIGHT, shapes);
    }

    public void picture(int x, int y, int u, int v, int width, int height, int scale) {
        graphics.blit(screen.cardTexture, x, y, width * scale, height * scale, u, v, width, height, ResearchTemplate.CARD_WIDTH, ResearchTemplate.CARD_HEIGHT);
    }

    public void backdrop() {
        graphics.blit(screen.cardTexture, -INSET_X, -INSET_Y, BACKDROP_X - INSET_X, BACKDROP_Y - INSET_Y, WIDTH, HEIGHT,
                ResearchTemplate.CARD_WIDTH * BACKDROP_SCALE, ResearchTemplate.CARD_HEIGHT * BACKDROP_SCALE);
    }

    public int backdropU(int x) {
        return (BACKDROP_X + x) / BACKDROP_SCALE;
    }

    public int backdropV(int y) {
        return (BACKDROP_Y + y) / BACKDROP_SCALE;
    }

    public void fog(int x, int y, int width, int height, Consumer<BufferBuilder> shapes) {
        screen.renderFog(graphics.pose(), x, y, width, height, shapes);
    }

    public void fog(Consumer<BufferBuilder> shapes) {
        fog(-INSET_X, -INSET_Y, WIDTH, HEIGHT, mask -> {
            RenderSystem.getModelViewStack().translate(INSET_X, INSET_Y, 0F);
            RenderSystem.applyModelViewMatrix();
            shapes.accept(mask);
        });
    }

    public void sample(int centerX, int u, int v, int size, int scale) {
        sample(centerX, CONTENT_HEIGHT / 2, u, v, size, scale);
    }

    public void sample(int centerX, int centerY, int u, int v, int size, int scale) {
        var side = size * scale;
        var left = centerX - side / 2;
        var top = centerY - side / 2;

        frame(left, top, side, side);
        picture(left, top, u, v, size, size, scale);
    }

    public void reveal(BufferBuilder mask, Vec2 center, float radius) {
        reveal(mask, center, center, radius);
    }

    public void reveal(BufferBuilder mask, Vec2 start, Vec2 end, float radius) {
        screen.maskSegment(mask, start, end, radius, 1F, 1F);
    }

    public void revealSquare(BufferBuilder mask, Vec2 center, float radius, float corner) {
        screen.maskSquare(mask, center, radius, corner, null, 0F);
    }

    public List<Vec2> trace(List<Vec2> route, float startTime, float endTime) {
        var length = 0F;

        for (var i = 1; i < route.size(); i++)
            length += Mth.sqrt(route.get(i - 1).distanceToSqr(route.get(i)));

        return trace(route, length * Mth.clamp((time - startTime) / (endTime - startTime), 0F, 1F));
    }

    public List<Vec2> trace(List<Vec2> route, float remaining) {
        var path = new ArrayList<Vec2>();

        path.add(route.getFirst());

        for (var i = 1; i < route.size() && remaining > 0F; i++) {
            var start = route.get(i - 1);
            var end = route.get(i);
            var distance = Mth.sqrt(start.distanceToSqr(end));

            if (remaining < distance) {
                var fraction = remaining / distance;

                path.add(new Vec2(Mth.lerp(fraction, start.x, end.x), Mth.lerp(fraction, start.y, end.y)));

                break;
            }

            path.add(end);
            remaining -= distance;
        }

        return path;
    }

    public void drawPath(List<Vec2> path, List<Vec2> stars, Vec2 mouse) {
        RenderSystem.enableBlend();

        if (path.size() > 1)
            screen.drawThread(graphics.pose().last().pose(), path, 1F, false);

        fog(mask -> {
            for (var star : stars)
                reveal(mask, star, 8F);

            reveal(mask, mouse, 10F);

            for (var i = 1; i < path.size(); i++)
                reveal(mask, path.get(i - 1), path.get(i), 5F);
        });

        RenderSystem.enableBlend();
    }
}
