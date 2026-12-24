package it.hurts.sskirillss.relics.client.astral;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.AstralSprites;
import it.hurts.sskirillss.relics.client.renderer.sky.ConstellationRenderer;
import it.hurts.sskirillss.relics.client.renderer.sky.ConstellationRenderer.ConstellationLine;
import it.hurts.sskirillss.relics.client.renderer.sky.StarFieldRenderer;
import it.hurts.sskirillss.relics.client.screen.description.relic.widgets.BigRelicCardWidget;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AstralSpaceRenderer {
    private static final Minecraft MC = Minecraft.getInstance();

    private static final float ITEM_SIZE = 1.1F;
    private static final int GLOW_COLOR = 0x7596FF;
    private static final int GLOW_ALPHA = 153;

    private static final Map<UUID, ItemVisual> VISUALS = new HashMap<>();

    private static float lastFrameTime;

    private static class ItemVisual {
        final float phase;
        boolean visible;
        BakedModel model;
        TextureAtlasSprite sprite;
        Vec3 position;
        float hover;
        float matchGlow;
        float size;
        float fog;
        float glowSize;
        int glowColor;
        float mergeTarget;
        float mergeGlow;
        float yaw;
        float roll;

        ItemVisual(UUID id) {
            phase = GlowRenderer.phaseOffset(id.hashCode());
        }
    }

    public static void render(Matrix4f baseView, Matrix4f projectionMatrix, float partialTick, boolean buffered) {
        if (MC.player == null || MC.level == null)
            return;

        if (buffered)
            AstralSceneBuffer.bind();

        var time = AstralSpace.getTime();
        var delta = Mth.clamp(time - lastFrameTime, 0F, 0.1F);

        lastFrameTime = time;

        var camera = AstralSpace.getCamera(partialTick);
        var palette = AstralSpace.getPalette();
        var entries = AstralMotion.getRenderEntries();
        var projection = new Matrix4f(projectionMatrix);
        var zoom = 1F - Mth.clamp(AstralSpace.getSpeed(partialTick) / 0.4F, 0F, 1F) * 0.13F;

        projection.m00(projection.m00() * zoom);
        projection.m11(projection.m11() * zoom);

        var view = baseView;

        var oldProjection = RenderSystem.getProjectionMatrix();
        var oldSorting = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();

        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);

        modelView.pushMatrix();
        modelView.identity();

        RenderSystem.applyModelViewMatrix();

        FogRenderer.setupNoFog();

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        var clearColor = palette.clearColor();

        RenderSystem.clearColor(clearColor.r(), clearColor.g(), clearColor.b(), clearColor.a());
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();

        var hurtIntensity = MC.player.hurtTime > 0 ? (MC.player.hurtTime - partialTick) / MC.player.hurtDuration : 0F;

        AstralDomeRenderer.render(view, time, camera, hurtIntensity, (float) AstralSpace.getRadius(), palette);

        var right = new Vector3f(view.m00(), view.m10(), view.m20());
        var up = new Vector3f(view.m01(), view.m11(), view.m21());
        var pose = new PoseStack();

        pose.mulPose(view);
        pose.translate(-camera.x, -camera.y, -camera.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        var stars = palette.stars();
        var sky = StarFieldRenderer.skyMatrix(view, MC.level.getTimeOfDay(partialTick));

        StarFieldRenderer.renderSpace(pose.last().pose(), right, up, time, stars.background(), stars.fog());
        ConstellationRenderer.render(sky, MC.level.getGameTime() + (double) partialTick, stars.constellations(), 1F, true);

        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();

        var aimed = AstralSpace.updateAim(entries, camera, partialTick);

        renderItems(pose, entries, partialTick, time, delta, aimed, camera, projection, view, right, up, buffered);

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);

        AstralFX.render(pose, right, up, partialTick, time);

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();

        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);

        renderOverlay();

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();

        if (buffered) {
            RenderSystem.disableBlend();

            MC.getMainRenderTarget().bindWrite(true);
        }

        modelView.popMatrix();

        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(oldProjection, oldSorting);
        RenderSystem.defaultBlendFunc();
    }

    private static void renderItems(PoseStack pose, List<AstralSatchelItem.Entry> entries, float partialTick, float time, float delta, int aimed, Vec3 camera, Matrix4f projection, Matrix4f view, Vector3f right, Vector3f up, boolean buffered) {
        var bufferSource = MC.renderBuffers().bufferSource();
        var radius = (float) AstralSpace.getRadius();
        var viewProjection = new Matrix4f(projection).mul(view);
        var facing = new Quaternionf().setFromNormalized(view).conjugate();
        var window = MC.getWindow();
        var halfWidth = (float) (window.getWidth() / window.getGuiScale()) * 0.5F;
        var halfHeight = (float) (window.getHeight() / window.getGuiScale()) * 0.5F;
        var flawless = AstralSpace.isVisuallyFlawless();
        var matrix = pose.last().pose();
        var ids = new HashSet<UUID>();

        var target = aimed < 0 ? null : entries.get(aimed);

        AstralTooltip.beginFrame(target == null ? null : target.id(), time, viewProjection, camera);

        for (var i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            var id = entry.id();
            var visual = VISUALS.computeIfAbsent(id, ItemVisual::new);
            var matches = target != null && i != aimed && ItemStack.isSameItemSameComponents(entry.stack(), target.stack());

            ids.add(id);

            visual.hover = Mth.lerp(Mth.clamp(delta * 14F, 0F, 1F), visual.hover, i == aimed ? 1F : 0F);
            visual.matchGlow = Mth.approach(visual.matchGlow, matches ? 1F : 0F, delta * 5F);

            var hover = visual.hover;
            var position = AstralMotion.getPosition(entry, partialTick, hover);
            var point = new Vector4f((float) (position.x - camera.x), (float) (position.y - camera.y), (float) (position.z - camera.z), 1F);

            viewProjection.transform(point);

            var birth = AstralMotion.getBirth(entry);
            var size = ITEM_SIZE * birth * (1F + AstralSpace.HOVER_GROWTH * hover) * AstralMotion.getPulse(id);

            var fog = Mth.lerp(Math.max(hover, visual.matchGlow), Mth.clamp(1.15F - (float) camera.distanceTo(position) / (radius * 1.6F), 0F, 1F), 1F);

            visual.position = position;
            visual.mergeTarget = 0F;
            visual.glowSize = size * (1.85F + 0.35F * hover) * Mth.sqrt(fog);
            var extent = Math.max(size, visual.glowSize);

            visual.visible = size > 0F && point.w > 0F && Math.abs(point.x) < point.w + extent * projection.m00() && Math.abs(point.y) < point.w + extent * projection.m11();

            if (!visual.visible)
                continue;

            var motion = AstralMotion.getSlideEnergy(id);

            visual.model = MC.getItemRenderer().getModel(entry.stack(), MC.level, null, 0);
            visual.sprite = RenderUtils.getItemSprite(visual.model);
            visual.glowColor = FastColor.ARGB32.color(GLOW_ALPHA, flawless ? 0xFFB840 : getGlowColor(entry.stack(), visual.sprite));
            visual.size = size;
            visual.fog = fog;
            visual.yaw = Mth.sin(time * 0.75F + visual.phase) * 18F * (1F - hover) + motion * 25F;
            visual.roll = Mth.sin(time * 1.1F + visual.phase) * 3.5F * (1F - hover) - motion * 14F;

            var x = (1F + point.x / point.w) * halfWidth;
            var y = (1F - point.y / point.w) * halfHeight;
            var labelRadius = size * projection.m11() * halfHeight / (2F * point.w);

            AstralTooltip.add(entry, x, y, labelRadius, birth * (1F - motion));
        }

        VISUALS.keySet().retainAll(ids);

        var links = new ArrayList<ConstellationLine>(AstralMotion.getAttractions().size());

        for (var pair : AstralMotion.getAttractions()) {
            if (!AstralMotion.isAttracting(pair))
                continue;

            var first = VISUALS.get(pair.first());
            var second = VISUALS.get(pair.second());

            if (first == null || second == null || !first.visible && !second.visible)
                continue;

            var distance = first.position.distanceTo(second.position);
            var closeness = Mth.clamp((AstralSatchelItem.MERGE_RANGE - distance) / (AstralSatchelItem.MERGE_RANGE - AstralMotion.ATTRACT_CONTACT), 0D, 1D);

            first.mergeTarget = second.mergeTarget = 0.5F + 0.5F * (float) closeness;

            ConstellationLine.addLink(links, matrix.transformPosition(first.position.toVector3f()), matrix.transformPosition(second.position.toVector3f()), first.phase);
        }

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);

        var glow = GlowRenderer.beginSpots(time);

        for (var visual : VISUALS.values()) {
            visual.mergeGlow = Mth.approach(visual.mergeGlow, visual.mergeTarget, delta * 5F);

            if (!visual.visible)
                continue;

            var position = visual.position;
            var glowSize = visual.glowSize;
            var frame = visual.sprite.contents();

            GlowRenderer.spot(glow, matrix, position.x, position.y, position.z, right, up, glowSize, 0F, visual.phase, visual.glowColor, frame.width(), frame.height());

            var highlight = Mth.lerp(visual.mergeGlow, 0.6F * visual.matchGlow, 1F);

            if (highlight > 0F) {
                var boost = glowSize * Mth.sqrt(highlight);

                GlowRenderer.spot(glow, matrix, position.x, position.y, position.z, right, up, boost, 0F, visual.phase, visual.glowColor, frame.width(), frame.height());
            }
        }

        AstralSprites.end(glow);

        ConstellationRenderer.renderLinks(links, MC.level.getGameTime() + (double) partialTick, AstralSpace.getPalette().stars().links());

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();

        Lighting.setupFor3DItems();

        for (var entry : entries) {
            var visual = VISUALS.get(entry.id());

            if (!visual.visible)
                continue;

            var fog = visual.fog;

            if (flawless)
                RenderSystem.setShaderColor(Mth.lerp(fog, 0.85F, 1F), Mth.lerp(fog, 0.66F, 1F), Mth.lerp(fog, 0.4F, 1F), 1F);
            else
                RenderSystem.setShaderColor(Mth.lerp(fog, 0.55F, 1F), Mth.lerp(fog, 0.5F, 1F), Mth.lerp(fog, 0.85F, 1F), 1F);

            renderItem(pose, bufferSource, entry.stack(), visual.model, visual.position, facing, visual.size, visual.yaw, visual.roll, buffered);
        }

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);

        for (var flyer : AstralMotion.getFlyers()) {
            var progress = AstralMotion.getFlyerProgress(flyer);
            var position = AstralMotion.getFlyerPosition(flyer, partialTick);
            var model = MC.getItemRenderer().getModel(flyer.stack(), MC.level, null, 0);

            renderItem(pose, bufferSource, flyer.stack(), model, position, facing, ITEM_SIZE * (1F - progress), 0F, -18F * Mth.sin(progress * Mth.PI), buffered);
        }
    }

    static int getGlowColor(ItemStack stack, TextureAtlasSprite sprite) {
        var color = FastColor.ARGB32.multiply(BigRelicCardWidget.getItemColor(sprite), MC.getItemColors().getColor(stack, 0));
        var red = FastColor.ARGB32.red(color);
        var green = FastColor.ARGB32.green(color);
        var blue = FastColor.ARGB32.blue(color);
        var peak = Math.max(red, Math.max(green, blue));

        if (peak == 0)
            return GLOW_COLOR;

        return AstralSprites.mix(GLOW_COLOR, FastColor.ARGB32.color(red * 255 / peak, green * 255 / peak, blue * 255 / peak), 0.75F);
    }

    private static void renderItem(PoseStack pose, MultiBufferSource.BufferSource bufferSource, ItemStack stack, BakedModel model, Vec3 position, Quaternionf facing, float size, float yaw, float roll, boolean buffered) {
        pose.pushPose();
        pose.translate(position.x, position.y, position.z);
        pose.mulPose(facing);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.scale(size, size, size);

        MC.getItemRenderer().render(stack, ItemDisplayContext.GUI, false, pose, bufferSource, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);

        pose.popPose();

        bufferSource.endBatch();

        if (buffered)
            AstralSceneBuffer.bind();
    }

    private static void renderOverlay() {
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        var vignette = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        var steps = 40;
        var inner = 0.62F;
        var outer = 1.6F;
        var edge = AstralSpace.getPalette().vignette().getARGB();
        var color = edge & 0xFFFFFF;

        for (var i = 0; i < steps; i++) {
            var a1 = (float) Math.PI * 2F * i / steps;
            var a2 = (float) Math.PI * 2F * (i + 1) / steps;

            vignette.addVertex(Mth.cos(a1) * inner, Mth.sin(a1) * inner, -0.5F).setColor(color);
            vignette.addVertex(Mth.cos(a1) * outer, Mth.sin(a1) * outer, -0.5F).setColor(edge);
            vignette.addVertex(Mth.cos(a2) * outer, Mth.sin(a2) * outer, -0.5F).setColor(edge);
            vignette.addVertex(Mth.cos(a2) * inner, Mth.sin(a2) * inner, -0.5F).setColor(color);
        }

        var vignetteMesh = vignette.build();

        if (vignetteMesh != null)
            BufferUploader.drawWithShader(vignetteMesh);
    }
}
