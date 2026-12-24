package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.DetailResearchGame;
import it.hurts.sskirillss.relics.research.ScanSample;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public class DetailResearchScreen extends ScanResearchScreen {
    private static final int SAMPLE_SCALE = 6;
    private static final int SAMPLE_WIDTH = DetailResearchGame.SAMPLE_SIZE * SAMPLE_SCALE;
    private static final int FRAME_SIZE = DetailResearchGame.SAMPLE_SIZE * PIXEL_SIZE;
    private static final int SAMPLE_RADIUS = FRAME_SIZE / 2;
    private static final float SCAN_RADIUS = SAMPLE_RADIUS + PIXEL_SIZE / 2F;
    private static final int SHUTTER_TIME_MS = 250;
    private static final int SCAN_CLOSURE_MS = 500;
    private static final ScanSample GUIDE_SAMPLE = ScanSample.centered(0, 12, 15, DetailResearchGame.SAMPLE_SIZE);

    private ScanSample previous;
    private Vec2 hint;
    private long changeTime;
    private float matchFlash;
    private int frameColor;
    private float shutterFade;
    private ResourceLocation scanTexture;
    private final Set<ScanSample> scans = new HashSet<>();
    private List<ScanSample> closingScans = List.of();
    private float closingRadius;

    public DetailResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);

        guideScenes = List.of(this::showMatch, this::showMiss);
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        super.initGame(pattern);

        previous = null;
        hint = null;
        closingScans = List.of();
    }

    @Override
    protected void syncProgress(ResearchData research) {
        var remaining = DetailResearchGame.getRemaining(research);
        var next = remaining.isEmpty() ? null : ScanSample.get(research, remaining.getFirst(), DetailResearchGame.SAMPLE_SIZE);

        updateSample(next, remaining);
    }

    @Override
    protected void onGameCompleted(ResearchComponent previous) {
        updateSample(null, List.of());
    }

    private void updateSample(ScanSample next, List<Integer> remaining) {
        if (current == null)
            scans.removeIf(scan -> next == null || scan.star() != next.star());

        if (!Objects.equals(current, next)) {
            if (current != null && next != null)
                onSamplesChanged();

            if (hint != null)
                closeCircle(hint, FRAME_SIZE);

            clearStatusMessage();
            focus = null;
            shutter = null;
            previous = current;
            current = next;
            changeTime = Util.getMillis();

            closingScans = previous != null ? List.copyOf(scans) : List.of();

            if (!closingScans.isEmpty()) {
                scans.clear();

                var star = stars.get(previous.star());
                var maxDistanceSqr = 0F;

                for (var scan : closingScans)
                    maxDistanceSqr = Math.max(maxDistanceSqr, centerOf(scan).distanceToSqr(star));

                closingRadius = Mth.sqrt(maxDistanceSqr) + SCAN_RADIUS * Mth.SQRT_OF_TWO;
            }
        } else if (hint == null && isSampleHinted()) {
            for (var scan : scans) {
                var center = centerOf(scan);

                closeOpening(mask -> maskSquare(mask, center, SCAN_RADIUS, SCAN_RADIUS / 2F, null, 0F));
            }

            scans.clear();
        }

        hint = isSampleHinted() ? centerOf(current) : null;

        for (var entry : widgets.entrySet()) {
            var widget = entry.getValue();
            var visible = !remaining.contains(entry.getKey());

            if (!widget.visible && visible)
                widget.flash();

            widget.visible = visible;
        }
    }

    @Override
    protected boolean isAnimating() {
        return !closingScans.isEmpty() && Util.getMillis() - changeTime < SCAN_CLOSURE_MS;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && isChangingSamples() && onCard(cursor(mouseX, mouseY)))
            return true;

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderCard(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderCard(guiGraphics, mouseX, mouseY, partialTick);

        var now = Util.getMillis();

        if (!cardTexture.equals(scanTexture)) {
            scanTexture = cardTexture;
            scans.clear();
            closingScans = List.of();
        }

        matchFlash = previous == null ? 0F : widgets.get(previous.star()).getFlash();

        if (matchFlash > 0F) {
            var left = cardLeft() + previous.x() * PIXEL_SIZE;
            var top = cardTop() + previous.y() * PIXEL_SIZE;
            var radius = SAMPLE_RADIUS + PIXEL_SIZE * (1F - matchFlash);

            guiGraphics.fill(left, top, left + FRAME_SIZE, top + FRAME_SIZE, FastColor.ARGB32.color((int) (80 * matchFlash), 0x8CFFDB));
            enableCardScissor(guiGraphics);
            drawReticle(guiGraphics.pose(), centerOf(previous), radius, FastColor.ARGB32.lerp(matchFlash, 0x008CFFDB, 0xFFFFFFFF));
            guiGraphics.disableScissor();
        }

        shutterFade = shutter == null ? 0F : 1F - (float) Mth.smoothstep(Math.min(1F, (now - shutterTime) / (float) SHUTTER_TIME_MS));

        if (current == null) {
            frame = null;

            return;
        }

        var sample = followFrame();

        frameColor = focus == null ? 0xFFFFFFFF : 0xFF91F6FF;

        if (shutterFade > 0F && !shutter.equals(current) && shutter.equals(sample))
            frameColor = FastColor.ARGB32.lerp(shutterFade, 0xFFFFFFFF, 0xFFFF725A);
    }

    @Override
    protected void buildGoal(GoalLayout goal) {
        super.buildGoal(goal);

        if (current != null)
            goal.samples(SAMPLE_WIDTH, this::drawGoalSample);
    }

    private void drawGoalSample(GuiGraphics guiGraphics, int top) {
        var pose = guiGraphics.pose();
        var left = x + PAGE_CENTER - SAMPLE_WIDTH / 2;

        guiGraphics.fill(left, top, left + SAMPLE_WIDTH, top + SAMPLE_WIDTH, 0xFF28162D);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        drawSample(pose, current, left, top, SAMPLE_SCALE, SAMPLE_WIDTH, 1F);
        drawSampleBurn(pose, left, top, SAMPLE_WIDTH);
    }

    @Override
    protected List<ResearchCounter> getCounters() {
        return List.of(starCounter());
    }

    @Override
    protected void drawStarMask(BufferBuilder mask, float expansion) {
        super.drawStarMask(mask, expansion);

        for (var scan : scans)
            maskSquare(mask, centerOf(scan), SCAN_RADIUS, SCAN_RADIUS / 2F, null, 0F);

        var progress = (Util.getMillis() - changeTime) / (float) SCAN_CLOSURE_MS;

        if (!closingScans.isEmpty() && progress < 1F) {
            var star = stars.get(previous.star());
            var radius = closingRadius * (float) Mth.smoothstep(1F - progress);

            for (var scan : closingScans)
                maskSquare(mask, centerOf(scan), SCAN_RADIUS, SCAN_RADIUS / 2F, star, radius);
        }

        if (shutterFade > 0F)
            revealFrame(mask, centerOf(shutter), shutterFade);

        if (matchFlash > 0F)
            revealFrame(mask, centerOf(previous), matchFlash);

        if (hint != null)
            maskSegment(mask, hint, hint, FRAME_SIZE, 1F, 1F);
    }

    @Override
    protected void drawCursorMask(BufferBuilder mask, Vec2 cursor) {
        super.drawCursorMask(mask, cursor);

        if (frame != null)
            revealFrame(mask, frame, 1F);
    }

    private void revealFrame(BufferBuilder mask, Vec2 center, float strength) {
        maskSegment(mask, center, center, SAMPLE_RADIUS * Mth.SQRT_OF_TWO + PIXEL_SIZE, strength, strength);
    }

    @Override
    protected void renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var pose = guiGraphics.pose();

        enableCardScissor(guiGraphics);

        if (focus != null) {
            drawProjection(guiGraphics, frame, focusProgress(), 1F, false);
        } else if (shutterFade > 0F) {
            var missed = !shutter.equals(current);

            drawProjection(guiGraphics, centerOf(shutter), missed ? shutterFade : 1F, shutterFade, missed);
        }

        if (frame != null)
            drawReticle(pose, frame, SAMPLE_RADIUS, frameColor);

        guiGraphics.disableScissor();
    }

    @Override
    protected void capture() {
        scans.add(focus);

        if (!focus.equals(current))
            showMistake("missed");

        super.capture();
    }

    private void showMatch(ResearchGuide guide) {
        var mouse = guideCursor(guide);

        guide.card(GUIDE_CARD_LEFT, 1, mask -> {
            guide.reveal(mask, mouse, 5F);

            if (guide.time() >= GUIDE_SCAN_END)
                guide.reveal(mask, GUIDE_SAMPLE.center(), 4F);
        });

        drawGuideScan(guide, GUIDE_SAMPLE, 4, mouse, true, 1F);
    }

    private void showMiss(ResearchGuide guide) {
        var focusTime = FOCUS_TIME_MS / 1000F;
        var shutterTime = SHUTTER_TIME_MS / 1000F;
        var size = GUIDE_SAMPLE.size();
        var firstEnd = 0.3F + focusTime;
        var secondStart = firstEnd + shutterTime + 0.5F;
        var secondEnd = secondStart + focusTime;
        var first = guide.progress(0.3F, firstEnd);
        var move = guide.progress(firstEnd + shutterTime, secondStart);
        var second = guide.progress(secondStart, secondEnd);
        var leave = guide.progress(secondEnd + shutterTime, secondEnd + shutterTime + 0.55F);
        var focus = first < 1F ? first : second;
        var shot = guide.time() < secondStart ? firstEnd : secondEnd;
        var fade = guide.time() < shot ? 0F : 1F - guide.progress(shot, shot + shutterTime);
        var point = new Vec2(12 + 2 * size * move, 14);
        var mouse = new Vec2(point.x + 16 * leave, point.y + 5 * leave);
        var radius = size + 1F;

        guide.frame(2, 1, 36, 30);
        guide.picture(2, 1, 2, 8, 18, 15, 2);
        guide.fog(2, 1, 36, 30, mask -> {
            if (mouse.x < 36)
                guide.reveal(mask, mouse, 10F);

            if (first == 1F)
                guide.revealSquare(mask, new Vec2(12, 14), radius, radius / 2F);

            if (second == 1F)
                guide.revealSquare(mask, point, radius, radius / 2F);
        });

        guide.sample(60, GUIDE_SAMPLE.x(), GUIDE_SAMPLE.y(), size, 4);
        var held = focus > 0F && focus < 1F;

        if (held || fade > 0F)
            drawProjection(guide.graphics(), GUIDE_SAMPLE, 2, 2 + point.x, 15, held ? focus : fade, held ? 1F : fade, !held);

        if (mouse.x < 36) {
            var color = held ? 0xFF91F6FF : FastColor.ARGB32.lerp(fade, 0xFFFFFFFF, 0xFFFF725A);

            guide.corners(2 + Math.min(36 - radius, mouse.x), 1 + mouse.y, radius, radius, color);
        }

        guide.cursor(2 + mouse.x, 1 + mouse.y, held);
    }
}
