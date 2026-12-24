package it.hurts.sskirillss.relics.client.renderer.sky;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.client.renderer.GlowRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class StarFieldRenderer {
    static final float SKY_RADIUS = 100F;

    private static List<Layer> skyLayers;
    private static List<Layer> spaceLayers;

    private record Layer(List<SkyStar> stars, float spin, float alpha, float glow, float fog) {
    }

    public static Matrix4f skyMatrix(Matrix4f view, float timeOfDay) {
        return new Matrix4f(view).rotate(Axis.YP.rotationDegrees(-90F)).rotate(Axis.XP.rotationDegrees(timeOfDay * 360F));
    }

    private static List<Layer> createLayers(boolean space) {
        return List.of(
                createLayer(space, 118F, 1.05F, 2.3F, 90, 77221L, -0.004F, 0.95F, 0.44F),
                createLayer(space, 108F, 0.5F, 1.5F, 900, 41315L, 0.020F, 1F, 0F),
                createLayer(space, 98F, 0.5F, 1.6F, 760, 35151L, -0.017F, 0.90F, 0F),
                createLayer(space, 88F, 0.7F, 2F, 540, 61354L, 0.013F, space ? 0.95F : 0.78F, 0F),
                createLayer(space, 78F, 0.9F, 2.3F, 1240, 61355L, -0.011F, 0.42F, 0F),
                createLayer(space, 68F, 1.1F, 3.05F, 90, 61356L, 0.0045F, 0.85F, 0.82F)
        );
    }

    private static Layer createLayer(boolean space, float distance, float minSize, float maxSize, int count, long seed, float spin, float alpha, float glow) {
        var random = new LegacyRandomSource(seed);
        var stars = new ArrayList<SkyStar>();
        var radius = space ? distance : SKY_RADIUS;
        var fog = space ? (distance - 68F) / 50F * 0.55F : 0F;

        for (var i = 0; i < count; i++) {
            var position = new Vector3f();

            do {
                position.set(random.nextFloat() * 2F - 1F, random.nextFloat() * 2F - 1F, random.nextFloat() * 2F - 1F);
            } while (space && !isStarDirection(position));

            var size = Mth.lerp(random.nextFloat(), minSize, maxSize) * (radius / SKY_RADIUS);

            if (!space && !isStarDirection(position))
                continue;

            position.normalize(radius);

            stars.add(SkyStar.create(position, size, random.nextFloat() * Mth.TWO_PI, random.nextFloat() * Mth.TWO_PI, 0.045F + random.nextFloat() * 0.045F));
        }

        return new Layer(stars, spin, alpha, glow, fog);
    }

    private static boolean isStarDirection(Vector3f position) {
        var lengthSquared = position.lengthSquared();

        return lengthSquared > 0.001F && lengthSquared < 1F;
    }

    public static void renderSky(Matrix4f matrix, double ticks, StarColors colors, float alpha) {
        if (skyLayers == null)
            skyLayers = createLayers(false);

        render(skyLayers, matrix, ticks, colors, alpha, 0, null, null);
    }

    public static void renderSpace(Matrix4f matrix, Vector3f right, Vector3f up, float seconds, StarColors colors, OctoColor fog) {
        if (spaceLayers == null)
            spaceLayers = createLayers(true);

        render(spaceLayers, matrix, seconds * 20D, colors, 1F, fog.getARGB(), right, up);
    }

    private static void render(List<Layer> layers, Matrix4f matrix, double ticks, StarColors colors, float alpha, int fogColor, Vector3f right, Vector3f up) {
        var billboard = right != null;

        for (var i = 0; i < layers.size(); i++) {
            var layer = layers.get(i);
            var tone = i % 2 == 0 ? colors.secondary() : colors.primary();
            var spin = ticks * layer.spin();
            var luminous = layer.glow() > 0F;

            if (luminous) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);

                var frame = AstralSprites.starSize(AstralSprites.STARS[i]);
                var halo = GlowRenderer.beginSpots();
                var glowColor = FastColor.ARGB32.color((int) (255F * alpha * layer.glow()), tone.getARGB());

                for (var star : layer.stars()) {
                    var flash = star.flare(ticks);
                    var radius = star.size(flash) * 2F;

                    if (billboard) {
                        var position = star.position();

                        GlowRenderer.spot(halo, matrix, position.x, position.y, position.z, right, up, radius, star.angle() + (float) spin,
                                star.pulseOffset(), glowColor, frame.width(), frame.height());
                    } else
                        star.glow(halo, matrix, radius, star.angle() + spin, 1F, glowColor, frame);
                }

                AstralSprites.end(halo);
            }

            var buffer = AstralSprites.begin(AstralSprites.STARS[i]);
            var opacity = layer.alpha() * (1F - layer.fog() * 0.45F);

            for (var star : layer.stars()) {
                var flash = luminous ? star.flare(ticks) : 0F;
                var size = star.size(flash);
                var brightness = Mth.lerp(flash, opacity * star.alphaPulse(ticks), 1F);
                var color = star.color(ticks, tone);

                if (layer.fog() > 0F)
                    color = AstralSprites.mix(color, fogColor, layer.fog());

                drawStar(buffer, matrix, star, right, up, size, spin, color, (int) (255F * alpha * brightness));
            }

            AstralSprites.end(buffer);

            if (luminous && billboard)
                RenderSystem.defaultBlendFunc();
            else if (luminous)
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        }
    }

    private static void drawStar(VertexConsumer buffer, Matrix4f matrix, SkyStar star, Vector3f right, Vector3f up, float size, double spin, int color, int alpha) {
        if (right == null)
            star.sprite(buffer, matrix, size, star.angle() + spin, color, alpha);
        else {
            var position = star.position();

            AstralSprites.quad(buffer, matrix, position.x, position.y, position.z, right, up, size, star.angle() + (float) spin, color, alpha);
        }
    }
}
