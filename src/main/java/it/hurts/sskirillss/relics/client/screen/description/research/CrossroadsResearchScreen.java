package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.CrossroadsClues;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.CrossroadsResearchGame;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@OnlyIn(Dist.CLIENT)
public class CrossroadsResearchScreen extends AbilityResearchScreen {
    private static final float HINT_RADIUS = CrossroadsClues.SIZE / 2F;

    private static final int TICK_SIZE = 5;
    private static final Vec2 GUIDE_CROSSING = new Vec2(16, 18);
    private static final CrossroadsClues GUIDE_CLUES = CrossroadsClues.create(GUIDE_CROSSING.scale(ResearchTemplate.CARD_SCALE), 0L);
    private static final Vec2 GUIDE_COLUMN = GUIDE_CLUES.column().center().scale(1F / ResearchTemplate.CARD_SCALE);
    private static final Vec2 GUIDE_ROW = GUIDE_CLUES.row().center().scale(1F / ResearchTemplate.CARD_SCALE);

    private final List<Vec2> hints = new ArrayList<>();
    private Integer current;
    private Integer hit;
    private CrossroadsClues clues;
    private Vec2 pointer;
    private Vec2 aiming;
    private long aimTime;

    public CrossroadsResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);

        guideScenes = List.of(this::showFragments, this::showCrossroads);
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        current = null;
        hit = null;
        pointer = null;
        hints.clear();
    }

    @Override
    protected void syncProgress(ResearchData research) {
        updateClues(CrossroadsResearchGame.getRemaining(research));
    }

    @Override
    protected void onGameCompleted(ResearchComponent previous) {
        updateClues(List.of());
    }

    private void updateClues(List<Integer> remaining) {
        var next = remaining.isEmpty() ? null : remaining.getFirst();

        for (var entry : widgets.entrySet()) {
            var widget = entry.getValue();
            var visible = !remaining.contains(entry.getKey());

            if (current != null && visible && !widget.visible) {
                widget.setRevealTime(Util.getMillis());
                widget.flash();
            }

            widget.visible = visible;
        }

        if (!Objects.equals(current, next)) {
            if (current != null && next != null)
                onSamplesChanged();

            for (var hint : hints)
                closeOpening(mask -> maskSquare(mask, hint, HINT_RADIUS + 2F, 2F, null, 0F));

            hit = current;
            current = next;
            clues = current == null ? null : CrossroadsClues.create(stars.get(current), getResearch().getGameSeed() + current);
            aiming = null;
            clearStatusMessage();
        }

        hints.clear();

        if (current == null || !getHints().contains(current))
            return;

        for (var clue : List.of(clues.column(), clues.row()))
            hints.add(clue.center());
    }

    @Override
    protected boolean isAnimating() {
        return widgets.values().stream().anyMatch(widget -> widget.getRevealProgress() < 1F);
    }

    @Override
    protected List<ResearchCounter> getCounters() {
        return List.of(starCounter());
    }

    private Vec2 pointAt(double mouseX, double mouseY) {
        var point = cursor((int) mouseX, (int) mouseY);

        return onCard(point) ? point : null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var point = pointAt(mouseX, mouseY);

        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || clues == null || point == null)
            return super.mouseClicked(mouseX, mouseY, button);

        if (isChangingSamples())
            return true;

        aiming = point;
        aimTime = Util.getMillis();
        clearStatusMessage();

        return true;
    }

    private boolean onTarget(double mouseX, double mouseY) {
        var point = pointAt(mouseX, mouseY);

        return point != null && Math.abs(point.x - aiming.x) <= PIXEL_SIZE / 2 && Math.abs(point.y - aiming.y) <= PIXEL_SIZE / 2;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (aiming == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);

        if (!onTarget(mouseX, mouseY))
            aiming = null;

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (aiming == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return super.mouseReleased(mouseX, mouseY, button);

        finishAim(minecraft.isWindowActive() && onTarget(mouseX, mouseY));

        return true;
    }

    @Override
    public void tick() {
        super.tick();

        if (aiming == null || minecraft.screen != this)
            return;

        var held = minecraft.isWindowActive() && GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (!held || Util.getMillis() - aimTime >= ScanResearchScreen.FOCUS_TIME_MS)
            finishAim(held);
    }

    private void finishAim(boolean held) {
        var point = aiming;

        aiming = null;

        if (!held || Util.getMillis() - aimTime < ScanResearchScreen.FOCUS_TIME_MS)
            return;

        var star = stars.get(current);
        var missedColumn = Math.abs(point.x - star.x) > CrossroadsResearchGame.TOLERANCE;
        var missedRow = Math.abs(point.y - star.y) > CrossroadsResearchGame.TOLERANCE;

        if (missedColumn)
            showMistake(missedRow ? "both" : "column");
        else if (missedRow)
            showMistake("row");

        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.TRIPWIRE_CLICK_ON, 1.5F, 0.6F));
        submitAction(List.of(current, (int) point.x, (int) point.y));
    }

    @Override
    protected float cardBrightness(float partialTick) {
        return 1F;
    }

    @Override
    protected void renderCard(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderCard(guiGraphics, mouseX, mouseY, partialTick);

        var next = clues == null ? null : aiming == null ? pointAt(mouseX, mouseY) : aiming;

        if (next == null && pointer != null) {
            var last = pointer;

            closeOpening(mask -> maskAxes(mask, last));
        }

        pointer = next;
    }

    @Override
    protected void drawStarMask(BufferBuilder mask, float expansion) {
        super.drawStarMask(mask, expansion);

        for (var hint : hints)
            maskSquare(mask, hint, HINT_RADIUS + 2F, 2F, null, 0F);
    }

    @Override
    protected void drawCursorMask(BufferBuilder mask, Vec2 cursor) {
        super.drawCursorMask(mask, cursor);

        if (pointer != null)
            maskAxes(mask, pointer);
    }

    private void maskAxes(BufferBuilder mask, Vec2 point) {
        maskSegment(mask, new Vec2(point.x, 0), new Vec2(point.x, CARD_HEIGHT), PIXEL_SIZE, 1F, 1F);
        maskSegment(mask, new Vec2(0, point.y), new Vec2(CARD_WIDTH, point.y), PIXEL_SIZE, 1F, 1F);
    }

    @Override
    protected void renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var pose = guiGraphics.pose();

        pushCard(guiGraphics);

        for (var hint : hints)
            drawCorners(pose, hint.x, hint.y, HINT_RADIUS, HINT_RADIUS, 0xFFFFDC77);

        var reveal = hit == null ? 1F : widgets.get(hit).getRevealProgress();

        if (clues != null && pointer != null) {
            drawAxes(guiGraphics, (int) pointer.x, (int) pointer.y, CARD_WIDTH, CARD_HEIGHT);

            if (aiming != null) {
                var progress = (float) Mth.smoothstep(Math.min(1F, (Util.getMillis() - aimTime) / (float) ScanResearchScreen.FOCUS_TIME_MS));

                drawCrosshair(pose, aiming, PIXEL_SIZE * (1F - progress), 0xFF91F6FF);
            } else if (reveal == 1F)
                drawCrosshair(pose, pointer, 0F, 0xFFFFDC77);
        }

        if (reveal < 1F)
            drawCrosshair(pose, stars.get(hit), 2F * PIXEL_SIZE * reveal, FastColor.ARGB32.color((int) (255 * (1F - reveal)), 0x8CFFDB));

        popCard(guiGraphics);
    }

    private static void drawAxes(GuiGraphics graphics, int x, int y, int width, int height) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        drawAxis(graphics, x, y, width);

        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(0F, height, 0F);
        pose.mulPose(Axis.ZP.rotationDegrees(-90F));

        drawAxis(graphics, height - 1 - y, x, height);

        pose.popPose();
        RenderSystem.disableBlend();
    }

    private static void drawAxis(GuiGraphics graphics, int x, int y, int width) {
        var top = Math.max(0, y - 1);
        var rows = y - top + 1;

        if (x > 2)
            graphics.blit(DescriptionTextures.RESEARCH_CROSS_AXIS, 0, top, 0, 2 - rows, x - 2, rows, 160, 2);

        var right = width - x - 3;

        if (right > 0)
            graphics.blit(DescriptionTextures.RESEARCH_CROSS_AXIS, x + 3, top, 160 - right, 2 - rows, right, rows, 160, 2);
    }

    private void drawCrosshair(PoseStack pose, Vec2 point, float offset, int color) {
        var radius = 9.5F + offset;

        drawCorners(pose, point.x + 0.5F, point.y + 0.5F, radius, radius, color);
    }

    private static void drawTicks(GuiGraphics graphics, int x, int y, int size, int offset, boolean vertical) {
        RenderSystem.enableBlend();

        if (vertical) {
            drawTick(graphics, x + offset - TICK_SIZE / 2, y - TICK_SIZE, DescriptionTextures.RESEARCH_SAMPLE_TICK_TOP);
            drawTick(graphics, x + offset - TICK_SIZE / 2, y + size, DescriptionTextures.RESEARCH_SAMPLE_TICK_BOTTOM);
        } else {
            drawTick(graphics, x - TICK_SIZE, y + offset - TICK_SIZE / 2, DescriptionTextures.RESEARCH_SAMPLE_TICK_LEFT);
            drawTick(graphics, x + size, y + offset - TICK_SIZE / 2, DescriptionTextures.RESEARCH_SAMPLE_TICK_RIGHT);
        }

        RenderSystem.disableBlend();
    }

    private static void drawTick(GuiGraphics graphics, int x, int y, ResourceLocation texture) {
        drawMarkerGlow(graphics.pose(), x + TICK_SIZE / 2F, y + TICK_SIZE / 2F, TICK_SIZE, 14.5F, 0xFFCC33, texture.hashCode());
        graphics.blit(texture, x, y, 0, 0, TICK_SIZE, TICK_SIZE, TICK_SIZE, TICK_SIZE);
    }

    @Override
    protected void buildGoal(GoalLayout goal) {
        super.buildGoal(goal);

        if (clues == null)
            return;

        var size = CrossroadsClues.SIZE * 4 / PIXEL_SIZE;

        goal.samples(size, (graphics, top) -> {
            for (var i = 0; i < 2; i++) {
                var clue = i == 0 ? clues.column() : clues.row();
                var left = x + PAGE_CENTER + (i == 0 ? -22 : 22) - size / 2;

                graphics.blit(cardTexture, left, top, size, size, clue.x(), clue.y(), CrossroadsClues.SIZE, CrossroadsClues.SIZE, CARD_WIDTH, CARD_HEIGHT);
                drawSampleBurn(graphics.pose(), left, top, size);

                if (!isChangingSamples())
                    drawTicks(graphics, left, top, size, Math.round((float) clue.tick() * size / CrossroadsClues.SIZE), i == 0);
            }
        });
    }

    private void showFragments(ResearchGuide guide) {
        var first = guide.progress(0.2F, 1.1F);
        var second = guide.progress(1.8F, 2.6F);

        showAim(guide, Mth.lerp(second, Mth.lerp(first, 4F, GUIDE_COLUMN.x), GUIDE_ROW.x),
                Mth.lerp(second, Mth.lerp(first, 15F, GUIDE_COLUMN.y), GUIDE_ROW.y), false);
    }

    private void showCrossroads(ResearchGuide guide) {
        showAim(guide, Mth.lerp(guide.progress(0.3F, 1.6F), GUIDE_ROW.x, GUIDE_CROSSING.x), GUIDE_CROSSING.y, true);
    }

    private void showAim(ResearchGuide guide, float x, float y, boolean scan) {
        var graphics = guide.graphics();
        var pose = graphics.pose();
        var left = 2;
        var end = 1.8F + ScanResearchScreen.FOCUS_TIME_MS / 1000F;
        var focus = scan ? guide.progress(1.8F, end) : 0F;
        var held = focus > 0F && focus < 1F;
        var reveal = scan ? guide.starReveal(end) : 0F;
        var point = new Vec2(Math.round(x), Math.round(y));

        guide.card(left, 1, mask -> {
            guide.reveal(mask, point, 4F);
            guide.reveal(mask, new Vec2(point.x, 0), new Vec2(point.x, ResearchTemplate.CARD_HEIGHT), 1F);
            guide.reveal(mask, new Vec2(0, point.y), new Vec2(ResearchTemplate.CARD_WIDTH, point.y), 1F);
        });

        var size = CrossroadsClues.SIZE / ResearchTemplate.CARD_SCALE;

        for (var i = 0; i < 2; i++) {
            var clue = i == 0 ? GUIDE_CLUES.column() : GUIDE_CLUES.row();
            var center = i == 0 ? 36 : 60;

            guide.sample(center, clue.x() / ResearchTemplate.CARD_SCALE, clue.y() / ResearchTemplate.CARD_SCALE, size, 2);
            drawTicks(graphics, center - size, 16 - size, size * 2, clue.tick() * 2 / ResearchTemplate.CARD_SCALE, i == 0);
        }

        if (reveal > 0F)
            guide.star(left + (int) GUIDE_CROSSING.x, 1 + (int) GUIDE_CROSSING.y, reveal);

        pose.pushPose();
        pose.translate(left, 1, 0F);
        drawAxes(graphics, (int) point.x, (int) point.y, ResearchTemplate.CARD_WIDTH, ResearchTemplate.CARD_HEIGHT);

        var radius = 4.5F;
        var color = 0xFFFFDC77;

        if (held) {
            radius += 1F - focus;
            color = 0xFF91F6FF;
        } else if (reveal > 0F && reveal < 1F) {
            radius += 2F * reveal;
            color = FastColor.ARGB32.color((int) (255 * (1F - reveal)), 0x8CFFDB);
        }

        guide.corners(point.x + 0.5F, point.y + 0.5F, radius, radius, color);
        pose.popPose();
        guide.cursor(left + x, 1 + y, held);
    }
}
