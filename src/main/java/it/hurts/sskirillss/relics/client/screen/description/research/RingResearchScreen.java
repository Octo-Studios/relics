package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.RingRenderer;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.RingBoard;
import it.hurts.sskirillss.relics.research.RingResearchGame;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

@OnlyIn(Dist.CLIENT)
public class RingResearchScreen extends AbilityResearchScreen {
    private static final int FADE_TIME_MS = 500;
    private static final List<Vec2> GUIDE_POINTS = List.of(new Vec2(10, 19), new Vec2(24, 7), new Vec2(48, 7), new Vec2(62, 19));
    private static final RingBoard GUIDE_BOARD = new RingBoard(GUIDE_POINTS, List.of(),
            List.of(new RingBoard.Rope(0, 1), new RingBoard.Rope(1, 2), new RingBoard.Rope(2, 3)),
            List.of(GUIDE_POINTS.getLast(), GUIDE_POINTS.get(1), GUIDE_POINTS.get(2), GUIDE_POINTS.getFirst()));

    private final Map<Integer, Motion> motions = new HashMap<>();
    private final Deque<List<Vec2>> expectedLayouts = new ArrayDeque<>();

    private RingBoard board;
    private List<Vec2> rings;
    private RingBoard.State layout;
    private RingBoard.State view;
    private RingBoard.Placement trial;
    private Vec2 press;
    private Vec2 drag;
    private Vec2 activePoint;
    private Vec2 hintPoint;
    private Vec2 targetPoint;
    private int picked;
    private int hint;
    private boolean guided;
    private long solvedAt;

    public RingResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);

        guideScenes = List.of(this::showRings);
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        board = RingBoard.get(pattern);
        layout = null;
        view = null;
        motions.clear();
        expectedLayouts.clear();
        activePoint = null;
        hintPoint = null;
        targetPoint = null;
        solvedAt = 0L;
    }

    @Override
    protected void syncProgress(ResearchData research) {
        var next = RingResearchGame.getRings(research, board);

        guided = research.getGameState().guided();

        while (!expectedLayouts.isEmpty()) {
            var expected = expectedLayouts.getFirst();

            if (IntStream.range(0, next.size()).allMatch(i -> expected.get(i).equals(next.get(i)))) {
                if (expectedLayouts.size() == 1)
                    hint = RingResearchGame.getHint(research);

                return;
            }

            expectedLayouts.removeFirst();
        }

        expectedLayouts.addLast(next);
        motions.clear();
        rings = next;
        layout = board.inspect(rings);
        view = layout;
        hint = RingResearchGame.getHint(research);
        cancelDrag();

        super.syncProgress(research);
    }

    @Override
    protected void onGameCompleted(ResearchComponent previous) {
        expectedLayouts.clear();
        solvedAt = Util.getMillis();
        hint = -1;
        cancelDrag();

        for (var widget : widgets.values()) {
            widget.visible = true;
            widget.setRevealTime(solvedAt);
            widget.flash();
        }
    }

    @Override
    protected boolean isAnimating() {
        return solvedAt != 0L && Util.getMillis() - solvedAt < FADE_TIME_MS;
    }

    @Override
    protected float cardBrightness(float partialTick) {
        return 1F;
    }

    private void cancelDrag() {
        press = null;
        drag = null;
        picked = -1;
        trial = null;
    }

    private List<Vec2> displayed() {
        return view.points().subList(0, rings.size());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var point = cursor(mouseX, mouseY);

        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || solvedAt != 0L || !onCard(point))
            return super.mouseClicked(mouseX, mouseY, button);

        clearStatusMessage();
        press = point;
        picked = RingBoard.nearest(displayed(), point, 9, -1);

        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (press == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);

        var point = cursor(mouseX, mouseY);

        if (picked >= 0 && (drag != null || press.distanceToSqr(point) > 9F)) {
            motions.remove(picked);
            drag = point;
        }

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (press == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT)
            return super.mouseReleased(mouseX, mouseY, button);

        var point = cursor(mouseX, mouseY);
        var index = drag == null ? -1 : picked;

        cancelDrag();

        if (index < 0 || !onCard(point))
            return true;

        var target = board.dropTarget(rings, displayed(), index, point);
        var move = board.place(rings, index, target);

        if (move.blocked()) {
            showMistake("blocked");

            return true;
        }

        if (rings.get(index).equals(move.rings().get(index)))
            return true;

        if (move.other() >= 0) {
            var now = Util.getMillis();

            motions.put(index, new Motion(RingBoard.clamp(point), now, false));
            motions.put(move.other(), new Motion(view.points().get(move.other()), now, true));
        } else
            motions.remove(index);

        rings = move.rings();
        expectedLayouts.addLast(rings);
        layout = board.inspect(rings);

        hint = board.updateHint(rings, hint, guided);

        if (move.other() >= 0 || RingBoard.nearest(board.stars(), rings.get(index), 0, -1) >= 0)
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(RelicsSounds.CONNECT_STARS.get(), 0.75F + minecraft.player.getRandom().nextFloat() * 0.5F, 0.75F));

        submitAction(List.of(index, (int) target.x, (int) target.y));

        return true;
    }

    @Override
    protected void drawStarMask(BufferBuilder mask, float expansion) {
        super.drawStarMask(mask, expansion);

        if (view == null)
            return;

        var displayed = view.points();
        var suggested = board.hintRing(hint);

        activePoint = revealPoint(mask, activePoint, picked < 0 || motions.containsKey(picked) ? null : displayed.get(picked));
        hintPoint = revealPoint(mask, hintPoint, suggested < 0 || suggested == picked || motions.containsKey(suggested) ? null : displayed.get(suggested));
        targetPoint = revealPoint(mask, targetPoint, hint < 0 ? null : board.hintTarget(hint));

        for (var index : motions.keySet()) {
            var point = displayed.get(index);

            maskSegment(mask, point, point, getCursorRadius(), 1F, 1F);
        }
    }

    private Vec2 revealPoint(BufferBuilder mask, Vec2 previous, Vec2 point) {
        if (previous != null && (point == null || trial == null && !previous.equals(point)))
            closeCircle(previous, getCursorRadius());

        if (point != null)
            maskSegment(mask, point, point, getCursorRadius(), 1F, 1F);

        return point;
    }

    private RingBoard.State animatedView(long now) {
        if (motions.isEmpty() && drag == null)
            return layout;

        var points = new ArrayList<>(rings);
        var returning = new HashSet<Integer>();

        if (drag != null)
            points.set(picked, RingBoard.clamp(drag));

        for (var iterator = motions.entrySet().iterator(); iterator.hasNext();) {
            var entry = iterator.next();
            var index = entry.getKey();
            var motion = entry.getValue();
            var elapsed = now - motion.start;

            if (elapsed >= RingRenderer.EXCHANGE_TIME_MS) {
                closeCircle(rings.get(index), getCursorRadius());
                iterator.remove();
                continue;
            }

            var progress = (float) Mth.smoothstep(elapsed / (float) RingRenderer.EXCHANGE_TIME_MS);

            points.set(index, RingRenderer.lerp(motion.from, rings.get(index), progress));

            if (motion.returning)
                returning.add(index);
        }

        return board.inspect(points, returning);
    }

    @Override
    protected void renderCard(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderCard(guiGraphics, mouseX, mouseY, partialTick);

        if (solvedAt != 0L && (!isAnimating() || view == null))
            return;

        var now = Util.getMillis();
        view = animatedView(now);
        trial = drag == null ? null : board.place(rings, picked, board.dropTarget(rings, displayed(), picked, drag));

        var pose = guiGraphics.pose();
        var focus = picked;

        if (focus < 0 && solvedAt == 0L)
            focus = RingBoard.nearest(displayed(), cursor(mouseX, mouseY), 9, -1);

        var alpha = solvedAt == 0L ? 1F : 1F - (float) Mth.smoothstep(Math.min(1F, (now - solvedAt) / (float) FADE_TIME_MS));
        var time = minecraft.player.tickCount + partialTick;
        var other = trial == null ? -1 : trial.other();

        pushCard(guiGraphics);

        var suggested = board.hintRing(hint);

        RingRenderer.draw(pose.last().pose(), board, view, focus, other, motions.keySet(), suggested, alpha);

        if (hint >= 0)
            drawSelection(pose, board.hintTarget(hint), time, false);

        var blocked = trial != null && trial.blocked();

        if (picked >= 0 && (picked != suggested || blocked))
            drawSelection(pose, view.points().get(picked), time, blocked);

        popCard(guiGraphics);
    }

    private void drawSelection(PoseStack pose, Vec2 point, float time, boolean blocked) {
        var radius = 9.5F + Mth.sin(time * 0.3F);

        drawCorners(pose, point.x + 0.5F, point.y + 0.5F, radius, radius, blocked ? 0xFFFF725A : 0xFFA0FFFF);
    }

    @Override
    protected List<ResearchCounter> getCounters() {
        if (solvedAt != 0L)
            return List.of();

        return List.of(new ResearchCounter(ResearchCounter.Icon.CROSSINGS, "crossings", view.marks().size()),
                new ResearchCounter(ResearchCounter.Icon.RINGS, "mounted", board.mounted(displayed()), board.stars().size()));
    }

    @Override
    protected Component getStatusMessage() {
        return trial != null && trial.blocked() ? gameText("message.blocked") : null;
    }

    private void showRings(ResearchGuide guide) {
        var time = guide.time();
        var pose = guide.graphics().pose();
        var pick = 0.8F;
        var release = 2.2F;
        var finish = release + RingRenderer.EXCHANGE_TIME_MS / 1000F;
        var drag = guide.progress(1F, release);
        var swap = guide.progress(release, finish);
        var initial = GUIDE_BOARD.initial();
        var left = initial.getLast();
        var right = initial.getFirst();
        var point = new Vec2(Mth.lerp(drag, left.x, right.x), left.y + 2 * (guide.progress(1F, 1.6F) - guide.progress(1.9F, release)));
        var inspect = 1F - guide.progress(0.2F, 0.7F);
        var mouse = new Vec2(point.x + 26 * inspect + 4 * guide.progress(release, 2.7F), point.y - 9 * inspect);
        var pressed = time >= pick && time < release;
        var ring = initial.size() - 1;
        var move = GUIDE_BOARD.place(initial, ring, point);
        var view = RingRenderer.movingView(GUIDE_BOARD, move, ring, point, swap);
        var active = time >= pick && time < finish;
        var focus = active ? ring : RingBoard.nearest(view.points(), mouse, 9, -1);

        guide.backdrop();
        RingRenderer.draw(pose.last().pose(), GUIDE_BOARD, view, focus, active ? move.other() : -1, Set.of(), -1, 1F);
        RenderSystem.depthMask(false);

        if (pressed)
            drawSelection(pose, view.points().get(ring), time * 20F, move.blocked());

        guide.fog(mask -> {
            var radius = getCursorRadius() * ResearchGuide.CONTENT_WIDTH / CARD_WIDTH;
            var closing = guide.progress(finish, finish + INK_FADE_MS / 1000F);

            guide.reveal(mask, mouse, radius);

            if (time >= pick && closing < 1F) {
                var opening = radius * (1F - closing);

                guide.reveal(mask, view.points().get(ring), opening);

                if (time >= release)
                    guide.reveal(mask, view.points().get(move.other()), opening);
            }
        });

        guide.cursor(mouse.x, mouse.y, pressed);
    }

    private record Motion(Vec2 from, long start, boolean returning) {
    }
}
