package it.hurts.sskirillss.relics.client.renderer.items;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import it.hurts.sskirillss.relics.client.style.base.RelicStyle;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import it.hurts.sskirillss.relics.init.RelicsRelicStyles;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.awt.*;
import java.util.*;
import java.util.List;

public class RelicAuraRenderer {
    private static final RelicStyle DEFAULT_STYLE = new RelicStyle();

    private static final Map<TextureAtlasSprite, List<OctoColor>> SPRITE_COLORS = new WeakHashMap<>();

    private static final int HUE_SECTORS = 12;
    private static final int MAX_ACCENTS = 3;

    public static void render(GuiGraphics graphics, Player player, ItemStack stack, BakedModel model, int seed, boolean flawless) {
        var style = RelicsRelicStyles.getStyle(stack.getItem()).orElse(DEFAULT_STYLE);
        var colors = flawless ? style.getFlawlessAuraColors(player, stack) : style.getAuraColors(player, stack);
        var sprite = RenderUtils.getItemSprite(model);

        if (!flawless && colors == null)
            colors = SPRITE_COLORS.computeIfAbsent(sprite, RelicAuraRenderer::extractAccents);

        if (colors.isEmpty())
            return;

        var start = flawless ? style.getFlawlessStartColor(player, stack) : null;
        var end = flawless ? style.getFlawlessEndColor(player, stack) : null;

        if (flawless && (start == null || end == null))
            return;

        var pose = new Matrix4f(graphics.pose().last().pose());
        var depthScale = Vector3f.length(pose.m20(), pose.m21(), pose.m22());

        pose.translateLocal(0F, 0F, -16F * Math.min(1F, depthScale));

        draw(graphics, player, pose, sprite.contents().width(), sprite.contents().height(),
                GlowRenderer.phaseOffset(BuiltInRegistries.ITEM.getKey(stack.getItem()).hashCode() ^ seed), colors, start, end);
    }

    public static void renderIconAura(GuiGraphics graphics, Player player, String icon, float x, float y, List<OctoColor> colors, OctoColor start, OctoColor end) {
        var pose = new Matrix4f(graphics.pose().last().pose()).translate(x, y, -1F);

        draw(graphics, player, pose, Math.round(x * 2F), Math.round(y * 2F), GlowRenderer.phaseOffset(icon.hashCode()), colors, start, end);
    }

    private static void draw(GuiGraphics graphics, Player player, Matrix4f pose, int width, int height, float phase, List<OctoColor> colors, OctoColor start, OctoColor end) {
        if (RelicsCoreShaders.SPOT_GLOW_SHADER == null)
            return;

        graphics.flush();

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.depthMask(false);

        var time = (player.tickCount + RenderUtils.getPartialTick(false)) / 20F;
        var buffer = GlowRenderer.beginSpots(time, start == null ? 12F : 16F, colors.size(), start, end);

        for (var color : colors)
            GlowRenderer.spot(buffer, pose, 0F, 0F, 0F, 16F, phase, color.getARGB(), width, height);

        BufferUploader.drawWithShader(buffer.buildOrThrow());

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static List<OctoColor> extractAccents(TextureAtlasSprite sprite) {
        var accents = new Accent[HUE_SECTORS];
        var hsb = new float[3];
        var total = 0D;
        var count = 0;

        for (var y = 0; y < sprite.contents().height(); y++) {
            for (var x = 0; x < sprite.contents().width(); x++) {
                var pixel = sprite.getPixelRGBA(0, x, y);
                var alpha = FastColor.ABGR32.alpha(pixel);

                if (alpha == 0)
                    continue;

                Color.RGBtoHSB(FastColor.ABGR32.red(pixel), FastColor.ABGR32.green(pixel), FastColor.ABGR32.blue(pixel), hsb);

                var score = alpha * hsb[1] * hsb[2] * hsb[2];
                var sector = Math.round(hsb[0] * HUE_SECTORS) % HUE_SECTORS;

                if (accents[sector] == null || score > accents[sector].score())
                    accents[sector] = new Accent(OctoColor.fromHSV(hsb[0], hsb[1], 1F, 1F), score);

                total += score;
                count++;
            }
        }

        if (count == 0)
            return List.of();

        var average = total / count;

        return Arrays.stream(accents)
                .filter(accent -> accent != null && accent.score() >= average)
                .sorted(Comparator.comparingDouble(Accent::score).reversed())
                .limit(MAX_ACCENTS)
                .map(Accent::color)
                .toList();
    }

    private record Accent(OctoColor color, float score) {
    }
}
