package it.hurts.sskirillss.relics.client.screen.description.research;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.SetMultimap;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.relics.data.ResearchData;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionTextures;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.ResearchGesture;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.ResearchLink;
import it.hurts.sskirillss.relics.client.screen.description.research.misc.ThreadTint;
import it.hurts.sskirillss.relics.client.screen.description.research.widgets.StarWidget;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL14;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public class GestureResearchScreen extends AbilityResearchScreen {
    private static final List<Vec2> GUIDE_STARS = List.of(new Vec2(12, 19), new Vec2(36, 11), new Vec2(60, 19));
    private static final List<Vec2> GUIDE_GESTURE = List.of(GUIDE_STARS.get(1), GUIDE_STARS.getFirst(), GUIDE_STARS.get(1), GUIDE_STARS.getLast());
    private static final List<Vec2> GUIDE_LINK = GUIDE_GESTURE.subList(0, 2);

    private final Map<ResearchLink, ResearchGesture.Section> connected = new LinkedHashMap<>();
    private final SetMultimap<Integer, Integer> pending = HashMultimap.create();
    private final List<Vec2> breakingThread = new ArrayList<>();
    private int breakLength;
    private long breakTime;
    private ResearchGesture gesture;

    public GestureResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);

        guideScenes = List.of(this::showMatch,
                guide -> showGesture(guide, GUIDE_LINK, 1.4F, 2.3F),
                guide -> showGesture(guide, GUIDE_GESTURE, 0.5F, 3F));
    }

    @Override
    protected boolean isDrawn(ResearchLink link) {
        return connected.containsKey(link);
    }

    @Override
    protected List<Integer> getHintedStars() {
        return getHints();
    }

    @Override
    public boolean shouldShowConnections(int star, boolean highlighted) {
        return true;
    }

    @Override
    protected float cardBrightness(float partialTick) {
        var progress = researchProgress == 0 ? 0F : Math.min(1F, (researchProgress - 1 + partialTick) / 20F);

        return 1F - 0.3F * fogSpread * (1F - (float) Mth.smoothstep(progress));
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        gesture = null;
        connected.clear();
        breakingThread.clear();
    }

    @Override
    protected void syncProgress(ResearchData research) {
        var saved = research.getLinks();

        for (var link : links) {
            var confirmed = ResearchData.hasLink(saved, link.from(), link.to());

            if (confirmed)
                pending.remove(link.from(), link.to());

            if (confirmed || pending.containsEntry(link.from(), link.to()))
                connected.computeIfAbsent(link, ResearchGesture.Section::new);
            else
                connected.remove(link);
        }
    }

    @Override
    protected void onGameCompleted(ResearchComponent previous) {
        gesture = null;
        pending.clear();

        for (var link : links)
            connected.computeIfAbsent(link, ResearchGesture.Section::new);
    }

    @Override
    protected void collectPaths(List<List<Vec2>> paths, float pPartialTick) {
        var now = Util.getMillis();

        for (var section : connected.values())
            paths.add(section.straighten(now));

        if (gesture != null)
            gesture.collectPaths(paths);

        if (!breakingThread.isEmpty()) {
            var remaining = Math.max(0, Mth.ceil(breakLength * (1F - (now - breakTime) / 250F)));

            while (breakingThread.size() > remaining) {
                var point = breakingThread.removeLast();

                if (breakingThread.size() % 3 == 0)
                    spawnParticle(point);
            }

            if (breakingThread.size() > 1)
                paths.add(breakingThread);
        }
    }

    @Override
    protected List<ResearchCounter> getCounters() {
        return List.of(new ResearchCounter(ResearchCounter.Icon.LINKS, "links", connected.size(), links.size()));
    }

    @Override
    protected void drawGlow(List<List<Vec2>> paths) {
        super.drawGlow(paths);

        if (gesture != null && gesture.getReturnPoint() != null) {
            RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

            var point = gesture.getReturnPoint();
            var highlight = GlowRenderer.beginSpots();

            GlowRenderer.spot(highlight, new Matrix4f(), point.x + 0.5F, point.y + 0.5F, 20F, 0F, 0xFFFFE5FF, 1);
            AstralSprites.end(highlight);
        }
    }

    @Override
    protected boolean isActiveThread(List<Vec2> path) {
        return gesture != null && path == gesture.getTrail();
    }

    @Override
    protected ThreadTint threadTint(List<Vec2> path, int index) {
        return path == breakingThread ? ThreadTint.BROKEN : ThreadTint.NORMAL;
    }

    @Override
    protected void renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        var hints = getHintedStars();

        if (hints.isEmpty())
            return;

        var pose = guiGraphics.pose();

        pushCard(guiGraphics);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        for (var link : links) {
            if (isDrawn(link))
                continue;

            if (hints.contains(link.from()))
                drawRay(pose, link, false);

            if (hints.contains(link.to()))
                drawRay(pose, link, true);
        }

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();

        popCard(guiGraphics);
    }

    private void drawRay(PoseStack pose, ResearchLink link, boolean reverse) {
        var length = link.length();
        var reach = Math.min(0.5F, 20F / length);
        var steps = Mth.ceil(length * reach);
        var path = new ArrayList<Vec2>(steps + 1);

        for (var i = 0; i <= steps; i++) {
            var progress = reach * i / steps;

            path.add(link.chord(reverse ? 1F - progress : progress));
        }

        drawThread(pose.last().pose(), path, 0.6F, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && stack.getItem() instanceof IRelicItem) {
            var cursor = cursor(mouseX, mouseY);
            var star = ResearchGesture.nearest(stars, cursor);

            if (star != -1 && connected.size() < links.size() && !getResearch().isResearched()) {
                clearStatusMessage();
                gesture = new ResearchGesture(stars, links, connected, star, cursor, index -> widgets.get(index).flash(),
                        this::onStarConnected, this::breakThread, this::closePath, () -> showMistake("unlinked"));
                widgets.get(star).flash();

                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || gesture == null)
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);

        gesture.move(cursor(mouseX, mouseY));

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || gesture == null)
            return super.mouseReleased(mouseX, mouseY, button);

        gesture.release(cursor(mouseX, mouseY));
        gesture = null;

        return true;
    }

    private void onStarConnected(ResearchLink link) {
        pending.put(link.from(), link.to());
        submitAction(List.of(link.from(), link.to()));
        clearStatusMessage();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(RelicsSounds.CONNECT_STARS.get(), 0.75F + minecraft.player.getRandom().nextFloat() * 0.5F, 0.75F));
    }

    private void breakThread(List<Vec2> trail) {
        closePath(breakingThread);
        breakingThread.clear();
        breakingThread.addAll(trail);
        breakLength = breakingThread.size();
        breakTime = Util.getMillis();

        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(RelicsSounds.DISCONNECT_STARS.get(), 0.75F + minecraft.player.getRandom().nextFloat() * 0.5F, 0.75F));
    }

    private void showMatch(ResearchGuide guide) {
        var width = ResearchTemplate.CARD_WIDTH;
        var height = ResearchTemplate.CARD_HEIGHT;
        var left = ResearchGuide.CONTENT_WIDTH / 4 - width / 2;
        var right = ResearchGuide.CONTENT_WIDTH - left - width;

        guide.card(left, 1, width, height);
        guide.card(right, 1, width, height);

        var graphics = guide.graphics();
        var cover = guide.progress(1F, 2.3F) - guide.progress(2.7F, 3.3F);

        if (cover > 0F)
            guide.fog(right, 1, width, height, mask -> {
                var radius = (STAR_RADIUS + fogRadius(1F - cover)) / PIXEL_SIZE;

                for (var point : stars.values())
                    guide.reveal(mask, new Vec2(point.x / PIXEL_SIZE + 0.5F, point.y / PIXEL_SIZE + 0.5F), radius);
            });

        RenderSystem.enableBlend();

        for (var entry : stars.entrySet()) {
            var index = entry.getKey();
            var point = entry.getValue();
            var x = right + Math.round(point.x / PIXEL_SIZE);
            var y = 1 + Math.round(point.y / PIXEL_SIZE);
            var count = widgets.get(index).getTotalCount();
            var reveal = guide.starReveal(0.2F + point.y / CARD_HEIGHT) * (1F - guide.starReveal(3.25F));

            RenderSystem.setShaderColor(1F, 1F, 1F, reveal);
            guide.blitStar(DescriptionTextures.RESEARCH_GUIDE_STAR, x, y, 7);

            for (var i = 0; i < count; i++) {
                var angle = guide.time() + index * 5F + Mth.TWO_PI * i / count;

                graphics.blit(DescriptionTextures.RESEARCH_DOT, x + Math.round(4F * Mth.cos(angle)), y + Math.round(4F * Mth.sin(angle)), 2, 2, 1, 1, 5, 5);
            }
        }

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private void showGesture(ResearchGuide guide, List<Vec2> route, float startTime, float endTime) {
        var path = guide.trace(route, startTime, endTime);
        var tip = path.getLast();
        var approach = 1F - guide.progress(0.05F, startTime * 0.6F);
        var mouse = new Vec2(tip.x - 19F * approach, tip.y - 10F * approach - 13F * guide.progress(endTime, endTime + 0.3F));
        var radiusSqr = Mth.square(ResearchGesture.STAR_RADIUS);
        var links = path.size() > 2 || tip.distanceToSqr(GUIDE_STARS.getFirst()) <= radiusSqr ? 1 : 0;
        var pose = guide.graphics().pose();

        if (tip.distanceToSqr(GUIDE_STARS.getLast()) <= radiusSqr) {
            links = 2;
            path = GUIDE_STARS;
        } else if (path.size() == 4)
            path = path.subList(1, 4);
        else if (links == 1)
            path = GUIDE_LINK;

        guide.backdrop();
        guide.drawPath(path, GUIDE_STARS, mouse);

        for (var i = 0; i < GUIDE_STARS.size(); i++) {
            var point = GUIDE_STARS.get(i);
            var occupied = switch (i) {
                case 0 -> Math.min(links, 1);
                case 1 -> links;
                default -> Math.max(links - 1, 0);
            };

            pose.pushPose();
            pose.translate(point.x, point.y, 0F);
            StarWidget.drawConnections(pose, guide.time() * 20F + i * 100F, occupied, i == 1 ? 2 : 1, 1F);
            pose.popPose();

            guide.star((int) point.x, (int) point.y);
        }

        guide.cursor(mouse.x, mouse.y, guide.time() >= startTime && guide.time() < endTime);
    }
}
