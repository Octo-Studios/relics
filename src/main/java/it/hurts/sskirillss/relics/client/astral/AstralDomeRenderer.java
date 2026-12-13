package it.hurts.sskirillss.relics.client.astral;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.hurts.sskirillss.relics.init.RelicsCoreShaders;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class AstralDomeRenderer {
    private static final float DOME_RADIUS = 40F;
    private static final int BASE_RINGS = 9;
    private static final int BASE_MERIDIANS = 16;

    public static void render(Matrix4f view, float time, Vec3 camera, float hurtIntensity) {
        var shader = RelicsCoreShaders.ASTRAL_NEBULA_SHADER;

        if (shader == null)
            return;

        var modelView = RenderSystem.getModelViewStack();

        modelView.pushMatrix();
        modelView.mul(view);

        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShader(() -> shader);

        var radius = (float) AstralSpace.getRadius();
        var density = radius / AstralSatchelItem.DEFAULT_RADIUS;
        var rings = Mth.clamp((int) Math.round(BASE_RINGS * density), 5, 41) | 1;
        var meridians = Mth.clamp((int) Math.round(BASE_MERIDIANS * density), 8, 64);

        shader.safeGetUniform("Radius").set(radius);
        shader.safeGetUniform("GridStep").set(Mth.TWO_PI / meridians, Mth.PI / (rings + 1));
        shader.safeGetUniform("Time").set(time);
        shader.safeGetUniform("Offset").set((float) camera.x, (float) camera.y, (float) camera.z);
        shader.safeGetUniform("HurtIntensity").set(hurtIntensity);

        AstralSpace.getPalette().applyDome(shader);

        var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        var stacks = 14;
        var slices = 28;

        for (var i = 0; i < stacks; i++) {
            var lat1 = (float) Math.PI * i / stacks - (float) Math.PI / 2F;
            var lat2 = (float) Math.PI * (i + 1) / stacks - (float) Math.PI / 2F;

            for (var j = 0; j < slices; j++) {
                var lon1 = (float) Math.PI * 2F * j / slices;
                var lon2 = (float) Math.PI * 2F * (j + 1) / slices;

                vertex(builder, lat1, lon1);
                vertex(builder, lat1, lon2);
                vertex(builder, lat2, lon2);
                vertex(builder, lat2, lon1);
            }
        }

        var mesh = builder.build();

        if (mesh != null)
            BufferUploader.drawWithShader(mesh);

        modelView.popMatrix();

        RenderSystem.applyModelViewMatrix();
    }

    private static void vertex(VertexConsumer builder, float latitude, float longitude) {
        builder.addVertex(Mth.cos(latitude) * Mth.cos(longitude) * DOME_RADIUS, Mth.sin(latitude) * DOME_RADIUS, Mth.cos(latitude) * Mth.sin(longitude) * DOME_RADIUS);
    }
}
