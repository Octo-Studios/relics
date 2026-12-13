package it.hurts.sskirillss.relics.client.astral;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.hurts.sskirillss.relics.api.events.utility.TooltipDisplayEvent;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
import it.hurts.sskirillss.relics.client.renderer.sky.ConstellationRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.ConstellationRenderer.ConstellationLine;
import it.hurts.sskirillss.relics.client.renderer.sky.StarFieldRenderer;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.items.AstralSatchelItem.Entry;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector2i;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class AstralStorageView {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int PADDING = 12;
    private static final int MARGIN = 8;
    private static final int INNER_PADDING = TooltipRenderUtil.PADDING_LEFT - 1;

    private static final Vector3f RIGHT = new Vector3f(1F, 0F, 0F);
    private static final Vector3f UP = new Vector3f(0F, -1F, 0F);

    private final List<Icon> icons = new ArrayList<>();
    private final Map<UUID, ItemAnimation> animations = new HashMap<>();

    private final int windowWidth;
    private final int windowHeight;

    @Getter
    private Icon held;
    @Getter
    private Icon hovered;

    private int windowLeft;
    private int windowTop;
    private Vector2i dragOffset;
    private boolean moved;

    private Tooltip tooltip;
    private long lastFrame = System.nanoTime();
    private boolean closing;
    private float progress;
    private float resize;
    private float opacity = 1F;
    private TextureTarget opening;

    private List<Entry> entries;
    private ScreenRectangle field;
    private double radius;

    private float left;
    private float top;
    private float width;
    private float height;

    record Icon(Entry entry, int x, int y) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x - 8 && mouseX < x + 8 && mouseY >= y - 8 && mouseY < y + 8;
        }
    }

    private record ItemAnimation(long start, int x, int y, Vec3[] sparks) {
        float progress(long now) {
            return (now - start) / 300_000_000F;
        }
    }

    private record Tooltip(Font font, List<ClientTooltipComponent> components, ScreenRectangle bounds) {
        static Tooltip from(RenderTooltipEvent.Pre event) {
            return create(event.getFont(), event.getComponents(), event.getTooltipPositioner(), event.getX(), event.getY());
        }

        static Tooltip create(Font font, List<ClientTooltipComponent> components, ClientTooltipPositioner positioner, int x, int y) {
            var width = 0;
            var height = components.size() == 1 ? -2 : 0;

            for (var component : components) {
                width = Math.max(width, component.getWidth(font));
                height += component.getHeight();
            }

            var pos = positioner.positionTooltip(MC.screen.width, MC.screen.height, x, y, width, height);

            return new Tooltip(font, components, new ScreenRectangle(pos.x(), pos.y(), width, height));
        }

        void render(GuiGraphics graphics, float left, float top, float width, float height) {
            var pose = graphics.pose();
            var scale = Math.min(1F, Math.min(width / bounds.width(), height / bounds.height()));

            pose.pushPose();
            pose.translate(left + (width - bounds.width() * scale) / 2F, top + (height - bounds.height() * scale) / 2F, 1F);
            pose.scale(scale, scale, 1F);

            var y = 0;

            for (var i = 0; i < components.size(); i++) {
                var component = components.get(i);

                component.renderText(font, 0, y, pose.last().pose(), graphics.bufferSource());

                y += component.getHeight() + (i == 0 ? 2 : 0);
            }

            y = 0;

            for (var i = 0; i < components.size(); i++) {
                var component = components.get(i);

                component.renderImage(font, 0, y, graphics);

                y += component.getHeight() + (i == 0 ? 2 : 0);
            }

            pose.popPose();
        }
    }

    AstralStorageView(AbstractContainerScreen<?> screen, ItemStack satchel, int x, int y, RenderTooltipEvent.Pre event) {
        if (event != null && event.getItemStack() == satchel)
            tooltip = Tooltip.from(event);
        else {
            var components = ClientHooks.gatherTooltipComponents(satchel, Screen.getTooltipFromItem(MC, satchel), satchel.getTooltipImage(), x, screen.width, screen.height, MC.font);

            tooltip = Tooltip.create(MC.font, components, DefaultTooltipPositioner.INSTANCE, x, y);
        }

        var scale = ((AstralSatchelItem) satchel.getItem()).getAbility(MC.player, satchel).getStatData("window_scale").getValue();

        windowWidth = (int) Math.round(184 * scale);
        windowHeight = (int) Math.round(104 * scale);

        windowLeft = tooltip.bounds.left() >= x ? tooltip.bounds.left() : tooltip.bounds.right() - windowWidth;
        windowTop = tooltip.bounds.top();
    }

    void toggle(RenderTooltipEvent.Pre event) {
        if (isReady() && event != null)
            tooltip = Tooltip.from(event);

        closing = !closing;
        held = null;

        stopDrag();
    }

    boolean isClosed() {
        return closing && resize == 0F;
    }

    boolean isReady() {
        return !closing && progress == 1F;
    }

    boolean contains(double x, double y) {
        return x >= left - MARGIN && x < left + width + MARGIN && y >= top - MARGIN && y < top + height + MARGIN;
    }

    boolean isBorder(int x, int y) {
        return x < field.left() - 8 || x >= field.right() + 8 || y < field.top() - 8 || y >= field.bottom() + 8;
    }

    void startDrag(int x, int y) {
        dragOffset = new Vector2i(x - windowLeft, y - windowTop);
    }

    void drag(int x, int y) {
        if (dragOffset != null) {
            moved = true;

            windowLeft = x - dragOffset.x;
            windowTop = y - dragOffset.y;
        }
    }

    void stopDrag() {
        dragOffset = null;
    }

    Icon pick(int x, int y) {
        for (var icon : icons.reversed()) {
            if (icon != held && icon.contains(x, y))
                return icon;
        }

        return null;
    }

    void hold(Icon icon) {
        held = icon;

        if (icon != null)
            animate(icon);
    }

    float horizontal(int x) {
        return 2F * (x - field.left()) / field.width() - 1F;
    }

    float vertical(int y) {
        return 1F - 2F * (y - field.top()) / field.height();
    }

    private static double project(double x, double y) {
        var base = 2D + x * x - y * y;
        var offset = 2D * Math.sqrt(2D) * x;

        return (Math.sqrt(Math.max(0D, base + offset)) - Math.sqrt(Math.max(0D, base - offset))) / 2D;
    }

    private int clampPosition(int position, int size, int screenSize) {
        return moved ? Mth.clamp(position, MARGIN - size, screenSize - MARGIN)
                : Mth.clamp(position, MARGIN, screenSize - size - MARGIN);
    }

    private void layout(AbstractContainerScreen<?> screen, ItemStack satchel, double radius) {
        var bounds = tooltip.bounds;
        var size = (float) Mth.smoothstep(resize);
        var targetWidth = Math.min(windowWidth, screen.width - 2 * MARGIN);
        var targetHeight = Math.min(windowHeight, screen.height - 2 * MARGIN);

        windowLeft = clampPosition(windowLeft, targetWidth, screen.width);
        windowTop = clampPosition(windowTop, targetHeight, screen.height);

        left = Mth.lerp(size, bounds.left(), windowLeft);
        top = Mth.lerp(size, bounds.top(), windowTop);
        width = Mth.lerp(size, bounds.width(), targetWidth);
        height = Mth.lerp(size, bounds.height(), targetHeight);

        var area = new ScreenRectangle(windowLeft + PADDING, windowTop + PADDING, targetWidth - 2 * PADDING, targetHeight - 2 * PADDING);
        var contents = AstralSatchelItem.getEntries(satchel);

        if (contents != entries || radius != this.radius || !area.equals(field)) {
            var previous = held;

            held = null;
            field = area;
            this.radius = radius;

            icons.clear();

            for (var entry : contents) {
                var icon = project(entry);

                icons.add(icon);

                if (previous != null && previous.entry.id().equals(entry.id()) && previous.entry.position().equals(entry.position()))
                    held = icon;
            }

            icons.sort(Comparator.comparingDouble(icon -> icon.entry.position().z));

            if (entries != null && contents != entries)
                animateChanges();

            entries = contents;
        }
    }

    private Icon project(Entry entry) {
        var position = AstralSatchelItem.clamp(entry.position(), radius);

        var x = position.x / (radius - 1D);
        var y = position.y / (radius - 1D);

        var px = field.left() + (int) Math.round((1D + project(x, y)) * field.width() / 2D);
        var py = field.top() + (int) Math.round((1D - project(y, x)) * field.height() / 2D);

        return new Icon(entry, px, py);
    }

    private void animateChanges() {
        var previous = new HashMap<UUID, Entry>();

        for (var entry : entries)
            previous.put(entry.id(), entry);

        for (var icon : icons) {
            var entry = icon.entry;
            var old = previous.remove(entry.id());

            if (old == null || old.amount() != entry.amount() || !old.position().equals(entry.position()))
                animate(icon);
        }

        for (var removed : previous.values())
            animate(project(removed));
    }

    private void animate(Icon icon) {
        var sparks = new Vec3[7];

        for (var i = 0; i < sparks.length; i++)
            sparks[i] = AstralFX.randomInSphere(24D);

        animations.put(icon.entry.id(), new ItemAnimation(lastFrame, icon.x - field.left(), icon.y - field.top(), sparks));
    }

    float getItemScale(UUID id) {
        var animation = animations.get(id);

        return animation == null ? 1F : 1F + 0.2F * Mth.square(Mth.sin(Mth.PI * animation.progress(lastFrame)));
    }

    Vector2i freePosition() {
        var result = new Vector2i(field.left() + field.width() / 2, field.top() + field.height() / 2);

        if (icons.isEmpty())
            return result;

        var best = 0;

        var random = new LegacyRandomSource(icons.size());

        for (var i = 0; i < width * height / (16 * 16); i++) {
            var x = field.left() + random.nextInt(field.width());
            var y = field.top() + random.nextInt(field.height());
            var gap = Integer.MAX_VALUE;

            for (var icon : icons)
                gap = Math.min(gap, Mth.square(x - icon.x) + Mth.square(y - icon.y));

            if (gap > best) {
                best = gap;

                result.set(x, y);
            }
        }

        return result;
    }

    void render(GuiGraphics graphics, AbstractContainerScreen<?> screen, ItemStack satchel, int mouseX, int mouseY) {
        var now = System.nanoTime();
        var delta = (now - lastFrame) / 1.0E9F;
        var step = delta / 0.9F;
        var previousResize = resize;

        var carried = screen.getMenu().getCarried();
        var slot = screen.getSlotUnderMouse();
        var showTooltip = !closing || carried.isEmpty() && slot != null && slot.getItem() == satchel;

        lastFrame = now;
        resize = Mth.clamp(resize + (closing ? -step : step), 0F, 1F);

        if (isClosed())
            return;

        if (closing) {
            var remaining = resize / previousResize;

            progress *= remaining;
            opacity = Mth.lerp(remaining, showTooltip ? 1F : 0F, opacity);
        } else {
            progress = Math.min(1F, progress + delta / AstralSpace.TRANSITION_DURATION);
            opacity = Math.min(1F, opacity + step);
        }

        var coverage = AstralSpace.ease(progress);
        var masked = coverage < 1F && RelicsCoreShaders.ASTRAL_VOID_SHADER != null;
        var alpha = (float) Mth.smoothstep(opacity);

        var relic = (AstralSatchelItem) satchel.getItem();
        var golden = relic.getRelicData(MC.player, satchel).isVisuallyFlawless();
        var palette = golden ? AstralPalette.GOLDEN : AstralPalette.DEFAULT;
        var pose = graphics.pose();

        layout(screen, satchel, relic.getRadius(MC.player, satchel));

        AstralTooltip.prepareNumbers();

        graphics.flush();

        pose.pushPose();
        pose.translate(0F, 0F, 320F);

        var x = Math.round(left);
        var y = Math.round(top);

        var frameWidth = 2 * Math.round(width / 2F);
        var frameHeight = Math.round(height);

        var sceneWidth = width + 2 * INNER_PADDING;
        var sceneHeight = height + 2 * INNER_PADDING;

        var frame = new Matrix4f().translation(left - INNER_PADDING, top - INNER_PADDING, 0F)
                .scale(sceneWidth / (frameWidth + 2 * INNER_PADDING), sceneHeight / (frameHeight + 2 * INNER_PADDING), 1F)
                .translate(INNER_PADDING - x, INNER_PADDING - y, 0F);

        var colors = ClientHooks.onRenderTooltipColor(satchel, graphics, x, y, tooltip.font, tooltip.components);
        var borderTop = colors.getBorderStart();
        var borderBottom = colors.getBorderEnd();
        var start = colors.getBackgroundStart();
        var end = colors.getBackgroundEnd();

        if (golden) {
            start = FastColor.ARGB32.lerp(coverage, start, 0xFA301D10);
            end = FastColor.ARGB32.lerp(coverage, end, 0xFA150D0C);
        }

        pose.pushPose();
        pose.mulPose(frame);

        graphics.setColor(1F, 1F, 1F, alpha);
        TooltipRenderUtil.renderTooltipBackground(graphics, x, y, frameWidth, frameHeight, 0, start, end, 0, 0);
        graphics.flush();

        pose.popPose();

        if (masked && showTooltip) {
            tooltip.render(graphics, left, top, width, height);
            graphics.flush();
        }

        graphics.setColor(1F, 1F, 1F, 1F);

        var window = MC.getWindow();
        var scale = window.getGuiScale();
        var viewWidth = (float) (window.getWidth() / scale);
        var viewHeight = (float) (window.getHeight() / scale);

        var viewport = new Matrix4f().translation((2F * left + width) / viewWidth - 1F, 1F - (2F * top + height) / viewHeight, 0F)
                .scale(sceneWidth / viewWidth, sceneHeight / viewHeight, 1F);

        if (!carried.isEmpty())
            held = null;
        else if (held != null)
            carried = held.entry.stack();

        if (masked) {
            if (opening == null)
                opening = new TextureTarget((int) ((Math.max(tooltip.bounds.width(), windowWidth) + 2 * INNER_PADDING) * scale),
                        (int) ((Math.max(tooltip.bounds.height(), windowHeight) + 2 * INNER_PADDING) * scale), true, Minecraft.ON_OSX);

            var projection = RenderSystem.getProjectionMatrix();
            var sorting = RenderSystem.getVertexSorting();
            var sceneLeft = field.left() + (field.width() - sceneWidth) / 2F;
            var sceneTop = field.top() + (field.height() - sceneHeight) / 2F;

            opening.clear(Minecraft.ON_OSX);
            opening.bindWrite(true);

            try {
                RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(sceneLeft, sceneLeft + sceneWidth, sceneTop + sceneHeight, sceneTop, 1000F, ClientHooks.getGuiFarPlane()), VertexSorting.ORTHOGRAPHIC_Z);

                renderContents(graphics, new Matrix4f(), palette, carried, mouseX, mouseY);
            } finally {
                RenderSystem.setProjectionMatrix(projection, sorting);

                MC.getMainRenderTarget().bindWrite(true);
            }

            AstralVoidOverlay.render(opening.getColorTextureId(), coverage, sceneWidth / sceneHeight, palette, viewport);
        } else {
            release();

            graphics.enableScissor(x - INNER_PADDING, y - INNER_PADDING, Math.round(left + width) + INNER_PADDING, Math.round(top + height) + INNER_PADDING);

            renderContents(graphics, viewport, palette, carried, mouseX, mouseY);

            graphics.disableScissor();
        }

        pose.mulPose(frame);
        pose.translate(0F, 0F, 40F);

        graphics.setColor(1F, 1F, 1F, alpha);

        TooltipRenderUtil.renderTooltipBackground(graphics, x, y, frameWidth, frameHeight, 0, 0, 0, borderTop, borderBottom);

        graphics.flush();

        pose.translate(0F, 0F, -400F);

        NeoForge.EVENT_BUS.post(new TooltipDisplayEvent(satchel, graphics, frameWidth, frameHeight, x, y, borderTop, borderBottom));

        graphics.setColor(1F, 1F, 1F, 1F);

        pose.popPose();

        if (held != null)
            renderHeld(graphics, palette, mouseX, mouseY);
    }

    private void renderHeld(GuiGraphics graphics, AstralPalette palette, int x, int y) {
        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(0F, 0F, 400F);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);

        var glow = AstralSprites.begin(AstralSprites.STAR_GLOW);

        AstralSprites.quad(glow, pose.last().pose(), x, y, 1F, RIGHT, UP, 18F, 0F, glowColor(held.entry.stack(), palette), 225);
        AstralSprites.end(glow);

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();

        renderItem(graphics, held.entry, x, y);
        renderCount(graphics, held.entry.amount(), x, y, 0F, true);

        graphics.flush();

        pose.popPose();
    }

    void release() {
        if (opening == null)
            return;

        opening.destroyBuffers();
        opening = null;

        MC.getMainRenderTarget().bindWrite(true);
    }

    private void renderContents(GuiGraphics graphics, Matrix4f viewport, AstralPalette palette, ItemStack carried, int mouseX, int mouseY) {
        var time = MC.level.getGameTime() + (double) RenderUtils.getPartialTick(false);
        var pose = graphics.pose();

        renderSky(viewport, palette, time);

        animations.values().removeIf(animation -> animation.progress(lastFrame) >= 1F);

        hovered = isReady() ? pick(mouseX, mouseY) : null;

        if (icons.isEmpty() && animations.isEmpty())
            return;

        var focus = carried.isEmpty() ? hovered : null;
        var stack = isReady() && !isBorder(mouseX, mouseY) ? carried : ItemStack.EMPTY;
        var step = 80F / Math.max(6, icons.size());

        pose.pushPose();
        pose.last().pose().scale(1F, 1F, 0.25F);

        renderHighlights(graphics, palette, time, focus == null ? stack : focus.entry.stack(),
                focus == null ? mouseX : focus.x, focus == null ? mouseY : focus.y);

        pose.translate(0F, 0F, 16F);
        pose.last().pose().scale(1F, 1F, step / 40F);

        if (held != null) {
            graphics.setColor(0.4F, 0.4F, 0.4F, 0.4F);
            graphics.renderItem(held.entry.stack(), held.x - 8, held.y - 8);
            graphics.setColor(1F, 1F, 1F, 1F);

            pose.translate(0F, 0F, 40F);
        }

        for (var icon : icons) {
            if (icon == held)
                continue;

            renderItem(graphics, icon.entry, icon.x, icon.y);

            if (opening != null)
                opening.bindWrite(true);

            if (icon != hovered)
                renderCount(graphics, icon.entry.amount(), icon.x, icon.y, windowLeft, false);

            pose.translate(0F, 0F, 40F);
        }

        if (hovered != null)
            renderCount(graphics, hovered.entry.amount(), hovered.x, hovered.y, windowLeft, true);

        graphics.flush();

        pose.popPose();
    }

    private void renderItem(GuiGraphics graphics, Entry entry, int x, int y) {
        var scale = getItemScale(entry.id());
        var pose = graphics.pose();

        if (scale != 1F) {
            pose.pushPose();
            pose.last().pose().scaleAround(scale, scale, 1F, x, y, 0F);
        }

        graphics.renderItem(entry.stack(), x - 8, y - 8);

        if (scale != 1F)
            pose.popPose();
    }

    private void renderSky(Matrix4f viewport, AstralPalette palette, double ticks) {
        var focalLength = Math.min(width * 0.75F, height * 1.5F);
        var halfWidth = (width + 2 * INNER_PADDING) / (2F * focalLength);
        var halfHeight = (height + 2 * INNER_PADDING) / (2F * focalLength);
        var projection = viewport.frustum(-halfWidth, halfWidth, -halfHeight, halfHeight, 1F, Float.POSITIVE_INFINITY);
        var oldProjection = RenderSystem.getProjectionMatrix();
        var sorting = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();

        modelView.pushMatrix();
        modelView.identity();

        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();

        var view = new Matrix4f();
        var time = AstralSpace.getTime();
        var stars = palette.stars();

        AstralDomeRenderer.render(view, time, Vec3.ZERO, 0F, (float) radius, palette);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        StarFieldRenderer.renderSpace(view, RIGHT, new Vector3f(0F, 1F, 0F), time, stars.background(), stars.fog());
        ConstellationRenderer.renderPreview(ticks, stars.constellations(), halfWidth, halfHeight);

        modelView.popMatrix();

        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(oldProjection, sorting);

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static int glowColor(ItemStack stack, AstralPalette palette) {
        return palette == AstralPalette.GOLDEN ? 0xFFB840 : AstralSpaceRenderer.getGlowColor(stack, MC.getItemRenderer().getModel(stack, MC.level, MC.player, 0));
    }

    private void renderHighlights(GuiGraphics graphics, AstralPalette palette, double time, ItemStack focus, int startX, int startY) {
        var matrix = graphics.pose().last().pose();
        var links = new ArrayList<ConstellationLine>();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);

        var glow = AstralSprites.begin(AstralSprites.STAR_GLOW);

        for (var icon : icons) {
            var stack = icon.entry.stack();
            var matches = icon != held && ItemStack.isSameItemSameComponents(stack, focus);

            AstralSprites.quad(glow, matrix, icon.x, icon.y, 1F, RIGHT, UP, matches ? 18F : 14F, 0F, glowColor(stack, palette), matches ? 225 : 120);

            if (matches)
                ConstellationLine.addGuiLink(links, startX, startY, icon.x, icon.y, icon.x);
        }

        for (var animation : animations.values()) {
            var light = Mth.sin(Mth.PI * animation.progress(lastFrame));

            AstralSprites.quad(glow, matrix, field.left() + animation.x, field.top() + animation.y, 1F, RIGHT, UP,
                    14F + 10F * light, 0F, palette.stars().links().primary().getARGB(), (int) (220F * light));
        }

        AstralSprites.end(glow);
        ConstellationRenderer.renderGuiLinks(matrix, links, time, palette.stars().links());

        if (!animations.isEmpty())
            renderSparks(matrix, palette.stars().links().secondary().getARGB());

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void renderSparks(Matrix4f matrix, int color) {
        var sparks = AstralSprites.begin(AstralSprites.SPARK);

        for (var animation : animations.values()) {
            var t = animation.progress(lastFrame);
            var travel = t * (2F - t);
            var x = field.left() + animation.x;
            var y = field.top() + animation.y;

            for (var spark : animation.sparks)
                AstralSprites.quad(sparks, matrix, x + spark.x * travel, y + spark.y * travel, 1F,
                        RIGHT, UP, 8F * (1F - t), 0F, color, (int) (255F * (1F - t)));
        }

        AstralSprites.end(sparks);
    }

    private static void renderCount(GuiGraphics graphics, int amount, int x, int y, float left, boolean hovered) {
        if (amount <= 1)
            return;

        var text = AstralTooltip.formatCount(amount, hovered);
        var textWidth = MC.font.width(text);
        var scale = hovered ? 0.75F : Math.min(0.75F, 22F / textWidth);

        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(0F, 0F, 170F);

        AstralTooltip.drawCount(graphics, text, Math.max(left, x + 9 - textWidth * scale), y + 9 - MC.font.lineHeight * scale, scale, 0xFFFFFF, 1F);

        pose.popPose();
    }
}
