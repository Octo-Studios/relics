package it.hurts.sskirillss.relics.client.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class GlowRenderer {
    private static final Vector3f RIGHT = new Vector3f(1F, 0F, 0F);
    private static final Vector3f UP = new Vector3f(0F, -1F, 0F);

    public static float phaseOffset(int seed) {
        return Mth.murmurHash3Mixer(seed) * (Mth.PI / Integer.MAX_VALUE);
    }

    public static BufferBuilder beginSpots() {
        return beginSpots(RenderUtils.getAnimationTime(), 0F, 16F, 1, null, null);
    }

    public static BufferBuilder beginSpots(float time) {
        return beginSpots(time, 12F, 1, null, null);
    }

    public static BufferBuilder beginSpots(float time, float radius, int layers, OctoColor rayStart, OctoColor rayEnd) {
        return beginSpots(time, 1F, radius, layers, rayStart, rayEnd);
    }

    public static BufferBuilder beginSpots(float time, float bloom, float radius, int layers, OctoColor rayStart, OctoColor rayEnd) {
        var shader = RelicsCoreShaders.SPOT_GLOW_SHADER;

        RenderSystem.setShader(() -> shader);

        shader.safeGetUniform("Time").set(time);
        shader.safeGetUniform("Bloom").set(bloom);
        shader.safeGetUniform("Radius").set(radius);
        shader.safeGetUniform("LayerCount").set(layers);

        if (rayStart != null) {
            shader.safeGetUniform("StartColor").set(rayStart.r(), rayStart.g(), rayStart.b(), rayStart.a());
            shader.safeGetUniform("EndColor").set(rayEnd.r(), rayEnd.g(), rayEnd.b(), rayEnd.a());
        } else
            shader.safeGetUniform("StartColor").set(0F, 0F, 0F, 0F);

        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR);
    }

    public static void spot(BufferBuilder buffer, Matrix4f pose, float x, float y, float radius, float phase, int argb, int size) {
        spot(buffer, pose, x, y, 0F, radius, phase, argb, size, size);
    }

    public static void spot(BufferBuilder buffer, Matrix4f pose, float x, float y, float z, float radius, float phase, int argb, int width, int height) {
        spot(buffer, pose, x, y, z, RIGHT, UP, radius, 0F, phase, argb, width, height);
    }

    public static void spot(BufferBuilder buffer, Matrix4f pose, double x, double y, double z, Vector3f right, Vector3f up, float radius, float roll, float phase, int argb, int width, int height) {
        var cos = Mth.cos(roll) * radius;
        var sin = Mth.sin(roll) * radius;

        for (var i = 0; i < 4; i++) {
            var u = i == 1 || i == 2 ? 1 : -1;
            var v = i < 2 ? -1 : 1;
            var dx = u * cos - v * sin;
            var dy = v * cos + u * sin;

            buffer.addVertex(pose, (float) x + right.x * dx + up.x * dy, (float) y + right.y * dx + up.y * dy, (float) z + right.z * dx + up.z * dy)
                    .setUv(phase, 1F).setUv2(width, height).setColor(argb);
        }
    }

    public static BufferBuilder beginLines(float falloff, float opacity, float pixelSize) {
        var shader = RelicsCoreShaders.LINE_GLOW_SHADER;

        RenderSystem.setShader(() -> shader);

        shader.safeGetUniform("Time").set(RenderUtils.getAnimationTime());
        shader.safeGetUniform("Falloff").set(falloff);
        shader.safeGetUniform("Opacity").set(opacity);
        shader.safeGetUniform("PixelSize").set(pixelSize);

        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    public static void line(BufferBuilder buffer, float x, float y, float toX, float toY, float radius, float phase, int argb) {
        var dx = toX - x;
        var dy = toY - y;

        var length = Mth.sqrt(dx * dx + dy * dy);

        if (length == 0F)
            return;

        var rx = dx * radius / length;
        var ry = dy * radius / length;

        var extent = 1F + length / (2F * radius);

        buffer.addVertex(x - rx - ry, y - ry + rx, 0F).setUv(phase, -extent).setColor(argb);
        buffer.addVertex(toX + rx - ry, toY + ry + rx, 0F).setUv(phase, extent).setColor(argb);
        buffer.addVertex(toX + rx + ry, toY + ry - rx, 0F).setUv(phase, extent).setColor(argb);
        buffer.addVertex(x - rx + ry, y - ry - rx, 0F).setUv(phase, -extent).setColor(argb);
    }
}
