package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.RecallResearchGame;
import it.hurts.sskirillss.relics.research.RecallResearchGame.Round;
import it.hurts.sskirillss.relics.research.RecallResearchGame.Stage;
import it.hurts.sskirillss.relics.research.ScanSample;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.Collection;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class RecallResearchScreen extends ScanResearchScreen {
    private static final int FRAME_SIZE = RecallResearchGame.SAMPLE_SIZE * PIXEL_SIZE;
    private static final float REVEAL_RADIUS = FRAME_SIZE / 2F + 2F;
    private static final int REVEAL_TIME_MS = 500;
    private static final ScanSample GUIDE_SAMPLE = ScanSample.centered(0, 12, 15, RecallResearchGame.SAMPLE_SIZE);

    private Round round;
    private Vec2 revealedGuess;
    private boolean hintedShot;
    private long revealTime;
    private Vec2 missedGuess;
    private Vec2 missedAnswer;
    private long closeTime;
    private float missScale;

    public RecallResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);

        guideScenes = List.of(this::showStudy, this::showRecall);
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        super.initGame(pattern);

        round = null;
        revealTime = 0L;
        missedAnswer = null;
    }

    @Override
    protected void syncProgress(ResearchData research) {
        var next = RecallResearchGame.getRound(research);

        if (next.equals(round))
            return;

        var success = round != null && round.stage() == Stage.QUESTION && next.found().contains(round.target());

        revealTime = current != null && (success || next.stage() == Stage.MISSED) ? Util.getMillis() : 0L;

        if (success)
            onSamplesChanged(revealTime, REVEAL_TIME_MS);
        else if (round != null && round.stage() != next.stage()) {
            if (round.stage() == Stage.MISSED)
                closeTime = Util.getMillis();

            onGoalChanged(round.stage() == Stage.STUDY);
        }

        updateStars(next.found(), success);
        round = next;
        current = round.stage() == Stage.STUDY ? null : ScanSample.get(research, round.target(), RecallResearchGame.SAMPLE_SIZE);

        if (round.stage() == Stage.MISSED) {
            missedGuess = round.miss() == null ? null : centerOf(round.miss());
            missedAnswer = centerOf(current);
        }

        if (round.stage() != Stage.QUESTION)
            frame = null;
    }

    @Override
    protected void onGameCompleted(ResearchComponent previous) {
        var success = round != null && round.stage() == Stage.QUESTION;

        revealTime = success ? Util.getMillis() : 0L;
        updateStars(stars.keySet(), success);
        round = null;
        current = null;
        frame = null;
        missedAnswer = null;
    }

    private void updateStars(Collection<Integer> found, boolean success) {
        focus = null;
        revealedGuess = success && shutter != null ? centerOf(shutter) : null;

        if (success && !lastResearch.isResearched())
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(RelicsSounds.CONNECT_STARS.get(), 1F));

        for (var entry : widgets.entrySet()) {
            var widget = entry.getValue();
            var index = entry.getKey();
            var visible = found.contains(index);

            if (success && visible && !round.found().contains(index)) {
                widget.setRevealTime(revealTime);
                widget.flash();
            }

            widget.visible = visible;
        }
    }

    @Override
    protected boolean isAnimating() {
        return revealTime != 0L && Util.getMillis() - revealTime < REVEAL_TIME_MS;
    }

    @Override
    protected float getCursorRadius() {
        return round == null || round.stage() == Stage.QUESTION || isAnimating() ? 0F : super.getCursorRadius();
    }

    @Override
    protected void drawStarMask(BufferBuilder mask, float expansion) {
        super.drawStarMask(mask, expansion);

        var now = Util.getMillis();
        var progress = (now - revealTime) / (float) REVEAL_TIME_MS;

        if (missedAnswer != null) {
            var showing = round.stage() == Stage.MISSED;
            var amount = showing ? progress * 2F : 1F - (now - closeTime) / (float) REVEAL_TIME_MS;
            missScale = squareScale(amount);

            if (missedGuess != null)
                revealSquare(mask, missedGuess, missScale);

            revealSquare(mask, missedAnswer, missScale);

            if (showing)
                return;

            if (missScale == 0F)
                missedAnswer = null;
        }

        if (revealedGuess != null && progress < 2F)
            revealSquare(mask, revealedGuess, guessScale(progress, hintedShot));

        if (isSampleHinted() && !isAnimating())
            revealSquare(mask, centerOf(current), 1F);
    }

    private static float guessScale(float progress, boolean hinted) {
        return squareScale(Math.min(hinted ? 1F : progress * 2F, 2F - progress));
    }

    private static float squareScale(float progress) {
        return (float) Mth.smoothstep(Mth.clamp(progress, 0F, 1F));
    }

    private void revealSquare(BufferBuilder mask, Vec2 center, float scale) {
        if (scale > 0F)
            maskSquare(mask, center, REVEAL_RADIUS * scale, PIXEL_SIZE * scale, null, 0F);
    }

    @Override
    protected Component getRules() {
        return round == null || round.stage() == Stage.QUESTION
                ? gameText("description.question") : super.getRules();
    }

    @Override
    protected Component getStatusMessage() {
        return round != null && round.stage() == Stage.MISSED ? gameText("message.missed") : null;
    }

    @Override
    protected List<ResearchCounter> getCounters() {
        var found = round == null ? stars.size() : round.found().size();

        return List.of(new ResearchCounter(ResearchCounter.Icon.STARS, "stars", found, stars.size()));
    }

    @Override
    protected void buildGoal(GoalLayout goal) {
        super.buildGoal(goal);

        if (current == null || round.stage() != Stage.QUESTION)
            return;

        var size = RecallResearchGame.SAMPLE_SIZE * 4;
        var left = x + PAGE_CENTER - size / 2;

        goal.samples(size, (graphics, top) -> {
            drawSample(graphics.pose(), current, left, top, 4, size, 1F);
            drawSampleBurn(graphics.pose(), left, top, size);
        });
    }

    @Override
    protected void renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var pose = guiGraphics.pose();

        enableCardScissor(guiGraphics);

        if (missedAnswer != null) {
            if (missedGuess != null)
                drawMissReticle(pose, missedGuess, 0xFFFF725A);

            drawMissReticle(pose, missedAnswer, 0xFF8AFF9C);
        }

        if (revealedGuess != null && isAnimating())
            drawReticle(pose, revealedGuess, FRAME_SIZE / 2, 0xFF8CFFDB);
        else if (current != null && round.stage() == Stage.QUESTION) {
            followFrame();

            if (isSampleHinted())
                drawReticle(pose, centerOf(current), FRAME_SIZE / 2, 0xFFFFDC77);

            if (focus != null)
                drawProjection(guiGraphics, frame, focusProgress(), 1F, false);

            if (focus != null || !overHint(cursor(mouseX, mouseY)))
                drawReticle(pose, frame, FRAME_SIZE / 2, focus == null ? 0xFFFFFFFF : 0xFF91F6FF);
        }

        guiGraphics.disableScissor();
    }

    private void drawMissReticle(PoseStack pose, Vec2 center, int color) {
        var radius = REVEAL_RADIUS * missScale;

        if (radius >= 1F)
            drawCorners(pose, cardLeft() + center.x, cardTop() + center.y, radius, radius, color, DescriptionTextures.RESEARCH_SCAN_CORNER, Math.min(8, Mth.floor(radius)));
    }

    private boolean overHint(Vec2 point) {
        if (!isSampleHinted())
            return false;

        var center = centerOf(current);

        return Math.abs(point.x - center.x) <= FRAME_SIZE / 2 && Math.abs(point.y - center.y) <= FRAME_SIZE / 2;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var point = cursor(mouseX, mouseY);

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && onCard(point)) {
            if (isAnimating() || lastResearch.isResearched() || lastResearch.isStarsFound())
                return true;

            if (round.stage() != Stage.QUESTION) {
                submitAction(List.of());

                return true;
            }

            hintedShot = overHint(point);

            if (hintedShot) {
                focus = current;
                capture();

                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void showStudy(ResearchGuide guide) {
        var left = (ResearchGuide.CONTENT_WIDTH - ResearchTemplate.CARD_WIDTH) / 2;
        var x = 5 + 11 * guide.progress(0F, 1.4F) - 4 * guide.progress(1.4F, 2.8F);
        var y = 7 + 13 * guide.progress(0.3F, 2F) - 5 * guide.progress(2F, 2.8F);

        guide.card(left, 1, mask -> {
            if (guide.time() < 2.8F)
                guide.reveal(mask, new Vec2(x, y), 4F);
        });
        guide.cursor(left + x, 1 + y, guide.time() >= 2.8F && guide.time() < 3.1F);
    }

    private void showRecall(ResearchGuide guide) {
        var target = GUIDE_SAMPLE.center();
        var radius = GUIDE_SAMPLE.size() / 2 + 1;
        var reveal = (guide.time() - GUIDE_SCAN_END) * 1000F / REVEAL_TIME_MS;
        var square = guessScale(reveal, false);
        var opacity = guide.starReveal(GUIDE_SCAN_END);

        guide.card(GUIDE_CARD_LEFT, 1, mask -> {
            if (reveal >= 0F)
                guide.reveal(mask, target, 4F * opacity);

            if (square > 0F)
                guide.revealSquare(mask, target, radius * square, square);
        });

        if (reveal >= 0F && reveal < 1F)
            guide.corners(GUIDE_CARD_LEFT + target.x, 1 + target.y, radius + 1, radius + 1, 0xFF8CFFDB);

        drawGuideScan(guide, GUIDE_SAMPLE, 2, guideCursor(guide), false, opacity);
    }
}
