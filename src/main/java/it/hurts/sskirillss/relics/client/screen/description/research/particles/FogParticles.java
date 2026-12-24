package it.hurts.sskirillss.relics.client.screen.description.research.particles;

import lombok.RequiredArgsConstructor;
import lombok.Setter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public class FogParticles {
    private final Screen screen;
    private final int width;
    private final int height;
    private final List<ResearchParticleData> particles = new ArrayList<>();
    private final List<Sample> samples = new ArrayList<>();

    @Setter
    private float particleScale = 1F;

    public void tick() {
        particles.removeIf(particle -> particle.getLifeTime() <= 0);

        for (var particle : particles) {
            particle.tick(screen);
            particle.setLifeTime(particle.getLifeTime() - 1);
        }

        var random = screen.getMinecraft().player.getRandom();

        samples.clear();

        for (var i = 0; i < 24; i++)
            samples.add(new Sample(random.nextFloat() * width, random.nextFloat() * height));
    }

    public void segment(Vec2 start, Vec2 end, float startRadius, float endRadius) {
        if (samples.isEmpty())
            return;

        var dx = end.x - start.x;
        var dy = end.y - start.y;
        var lengthSqr = dx * dx + dy * dy;
        var delta = endRadius - startRadius;

        if (lengthSqr <= delta * delta) {
            var center = delta > 0F ? end : start;
            var radius = Math.max(startRadius, endRadius);

            for (var sample : samples)
                sample.distance = Math.min(sample.distance, Mth.sqrt(sample.point.distanceToSqr(center)) - radius);

            return;
        }

        var slope = delta / Mth.sqrt(lengthSqr - delta * delta);

        for (var sample : samples) {
            var x = sample.point.x - start.x;
            var y = sample.point.y - start.y;
            var t = Mth.clamp((x * dx + y * dy + Math.abs(x * dy - y * dx) * slope) / lengthSqr, 0F, 1F);
            var distance = Mth.sqrt(Mth.square(x - dx * t) + Mth.square(y - dy * t));

            sample.distance = Math.min(sample.distance, distance - Mth.lerp(t, startRadius, endRadius));
        }
    }

    public void scan(Vec2 center, float radius, float corner, Vec2 star, float closingRadius) {
        var inset = radius - corner;

        for (var sample : samples) {
            var x = Math.max(0F, Math.abs(sample.point.x - center.x) - inset);
            var y = Math.max(0F, Math.abs(sample.point.y - center.y) - inset);
            var distance = Mth.sqrt(x * x + y * y) - corner;

            if (star != null)
                distance = Math.max(distance, Mth.sqrt(sample.point.distanceToSqr(star)) - closingRadius);

            sample.distance = Math.min(sample.distance, distance);
        }
    }

    public void wave(Vec2 star, float radius) {
        for (var sample : samples)
            sample.wave = Math.min(sample.wave, Mth.sqrt(sample.point.distanceToSqr(star)) - radius);
    }

    public void render(GuiGraphics graphics, int left, int top, int mouseX, int mouseY, float partialTick, boolean garnet) {
        var random = screen.getMinecraft().player.getRandom();

        for (var sample : samples) {
            if (sample.distance > 0F && (sample.distance <= 4F || Math.abs(sample.wave) <= 4F)) {
                var color = garnet || sample.wave <= 4F ? new Color(255, 125, 100) : new Color(100, 130, 255);

                particles.add(new ResearchParticleData(color, sample.point.x, sample.point.y, particleScale, 10 + random.nextInt(6), 0.05F));
            }
        }

        samples.clear();

        if (particles.isEmpty())
            return;

        graphics.enableScissor(left, top, left + width, top + height);
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0F);

        for (var particle : particles)
            particle.render(screen, graphics, mouseX, mouseY, partialTick);

        graphics.pose().popPose();
        graphics.disableScissor();
    }

    private static class Sample {
        private final Vec2 point;
        private float distance = Float.POSITIVE_INFINITY;
        private float wave = Float.POSITIVE_INFINITY;

        private Sample(float x, float y) {
            point = new Vec2(x, y);
        }
    }
}
