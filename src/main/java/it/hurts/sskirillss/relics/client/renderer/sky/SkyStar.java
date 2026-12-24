package it.hurts.sskirillss.relics.client.renderer.sky;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.hurts.octostudios.octolib.util.OctoColor;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

record SkyStar(Vector3f position, float size, float angle, float pulseOffset, float pulseSpeed, float sinYaw, float cosYaw, float sinPitch, float cosPitch) {
    static SkyStar create(Vector3f position, float size, float angle, float pulseOffset, float pulseSpeed) {
        var length = position.length();
        var unitX = position.x / length;
        var unitZ = position.z / length;
        var horizontal = Mth.sqrt(unitX * unitX + unitZ * unitZ);
        var flat = horizontal == 0F;

        return new SkyStar(position, size, angle, pulseOffset, pulseSpeed, flat ? 0F : unitX / horizontal, flat ? 1F : unitZ / horizontal, horizontal, position.y / length);
    }

    float flare(double ticks) {
        return (float) Math.pow(Math.max(0D, Math.sin(ticks * 0.4D * pulseSpeed + pulseOffset)), 8);
    }

    float size(float flash) {
        return size * (1F + 0.52F * flash);
    }

    float alphaPulse(double time) {
        return 0.78F + 0.22F * (float) Math.sin(time * (pulseSpeed * 1.17F) + (pulseOffset + 1.4F));
    }

    int color(double time, OctoColor tone) {
        var pulse = 0.5F + 0.5F * (float) Math.sin(time * pulseSpeed + pulseOffset);
        var red = Mth.clamp(Mth.lerp(pulse, 1F, tone.r()) * 1.25F, 0F, 1F);
        var green = Mth.clamp(Mth.lerp(pulse, 1F, tone.g()) * 1.25F, 0F, 1F);
        var blue = Mth.clamp(Mth.lerp(pulse, 1F, tone.b()) * 1.25F, 0F, 1F);

        return FastColor.ARGB32.colorFromFloat(1F, red, green, blue);
    }

    void glow(VertexConsumer buffer, Matrix4f matrix, float radius, double spin, float reveal, int argb, FrameSize frame) {
        quad(buffer, matrix, radius * reveal, spin, argb, reveal, frame);
    }

    void sprite(VertexConsumer buffer, Matrix4f matrix, float radius, double spin, int color, int alpha) {
        quad(buffer, matrix, radius, spin, FastColor.ARGB32.color(alpha, color), 1F, null);
    }

    private void quad(VertexConsumer buffer, Matrix4f matrix, float radius, double spin, int argb, float reveal, FrameSize frame) {
        var sin = (float) Math.sin(spin) * radius;
        var cos = (float) Math.cos(spin) * radius;

        for (var i = 0; i < 4; i++) {
            var x = (i & 2) - 1;
            var y = (i + 1 & 2) - 1;

            var vertex = vertex(buffer, matrix, x * cos - y * sin, y * cos + x * sin);

            if (frame == null)
                vertex.setUv(x < 0 ? 0F : 1F, y < 0 ? 0F : 1F);
            else
                vertex.setUv(pulseOffset, reveal).setUv2(frame.width(), frame.height());

            vertex.setColor(argb);
        }
    }

    VertexConsumer vertex(VertexConsumer buffer, Matrix4f matrix, float x, float y) {
        var depth = -x * cosPitch;

        return buffer.addVertex(matrix,
                position.x + depth * sinYaw - y * cosYaw,
                position.y + x * sinPitch,
                position.z + y * sinYaw + depth * cosYaw);
    }
}
