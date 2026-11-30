package it.hurts.sskirillss.relics.items.relics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.relics.AbilityMetricTemplate;
import it.hurts.sskirillss.relics.api.relics.AbilityStatisticTemplate;
import it.hurts.sskirillss.relics.api.relics.RelicTemplate;
import it.hurts.sskirillss.relics.api.relics.VisibilityState;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilitiesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourceTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourcesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStackingType;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.AbilityTargetingTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.SelectorType;
import it.hurts.sskirillss.relics.dev.chromatic_aberration.ChromaticAberration;
import it.hurts.sskirillss.relics.dev.chromatic_aberration.ChromaticAberrationManager;
import it.hurts.sskirillss.relics.dev.shake.Shake;
import it.hurts.sskirillss.relics.dev.shake.ShakeManager;
import it.hurts.sskirillss.relics.init.RelicsDataComponents;
import it.hurts.sskirillss.relics.init.RelicsMobEffects;
import it.hurts.sskirillss.relics.init.RelicsRelicContainers;
import it.hurts.sskirillss.relics.init.RelicsScalingModels;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import it.hurts.sskirillss.relics.items.relics.base.RelicItem;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.LootTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.misc.LootEntries;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.S2CSetEntityMotion;
import it.hurts.sskirillss.relics.network.packets.item.shield_of_retaliation.C2SShieldOfRetaliationRelease;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.RenderUtils;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ShieldOfRetaliationItem extends RelicItem {
    private static final String REFLECTED_PROJECTILE_DAMAGE_TAG = "relics:shield_of_retaliation_projectile_damage";

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder("retaliation")
                                .activeContainers(RelicsRelicContainers.HANDS.get())
                                .rankModifier(1, "projectile")
                                .rankModifier(3, "stun")
                                .rankModifier(5, "guard")
                                .levelContribution(10)
                                .stat(AbilityStatTemplate.builder("window")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(0.5D, 0.75D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 1.5D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("miss_damage")
                                        .activeContainers(RelicsRelicContainers.INVENTORY.get())
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(1D, 0.75D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.1D)
                                        .formatValue(value -> (int) MathUtils.round(value * 100D, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("miss_duration")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(5D, 3.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 1D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(1.5D, 1D)
                                        .thresholdValue(0.05D, Double.MAX_VALUE)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.25D)
                                        .formatValue(value -> MathUtils.round(value, 2))
                                        .build())
                                .stat(AbilityStatTemplate.builder("projectile_damage")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(0.25D, 0.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 2.5D)
                                        .formatValue(value -> (int) MathUtils.round(value * 100D, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("extension")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(0.5D, 0.75D)
                                        .thresholdValue(0.05D, Double.MAX_VALUE)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 2.5D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("stun_radius")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(1D, 2.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 5D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("stun")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(0.5D, 1D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 2.5D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("block")
                                        .source(ExperienceSourceTemplate.builder("stun")
                                                .rankModifierVisibilityState("stun", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("blocks")
                                                .formatValue(value -> String.valueOf(value.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("damage_blocked")
                                                .formatValue(value -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("projectiles_reflected")
                                                .formatValue(value -> String.valueOf(value.intValue()))
                                                .rankModifierVisibilityState("projectile", VisibilityState.OBFUSCATED)
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("targets_stunned")
                                                .formatValue(value -> String.valueOf(value.intValue()))
                                                .rankModifierVisibilityState("stun", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 12, 4).star(1, 6, 9).star(2, 18, 9).star(3, 12, 15).star(4, 5, 22).star(5, 19, 22).star(6, 12, 28)
                                        .link(0, 1).link(0, 2).link(1, 3).link(2, 3).link(3, 4).link(3, 5).link(4, 6).link(5, 6)
                                        .build())
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .step(200)
                        .build())
                .loot(LootTemplate.builder()
                        .entry(LootEntries.NETHER_LIKE, LootEntries.THE_NETHER)
                        .build())
                .build();
    }

    private int getParryTicks(Player player, ItemStack stack) {
        var ability = this.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");

        if (!ability.canPlayerUse(player))
            return 0;

        return Math.max(1, (int) Math.round(ability.getStatData("window").getValue() * 20D));
    }

    private void startCooldown(Player player, ItemStack stack) {
        var ability = this.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");

        if (!ability.canPlayerUse(player))
            return;

        var ticks = Math.max(1, (int) Math.round(ability.getStatData("cooldown").getValue() * 20D));

        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_COOLDOWN, ticks);
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_COOLDOWN_DURATION, ticks);
    }

    private static int getCooldownTicks(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_COOLDOWN, 0);
    }

    private static int getActiveTicks(ItemStack stack) {
        return Math.max(0, stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_PARRY_TICKS, 0));
    }

    private static void setActiveTicks(ItemStack stack, int ticks) {
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_PARRY_TICKS, Math.max(0, ticks));
    }

    private static int getActiveDuration(ItemStack stack) {
        return Math.max(0, stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_PARRY_DURATION, 0));
    }

    private static void setActiveDuration(ItemStack stack, int ticks) {
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_PARRY_DURATION, Math.max(0, ticks));
    }

    private static boolean hasSucceeded(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_PARRY_SUCCEEDED, false);
    }

    private static void setSucceeded(ItemStack stack, boolean state) {
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_PARRY_SUCCEEDED, state);
    }

    private static boolean hasMissed(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_MISSED, false)
                && getMissedTicks(stack) > 0;
    }

    private static void setMissed(ItemStack stack, boolean state) {
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_MISSED, state);

        if (!state)
            setMissedTicks(stack, 0);
    }

    private static int getMissedTicks(ItemStack stack) {
        return Math.max(0, stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_MISSED_TICKS, 0));
    }

    private static void setMissedTicks(ItemStack stack, int ticks) {
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_MISSED_TICKS, Math.max(0, ticks));
    }

    public static void setReleaseLocked(ItemStack stack, boolean state) {
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_RELEASE_LOCKED, state);
    }

    private static boolean isReleaseLocked(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_RELEASE_LOCKED, false);
    }

    private static List<CapturedProjectileData> getCapturedProjectiles(ItemStack stack) {
        return new ArrayList<>(stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_CAPTURED_PROJECTILES, List.of()));
    }

    private static void setCapturedProjectiles(ItemStack stack, List<CapturedProjectileData> projectiles) {
        stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_CAPTURED_PROJECTILES, List.copyOf(projectiles));
    }

    private static boolean isParryStack(Player player, ItemStack stack) {
        return player.isUsingItem() && player.getUseItem() == stack;
    }

    private static void finishParry(Player player, ItemStack stack, boolean evaluateMiss) {
        var wasActive = getActiveTicks(stack) > 0 || !getCapturedProjectiles(stack).isEmpty();

        releaseCapturedProjectiles(player, stack);

        if (evaluateMiss && !hasSucceeded(stack) && stack.getItem() instanceof ShieldOfRetaliationItem relic
                && relic.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation").canPlayerUse(player)) {
            var ability = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");

            setMissed(stack, true);
            setMissedTicks(stack, Math.max(1, (int) Math.round(ability.getStatData("miss_duration").getValue() * 20D)));
        }

        if (wasActive && stack.getItem() instanceof ShieldOfRetaliationItem relic)
            relic.startCooldown(player, stack);

        setActiveTicks(stack, 0);
        setActiveDuration(stack, 0);
        setSucceeded(stack, false);
        setReleaseLocked(stack, true);
    }

    private static boolean canBlockDamageFrom(Player player, LivingIncomingDamageEvent event) {
        var sourcePosition = getDamageSourcePosition(event);

        if (sourcePosition == null)
            return true;

        var view = player.getViewVector(1F);
        var direction = sourcePosition.vectorTo(player.position()).normalize();
        direction = new Vec3(direction.x, 0D, direction.z);

        return direction.dot(view) < 0D;
    }

    private static Vec3 getDamageSourcePosition(LivingIncomingDamageEvent event) {
        Vec3 sourcePosition = null;

        if (event.getSource().getDirectEntity() != null)
            sourcePosition = event.getSource().getDirectEntity().getBoundingBox().getCenter();

        if (sourcePosition == null && event.getSource().getEntity() != null)
            sourcePosition = event.getSource().getEntity().getBoundingBox().getCenter();

        if (sourcePosition == null)
            sourcePosition = event.getSource().getSourcePosition();

        return sourcePosition;
    }

    private static Vec3 getViewRight(Player player) {
        var yaw = Math.toRadians(player.getYRot());

        return new Vec3(-Math.cos(yaw), 0D, -Math.sin(yaw)).normalize();
    }

    private static void applyBlockRecoil(Player player, Vec3 sourcePosition, Vec3 incomingMotion, double blockedDamage) {
        var recoilDirection = sourcePosition == null ? Vec3.ZERO : player.getBoundingBox().getCenter().subtract(sourcePosition);

        if (recoilDirection.lengthSqr() <= 0.0001D && incomingMotion != null)
            recoilDirection = incomingMotion;

        if (recoilDirection.lengthSqr() <= 0.0001D) {
            var look = player.getLookAngle();

            recoilDirection = look.reverse();
        }

        var strength = 0.18D + Mth.clamp(Math.sqrt(Math.max(0D, blockedDamage)) * 0.13D, 0D, 1.65D);
        var recoil = recoilDirection.lengthSqr() <= 0.0001D ? Vec3.ZERO : recoilDirection.normalize().scale(strength);
        var motion = player.getDeltaMovement().add(recoil);

        if (player instanceof ServerPlayer serverPlayer)
            NetworkHandler.sendToClient(new S2CSetEntityMotion(player.getId(), motion.toVector3f()), serverPlayer);
    }

    private static boolean captureProjectile(Player player, ItemStack stack, Projectile projectile) {
        if (projectile.isRemoved())
            return false;

        var captured = getCapturedProjectiles(stack);
        var uuid = projectile.getStringUUID();

        if (captured.stream().anyMatch(data -> data.uuid().equals(uuid)))
            return false;

        var look = player.getLookAngle().normalize();
        var right = getViewRight(player);
        var up = right.cross(look).normalize();
        var delta = projectile.position().subtract(player.getEyePosition());
        var forwardOffset = Mth.clamp(delta.dot(look), 0.75D, 2.25D);
        var rightOffset = Mth.clamp(delta.dot(right), -1.35D, 1.35D);
        var upOffset = Mth.clamp(delta.dot(up), -0.9D, 0.9D);

        captured.add(new CapturedProjectileData(uuid, forwardOffset, rightOffset, upOffset));
        setCapturedProjectiles(stack, captured);

        projectile.setNoGravity(true);
        projectile.setDeltaMovement(Vec3.ZERO);

        return true;
    }

    private static Projectile findCapturedProjectile(Player player, String uuid) {
        if (player.level() instanceof ServerLevel serverLevel) {
            var entity = serverLevel.getEntity(UUID.fromString(uuid));

            return entity instanceof Projectile projectile ? projectile : null;
        }

        return player.level().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(8D),
                        projectile -> projectile.getStringUUID().equals(uuid))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private static boolean positionCapturedProjectiles(Player player, ItemStack stack, boolean cleanupMissing, float partialTick) {
        var captured = getCapturedProjectiles(stack);
        var changed = false;
        var look = player.getLookAngle().normalize();
        var horizontal = Math.sqrt(look.x * look.x + look.z * look.z);
        var yRot = (float) Math.toDegrees(Math.atan2(look.x, look.z));
        var xRot = (float) Math.toDegrees(Math.atan2(look.y, horizontal));
        var right = getViewRight(player);
        var up = right.cross(look).normalize();

        for (int i = captured.size() - 1; i >= 0; i--) {
            var data = captured.get(i);
            var projectile = findCapturedProjectile(player, data.uuid());

            if (projectile == null || projectile.isRemoved()) {
                if (cleanupMissing) {
                    captured.remove(i);
                    changed = true;
                }

                continue;
            }

            var position = player.getEyePosition(partialTick)
                    .add(look.scale(data.forwardOffset()))
                    .add(right.scale(data.rightOffset()))
                    .add(up.scale(data.upOffset()));

            projectile.setNoGravity(true);
            projectile.setDeltaMovement(look.scale(0.05D));
            projectile.setPos(position.x, position.y, position.z);
            projectile.xo = position.x;
            projectile.yo = position.y;
            projectile.zo = position.z;
            projectile.xOld = position.x;
            projectile.yOld = position.y;
            projectile.zOld = position.z;
            projectile.setYRot(yRot);
            projectile.setXRot(xRot);
            projectile.yRotO = yRot;
            projectile.xRotO = xRot;
        }

        if (changed)
            setCapturedProjectiles(stack, captured);

        return changed;
    }

    private static void holdCapturedProjectiles(Player player, ItemStack stack) {
        if (!(stack.getItem() instanceof ShieldOfRetaliationItem relic))
            return;

        var ability = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");

        if (!ability.canPlayerUse(player) || !ability.getRankModifierData("projectile").isEnabled())
            return;

        var captured = getCapturedProjectiles(stack);
        var changed = positionCapturedProjectiles(player, stack, true, 1F);

        var eyePosition = player.getEyePosition();
        var shieldCenter = eyePosition.add(player.getLookAngle().normalize().scale(1.4D));
        var shieldBox = new AABB(eyePosition, shieldCenter).inflate(1.25D, 1.0D, 1.25D);

        for (var projectile : player.level().getEntitiesOfClass(Projectile.class, shieldBox.inflate(12D), Projectile::isAlive)) {
            var start = new Vec3(projectile.xOld, projectile.yOld, projectile.zOld);
            var end = projectile.position();
            var hit = shieldBox.clip(start, end);

            if (!shieldBox.intersects(projectile.getBoundingBox()) && hit.isEmpty())
                continue;

            var point = hit.orElse(end);
            var view = player.getViewVector(1F);
            var flatView = new Vec3(view.x, 0D, view.z);
            var direction = point.subtract(player.getEyePosition());
            direction = new Vec3(direction.x, 0D, direction.z);

            if (flatView.lengthSqr() > 0.0001D && direction.lengthSqr() > 0.0001D && direction.normalize().dot(flatView.normalize()) <= 0D)
                continue;

            var motion = projectile.getDeltaMovement();

            if (motion.lengthSqr() >= 0.0001D && motion.normalize().dot(player.getEyePosition().subtract(start).normalize()) <= 0D)
                continue;

            var uuid = projectile.getStringUUID();

            if (captured.stream().anyMatch(data -> data.uuid().equals(uuid)))
                continue;

            var look = player.getLookAngle().normalize();
            var right = getViewRight(player);
            var up = right.cross(look).normalize();
            var delta = projectile.position().subtract(player.getEyePosition());
            var forwardOffset = Mth.clamp(delta.dot(look), 0.75D, 2.25D);
            var rightOffset = Mth.clamp(delta.dot(right), -1.35D, 1.35D);
            var upOffset = Mth.clamp(delta.dot(up), -0.9D, 0.9D);

            captured.add(new CapturedProjectileData(uuid, forwardOffset, rightOffset, upOffset));
            applyBlockRecoil(player, projectile.getOwner() == null ? null : projectile.getOwner().position(), projectile.getDeltaMovement(), 0D);

            projectile.setNoGravity(true);
            projectile.setDeltaMovement(Vec3.ZERO);

            setSucceeded(stack, true);
            addBlockRewards(player, stack, 0D, 0);
            extendShieldWindow(stack, relic, player);
            player.level().playSound(null, projectile.blockPosition(), RelicsSounds.SHIELD_OF_RETALIATION_PROJECTILE.get(), SoundSource.PLAYERS, 0.8F, 0.9F + player.getRandom().nextFloat() * 0.2F);

            ShakeManager.addForPlayer(player, (projectile.getOwner() != null ? Shake.builder(projectile.getOwner().position()) : Shake.builder(player))
                    .amplitude(0.15F)
                    .radius(Integer.MAX_VALUE)
                    .duration(5)
                    .speed(2.5F)
                    .build());

            changed = true;
        }

        if (changed)
            setCapturedProjectiles(stack, captured);
    }

    private static int stunNearbyTargets(Player player, ItemStack stack) {
        if (!(stack.getItem() instanceof ShieldOfRetaliationItem relic))
            return 0;

        var ability = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");

        if (!ability.getRankModifierData("stun").isEnabled())
            return 0;

        var stunned = 0;
        var radius = ability.getStatData("stun_radius").getValue();
        var stunTicks = (int) Math.round(ability.getStatData("stun").getValue() * 20D);
        var view = player.getViewVector(1F);

        for (var target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), target -> TargetingUtils.canHarm(player, target, stack, "retaliation"))) {
            var direction = target.position().subtract(player.position());
            direction = new Vec3(direction.x, 0D, direction.z);

            if (direction.lengthSqr() > 0.0001D && direction.normalize().dot(view) <= 0D)
                continue;

            if (TargetingUtils.addHarmfulEffect(target, new MobEffectInstance(RelicsMobEffects.STUN, stunTicks, 0, false, false), player, stack, "retaliation"))
                stunned++;
        }

        return stunned;
    }

    private static void addBlockRewards(Player player, ItemStack stack, double blockedDamage, int stunned) {
        if (!(stack.getItem() instanceof ShieldOfRetaliationItem relic))
            return;

        var ability = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");

        if (blockedDamage > 0D)
            relic.getRelicData(player, stack).getLevelingData().addExperience("retaliation", "block", player.getRandom().nextDouble() * blockedDamage);

        if (stunned > 0) {
            relic.getRelicData(player, stack).getLevelingData().addExperience("retaliation", "stun", stunned);
            ability.getStatisticData().getMetricData("targets_stunned").addValue(stunned);
        }

        ability.getStatisticData().getMetricData("blocks").addValue(1D);
        ability.getStatisticData().getMetricData("damage_blocked").addValue(blockedDamage);
    }

    private static void extendShieldWindow(ItemStack stack, ShieldOfRetaliationItem relic, Player player) {
        var ability = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");

        if (!ability.getRankModifierData("projectile").isEnabled())
            return;

        var extension = Math.max(1, (int) Math.round(ability.getStatData("extension").getValue() * 20D));

        setActiveTicks(stack, getActiveTicks(stack) + extension);
        setActiveDuration(stack, getActiveDuration(stack) + extension);
    }

    private static void addShake(Player player, float amplitude, int duration) {
        ShakeManager.addForPlayer(player, Shake.builder(player)
                .radius(Integer.MAX_VALUE)
                .amplitude(amplitude)
                .duration(duration)
                .build());
    }

    private static void releaseCapturedProjectiles(Player player, ItemStack stack) {
        if (!(player.level() instanceof ServerLevel serverLevel) || !(stack.getItem() instanceof ShieldOfRetaliationItem relic))
            return;

        var captured = getCapturedProjectiles(stack);

        if (captured.isEmpty())
            return;

        var ability = relic.getRelicData(player, stack).getAbilitiesData().getAbilityData("retaliation");
        var look = player.getLookAngle().normalize();
        var right = getViewRight(player);
        var up = right.cross(look).normalize();
        var eyePosition = player.getEyePosition();
        var maxAimDistance = 64D;
        var aimEnd = eyePosition.add(look.scale(maxAimDistance));
        var blockHit = player.level().clip(new ClipContext(eyePosition, aimEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        var entityHit = EntityUtils.rayTraceEntity(player, entity -> entity instanceof LivingEntity living && living.isAlive() && !living.is(player), maxAimDistance);
        var aimPoint = aimEnd;

        if (blockHit.getType() != HitResult.Type.MISS)
            aimPoint = blockHit.getLocation();

        if (entityHit != null && eyePosition.distanceToSqr(entityHit.getLocation()) < eyePosition.distanceToSqr(aimPoint))
            aimPoint = entityHit.getLocation();

        var bonus = ability.getStatData("projectile_damage").getValue();
        var released = 0;

        for (var data : captured) {
            var entity = serverLevel.getEntity(UUID.fromString(data.uuid()));

            if (!(entity instanceof Projectile projectile) || projectile.isRemoved())
                continue;

            projectile.setOwner(player);
            projectile.setNoGravity(false);
            var position = player.getEyePosition()
                    .add(look.scale(data.forwardOffset()))
                    .add(right.scale(data.rightOffset()))
                    .add(up.scale(data.upOffset()));
            var direction = aimPoint.subtract(position);

            if (direction.lengthSqr() < 0.0001D)
                direction = look;
            else
                direction = direction.normalize();

            var horizontal = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
            var yRot = (float) Math.toDegrees(Math.atan2(direction.x, direction.z));
            var xRot = (float) Math.toDegrees(Math.atan2(direction.y, horizontal));

            projectile.setPos(position.x, position.y, position.z);
            projectile.setDeltaMovement(direction.scale(3.5F));
            projectile.setYRot(yRot);
            projectile.setXRot(xRot);
            projectile.yRotO = yRot;
            projectile.xRotO = xRot;
            projectile.getPersistentData().putDouble(REFLECTED_PROJECTILE_DAMAGE_TAG, bonus);

            released++;
        }

        if (released > 0)
            ability.getStatisticData().getMetricData("projectiles_reflected").addValue(released);

        if (released > 0) {
            player.level().playSound(null, player.blockPosition(), RelicsSounds.SHIELD_OF_RETALIATION_RELEASE.get(), SoundSource.PLAYERS, 1F, 0.95F + player.getRandom().nextFloat() * 0.1F);

            ShakeManager.addForPlayer(player, Shake.builder(player)
                    .amplitude(0.15F + Math.min(released * 0.05F, 0.25F))
                    .radius(Integer.MAX_VALUE)
                    .duration(10)
                    .speed(2.5F)
                    .build());

            ChromaticAberrationManager.addForPlayer(player, ChromaticAberration.builder(player)
                    .strength(0.025F + Math.min(released * 0.025F, 0.1F))
                    .radius(Integer.MAX_VALUE)
                    .fadeOutTime(2)
                    .fadeInTime(2)
                    .duration(10)
                    .build());
        }

        setCapturedProjectiles(stack, List.of());
    }

    public record CapturedProjectileData(String uuid, double forwardOffset, double rightOffset, double upOffset) {
        public static final Codec<CapturedProjectileData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("uuid").forGetter(CapturedProjectileData::uuid),
                Codec.DOUBLE.fieldOf("forward_offset").forGetter(CapturedProjectileData::forwardOffset),
                Codec.DOUBLE.fieldOf("right_offset").forGetter(CapturedProjectileData::rightOffset),
                Codec.DOUBLE.fieldOf("up_offset").forGetter(CapturedProjectileData::upOffset)
        ).apply(instance, CapturedProjectileData::new));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        var ticks = this.getParryTicks(player, stack);

        if (ticks <= 0 || getCooldownTicks(stack) > 0 || isReleaseLocked(stack) || player.isUsingItem() || player.getCooldowns().isOnCooldown(this))
            return InteractionResultHolder.pass(stack);

        player.startUsingItem(hand);

        if (!level.isClientSide() && isParryStack(player, stack)) {
            setActiveTicks(stack, ticks);
            setActiveDuration(stack, ticks);
            setSucceeded(stack, false);
            setMissed(stack, false);
            setReleaseLocked(stack, false);
            setCapturedProjectiles(stack, List.of());
        }

        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);

        if (level.isClientSide() || !(entity instanceof Player player))
            return;

        var cooldown = getCooldownTicks(stack);

        if (cooldown > 0)
            stack.set(RelicsDataComponents.SHIELD_OF_RETALIATION_COOLDOWN, cooldown - 1);

        var ticks = getActiveTicks(stack);
        var missedTicks = getMissedTicks(stack);

        if (stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_MISSED, false) && missedTicks > 0) {
            if (missedTicks <= 1)
                setMissed(stack, false);
            else
                setMissedTicks(stack, missedTicks - 1);
        } else if (stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_MISSED, false) || missedTicks > 0) {
            setMissed(stack, false);
        }

        if (ticks <= 0)
            return;

        if (!isParryStack(player, stack)) {
            finishParry(player, stack, true);

            return;
        }

        holdCapturedProjectiles(player, stack);
        ticks = getActiveTicks(stack);

        if (ticks == 1) {
            finishParry(player, stack, true);
            player.stopUsingItem();

            return;
        }

        setActiveTicks(stack, ticks - 1);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeCharged) {
        super.releaseUsing(stack, level, livingEntity, timeCharged);

        if (!level.isClientSide() && livingEntity instanceof Player player)
            finishParry(player, stack, getActiveTicks(stack) > 0);
    }

    @Override
    public void onStopUsing(ItemStack stack, LivingEntity livingEntity, int timeCharged) {
        super.onStopUsing(stack, livingEntity, timeCharged);

        if (!livingEntity.level().isClientSide() && livingEntity instanceof Player player && getActiveTicks(stack) > 0)
            finishParry(player, stack, true);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (getActiveTicks(stack) <= 0)
            return 0x55AAFF;

        var max = Math.max(1, getActiveDuration(stack));

        return Mth.hsvToRgb(Math.max(0F, (float) getActiveTicks(stack) / max) / 3F, 1F, 1F);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        var ticks = getActiveTicks(stack);

        if (ticks > 0)
            return (int) Math.ceil(13F * ticks / Math.max(1, getActiveDuration(stack)));

        return (int) Math.ceil(13F * getCooldownTicks(stack) / stack.getOrDefault(RelicsDataComponents.SHIELD_OF_RETALIATION_COOLDOWN_DURATION, 1));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getActiveTicks(stack) > 0 || getCooldownTicks(stack) > 0;
    }

    @EventBusSubscriber(modid = Relics.MODID)
    public static class CommonEvents {
        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            if (event.getEntity().level().isClientSide())
                return;

            if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
                var bonus = projectile.getPersistentData().getDouble(REFLECTED_PROJECTILE_DAMAGE_TAG);

                if (bonus > 0D) {
                    event.setAmount((float) (event.getAmount() * (1D + bonus)));
                    projectile.getPersistentData().remove(REFLECTED_PROJECTILE_DAMAGE_TAG);
                }
            }

            if (!(event.getEntity() instanceof Player player))
                return;

            var shields = RelicStacks.lookup(player, stack -> stack.getItem() instanceof ShieldOfRetaliationItem, "retaliation");

            for (var entry : shields.active(ability -> true)) {
                var stack = entry.stack();
                var ability = entry.ability();
                var relic = (ShieldOfRetaliationItem) entry.relic();

                if (getActiveTicks(stack) <= 0)
                    continue;

                if (!isParryStack(player, stack))
                    continue;

                if (!canBlockDamageFrom(player, event))
                    continue;

                var incomingProjectile = event.getSource().getDirectEntity() instanceof Projectile projectile ? projectile : null;
                var sourcePosition = getDamageSourcePosition(event);

                var blockedDamage = event.getAmount();
                applyBlockRecoil(player, sourcePosition, incomingProjectile == null ? null : incomingProjectile.getDeltaMovement(), blockedDamage);

                if (incomingProjectile != null && ability.getRankModifierData("projectile").isEnabled()) {
                    event.setCanceled(true);
                    setSucceeded(stack, true);

                    if (captureProjectile(player, stack, incomingProjectile))
                        player.level().playSound(null, incomingProjectile.blockPosition(), RelicsSounds.SHIELD_OF_RETALIATION_PROJECTILE.get(), SoundSource.PLAYERS, 0.8F, 0.9F + player.getRandom().nextFloat() * 0.2F);

                    extendShieldWindow(stack, relic, player);

                    addBlockRewards(player, stack, blockedDamage, 0);

                    return;
                }

                event.setCanceled(true);

                setSucceeded(stack, true);
                player.level().playSound(null, player.blockPosition(), RelicsSounds.SHIELD_OF_RETALIATION_DEFLECT.get(), SoundSource.PLAYERS, 0.9F, 0.9F + player.getRandom().nextFloat() * 0.2F);

                if (incomingProjectile != null)
                    incomingProjectile.deflect(ProjectileDeflection.REVERSE, player, incomingProjectile.getOwner(), true);

                ShakeManager.addForPlayer(player, (sourcePosition != null ? Shake.builder(sourcePosition) : Shake.builder(player))
                        .radius(Integer.MAX_VALUE)
                        .amplitude(0.15F)
                        .duration(10)
                        .speed(2.5F)
                        .build());

                if (!ability.getRankModifierData("guard").isEnabled()) {
                    relic.startCooldown(player, stack);

                    setActiveTicks(stack, 0);
                    setActiveDuration(stack, 0);
                    setReleaseLocked(stack, true);
                    player.stopUsingItem();
                }

                addBlockRewards(player, stack, blockedDamage, stunNearbyTargets(player, stack));

                return;
            }

            for (var entry : shields.forStat("miss_damage")) {
                var stack = entry.stack();

                if (!hasMissed(stack))
                    continue;

                setMissed(stack, false);

                var amount = event.getAmount();
                var multiplier = 1D + entry.stat("miss_damage");
                var modified = amount * multiplier;

                if (Float.isFinite(amount) && Double.isFinite(modified) && modified <= Float.MAX_VALUE)
                    event.setAmount((float) modified);

                return;
            }
        }
    }

    @EventBusSubscriber(modid = Relics.MODID, value = Dist.CLIENT)
    public static class ClientEvents {
        private static boolean wasUseDown = false;
        private static int releaseSyncTicks = 0;

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            var minecraft = Minecraft.getInstance();

            if (minecraft.player == null)
                return;

            var useDown = minecraft.options.keyUse.isDown();

            if (useDown)
                releaseSyncTicks = 0;
            else if (wasUseDown)
                releaseSyncTicks = 5;

            if (releaseSyncTicks > 0) {
                releaseSyncTicks--;

                NetworkHandler.sendToServer(new C2SShieldOfRetaliationRelease(true));
            }

            wasUseDown = useDown;
        }

        @SubscribeEvent
        public static void onRenderFrame(RenderFrameEvent.Pre event) {
            var minecraft = Minecraft.getInstance();
            var player = minecraft.player;

            if (player == null || minecraft.isPaused())
                return;

            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                var stack = player.getInventory().getItem(i);

                if (!(stack.getItem() instanceof ShieldOfRetaliationItem) || getCapturedProjectiles(stack).isEmpty())
                    continue;

                positionCapturedProjectiles(player, stack, false, Mth.clamp(RenderUtils.getPartialTick(false), 0F, 1F));
            }
        }
    }
}
