package it.hurts.sskirillss.relics.client.astral;

import com.mojang.datafixers.util.Either;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@EventBusSubscriber(modid = Relics.MODID, value = Dist.CLIENT)
public class AstralTooltip {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final List<Label> LABELS = new ArrayList<>();
    private static final float APPEAR_DURATION = 0.15F;

    private static Matrix4f viewProjection;
    private static Vec3 camera;
    private static UUID aimed;
    private static Label target;
    private static AstralSatchelItem.Entry renderingEntry;
    private static float focusedAt;
    private static UUID rejected;
    private static float rejectedUntil;

    private static String language;
    private static NumberFormat exactNumbers;
    private static NumberFormat compactNumbers;

    private record Label(AstralSatchelItem.Entry entry, float x, float y, float radius, float opacity) {
    }

    public static void reset() {
        LABELS.clear();
        aimed = null;
        target = null;
        rejected = null;
    }

    public static void inventoryFull(UUID id) {
        rejected = id;
        rejectedUntil = AstralSpace.getTime() + 1.5F;
    }

    public static void beginFrame(UUID id, float time, Matrix4f projection, Vec3 origin) {
        viewProjection = projection;
        camera = origin;
        LABELS.clear();
        target = null;

        if (!Objects.equals(aimed, id)) {
            aimed = id;
            focusedAt = time;
        }

        prepareNumbers();
    }

    static void prepareNumbers() {
        var selected = MC.getLanguageManager().getSelected();

        if (!selected.equals(language)) {
            var locale = Locale.forLanguageTag(selected.replace('_', '-'));

            language = selected;
            exactNumbers = NumberFormat.getIntegerInstance(locale);
            compactNumbers = NumberFormat.getCompactNumberInstance(locale, NumberFormat.Style.SHORT);
            compactNumbers.setMaximumFractionDigits(1);
        }
    }

    static String formatCount(int amount, boolean focused) {
        return (focused ? exactNumbers : compactNumbers).format(amount);
    }

    public static void add(AstralSatchelItem.Entry entry, float x, float y, float radius, float opacity) {
        var focused = entry.id().equals(aimed);

        if (!focused)
            opacity *= Mth.clamp(radius / MC.font.lineHeight - 1F, 0F, 1F);

        if (opacity <= 0F)
            return;

        var label = new Label(entry, x, y, radius, opacity);

        if (focused)
            target = label;

        LABELS.add(label);
    }

    public static void renderCounts(GuiGraphics graphics) {
        if (!AstralSpace.isRendering() || MC.screen != null || MC.options.hideGui)
            return;

        LABELS.sort(Comparator.comparingDouble(Label::radius).reversed());

        var occupied = new ArrayList<ScreenRectangle>();

        for (var label : LABELS) {
            var entry = label.entry();
            var radius = label.radius();
            var scale = Mth.clamp(radius / (2F * MC.font.lineHeight), 0.75F, 1.25F);

            if (entry.amount() > 1) {
                var text = formatCount(entry.amount(), label == target);
                var width = MC.font.width(text) * scale;

                var x = label.x() + radius * 0.9F - width;
                var y = label.y() + radius * 0.9F - MC.font.lineHeight * scale;

                var bounds = new ScreenRectangle(Math.round(x) - 1, Math.round(y) - 1, Mth.ceil(width) + 2, Mth.ceil(MC.font.lineHeight * scale) + 2);

                if (label == target || occupied.stream().noneMatch(bounds::overlaps)) {
                    drawCount(graphics, text, x, y, scale, 0xFFFFFF, label.opacity());

                    occupied.add(bounds);
                }
            }

            occupied.add(new ScreenRectangle(Math.round(label.x() - radius * 0.7F), Math.round(label.y() - radius * 0.7F), Math.round(radius * 1.4F), Math.round(radius * 1.4F)));
        }

        for (var change : AstralMotion.getChanges()) {
            var progress = change.age() / AstralMotion.CHANGE_DURATION;

            if (progress < 0F)
                continue;

            var pos = change.position().subtract(camera);
            var point = viewProjection.transform(new Vector4f((float) pos.x, (float) pos.y, (float) pos.z, 1F));

            if (point.w <= 0F || Math.abs(point.x) > point.w || Math.abs(point.y) > point.w)
                continue;

            var x = (1F + point.x / point.w) * graphics.guiWidth() * 0.5F;
            var y = (1F - point.y / point.w) * graphics.guiHeight() * 0.5F;
            var text = (change.amount() > 0 ? "+" : "") + compactNumbers.format(change.amount());
            var color = AstralSpace.isVisuallyFlawless() ? 0xFFE598 : change.amount() > 0 ? 0x96FFD0 : 0xBDDDFF;

            drawCount(graphics, text, x + 8F, y - 16F - progress * 16F, 1F, color, 1F - progress);
        }

        graphics.flush();
    }

    static void drawCount(GuiGraphics graphics, String text, float x, float y, float scale, int color, float opacity) {
        var alpha = (int) (opacity * 255F);

        if (alpha < 4)
            return;

        var pose = graphics.pose();

        pose.pushPose();
        pose.translate(x, y, 0F);
        pose.scale(scale, scale, 1F);

        MC.font.drawInBatch8xOutline(Component.literal(text).getVisualOrderText(), 0F, 0F, color | alpha << 24, 0x090817 | alpha << 24, pose.last().pose(), graphics.bufferSource(), LightTexture.FULL_BRIGHT);

        pose.popPose();
    }

    public static void render(GuiGraphics graphics) {
        if (!AstralSpace.isRendering() || MC.screen != null || MC.options.hideGui || target == null)
            return;

        render(graphics, target.entry(), 0, 0);
    }

    static boolean isRenderingEntry() {
        return renderingEntry != null;
    }

    static void render(GuiGraphics graphics, AstralSatchelItem.Entry entry, int x, int y) {
        var pose = graphics.pose();

        pose.pushPose();

        renderingEntry = entry;

        try {
            graphics.renderTooltip(MC.font, entry.stack(), x, y);
        } finally {
            renderingEntry = null;

            pose.popPose();
        }
    }

    @SubscribeEvent
    public static void onGatherTooltip(RenderTooltipEvent.GatherComponents event) {
        if (renderingEntry == null || event.getItemStack() != renderingEntry.stack() || event.getTooltipElements().isEmpty())
            return;

        if (!renderingEntry.id().equals(rejected) || AstralSpace.getTime() >= rejectedUntil)
            return;

        var elements = event.getTooltipElements();
        var index = elements.size() > 1 && elements.get(1).right().isPresent() ? 2 : 1;

        elements.add(index, Either.left(Component.translatable("relics.message.astral_satchel.inventory_full").withStyle(ChatFormatting.RED)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTooltipPre(RenderTooltipEvent.Pre event) {
        if (MC.screen != null || renderingEntry == null || event.getItemStack() != renderingEntry.stack())
            return;

        var progress = Mth.clamp((AstralSpace.getTime() - focusedAt) / APPEAR_DURATION, 0F, 1F);
        var scale = 0.5F + 0.25F * progress * progress * (3F - 2F * progress);
        var width = event.getComponents().stream().mapToInt(component -> component.getWidth(event.getFont())).max().orElseThrow();
        var gap = target.radius() / scale + 6F;
        var right = target.x() + (gap + 12 + width) * scale < event.getScreenWidth() - 4;
        var pose = event.getGraphics().pose();

        pose.translate(target.x() + (right ? gap : -(gap + 24 + width)) * scale, target.y(), 0F);
        pose.scale(scale, scale, 1F);
    }
}
