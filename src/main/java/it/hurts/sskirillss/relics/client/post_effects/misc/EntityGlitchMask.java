package it.hurts.sskirillss.relics.client.post_effects.misc;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.hurts.sskirillss.relics.init.RelicsMobEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.LinkedHashMap;
import java.util.List;

public class EntityGlitchMask {
    private static final Minecraft MC = Minecraft.getInstance();

    private static TextureTarget target;
    private static boolean renderingMask;
    private static boolean depthCopied;
    private static boolean renderedThisFrame;

    public static void beginFrame() {
        var mask = getTarget();

        if (mask == null)
            return;

        var window = MC.getWindow();

        if (mask.width != window.getWidth() || mask.height != window.getHeight())
            mask.resize(window.getWidth(), window.getHeight(), Minecraft.ON_OSX);

        mask.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        mask.clear(Minecraft.ON_OSX);

        depthCopied = false;
        renderedThisFrame = false;

        MC.getMainRenderTarget().bindWrite(false);
    }

    public static boolean hasRenderedThisFrame() {
        return renderedThisFrame;
    }

    public static TextureTarget getTarget() {
        var window = MC.getWindow();

        if (target == null)
            target = new TextureTarget(window.getWidth(), window.getHeight(), true, Minecraft.ON_OSX);

        return target;
    }

    public static boolean shouldRender(LivingEntity entity) {
        return !renderingMask && MC.player != null && entity.isAlive() && entity.hasEffect(RelicsMobEffects.GLITCH);
    }

    public static <T extends LivingEntity, M extends EntityModel<T>> void render(T entity, M model, List<RenderLayer<T, M>> layers, ResourceLocation texture, PoseStack poseStack, int packedLight, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        var mask = getTarget();

        if (mask == null || !shouldRender(entity))
            return;

        var main = MC.getMainRenderTarget();
        var modelType = model.renderType(texture);

        renderingMask = true;

        try (var buffer = new MaskBufferSource(modelType)) {
            if (!depthCopied) {
                mask.copyDepthFrom(main);
                depthCopied = true;
            }

            mask.bindWrite(false);

            model.renderToBuffer(poseStack, buffer.getBuffer(modelType), packedLight, OverlayTexture.NO_OVERLAY, -1);

            if (!entity.isSpectator()) {
                for (var layer : layers)
                    layer.render(poseStack, buffer, packedLight, entity, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
            }

            buffer.endBatch();

            renderedThisFrame = true;
        } finally {
            renderingMask = false;

            main.bindWrite(false);
        }
    }

    private static final class MaskBufferSource extends MultiBufferSource.BufferSource implements AutoCloseable {
        private final RenderType modelType;

        private MaskBufferSource(RenderType modelType) {
            super(new ByteBufferBuilder(modelType.bufferSize()), new LinkedHashMap<>());

            this.modelType = modelType;
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            if (type != modelType)
                fixedBuffers.computeIfAbsent(type, key -> new ByteBufferBuilder(key.bufferSize()));

            return super.getBuffer(type);
        }

        @Override
        public void close() {
            sharedBuffer.close();
            fixedBuffers.values().forEach(ByteBufferBuilder::close);
        }
    }
}
