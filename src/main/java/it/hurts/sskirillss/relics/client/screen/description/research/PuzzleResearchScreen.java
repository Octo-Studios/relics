package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.PuzzleGrid;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.PuzzleResearchGame;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class PuzzleResearchScreen extends AbilityResearchScreen {
    private static final int SELECTED_COLOR = 0xFFFFF294;
    private static final int ADJACENT_COLOR = 0xFFA7EBFA;
    private static final int HOVER_COLOR = 0xFFFFF7EE;
    private static final int SWAP_TIME_MS = 350;
    private static final int APPROACH_TICKS = 3;
    private static final int HINT_COLOR = 0xFFFFDC68;
    private static final int GUIDE_CENTER = ResearchGuide.CONTENT_WIDTH / 2;
    private static final int GUIDE_SIZE = ResearchGuide.CONTENT_HEIGHT;
    private static final PuzzleGrid.Cell LEFT_TILE = new PuzzleGrid.Cell(GUIDE_CENTER - GUIDE_SIZE, 0, GUIDE_SIZE, GUIDE_SIZE);
    private static final PuzzleGrid.Cell RIGHT_TILE = new PuzzleGrid.Cell(GUIDE_CENTER, 0, GUIDE_SIZE, GUIDE_SIZE);

    private final PuzzleGrid grid = new PuzzleGrid(PIXEL_SIZE);
    private final List<Swap> swaps = new ArrayList<>();
    private final ArrayDeque<List<Integer>> queued = new ArrayDeque<>();
    private ResearchTemplate pattern;
    private List<Integer> order;
    private int placed;
    private Swap selection;
    private Swap submitted;
    private long revealTime;
    private int hovered;
    private int pressed;
    private int hint;

    public PuzzleResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);

        guideScenes = List.of(this::showPuzzle);
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        this.pattern = pattern;
        order = null;
        selection = null;
        submitted = null;
        pressed = -1;
        revealTime = 0L;

        swaps.clear();
        queued.clear();

        for (var widget : widgets.values())
            widget.visible = false;

        fogParticles.setParticleScale(2F);
    }

    @Override
    protected void syncProgress(ResearchData research) {
        hint = PuzzleResearchGame.getHint(research);

        updateOrder(PuzzleResearchGame.getOrder(research));
    }

    @Override
    protected void onGameCompleted(ResearchComponent previous) {
        hint = -1;
        queued.clear();
        pressed = -1;

        if (selection != null)
            cancelSelection();

        updateOrder(PuzzleResearchGame.SOLVED);
    }

    private void updateOrder(List<Integer> next) {
        if (next.equals(order))
            return;

        if (submitted != null) {
            submitted.start = Util.getMillis();
            submitted = null;
        }

        order = next;

        updateStars();
        submitNext();
    }

    private void updateStars() {
        var settled = new ArrayList<>(order);

        for (var i = 0; i < settled.size(); i++)
            if (isMoving(i))
                settled.set(i, -1);

        placed = PuzzleResearchGame.countPlaced(settled);

        for (var star : pattern.getStars().values()) {
            var widget = widgets.get(star.getIndex());
            var visible = PuzzleResearchGame.isRevealed(star, settled);

            if (visible && !widget.visible)
                widget.setRevealTime(revealTime);
            else if (!visible && widget.visible)
                closeCircle(stars.get(star.getIndex()), STAR_RADIUS * widget.getRevealProgress());

            widget.visible = visible;
        }
    }

    @Override
    protected List<ResearchCounter> getCounters() {
        return List.of(starCounter(), new ResearchCounter(ResearchCounter.Icon.TILES, "tiles", placed, order.size()));
    }

    @Override
    protected boolean isAnimating() {
        return !swaps.isEmpty() || widgets.values().stream().anyMatch(widget -> widget.visible && widget.getRevealProgress() < 1F);
    }

    @Override
    protected float getCursorRadius() {
        var swap = swapAt(hovered);

        return super.getCursorRadius() * (pressed >= 0 || swap == null ? 1F : 1F - Mth.sin(swap.progress * Mth.PI));
    }

    @Override
    protected void drawStarMask(BufferBuilder mask, float expansion) {
        super.drawStarMask(mask, expansion);

        for (var i = 0; i < order.size(); i++) {
            if (i % 2 == 0)
                maskEdge(mask, i, i + 1);

            if (i + 2 < order.size())
                maskEdge(mask, i, i + 2);
        }

        for (var swap : swaps) {
            if (swap.lift == 0F)
                continue;

            maskSwap(mask, swap);
        }
    }

    private void maskSwap(BufferBuilder mask, Swap swap) {
        maskTile(mask, swap.cell(swap.first), swap.lift);
        maskTile(mask, swap.cell(swap.second), swap.lift);
    }

    private void maskTile(BufferBuilder mask, PuzzleGrid.Cell cell, float lift) {
        var center = cell.center();

        maskSegment(mask, center, center, Math.min(cell.width(), cell.height()) / 2F, lift, lift);
    }

    private boolean isSolved() {
        return lastResearch.isStarsFound() || lastResearch.isResearched();
    }

    private Swap swapAt(int index) {
        for (var swap : swaps)
            if (swap.first == index || swap.second == index)
                return swap;

        return null;
    }

    private boolean isMoving(int index) {
        return swapAt(index) != null;
    }

    private boolean isPlaced(int index) {
        return order.get(index) == index && !isMoving(index);
    }

    private void selectSwap(int first, int second) {
        if (selection != null && selection.first == first && selection.second == second)
            return;

        var replacing = selection != null;

        if (replacing)
            cancelSelection();

        if (swapAt(first) == null && swapAt(second) == null) {
            selection = new Swap(first, second);

            swaps.add(selection);
        } else if (!replacing)
            return;

        updateStars();
    }

    private void cancelSelection() {
        var swap = selection;

        if (swap.lift > 0F)
            closeOpening(mask -> maskSwap(mask, swap));

        swaps.remove(swap);
        selection = null;
    }

    private void submitNext() {
        if (submitted != null || queued.isEmpty())
            return;

        var pair = queued.getFirst();

        selectSwap(pair.getFirst(), pair.getLast());

        if (selection == null)
            return;

        submitted = selection;
        selection = null;

        submitAction(queued.removeFirst());
    }

    private void updateSelection() {
        var adjacent = PuzzleResearchGame.areAdjacent(pressed, hovered);

        if (adjacent)
            selectSwap(pressed, hovered);

        if (selection == null)
            return;

        var step = minecraft.getTimer().getRealtimeDeltaTicks() / APPROACH_TICKS;

        selection.approach = Mth.clamp(selection.approach + (adjacent ? step : -step), 0F, 1F);

        if (!adjacent && selection.approach == 0F) {
            swaps.remove(selection);
            selection = null;

            updateStars();
        }
    }

    private static float swapTravel(float progress, float approach) {
        return Mth.lerp(progress, (float) Mth.smoothstep(approach) * 0.16F, 1F);
    }

    private void updateMovement() {
        if (queued.isEmpty())
            updateSelection();

        var now = Util.getMillis();
        var landed = false;

        for (var i = swaps.size() - 1; i >= 0; i--) {
            var swap = swaps.get(i);

            if (swap.start != 0L)
                swap.progress = (float) Mth.smoothstep(Math.min(1F, (now - swap.start) / (float) SWAP_TIME_MS));

            if (swap.progress == 1F) {
                swaps.remove(i);
                landed = true;
            } else {
                swap.travel = swapTravel(swap.progress, swap.approach);
                swap.lift = Mth.sin(swap.travel * Mth.PI);
            }
        }

        if (!landed)
            return;

        revealTime = now;

        updateStars();
        submitNext();
    }

    @Override
    protected void renderCard(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var pose = guiGraphics.pose();

        hovered = grid.index(cursor(mouseX, mouseY));

        updateMovement();

        pushCard(guiGraphics);

        GUIRenderer.begin(DescriptionTextures.RESEARCH_FOG, pose)
                .anchor(SpriteAnchor.TOP_LEFT)
                .texSize(CARD_WIDTH, CARD_HEIGHT)
                .end();

        for (var i = 0; i < order.size(); i++)
            if (!isMoving(i))
                drawTile(guiGraphics, order.get(i), grid.cell(i), isPlaced(i) ? 1F : 0.8F);

        for (var swap : swaps) {
            drawMovingTile(guiGraphics, swap, swap.first, swap.second);
            drawMovingTile(guiGraphics, swap, swap.second, swap.first);
        }

        popCard(guiGraphics);
    }

    private void drawMovingTile(GuiGraphics guiGraphics, Swap swap, int from, int to) {
        var id = order.get(swap.start == 0L ? from : to);
        var brightness = Mth.lerp(swap.progress, id == from ? 1F : 0.8F, id == to ? 1F : 0.8F);

        drawTile(guiGraphics, id, swap.cell(to), brightness);
    }

    private void drawTile(GuiGraphics guiGraphics, int id, PuzzleGrid.Cell target, float brightness) {
        var pose = guiGraphics.pose();
        var source = grid.cell(id);

        pose.pushPose();
        pose.translate(target.x(), target.y(), 0F);
        pose.scale(target.width() / source.width(), target.height() / source.height(), 1F);

        GUIRenderer.begin(cardTexture, pose)
                .anchor(SpriteAnchor.TOP_LEFT)
                .texSize(CARD_WIDTH, CARD_HEIGHT)
                .texOff((int) source.x(), (int) source.y())
                .patternSize((int) source.width(), (int) source.height())
                .color(brightness, brightness, brightness, 1F)
                .end();

        pose.popPose();
    }

    @Override
    protected void renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var pose = guiGraphics.pose();

        pushCard(guiGraphics);

        for (var swap : swaps)
            markSwap(pose, swap.cell(swap.second), swap.cell(swap.first), swap.progress);

        if (selection == null && !isSolved()) {
            var first = hint / order.size();
            var second = hint % order.size();
            var showHint = hint >= 0 && !isMoving(first) && !isMoving(second);

            if (showHint)
                drawHintEdge(pose, grid.cell(second), second == first + 1);

            for (var i = 0; i < order.size(); i++) {
                if (isMoving(i))
                    continue;

                var cell = grid.cell(i);

                if (i == pressed)
                    mark(pose, cell, SELECTED_COLOR);
                else if (pressed < 0 && i == hovered)
                    mark(pose, cell, HOVER_COLOR);
                else if (showHint && (i == first || i == second))
                    mark(pose, cell, HINT_COLOR);
                else if (PuzzleResearchGame.areAdjacent(pressed, i))
                    mark(pose, cell, ADJACENT_COLOR);
            }
        }

        popCard(guiGraphics);
    }

    private void drawHintEdge(PoseStack pose, PuzzleGrid.Cell cell, boolean vertical) {
        var length = (int) (vertical ? cell.height() : cell.width());

        pose.pushPose();
        pose.translate(cell.x(), vertical ? cell.y() + cell.height() : cell.y(), 0F);

        if (vertical)
            pose.mulPose(Axis.ZP.rotationDegrees(-90F));

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        GUIRenderer.begin(length == 55 ? DescriptionTextures.RESEARCH_PUZZLE_HINT_LONG : DescriptionTextures.RESEARCH_PUZZLE_HINT_SHORT, pose)
                .anchor(SpriteAnchor.CENTER_LEFT)
                .texSize(length, 2)
                .color(HINT_COLOR)
                .end();

        RenderSystem.disableBlend();
        pose.popPose();
    }

    private void maskEdge(BufferBuilder mask, int first, int second) {
        var swap = swapAt(first);

        if (isPlaced(first) && isPlaced(second) || swap != null && swap == swapAt(second))
            return;

        maskEdge(mask, grid.cell(second), second == first + 1);
    }

    private static void maskEdge(BufferBuilder mask, PuzzleGrid.Cell cell, boolean vertical) {
        if (vertical) {
            maskStrip(mask, cell.x() - 1, cell.y(), cell.x(), cell.y() + cell.height(), 0xDD);
            maskStrip(mask, cell.x(), cell.y(), cell.x() + 1, cell.y() + cell.height(), 0x80);
        } else {
            maskStrip(mask, cell.x(), cell.y() - 1, cell.x() + cell.width(), cell.y(), 0xDD);
            maskStrip(mask, cell.x(), cell.y(), cell.x() + cell.width(), cell.y() + 1, 0x80);
        }
    }

    private static void maskStrip(BufferBuilder mask, float left, float top, float right, float bottom, int alpha) {
        for (var i = 0; i < 4; i++)
            mask.addVertex(left, top, -alpha).setUv(right, bottom).setColor(-1);
    }

    private void markSwap(PoseStack pose, PuzzleGrid.Cell selected, PuzzleGrid.Cell adjacent, float progress) {
        var alpha = (int) (255 * (1F - progress * progress));

        mark(pose, selected, FastColor.ARGB32.color(alpha, SELECTED_COLOR));
        mark(pose, adjacent, FastColor.ARGB32.color(alpha, ADJACENT_COLOR));
    }

    private void mark(PoseStack pose, PuzzleGrid.Cell cell, int color) {
        var halfWidth = cell.width() / 2F;
        var halfHeight = cell.height() / 2F;

        drawCorners(pose, cell.x() + halfWidth, cell.y() + halfHeight, halfWidth - 2, halfHeight - 2, color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var index = grid.index(cursor(mouseX, mouseY));

        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || index < 0 || isSolved())
            return super.mouseClicked(mouseX, mouseY, button);

        clearStatusMessage();
        pressed = index;

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || pressed < 0)
            return super.mouseReleased(mouseX, mouseY, button);

        var index = grid.index(cursor(mouseX, mouseY));
        var start = pressed;

        pressed = -1;

        if (PuzzleResearchGame.areAdjacent(start, index)) {
            queued.addLast(List.of(start, index));

            submitNext();
        } else if (index >= 0 && index != start)
            showMistake("not_adjacent");

        return true;
    }

    private void showPuzzle(ResearchGuide guide) {
        var graphics = guide.graphics();
        var time = guide.time();
        var drag = 1F - guide.progress(0.1F, 0.8F) + guide.progress(1.1F, 2F);
        var release = 2.1F;
        var landing = release + SWAP_TIME_MS / 1000F;
        var pressed = time >= 0.9F && time < release;
        var approach = Mth.clamp((time - 1.55F) * 1000F / (APPROACH_TICKS * SharedConstants.MILLIS_PER_TICK), 0F, 1F);
        var swap = guide.progress(release, landing);
        var travel = swapTravel(swap, approach);
        var lift = swap == 1F ? 0F : Mth.sin(travel * Mth.PI);
        var selected = LEFT_TILE.exchange(RIGHT_TILE, travel, lift);
        var adjacent = RIGHT_TILE.exchange(LEFT_TILE, travel, lift);
        var x = GUIDE_CENTER + GUIDE_SIZE * (drag - 0.5F) + 8 * swap;
        var y = GUIDE_SIZE / 2;
        var brightness = Mth.lerp(swap, 0.8F, 1F);
        var reveal = guide.starReveal(landing);

        drawTile(graphics, 3, selected, brightness);
        drawTile(graphics, 2, adjacent, brightness);

        guide.fog(mask -> {
            guide.reveal(mask, new Vec2(x, y), 12F * (1F - Mth.sin(swap * Mth.PI)));

            if (approach == 0F)
                maskEdge(mask, RIGHT_TILE, true);

            if (lift > 0F) {
                maskTile(mask, selected, lift);
                maskTile(mask, adjacent, lift);
            } else if (reveal > 0F)
                guide.reveal(mask, new Vec2(GUIDE_CENTER, y), 12F * reveal);
        });

        if (pressed || lift > 0F)
            markSwap(graphics.pose(), selected, adjacent, swap);
        else
            mark(graphics.pose(), x < GUIDE_CENTER ? LEFT_TILE : RIGHT_TILE, HOVER_COLOR);

        if (reveal > 0F)
            guide.star(GUIDE_CENTER, y, reveal);

        guide.cursor(x, y, pressed);
    }

    private class Swap {
        private final int first;
        private final int second;
        private long start;
        private float approach;
        private float progress;
        private float travel;
        private float lift;

        private Swap(int first, int second) {
            this.first = first;
            this.second = second;
        }

        private PuzzleGrid.Cell cell(int index) {
            var from = index == first ? second : first;

            return grid.cell(from).exchange(grid.cell(index), travel, lift);
        }
    }
}
