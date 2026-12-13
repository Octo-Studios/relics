package it.hurts.sskirillss.relics.client.renderer.sky;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.hurts.octostudios.octolib.util.OctoColor;
import it.hurts.sskirillss.relics.init.RelicsItems;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import static it.hurts.sskirillss.relics.client.renderer.sky.StarFieldRenderer.SKY_RADIUS;

@EventBusSubscriber(value = Dist.CLIENT)
public class MidnightMantleSkyRenderer {
    private static final Minecraft MC = Minecraft.getInstance();

    private static final OctoColor NEW_MOON_TINT = new OctoColor(0.10F, 0.42F, 0.92F, 1F);
    private static final OctoColor FULL_MOON_TINT = new OctoColor(0.42F, 0.12F, 0.82F, 1F);
    private static final StarColors NEW_MOON_STARS = new StarColors(new OctoColor(0.30F, 0.78F, 1F, 1F), new OctoColor(0.62F, 0.90F, 1F, 1F));
    private static final StarColors FULL_MOON_STARS = new StarColors(new OctoColor(0.82F, 0.42F, 1F, 1F), new OctoColor(1F, 0.62F, 1F, 1F));

    private static final float FADE_RATE_PER_TICK = 0.21F;
    private static final float TINT_ALPHA = 0.11F;

    private static final int SKY_DOME_STACKS = 16;
    private static final int SKY_DOME_SLICES = 36;
    private static final float SKY_DOME_MIN_ELEVATION = -0.35F;

    private static final MidnightMantleSkyRenderer INSTANCE = new MidnightMantleSkyRenderer();

    private OctoColor currentTint = OctoColor.BLACK;
    private float currentTintAlpha;
    private float currentStarAlpha;

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || MC.player == null || MC.level == null)
            return;

        INSTANCE.render(event, getMantle());
    }

    private static RelicStacks.Entry getMantle() {
        return RelicStacks.lookup(MC.player, RelicsItems.MIDNIGHT_MANTLE.get(), "phase").located().getController();
    }

    public static boolean shouldSuppressVanillaStars() {
        if (MC.player == null || MC.level == null || !hasNormalSky())
            return false;

        return getMantle() != null || INSTANCE.currentStarAlpha > 0.003F;
    }

    private static boolean hasNormalSky() {
        return MC.level != null
                && MC.level.dimensionType().hasSkyLight()
                && MC.level.effects().skyType() == DimensionSpecialEffects.SkyType.NORMAL;
    }

    private void render(RenderLevelStageEvent event, RelicStacks.Entry mantle) {
        var deltaTracker = event.getPartialTick();
        var partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        var renderTime = MC.level.getGameTime() + (double) partialTick;
        var fadeSpeed = 1F - (float) Math.pow(1F - FADE_RATE_PER_TICK, deltaTracker.getRealtimeDeltaTicks());

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

        var skyOcclusion = hasNormalSky() ? getSkyOcclusion(event.getCamera()) : 0F;
        var visibility = getVisibility(partialTick) * skyOcclusion;
        var equipped = mantle != null;
        var newMoon = equipped && "new_moon".equals(mantle.ability().getMode());
        var targetTint = !equipped ? currentTint : newMoon ? NEW_MOON_TINT : FULL_MOON_TINT;

        updateTint(targetTint, equipped ? visibility * TINT_ALPHA : 0F, fadeSpeed);
        updateStarAlpha(equipped ? skyOcclusion : 0F, fadeSpeed);

        if (currentTintAlpha > 0.003F)
            renderSkyDome(event.getModelViewMatrix(), renderTime, currentTint, currentTintAlpha);

        if (currentStarAlpha > 0.003F && equipped && visibility > 0) {
            var matrix = StarFieldRenderer.skyMatrix(event.getModelViewMatrix(), MC.level.getTimeOfDay(partialTick));
            var colors = mantle.relicData().isVisuallyFlawless() ? StarColors.GOLDEN : newMoon ? NEW_MOON_STARS : FULL_MOON_STARS;
            var alpha = visibility * currentStarAlpha;

            StarFieldRenderer.renderSky(matrix, renderTime, colors, alpha);
            ConstellationRenderer.render(matrix, renderTime, colors, alpha, false);
        }

        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private void updateTint(OctoColor target, float targetAlpha, float speed) {
        currentTint = currentTint.lerp(target, speed);
        currentTintAlpha = Mth.lerp(speed, currentTintAlpha, targetAlpha);
    }

    private void updateStarAlpha(float targetAlpha, float speed) {
        currentStarAlpha = Mth.lerp(speed, currentStarAlpha, targetAlpha);

        if (targetAlpha == 0F && currentStarAlpha < 0.003F)
            currentStarAlpha = 0F;
        else if (targetAlpha == 1F && currentStarAlpha > 0.997F)
            currentStarAlpha = 1F;
    }

    private float getVisibility(float partialTick) {
        var night = Mth.clamp((1F - MC.level.getSkyDarken(partialTick)) * 1.65F, 0F, 1F);
        var weather = 1F - MC.level.getRainLevel(partialTick) * 0.65F;

        return Mth.clamp((MC.level.dimensionType().hasSkyLight() ? night : 1F) * weather, 0F, 1F);
    }

    private float getSkyOcclusion(Camera camera) {
        var fogType = camera.getFluidInCamera();

        if (fogType == FogType.LAVA || fogType == FogType.POWDER_SNOW || fogType == FogType.WATER)
            return 0F;

        if (camera.getEntity() instanceof LivingEntity entity
                && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS)))
            return 0F;

        return 1F;
    }

    private void renderSkyDome(Matrix4f matrix, double renderTime, OctoColor tone, float alpha) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();

        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (var stack = 0; stack < SKY_DOME_STACKS; stack++) {
            var lowerElevation = getDomeElevation(stack);
            var upperElevation = getDomeElevation(stack + 1);

            for (var slice = 0; slice < SKY_DOME_SLICES; slice++) {
                var leftAzimuth = slice * Mth.TWO_PI / SKY_DOME_SLICES;
                var rightAzimuth = (slice + 1) * Mth.TWO_PI / SKY_DOME_SLICES;

                addDomeVertex(buffer, matrix, lowerElevation, leftAzimuth, renderTime, tone, alpha);
                addDomeVertex(buffer, matrix, lowerElevation, rightAzimuth, renderTime, tone, alpha);
                addDomeVertex(buffer, matrix, upperElevation, rightAzimuth, renderTime, tone, alpha);
                addDomeVertex(buffer, matrix, upperElevation, leftAzimuth, renderTime, tone, alpha);
            }
        }

        AstralSprites.end(buffer);

        RenderSystem.enableCull();
    }

    private float getDomeElevation(int stack) {
        return Mth.lerp(stack / (float) SKY_DOME_STACKS, SKY_DOME_MIN_ELEVATION, Mth.HALF_PI);
    }

    private void addDomeVertex(BufferBuilder buffer, Matrix4f matrix, float elevation, float azimuth, double renderTime, OctoColor tone, float alpha) {
        var height = Mth.sin(elevation);
        var horizontal = Mth.cos(elevation);
        var glow = (float) Math.exp(-Math.max(height, 0F) * 3.2F);
        var drift = 0.85F + 0.15F * (float) Math.sin(renderTime * 0.01F + azimuth * 3F);
        var vertexAlpha = Mth.clamp(alpha * (0.55F + 2.1F * glow) * drift, 0F, 0.6F);

        buffer.addVertex(matrix, horizontal * Mth.cos(azimuth) * SKY_RADIUS, height * SKY_RADIUS, horizontal * Mth.sin(azimuth) * SKY_RADIUS)
                .setColor(
                        Mth.lerp(glow, tone.r() * 0.6F, tone.r() + (1F - tone.r()) * 0.3F),
                        Mth.lerp(glow, tone.g() * 0.6F, tone.g() + (1F - tone.g()) * 0.3F),
                        Mth.lerp(glow, tone.b() * 0.6F, tone.b() + (1F - tone.b()) * 0.3F),
                        vertexAlpha);
    }
}
