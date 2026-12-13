package it.hurts.sskirillss.relics.client.renderer.items;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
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
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class RelicAuraRenderer {
    private static final RelicStyle DEFAULT_STYLE = new RelicStyle();

    private static final Map<TextureAtlasSprite, List<OctoColor>> SPRITE_COLORS = new WeakHashMap<>();

    private static final int HUE_SECTORS = 12;
    private static final int MAX_ACCENTS = 3;

    public static void render(GuiGraphics graphics, Player player, ItemStack stack, BakedModel model, boolean flawless) {
        var shader = RelicsCoreShaders.RELIC_AURA_SHADER;
        var style = RelicsRelicStyles.getStyle(stack.getItem()).orElse(DEFAULT_STYLE);
        var colors = flawless ? style.getFlawlessAuraColors(player, stack) : style.getAuraColors(player, stack);

        if (!flawless && colors == null)
            colors = SPRITE_COLORS.computeIfAbsent(model.getParticleIcon(ModelData.EMPTY), RelicAuraRenderer::extractAccents);

        if (shader == null || colors.isEmpty())
            return;

        if (flawless) {
            var start = style.getFlawlessStartColor(player, stack);
            var end = style.getFlawlessEndColor(player, stack);

            if (start == null || end == null)
                return;

            shader.safeGetUniform("StartColor").set(start.r(), start.g(), start.b(), start.a());
            shader.safeGetUniform("EndColor").set(end.r(), end.g(), end.b(), end.a());
        }

        graphics.flush();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.depthMask(false);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, AstralSprites.STAR_GLOW);

        shader.safeGetUniform("Time").set((player.tickCount + RenderUtils.getPartialTick(false)) / 20F);
        shader.safeGetUniform("Phase").set(BuiltInRegistries.ITEM.getId(stack.getItem()) * 2.4F);
        shader.safeGetUniform("LayerCount").set(colors.size());
        shader.safeGetUniform("Flawless").set(flawless ? 1 : 0);

        var pose = new Matrix4f(graphics.pose().last().pose());
        var depthScale = Vector3f.length(pose.m20(), pose.m21(), pose.m22());

        pose.translateLocal(0F, 0F, -16F * Math.min(1F, depthScale));

        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        for (var color : colors) {
            var argb = color.getARGB();

            buffer.addVertex(pose, -16F, -16F, 0F).setUv(0F, 0F).setColor(argb);
            buffer.addVertex(pose, -16F, 16F, 0F).setUv(0F, 1F).setColor(argb);
            buffer.addVertex(pose, 16F, 16F, 0F).setUv(1F, 1F).setColor(argb);
            buffer.addVertex(pose, 16F, -16F, 0F).setUv(1F, 0F).setColor(argb);
        }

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
