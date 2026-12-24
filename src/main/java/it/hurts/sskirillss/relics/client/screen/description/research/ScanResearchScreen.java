package it.hurts.sskirillss.relics.client.screen.description.research;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.ScanSample;
import it.hurts.sskirillss.relics.utils.data.GUIRenderer;
import it.hurts.sskirillss.relics.utils.data.SpriteAnchor;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public abstract class ScanResearchScreen extends AbilityResearchScreen {
    static final int FOCUS_TIME_MS = 500;
    private static final float GUIDE_SCAN_START = 1.5F;
    protected static final float GUIDE_SCAN_END = GUIDE_SCAN_START + FOCUS_TIME_MS / 1000F;
    protected static final int GUIDE_CARD_LEFT = 6;
    private static final float FRAME_FOLLOW_PER_TICK = 0.9F;

    protected ScanSample current;
    protected ScanSample focus;
    protected ScanSample shutter;
    protected Vec2 frame;
    protected long shutterTime;
    private long focusTime;

    protected ScanResearchScreen(AbilityDescriptionScreen screen, String ability) {
        super(screen, ability);
    }

    @Override
    protected void initGame(ResearchTemplate pattern) {
        current = null;
        focus = null;
        shutter = null;
        frame = null;
    }

    @Override
    protected float cardBrightness(float partialTick) {
        return 1F;
    }

    @Override
    protected List<Integer> getHintedStars() {
        return isSampleHinted() ? List.of(current.star()) : List.of();
    }

    protected boolean isSampleHinted() {
        return current != null && getHints().contains(current.star());
    }

    protected ScanSample followFrame() {
        var window = minecraft.getWindow();
        var point = cursor(minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth(),
                minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight());

        var sample = focus == null ? sampleAt(point) : focus;
        var target = sample == null ? point : centerOf(sample);
        var progress = 1F - (float) Math.pow(1F - FRAME_FOLLOW_PER_TICK, minecraft.getTimer().getRealtimeDeltaTicks());

        frame = frame == null ? target : new Vec2(Mth.lerp(progress, frame.x, target.x), Mth.lerp(progress, frame.y, target.y));

        return sample;
    }

    protected Vec2 centerOf(ScanSample sample) {
        return sample.center().scale(PIXEL_SIZE);
    }

    protected void drawReticle(PoseStack pose, Vec2 center, float radius, int color) {
        drawCorners(pose, cardLeft() + center.x, cardTop() + center.y, radius + 2, radius + 2, color);
    }

    protected void drawSample(PoseStack pose, ScanSample sample, int left, int top, int scale, int height, float alpha) {
        GUIRenderer.begin(cardTexture, pose)
                .anchor(SpriteAnchor.TOP_LEFT)
                .pos(left, top)
                .texSize(ResearchTemplate.CARD_WIDTH * scale, ResearchTemplate.CARD_HEIGHT * scale)
                .texOff(sample.x() * scale, sample.y() * scale)
                .patternSize(sample.size() * scale, height)
                .color(1F, 1F, 1F, alpha)
                .end();
    }

    protected void drawProjection(GuiGraphics guiGraphics, Vec2 center, float progress, float alpha, boolean missed) {
        drawProjection(guiGraphics, current, PIXEL_SIZE, cardLeft() + center.x, cardTop() + center.y, progress, alpha, missed);
    }

    protected void drawProjection(GuiGraphics guiGraphics, ScanSample sample, int scale, float centerX, float centerY, float progress, float alpha, boolean missed) {
        var pose = guiGraphics.pose();
        var size = sample.size() * scale;
        var scan = size * progress;
        var height = Mth.floor(scan);
        var color = missed ? 0xFF646E : 0x73EFFF;

        pose.pushPose();
        pose.translate(centerX - size / 2F, centerY - size / 2F, 0F);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        drawSample(pose, sample, 0, 0, scale, height, 0.8F * alpha);

        RenderSystem.disableBlend();

        guiGraphics.fill(0, 0, size, height, FastColor.ARGB32.color((int) ((missed ? 90 : 30) * alpha), color));

        pose.translate(0F, Math.max(1F, scan), 0F);

        guiGraphics.fillGradient(0, -Math.min(scale, height), size, 0, color, FastColor.ARGB32.color((int) (150 * alpha), color));
        guiGraphics.fill(0, -1, size, 0, FastColor.ARGB32.color((int) (255 * alpha), 0xFFFFFF));

        pose.popPose();
    }

    protected float focusProgress() {
        return (float) Mth.smoothstep(Math.min(1F, (Util.getMillis() - focusTime) / (float) FOCUS_TIME_MS));
    }

    @Override
    public void tick() {
        super.tick();

        if (focus == null || minecraft.screen != this)
            return;

        if (!minecraft.isWindowActive() || GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS)
            focus = null;
        else if (Util.getMillis() - focusTime >= FOCUS_TIME_MS)
            capture();
    }

    protected void capture() {
        shutter = focus;
        shutterTime = Util.getMillis();
        focus = null;

        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.TRIPWIRE_CLICK_ON, 1.5F, 0.6F));
        submitAction(List.of(shutter.star(), shutter.x(), shutter.y()));
    }

    private ScanSample sampleAt(Vec2 point) {
        if (current == null || !onCard(point))
            return null;

        return ScanSample.centered(current.star(), Math.round(point.x / PIXEL_SIZE), Math.round(point.y / PIXEL_SIZE), current.size());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var selected = sampleAt(cursor(mouseX, mouseY));

        if (selected != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            clearStatusMessage();
            focus = selected;
            focusTime = Util.getMillis();

            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || focus == null)
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);

        if (!focus.equals(sampleAt(cursor(mouseX, mouseY))))
            focus = null;

        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || focus == null)
            return super.mouseReleased(mouseX, mouseY, button);

        if (minecraft.isWindowActive() && focus.equals(sampleAt(cursor(mouseX, mouseY))) && Util.getMillis() - focusTime >= FOCUS_TIME_MS)
            capture();
        else
            focus = null;

        return true;
    }

    protected Vec2 guideCursor(ResearchGuide guide) {
        var x = 6 + 6 * guide.progress(0.2F, 1.3F) + 16 * guide.progress(GUIDE_SCAN_END, GUIDE_SCAN_END + 0.5F);
        var y = 7 + 8 * guide.progress(0F, 1F);

        return new Vec2(x, y);
    }

    protected void drawGuideScan(ResearchGuide guide, ScanSample sample, int scale, Vec2 mouse, boolean follow, float opacity) {
        var focus = guide.progress(GUIDE_SCAN_START, GUIDE_SCAN_END);
        var held = focus > 0F && focus < 1F;
        var target = sample.center();
        var radius = sample.size() / 2 + 2;

        guide.sample(57, sample.x(), sample.y(), sample.size(), scale);

        if (held)
            drawProjection(guide.graphics(), sample, 1, GUIDE_CARD_LEFT + target.x, 1 + target.y, focus, 1F, false);

        if (guide.time() < GUIDE_SCAN_END || follow && mouse.x < ResearchTemplate.CARD_WIDTH)
            guide.corners(GUIDE_CARD_LEFT + Math.min(mouse.x, ResearchTemplate.CARD_WIDTH - radius), 1 + mouse.y, radius, radius, held ? 0xFF91F6FF : 0xFFFFFFFF);

        if (guide.time() >= GUIDE_SCAN_END)
            guide.star(GUIDE_CARD_LEFT + (int) target.x, 1 + (int) target.y, opacity);

        guide.cursor(GUIDE_CARD_LEFT + mouse.x, 1 + mouse.y, held);
    }
}
