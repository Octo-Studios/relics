package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.CARD_HEIGHT;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.CARD_WIDTH;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.INK_FADE_MS;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.MAX_RESEARCH_PROGRESS;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.STAR_RADIUS;
import static it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen.createPanelTarget;

@OnlyIn(Dist.CLIENT)
final class ResearchFog {
    private static final int TRAIL_DURATION_MS = 150;
    private static final int FOG_RETURN_MS = 500;

    private static TextureTarget closingTarget;

    private final AbilityResearchScreen screen;
    private final List<CursorSample> cursorTrail = new ArrayList<>();
    private final List<FogOpening> openings = new ArrayList<>();
    private final List<ClosingOpening> closingOpenings = new ArrayList<>();
    private long fogChangeTime;
    private float openingScale = 1F;
    private int cursorStart;
    private boolean recordingOpenings;

    ResearchFog(AbilityResearchScreen screen) {
        this.screen = screen;
    }

    void reset() {
        cursorTrail.clear();
        openings.clear();
        cursorStart = 0;
        closingOpenings.clear();
    }

    void startChange(boolean hadFog) {
        fogChangeTime = Util.getMillis() + (hadFog ? 0 : FOG_RETURN_MS);
    }

    void update(long now, boolean constellation) {
        screen.fogSpread = constellation ? Mth.clamp((now - fogChangeTime) / 1500F, 0F, 1F) : 0F;
        RelicsCoreShaders.REVEAL_SHADER.safeGetUniform("Garnet").set(screen.fogSpread == 1F ? 1F : 0F);
    }

    void onGoalChanged(boolean fadeCard) {
        if (fadeCard)
            startCardFade();
        else if (cursorStart < openings.size())
            closingOpenings.add(snapshotOpenings(cursorStart, Util.getMillis()));

        cursorTrail.clear();
    }

    void startCardFade() {
        if (!screen.transitions.hasCard())
            return;

        screen.transitions.startCardFade(snapshotOpenings(0, Util.getMillis()));
        closingOpenings.clear();
    }

    private ClosingOpening snapshotOpenings(int from, long now) {
        var snapshot = List.copyOf(openings.subList(from, openings.size()));

        return new ClosingOpening(now, (target, mask) -> {
            for (var opening : snapshot)
                opening.draw(target, mask);
        });
    }

    void render(GuiGraphics graphics, List<List<Vec2>> paths, Vec2 cursor, float partialTick, long now, boolean capture) {
        var transitions = screen.transitions;
        var shader = RelicsCoreShaders.REVEAL_SHADER;
        var progress = screen.researchProgress;
        var reveal = progress == 0 ? 0F : (progress - 1 + partialTick) / MAX_RESEARCH_PROGRESS;
        var expansion = fogRadius(Math.max(reveal, (fogChangeTime - now) / (float) FOG_RETURN_MS));

        if (transitions.previousCard != null) {
            if (closingTarget == null)
                closingTarget = createPanelTarget();

            screen.drawPanel(closingTarget, () -> drawFogMask(mask -> drawClosingOpenings(mask, transitions.previousOpenings, now)));
            openingScale = screen.lastResearch.isStarsFound() ? 1F : (float) Mth.smoothstep((now - transitions.cardFadeStart) / (float) INK_FADE_MS);

            shader.setSampler("PreviousPage", transitions.previousCard.id());
            shader.setSampler("ClosingMask", closingTarget.getColorTextureId());
            shader.safeGetUniform("Closing").set(1F);
        }

        openings.clear();
        recordingOpenings = capture;
        renderFog(graphics.pose(), screen.cardLeft(), screen.cardTop(), CARD_WIDTH, CARD_HEIGHT, mask -> drawMask(mask, paths, cursor, expansion));

        if (transitions.previousCard != null) {
            shader.setSampler("PreviousPage", null);
            shader.setSampler("ClosingMask", null);
            shader.safeGetUniform("Closing").set(0F);
        }

        if (recordingOpenings) {
            recordingOpenings = false;
            graphics.flush();
            transitions.captureCard(screen.cardLeft(), screen.cardTop());
        }
    }

    float fogRadius(float progress) {
        return CARD_WIDTH * 2F * progress * progress;
    }

    private void drawMask(BufferBuilder mask, List<List<Vec2>> paths, Vec2 cursor, float expansion) {
        screen.drawStarMask(mask, expansion);

        if (screen.fogSpread > 0F && screen.fogSpread < 1F) {
            var radius = STAR_RADIUS + fogRadius(screen.fogSpread);

            for (var star : screen.stars.values()) {
                screen.fogParticles.wave(star, radius);

                for (var i = 0; i < 4; i++)
                    mask.addVertex(star.x, star.y, radius).setUv(star.x, star.y).setColor(1F, 1F, 1F, 1F);
            }
        }

        for (var path : paths)
            maskPath(mask, path, expansion);

        drawClosingOpenings(mask, closingOpenings, Util.getMillis());
        openingScale = 1F;
        cursorStart = openings.size();
        screen.drawCursorMask(mask, cursor);
    }

    private void drawClosingOpenings(BufferBuilder mask, List<ClosingOpening> list, long now) {
        for (var i = list.size() - 1; i >= 0; i--) {
            var closing = list.get(i);
            var elapsed = now - closing.start;

            if (elapsed >= INK_FADE_MS) {
                list.remove(i);
                continue;
            }

            openingScale = (float) Mth.smoothstep(1F - elapsed / (float) INK_FADE_MS);
            closing.opening.draw(screen, mask);
        }
    }

    void closeOpening(Consumer<BufferBuilder> draw) {
        closingOpenings.add(new ClosingOpening(Util.getMillis(), (target, mask) -> draw.accept(mask)));
    }

    void closePath(List<Vec2> path) {
        if (path.size() < 2)
            return;

        var points = List.copyOf(path);

        screen.closeOpening(mask -> maskPath(mask, points, 0F));
    }

    private void maskPath(BufferBuilder mask, List<Vec2> path, float expansion) {
        for (var i = 1; i < path.size(); i++)
            screen.maskSegment(mask, path.get(i - 1), path.get(i), CARD_WIDTH * 0.08F + expansion,
                    screen.threadTint(path, i - 1).opacity(), screen.threadTint(path, i).opacity());
    }

    void drawStarMask(BufferBuilder mask, float expansion) {
        for (var entry : screen.stars.entrySet()) {
            var widget = screen.widgets.get(entry.getKey());

            if (!widget.visible)
                continue;

            var radius = STAR_RADIUS * widget.getRevealProgress() + expansion;

            if (radius > 0F)
                screen.maskSegment(mask, entry.getValue(), entry.getValue(), radius, 1F, 1F);
        }
    }

    void drawCursorMask(BufferBuilder mask, Vec2 cursor) {
        var now = Util.getMillis();
        var radius = screen.getCursorRadius();

        if (radius == 0F) {
            cursorTrail.clear();

            return;
        }

        var end = cursor;
        var endLife = 1F;

        screen.maskSegment(mask, cursor, cursor, radius, 1F, 1F);

        for (var i = cursorTrail.size() - 1; i >= 0; i--) {
            var sample = cursorTrail.get(i);
            var start = sample.point();
            var life = 1F - (now - sample.time()) / (float) TRAIL_DURATION_MS;

            if (!start.equals(end)) {
                if (life < 0F) {
                    var t = endLife / (endLife - life);

                    start = new Vec2(Mth.lerp(t, end.x, start.x), Mth.lerp(t, end.y, start.y));
                }

                screen.maskSegment(mask, start, end, radius, Math.max(0F, life), endLife);
            }

            if (life <= 0F) {
                cursorTrail.subList(0, i).clear();

                break;
            }

            end = start;
            endLife = life;
        }

        cursorTrail.add(new CursorSample(cursor, now));
    }

    void maskSegment(BufferBuilder mask, Vec2 start, Vec2 end, float radius, float startLife, float endLife) {
        var size = radius * openingScale;

        if (recordingOpenings && size > 0F)
            openings.add((target, buffer) -> target.maskSegment(buffer, start, end, size, startLife, endLife));

        screen.fogParticles.segment(start, end, size * startLife, size * endLife);

        for (var i = 0; i < 4; i++)
            mask.addVertex(start.x, start.y, size).setUv(end.x, end.y).setColor(startLife, endLife, 0F, 1F);
    }

    void maskSquare(BufferBuilder mask, Vec2 center, float radius, float corner, Vec2 star, float closingRadius) {
        if (star != null)
            RelicsCoreShaders.REVEAL_MASK_SHADER.safeGetUniform("ScanClosure").set(star.x, star.y, closingRadius);

        var size = radius * openingScale;
        var rounding = corner * openingScale;

        if (recordingOpenings && size > 0F)
            openings.add((target, buffer) -> target.maskSquare(buffer, center, size, rounding, star, closingRadius));

        screen.fogParticles.scan(center, size, rounding, star, closingRadius);

        for (var i = 0; i < 4; i++)
            mask.addVertex(center.x, center.y, size).setUv(center.x, center.y).setColor(1F, 1F, corner / radius, star == null ? 1F : 0F);
    }

    void renderFog(PoseStack pose, int left, int top, int width, int height, Consumer<BufferBuilder> shapes) {
        screen.renderPanel(pose, left, top, width, height, false, () -> drawFogMask(shapes));
    }

    private void drawFogMask(Consumer<BufferBuilder> shapes) {
        RenderSystem.setShader(() -> RelicsCoreShaders.REVEAL_MASK_SHADER);

        var mask = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        shapes.accept(mask);

        var mesh = mask.build();

        if (mesh != null)
            BufferUploader.drawWithShader(mesh);
    }

    private interface FogOpening {
        void draw(AbilityResearchScreen screen, BufferBuilder mask);
    }

    record ClosingOpening(long start, FogOpening opening) {
    }

    private record CursorSample(Vec2 point, long time) {
    }
}
