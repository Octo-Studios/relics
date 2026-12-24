package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.ShardThread;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.ShardGrid;
import it.hurts.sskirillss.relics.research.ShardResearchGame;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@OnlyIn(Dist.CLIENT)
public class ShardResearchScreen extends AbilityResearchScreen {
    private static final int COVERED_BEND_COLOR = 0xFF8AFF9C;
    private static final int REVEAL_TIME_MS = 600;
    private static final float MARKER_RADIUS = 14F;
    private static final int SAMPLE_SIZE = 8;
    private static final int SAMPLE_SCALE = 4;
    private static final int SAMPLE_WIDTH = SAMPLE_SIZE * SAMPLE_SCALE;
    private static final int STAR_SIZE = 9;
    private static final int BEND_SIZE = 8;
    private static final int BEND_CENTER = BEND_SIZE / 2 - 1;
    private static final int GUIDE_CELL = 12;
    private static final Vec2 GUIDE_WAYPOINT = new Vec2(37, 21);
    private static final List<Vec2> GUIDE_ROUTE = List.of(
            new Vec2(GUIDE_WAYPOINT.x - GUIDE_CELL, GUIDE_WAYPOINT.y - GUIDE_CELL),
            new Vec2(GUIDE_WAYPOINT.x - GUIDE_CELL, GUIDE_WAYPOINT.y),
            new Vec2(GUIDE_WAYPOINT.x + GUIDE_CELL, GUIDE_WAYPOINT.y),
            new Vec2(GUIDE_WAYPOINT.x + GUIDE_CELL, GUIDE_WAYPOINT.y - GUIDE_CELL));
    private static final List<Vec2> GUIDE_PAIR = List.of(GUIDE_ROUTE.getFirst(), GUIDE_ROUTE.getLast());
    private static final List<Vec2> GUIDE_TRIO = List.of(GUIDE_ROUTE.getFirst(), GUIDE_WAYPOINT, GUIDE_ROUTE.getLast());

    private final List<Vec2> route = new ArrayList<>();
    private List<Vec2> markers;
    private ShardResearchGame.Round current;
    private boolean bendsHinted;
    private ShardGrid grid;
    private ShardThread thread;
    private boolean drawing;
    private boolean missed;
    private long revealTime;
    private float revealProgress;
    private List<Vec2> revealed = List.of();
    private List<Vec2> previous = List.of();
    private float previousLength;

    public ShardResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);

        guideScenes = List.of(this::showBend, this::showShards);
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        current = null;
        bendsHinted = false;
        revealed = List.of();

        fogParticles.setParticleScale(2F);
    }

    @Override
    protected void syncProgress(ResearchData research) {
        var rounds = ShardResearchGame.rounds(research);
        var next = rounds.isEmpty() ? null : rounds.getFirst();
        var found = research.getGameProgress();

        var hinted = next != null && getHints().contains(next.hintId());

        for (var entry : widgets.entrySet())
            entry.getValue().visible = next == null || found.contains(entry.getKey());

        if (Objects.equals(current, next)) {
            bendsHinted = hinted;
            return;
        }

        changeRound(next, hinted);

        if (current == null)
            return;

        grid = ShardGrid.get(research, current);
        thread = new ShardThread(grid);
        markers = current.stars().stream().map(stars::get).toList();
    }

    @Override
    protected void onGameCompleted(ResearchComponent previous) {
        super.onGameCompleted(previous);
        changeRound(null, false);
    }

    private void changeRound(ShardResearchGame.Round next, boolean hinted) {
        if (current != null) {
            revealTime = Util.getMillis();

            if (next != null)
                onSamplesChanged(revealTime, REVEAL_TIME_MS);

            if (bendsHinted)
                for (var bend : grid.bends())
                    closeCircle(bendCenter(bend), BEND_SIZE);

            revealed = markers;
            previous = List.copyOf(route);
            previousLength = 0F;

            for (var i = 1; i < previous.size(); i++)
                previousLength += Mth.sqrt(previous.get(i - 1).distanceToSqr(previous.get(i)));

            for (var index : current.stars()) {
                var widget = widgets.get(index);

                widget.setRevealTime(revealTime);
                widget.flash();
            }
        }

        current = next;
        bendsHinted = hinted;
        clearStatusMessage();
        drawing = false;
        missed = false;
        route.clear();
    }

    private static List<Vec2> reelThread(List<Vec2> previous, float previousLength, float revealProgress) {
        var straight = (float) Mth.smoothstep(Math.min(1F, revealProgress * 2F));
        var length = previousLength * (1F - (float) Mth.smoothstep(revealProgress));
        var tail = previous.getFirst();
        var end = previous.getLast();
        var points = new ArrayList<Vec2>(previous.size());
        var distance = 0F;

        points.add(end);

        for (var i = previous.size() - 1; i > 0 && distance < length; i--) {
            var from = previous.get(i);
            var to = previous.get(i - 1);
            var span = Mth.sqrt(from.distanceToSqr(to));
            var fraction = Math.min(1F, (length - distance) / span);

            distance = Math.min(length, distance + span);

            var progress = distance / previousLength;
            var x = Mth.lerp(straight, Mth.lerp(fraction, from.x, to.x), Mth.lerp(progress, end.x, tail.x));
            var y = Mth.lerp(straight, Mth.lerp(fraction, from.y, to.y), Mth.lerp(progress, end.y, tail.y));

            points.add(new Vec2(x, y));
        }

        return points.reversed();
    }

    @Override
    protected boolean isAnimating() {
        return !revealed.isEmpty() && Util.getMillis() - revealTime < REVEAL_TIME_MS;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || current == null || isAnimating() || drawing || !thread.start(cursor(mouseX, mouseY)))
            return super.mouseClicked(mouseX, mouseY, button);

        drawing = true;
        missed = false;
        clearStatusMessage();

        closePath(route);
        updateRoute();

        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!drawing || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);

        drag(cursor(mouseX, mouseY));

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!drawing || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return super.mouseReleased(mouseX, mouseY, button);

        drag(cursor(mouseX, mouseY));

        if (drawing) {
            drawing = false;
            thread.release();
        }

        return true;
    }

    private void updateRoute() {
        route.clear();

        for (var node : thread.path())
            route.add(grid.point(node));

        if (!route.isEmpty() && !thread.tip().equals(route.getLast()))
            route.add(thread.tip());
    }

    private void drag(Vec2 point) {
        thread.drag(point);

        if (missed && thread.complete())
            return;

        updateRoute();

        if (!thread.complete()) {
            if (missed)
                clearStatusMessage();

            missed = false;

            return;
        }

        missed = !grid.accepts(thread.path());

        if (missed)
            showMistake("missed");
        else {
            var input = new ArrayList<>(thread.path());

            drawing = false;
            input.addFirst(current.id());
            submitAction(input);
        }
    }

    @Override
    protected float cardBrightness(float partialTick) {
        return 1F;
    }

    @Override
    protected void renderCard(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderCard(guiGraphics, mouseX, mouseY, partialTick);

        revealProgress = revealed.isEmpty() ? 1F : Math.min(1F, (Util.getMillis() - revealTime) / (float) REVEAL_TIME_MS);

        if (current == null || revealProgress < 1F)
            return;

        if (thread.retract()) {
            updateRoute();

            if (route.isEmpty() || thread.anchored())
                missed = false;
        }

        pushCard(guiGraphics);
        drawGrid(guiGraphics, PIXEL_SIZE);
        popCard(guiGraphics);
    }

    private void drawGrid(GuiGraphics guiGraphics, int scale) {
        for (var x : grid.columns())
            drawTileEdge(guiGraphics, x * scale, 0, ResearchTemplate.CARD_HEIGHT * scale, true);

        for (var y : grid.rows())
            drawTileEdge(guiGraphics, 0, y * scale, ResearchTemplate.CARD_WIDTH * scale, false);
    }

    private static void drawTileEdge(GuiGraphics guiGraphics, int x, int y, int length, boolean vertical) {
        var shadow = 0xDD140826;
        var light = 0x806C529B;

        if (vertical) {
            guiGraphics.fill(x - 1, y, x, y + length, shadow);
            guiGraphics.fill(x, y, x + 1, y + length, light);
        } else {
            guiGraphics.fill(x, y - 1, x + length, y, shadow);
            guiGraphics.fill(x, y, x + length, y + 1, light);
        }
    }

    @Override
    protected void collectPaths(List<List<Vec2>> paths, float partialTick) {
        super.collectPaths(paths, partialTick);

        if (revealProgress < 1F) {
            if (previous.size() > 1)
                paths.add(reelThread(previous, previousLength, revealProgress));

            return;
        }

        if (current == null)
            return;

        if (route.size() > 1)
            paths.add(route);
    }

    @Override
    protected boolean isActiveThread(List<Vec2> path) {
        return revealProgress < 1F || path == route;
    }

    @Override
    protected Vec2 threadOffset(Vec2 previous, Vec2 point, Vec2 next) {
        if (revealProgress < 1F || previous == point || point == next)
            return super.threadOffset(previous, point, next);

        return new Vec2(Mth.clamp(previous.y - next.y, -2F, 2F), Mth.clamp(next.x - previous.x, -2F, 2F));
    }

    @Override
    protected void drawStarMask(BufferBuilder mask, float expansion) {
        super.drawStarMask(mask, expansion);

        if (revealProgress < 1F) {
            var radius = Math.max(Mth.lerp(revealProgress, MARKER_RADIUS, STAR_RADIUS), 48F * Mth.sin(revealProgress * Mth.PI));

            for (var point : revealed)
                maskSegment(mask, point, point, radius, 1F, 1F);

            return;
        }

        if (current == null)
            return;

        for (var point : markers)
            maskSegment(mask, point, point, MARKER_RADIUS, 1F, 1F);

        if (bendsHinted) {
            for (var bend : grid.bends()) {
                var center = bendCenter(bend);

                maskSegment(mask, center, center, BEND_SIZE, 1F, 1F);
            }
        }
    }

    private Vec2 bendCenter(ShardGrid.Bend bend) {
        var point = grid.point(bend.node());

        return new Vec2(point.x + bend.dx() * BEND_CENTER, point.y + bend.dy() * BEND_CENTER);
    }

    @Override
    protected void renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (current == null || revealProgress < 1F)
            return;

        var pose = guiGraphics.pose();

        pushCard(guiGraphics);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        for (var point : markers)
            drawStar(pose, point.x, point.y);

        for (var bend : grid.bends()) {
            var covered = thread.covers(bend);

            if (!covered && !bendsHinted)
                continue;

            var point = grid.point(bend.node());

            drawBend(pose, point.x, point.y, bend.dx(), bend.dy(), covered ? COVERED_BEND_COLOR : 0xFFFFDC77);
        }

        if (route.size() > 1) {
            var tip = route.getLast();
            var mouse = cursor(mouseX, mouseY);

            if (drawing && !thread.complete() && !tip.equals(mouse) && tip.distanceToSqr(mouse) < ShardGrid.SIZE * ShardGrid.SIZE / 4F)
                drawThread(pose.last().pose(), List.of(tip, mouse), 0.6F, false);

            drawTip(pose, tip);
        }

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();

        popCard(guiGraphics);
    }

    private static void drawStar(PoseStack pose, float x, float y) {
        drawMarkerGlow(pose, x, y, STAR_SIZE, 13F, 0xD65AFF, (int) y * CARD_WIDTH + (int) x);

        var star = AstralSprites.begin(DescriptionTextures.RESEARCH_SHARD_STAR);

        AstralSprites.sprite(star, pose.last().pose(), x - STAR_SIZE / 2F, y - STAR_SIZE / 2F, STAR_SIZE, 1F);
        AstralSprites.end(star);
    }

    private static void drawTip(PoseStack pose, Vec2 tip) {
        GUIRenderer.begin(DescriptionTextures.RESEARCH_DOT, pose)
                .pos(tip.x, tip.y)
                .end();
    }

    private static void drawBend(PoseStack pose, float x, float y, int dx, int dy, int color) {
        drawMarkerGlow(pose, x, y, BEND_SIZE, 12F, color, (int) y * CARD_WIDTH + (int) x);

        pose.pushPose();
        pose.translate(x, y, 0F);
        pose.scale(dx, dy, 1F);

        GUIRenderer.begin(DescriptionTextures.RESEARCH_SCAN_CORNER, pose)
                .anchor(SpriteAnchor.TOP_LEFT)
                .texSize(BEND_SIZE, BEND_SIZE)
                .pos(-1, -1)
                .color(color)
                .end();

        pose.popPose();
    }

    @Override
    protected List<ResearchCounter> getCounters() {
        if (current == null)
            return List.of(starCounter());

        var covered = 0;

        for (var bend : grid.bends())
            if (thread.covers(bend))
                covered++;

        return List.of(starCounter(), new ResearchCounter(ResearchCounter.Icon.BENDS, "bends", covered, grid.bends().size()));
    }

    @Override
    protected void buildGoal(GoalLayout goal) {
        super.buildGoal(goal);

        if (current != null)
            goal.samples(SAMPLE_WIDTH, this::drawGoalSamples);
    }

    private void drawGoalSamples(GuiGraphics guiGraphics, int top) {
        var pose = guiGraphics.pose();

        for (var i = 0; i < grid.bends().size(); i++) {
            var bend = grid.bends().get(i);
            var point = grid.point(bend.node()).scale(1F / PIXEL_SIZE);
            var u = Mth.clamp((int) point.x - SAMPLE_SIZE / 2, 0, ResearchTemplate.CARD_WIDTH - SAMPLE_SIZE);
            var v = Mth.clamp((int) point.y - SAMPLE_SIZE / 2, 0, ResearchTemplate.CARD_HEIGHT - SAMPLE_SIZE);
            var left = x + PAGE_CENTER + (i == 0 ? -22 : 22) - SAMPLE_WIDTH / 2;
            var color = thread.covers(bend) ? COVERED_BEND_COLOR : missed ? 0xFFFF405A : 0xFFFFDC77;

            GUIRenderer.begin(cardTexture, pose)
                    .anchor(SpriteAnchor.TOP_LEFT)
                    .pos(left, top)
                    .texSize(ResearchTemplate.CARD_WIDTH * SAMPLE_SCALE, ResearchTemplate.CARD_HEIGHT * SAMPLE_SCALE)
                    .texOff(u * SAMPLE_SCALE, v * SAMPLE_SCALE)
                    .patternSize(SAMPLE_WIDTH, SAMPLE_WIDTH)
                    .end();

            guiGraphics.enableScissor(left, top, left + SAMPLE_WIDTH, top + SAMPLE_WIDTH);
            pose.pushPose();
            pose.translate(left - u * SAMPLE_SCALE, top - v * SAMPLE_SCALE, 0F);

            drawGrid(guiGraphics, SAMPLE_SCALE);

            RenderSystem.enableBlend();
            RenderSystem.depthMask(false);
            drawBend(pose, point.x * SAMPLE_SCALE, point.y * SAMPLE_SCALE, bend.dx(), bend.dy(), color);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();

            pose.popPose();
            guiGraphics.disableScissor();

            drawSampleBurn(pose, left, top, SAMPLE_WIDTH);
        }
    }

    @Override
    protected Component getStatusMessage() {
        if (current == null || revealProgress < 1F)
            return null;

        if (!drawing && route.size() > 1 && !thread.complete())
            return gameText(thread.anchored() ? "message.anchored" : "message.resume");

        return null;
    }

    private List<Vec2> guideStars() {
        return current != null && current.stars().size() == 3 ? GUIDE_TRIO : GUIDE_PAIR;
    }

    private void drawGuideGrid(ResearchGuide guide) {
        guide.backdrop();

        for (var x = (int) GUIDE_WAYPOINT.x % GUIDE_CELL; x < ResearchGuide.CONTENT_WIDTH; x += GUIDE_CELL)
            drawTileEdge(guide.graphics(), x, 0, ResearchGuide.CONTENT_HEIGHT, true);

        for (var y = (int) GUIDE_WAYPOINT.y % GUIDE_CELL; y < ResearchGuide.CONTENT_HEIGHT; y += GUIDE_CELL)
            drawTileEdge(guide.graphics(), 0, y, ResearchGuide.CONTENT_WIDTH, false);
    }

    private void showBend(ResearchGuide guide) {
        var graphics = guide.graphics();
        var approach = guide.progress(0.1F, 0.9F);
        var move = guide.progress(1.2F, 2.6F);
        var second = move >= 0.5F;
        var center = second ? 19 : 55;
        var bend = GUIDE_ROUTE.get(second ? 2 : 1);
        var stars = guideStars();
        var x = Mth.lerp(move, GUIDE_ROUTE.get(1).x, GUIDE_ROUTE.get(2).x) - GUIDE_CELL * (1F - approach);
        var y = bend.y - GUIDE_CELL * (1F - approach) - 8 * Mth.sin(move * Mth.PI);
        var u = guide.backdropU((int) bend.x) - SAMPLE_SIZE / 2;
        var v = guide.backdropV((int) bend.y) - SAMPLE_SIZE / 2;

        drawGuideGrid(guide);
        guide.drawPath(List.of(), stars, new Vec2(x, y));

        for (var star : stars)
            drawStar(graphics.pose(), star.x, star.y);

        guide.sample(center, u, v, SAMPLE_SIZE, 3);

        for (var offset = -9; offset <= 9; offset += 9) {
            drawTileEdge(graphics, center + offset, 4, 24, true);
            drawTileEdge(graphics, center - 12, 16 + offset, 24, false);
        }

        RenderSystem.enableBlend();
        drawBend(graphics.pose(), center, 16, second ? -1 : 1, -1, 0xFFFFDC77);
        guide.cursor(x, y, false);
    }

    private void showShards(ResearchGuide guide) {
        var pose = guide.graphics().pose();
        var time = guide.time();
        var stars = guideStars();
        var end = (ResearchGuide.LOOP_DURATION - REVEAL_TIME_MS) / 1000F;
        var start = end - 2.6F;
        var release = start + 0.8F;
        var resume = end - 1F;
        var released = time >= release && time < resume;
        var pull = 2.5F * (Mth.clamp(time - start, 0F, 0.8F) + Math.max(0F, time - resume));
        var rewind = Math.min(0.5F, Mth.square(Math.max(0F, time - release)));
        var cells = pull - rewind;
        var path = time < end ? guide.trace(GUIDE_ROUTE, cells * GUIDE_CELL)
                : reelThread(GUIDE_ROUTE, 4F * GUIDE_CELL, (time - end) * 1000F / REVEAL_TIME_MS);
        var tip = path.getLast();
        var x = released ? GUIDE_WAYPOINT.x - GUIDE_CELL / 2F * guide.progress(resume - 0.4F, resume) : tip.x + 8F * guide.progress(end, end + 0.4F);

        if (time < end)
            drawGuideGrid(guide);
        else
            guide.backdrop();

        guide.drawPath(path, stars, new Vec2(x, tip.y));

        for (var point : stars) {
            if (time < end)
                drawStar(pose, point.x, point.y);
            else
                guide.star((int) point.x, (int) point.y, guide.starReveal(end));
        }

        if (time < end && path.size() > 1) {
            if (cells >= 1.5F)
                drawBend(pose, GUIDE_ROUTE.get(1).x, GUIDE_ROUTE.get(1).y, 1, -1, COVERED_BEND_COLOR);

            if (cells >= 3.5F)
                drawBend(pose, GUIDE_ROUTE.get(2).x, GUIDE_ROUTE.get(2).y, -1, -1, COVERED_BEND_COLOR);

            drawTip(pose, tip);
        }

        guide.cursor(x, tip.y, time >= start && !released && time < end);
    }
}
