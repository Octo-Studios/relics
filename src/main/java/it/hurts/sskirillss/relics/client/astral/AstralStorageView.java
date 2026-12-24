package it.hurts.sskirillss.relics.client.astral;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.hurts.sskirillss.relics.api.events.utility.TooltipDisplayEvent;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
import it.hurts.sskirillss.relics.client.renderer.sky.ConstellationRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.ConstellationRenderer.ConstellationLine;
import it.hurts.sskirillss.relics.client.renderer.sky.StarFieldRenderer;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import it.hurts.sskirillss.relics.init.RelicsDataComponents;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.items.AstralSatchelItem.Entry;
import it.hurts.sskirillss.relics.items.AstralSatchelItem.WindowScale;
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
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class AstralStorageView {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int ICON_SIZE = 16;
    private static final int MIN_COLUMNS = 6;
    private static final int BORDER = 4;
    private static final int PADDING_Y = BORDER + ICON_SIZE / 2;
    private static final int MARGIN = 8;
    private static final int INNER_PADDING = TooltipRenderUtil.PADDING_LEFT - 1;

    private static final Vector3f RIGHT = new Vector3f(1F, 0F, 0F);
    private static final Vector3f UP = new Vector3f(0F, -1F, 0F);

    private final List<Icon> icons = new ArrayList<>();
    private final Map<UUID, ItemAnimation> animations = new HashMap<>();

    private final int maxArea;

    @Getter
    private WindowScale windowScale;

    @Getter
    private Icon held;
    @Getter
    private Icon hovered;

    private float windowLeft;
    private float windowTop;
    private float windowWidth;
    private float windowHeight;
    private float paddingX;
    private Vector2f dragOffset;
    private int resizeX;
    private int resizeY;
    private WindowScale dragScale;
    private boolean moved;

    private Tooltip tooltip;
    private long lastFrame = System.nanoTime();
    private boolean closing;
    private float progress;
    private float resize;
    private float opacity = 1F;
    private TextureTarget opening;

    private List<Entry> entries;
    private double radius;

    private float left;
    private float top;
    private float width;
    private float height;

    final class Icon {
        private final Entry entry;
        private final float phase;
        private final float u;
        private final float v;

        Icon(Entry entry) {
            this.entry = entry;
            phase = GlowRenderer.phaseOffset(entry.id().hashCode());

            var position = AstralSatchelItem.clamp(entry.position(), radius);
            var x = position.x / (radius - 1D);
            var y = position.y / (radius - 1D);

            u = (float) ((1D + project(x, y)) / 2D);
            v = (float) ((1D - project(y, x)) / 2D);
        }

        Entry entry() {
            return entry;
        }

        float x() {
            return windowLeft + paddingX + u * (windowWidth - 2 * paddingX);
        }

        float y() {
            return windowTop + PADDING_Y + v * (windowHeight - 2 * PADDING_Y);
        }

        boolean contains(float mouseX, float mouseY) {
            var x = x();
            var y = y();

            return mouseX >= x - 8 && mouseX < x + 8 && mouseY >= y - 8 && mouseY < y + 8;
        }
    }

    private record ItemAnimation(long start, Icon icon, Vec3[] sparks) {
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

        maxArea = AstralSatchelItem.getMaxWindowArea(MC.player, satchel);

        var scale = satchel.get(RelicsDataComponents.ASTRAL_SATCHEL_WINDOW_SCALE);

        if (scale == null)
            setWindowScale((tooltip.bounds.width() - 2 * BORDER) / (float) ICON_SIZE, (tooltip.bounds.height() - 2 * BORDER) / (float) ICON_SIZE);
        else
            setWindowScale(scale.width(), scale.height());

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

    private static int edge(float position, float start, float size) {
        return position < start + BORDER ? -1 : position >= start + size - BORDER ? 1 : 0;
    }

    boolean isBorder(float x, float y) {
        return edge(x, windowLeft, windowWidth) != 0 || edge(y, windowTop, windowHeight) != 0;
    }

    private void setWindowScale(float columns, float rows) {
        var maxColumns = (MC.screen.width - 2 * (MARGIN + BORDER)) / (float) ICON_SIZE;
        var maxRows = (MC.screen.height - 2 * (MARGIN + BORDER)) / (float) ICON_SIZE;

        if (dragScale != null && resizeX != 0 && resizeY != 0) {
            var startColumns = dragScale.width();
            var startRows = dragScale.height();
            var scale = (columns * startColumns + rows * startRows) / (Mth.square(startColumns) + Mth.square(startRows));
            var screenLimit = Math.min(maxColumns / startColumns, maxRows / startRows);
            var areaLimit = Mth.sqrt(maxArea / (startColumns * startRows));

            scale = Math.min(scale, Math.min(screenLimit, areaLimit));

            columns = startColumns * scale;
            rows = startRows * scale;
        } else if (dragScale != null && resizeX != 0)
            maxColumns = Math.min(maxColumns, maxArea / rows);

        windowScale = WindowScale.fit(Mth.clamp(columns, MIN_COLUMNS, maxColumns), Math.min(rows, maxRows), maxArea);

        windowWidth = ICON_SIZE * Math.max(MIN_COLUMNS, windowScale.width()) + 2 * BORDER;
        windowHeight = ICON_SIZE * windowScale.height() + 2 * BORDER;
        paddingX = (windowWidth - ICON_SIZE * (windowScale.width() - 1F)) / 2F;
    }

    boolean isDragging() {
        return dragOffset != null;
    }

    void startDrag(float x, float y, boolean canResize) {
        resizeX = canResize ? edge(x, windowLeft, windowWidth) : 0;
        resizeY = canResize ? edge(y, windowTop, windowHeight) : 0;
        dragScale = resizeX == 0 && resizeY == 0 ? null : windowScale;
        dragOffset = dragScale == null ? new Vector2f(x - windowLeft, y - windowTop) : new Vector2f(x, y);
    }

    void drag(float x, float y) {
        if (dragOffset == null)
            return;

        moved = true;

        if (dragScale == null) {
            windowLeft = x - dragOffset.x;
            windowTop = y - dragOffset.y;

            return;
        }

        var previousWidth = windowWidth;
        var previousHeight = windowHeight;

        setWindowScale(dragScale.width() + (x - dragOffset.x) * resizeX / ICON_SIZE,
                dragScale.height() + (y - dragOffset.y) * resizeY / ICON_SIZE);

        if (resizeX < 0)
            windowLeft += previousWidth - windowWidth;

        if (resizeY < 0)
            windowTop += previousHeight - windowHeight;
    }

    boolean stopDrag() {
        var resized = dragScale != null && !windowScale.equals(dragScale);

        dragOffset = null;
        dragScale = null;

        return resized;
    }

    Icon pick(float x, float y) {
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

    float horizontal(float x) {
        return windowWidth == 2 * paddingX ? 0F : 2F * (x - windowLeft - paddingX) / (windowWidth - 2 * paddingX) - 1F;
    }

    float vertical(float y) {
        return windowHeight == 2 * PADDING_Y ? 0F : 1F - 2F * (y - windowTop - PADDING_Y) / (windowHeight - 2 * PADDING_Y);
    }

    private static double project(double x, double y) {
        var base = 2D + x * x - y * y;
        var offset = 2D * Math.sqrt(2D) * x;

        return (Math.sqrt(Math.max(0D, base + offset)) - Math.sqrt(Math.max(0D, base - offset))) / 2D;
    }

    private float clampPosition(float position, float size, int screenSize) {
        return moved ? Mth.clamp(position, MARGIN - size, screenSize - MARGIN)
                : Mth.clamp(position, MARGIN, screenSize - size - MARGIN);
    }

    private void layout(AbstractContainerScreen<?> screen, ItemStack satchel, double radius) {
        var bounds = tooltip.bounds;
        var size = (float) Mth.smoothstep(resize);

        if (windowWidth > screen.width - 2 * MARGIN || windowHeight > screen.height - 2 * MARGIN)
            setWindowScale(windowScale.width(), windowScale.height());

        windowLeft = clampPosition(windowLeft, windowWidth, screen.width);
        windowTop = clampPosition(windowTop, windowHeight, screen.height);

        left = Mth.lerp(size, bounds.left(), windowLeft);
        top = Mth.lerp(size, bounds.top(), windowTop);
        width = Mth.lerp(size, bounds.width(), windowWidth);
        height = Mth.lerp(size, bounds.height(), windowHeight);

        var contents = AstralSatchelItem.getEntries(satchel);

        if (contents != entries || radius != this.radius) {
            var previous = held;

            held = null;
            this.radius = radius;

            icons.clear();

            for (var entry : contents) {
                var icon = new Icon(entry);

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
            animate(new Icon(removed));
    }

    private void animate(Icon icon) {
        var sparks = new Vec3[7];

        for (var i = 0; i < sparks.length; i++)
            sparks[i] = AstralFX.randomInSphere(24D);

        animations.put(icon.entry.id(), new ItemAnimation(lastFrame, icon, sparks));
    }

    float getItemScale(UUID id) {
        var animation = animations.get(id);

        return animation == null ? 1F : 1F + 0.2F * Mth.square(Mth.sin(Mth.PI * animation.progress(lastFrame)));
    }

    Vector2f freePosition() {
        var result = new Vector2f(windowLeft + windowWidth / 2F, windowTop + windowHeight / 2F);

        if (icons.isEmpty())
            return result;

        var best = 0F;

        var random = new LegacyRandomSource(icons.size());

        for (var i = 0; i < width * height / (ICON_SIZE * ICON_SIZE); i++) {
            var x = windowLeft + paddingX + random.nextFloat() * (windowWidth - 2 * paddingX);
            var y = windowTop + PADDING_Y + random.nextFloat() * (windowHeight - 2 * PADDING_Y);
            var gap = Float.MAX_VALUE;

            for (var icon : icons)
                gap = Math.min(gap, Mth.square(x - icon.x()) + Mth.square(y - icon.y()));

            if (gap > best) {
                best = gap;

                result.set(x, y);
            }
        }

        return result;
    }

    void render(GuiGraphics graphics, AbstractContainerScreen<?> screen, ItemStack satchel, int mouseX, int mouseY, int distributed) {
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
            var sceneLeft = windowLeft + (windowWidth - sceneWidth) / 2F;
            var sceneTop = windowTop + (windowHeight - sceneHeight) / 2F;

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
            renderHeld(graphics, palette, mouseX, mouseY, held.entry.amount() - distributed);
    }

    private void renderHeld(GuiGraphics graphics, AstralPalette palette, int x, int y, int amount) {
        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(0F, 0F, 400F);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);

        var glow = GlowRenderer.beginSpots(AstralSpace.getTime());

        drawIconGlow(glow, pose.last().pose(), held, x, y, 18F, 225, palette);
        AstralSprites.end(glow);

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();

        renderItem(graphics, held.entry, x, y);
        renderCount(graphics, amount, x, y, 0F, true);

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

        hovered = isReady() && !isDragging() ? pick(mouseX, mouseY) : null;

        if (icons.isEmpty() && animations.isEmpty())
            return;

        var focus = carried.isEmpty() ? hovered : null;
        var stack = isReady() && !isBorder(mouseX, mouseY) ? carried : ItemStack.EMPTY;
        var step = 80F / Math.max(6, icons.size());

        pose.pushPose();
        pose.last().pose().scale(1F, 1F, 0.25F);

        renderHighlights(graphics, palette, time, focus == null ? stack : focus.entry.stack(),
                focus == null ? mouseX : focus.x(), focus == null ? mouseY : focus.y());

        pose.translate(0F, 0F, 16F);
        pose.last().pose().scale(1F, 1F, step / 40F);

        for (var icon : icons) {
            if (icon == held)
                continue;

            renderItem(graphics, icon.entry, icon.x(), icon.y());

            if (opening != null)
                opening.bindWrite(true);

            if (icon != hovered)
                renderCount(graphics, icon.entry.amount(), icon.x(), icon.y(), windowLeft, false);

            pose.translate(0F, 0F, 40F);
        }

        if (hovered != null)
            renderCount(graphics, hovered.entry.amount(), hovered.x(), hovered.y(), windowLeft, true);

        graphics.flush();

        pose.popPose();
    }

    private void renderItem(GuiGraphics graphics, Entry entry, float x, float y) {
        var scale = getItemScale(entry.id());
        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(x, y, 0F);
        pose.last().pose().scale(scale, scale, 1F);

        graphics.renderItem(entry.stack(), -8, -8);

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

    private static void drawIconGlow(BufferBuilder glow, Matrix4f matrix, Icon icon, float x, float y, float radius, int alpha, AstralPalette palette) {
        var stack = icon.entry.stack();
        var model = MC.getItemRenderer().getModel(stack, MC.level, MC.player, 0);
        var sprite = RenderUtils.getItemSprite(model);
        var color = palette == AstralPalette.GOLDEN ? 0xFFB840 : AstralSpaceRenderer.getGlowColor(stack, sprite);

        GlowRenderer.spot(glow, matrix, x, y, 1F, radius, icon.phase, FastColor.ARGB32.color(alpha, color), sprite.contents().width(), sprite.contents().height());
    }

    private void renderHighlights(GuiGraphics graphics, AstralPalette palette, double time, ItemStack focus, float startX, float startY) {
        var matrix = graphics.pose().last().pose();
        var links = new ArrayList<ConstellationLine>();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);

        var glow = GlowRenderer.beginSpots(AstralSpace.getTime());

        for (var icon : icons) {
            if (icon == held)
                continue;

            var matches = ItemStack.isSameItemSameComponents(icon.entry.stack(), focus);

            drawIconGlow(glow, matrix, icon, icon.x(), icon.y(), matches ? 18F : 14F, matches ? 225 : 120, palette);

            if (matches)
                ConstellationLine.addGuiLink(links, startX, startY, icon.x(), icon.y(), icon.phase);
        }

        for (var animation : animations.values()) {
            var light = Mth.sin(Mth.PI * animation.progress(lastFrame));
            var model = MC.getItemRenderer().getModel(animation.icon.entry.stack(), MC.level, MC.player, 0);
            var frame = RenderUtils.getItemSprite(model).contents();

            GlowRenderer.spot(glow, matrix, animation.icon.x(), animation.icon.y(), 1F, 14F + 10F * light, animation.icon.phase,
                    FastColor.ARGB32.color((int) (220F * light), palette.stars().links().primary().getARGB()), frame.width(), frame.height());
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
            var x = animation.icon.x();
            var y = animation.icon.y();

            for (var spark : animation.sparks)
                AstralSprites.quad(sparks, matrix, x + spark.x * travel, y + spark.y * travel, 1F,
                        RIGHT, UP, 8F * (1F - t), 0F, color, (int) (255F * (1F - t)));
        }

        AstralSprites.end(sparks);
    }

    private static void renderCount(GuiGraphics graphics, int amount, float x, float y, float left, boolean hovered) {
        if (amount == 1)
            return;

        var text = AstralTooltip.formatCount(amount, hovered);
        var textWidth = MC.font.width(text);
        var scale = hovered ? 0.75F : Math.min(0.75F, 22F / textWidth);

        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(0F, 0F, 170F);

        AstralTooltip.drawCount(graphics, text, Math.max(left, x + 9 - textWidth * scale), y + 9 - MC.font.lineHeight * scale, scale, amount == 0 ? 0xFFFF55 : 0xFFFFFF, 1F);

        pose.popPose();
    }
}
