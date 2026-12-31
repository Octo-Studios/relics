package it.hurts.sskirillss.relics.items.relics.back;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.relics.AbilityMetricTemplate;
import it.hurts.sskirillss.relics.api.relics.AbilityStatisticTemplate;
import it.hurts.sskirillss.relics.api.relics.RelicTemplate;
import it.hurts.sskirillss.relics.api.relics.VisibilityState;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilitiesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourceTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourcesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatStackingTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStacking;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStackingType;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.AbilityTargetingTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.SelectorType;
import it.hurts.sskirillss.relics.entities.LeavesBlockEntity;
import it.hurts.sskirillss.relics.init.*;
import it.hurts.sskirillss.relics.items.relics.base.WearableRelicItem;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.LootTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.misc.LootEntries;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.ServerScheduler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Comparator;
import java.util.stream.IntStream;

public class LeafyMantleItem extends WearableRelicItem {
    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder("camouflage")
                                .rankModifier(3, "absorption")
                                .rankModifier(5, "disappearance")
                                .stat(AbilityStatTemplate.builder("heal")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.1D, 0.25D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 2.50009D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("absorption")
                                        .stacking(AbilityStatStackingTemplate.builder(StatStackingType.ADDITIVE)
                                                .condition(ability -> ability.getRankModifierData("absorption").isEnabled())
                                                .build())
                                        .initialValue(1D, 3D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 19.9995D)
                                        .formatValue(value -> (int) MathUtils.round(value, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(0D, Double.MAX_VALUE)
                                        .initialValue(15D, 10D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 4.9985D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("hide_duration")
                                                .formatValue((value) -> MathUtils.formatTime(value.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("heal_amount")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("hiding")
                                                .build())
                                        .source(ExperienceSourceTemplate.builder("healing")
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 8, 15).star(1, 14, 15).star(2, 2, 17).star(3, 20, 17).star(4, 2, 22).star(5, 11, 22).star(6, 20, 22).star(7, 2, 27).star(8, 20, 27)
                                        .link(5, 2).link(5, 3).link(5, 4).link(5, 6).link(5, 7).link(5, 8).link(0, 1)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder("revival")
                                .requiredLevel(5)
                                .rankModifier(1, "piercing")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("radius")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(5D, 10D)
                                        .targetValue(RelicsScalingModels.EXPONENTIAL.get(), 24.97833D)
                                        .rounding(Math::round)
                                        .build())
                                .stat(AbilityStatTemplate.builder("heal")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(0.5D, 1D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 4.99992D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("damage")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(0.5D, 1D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 4.99992D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("paralysis")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(0.5D, 1D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 4.99992D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("leaves_consumed")
                                                .formatValue((value) -> String.valueOf((int) MathUtils.round(value, 0)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("damage_negated")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("damage_dealt")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .rankModifierVisibilityState("piercing", VisibilityState.OBFUSCATED)
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("paralysis_duration")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .rankModifierVisibilityState("piercing", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("consuming_leaves")
                                                .build())
                                        .source(ExperienceSourceTemplate.builder("leaves_impact")
                                                .rankModifierVisibilityState("piercing", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 13, 5).star(1, 2, 14).star(2, 11, 17).star(3, 20, 19).star(4, 8, 28)
                                        .link(2, 0).link(2, 4).link(2, 1).link(2, 3)
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .step(200)
                        .build())
                .loot(LootTemplate.builder()
                        .entry(LootEntries.FOREST)
                        .entry(LootEntries.TROPIC)
                        .build())
                .build();
    }

    public boolean isHiding(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.LEAFY_MANTLE_HIDING, false);
    }

    public void setHiding(ItemStack stack, boolean hiding) {
        stack.set(RelicsDataComponents.LEAFY_MANTLE_HIDING, hiding);
    }

    public int getCurrentProgress(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.LEAFY_MANTLE_PROGRESS, 0);
    }

    public void setCurrentProgress(ItemStack stack, int progress) {
        stack.set(RelicsDataComponents.LEAFY_MANTLE_PROGRESS, Math.clamp(progress, 0, this.getMaxProgress()));
    }

    public void addCurrentProgress(ItemStack stack, int progress) {
        this.setCurrentProgress(stack, this.getCurrentProgress(stack) + progress);
    }

    public int getMaxProgress() {
        return 10;
    }

    public int getInvisibilityCooldown(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.LEAFY_MANTLE_INVISIBILITY_COOLDOWN.get(), 0);
    }

    public void setInvisibilityCooldown(ItemStack stack, int cooldown) {
        stack.set(RelicsDataComponents.LEAFY_MANTLE_INVISIBILITY_COOLDOWN.get(), cooldown);
    }

    public void addInvisibilityCooldown(ItemStack stack, int cooldown) {
        this.setInvisibilityCooldown(stack, this.getInvisibilityCooldown(stack) + cooldown);
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        if (!(slotContext.entity() instanceof LivingEntity entity))
            return;

        var level = entity.getCommandSenderWorld();

        var progress = this.getCurrentProgress(stack);
        var hiding = this.isHiding(stack);

        boolean inLeaves = BlockPos
                .betweenClosedStream(entity.getBoundingBox())
                .anyMatch(pos -> level.getBlockState(pos).is(BlockTags.LEAVES));

        var cooldown = this.getInvisibilityCooldown(stack);

        if (cooldown > 0)
            this.addInvisibilityCooldown(stack, -1);

        if (level.isClientSide() && inLeaves) {
            if (entity instanceof LocalPlayer player && player.input.jumping) {
                var motion = player.getDeltaMovement();

                player.setDeltaMovement(motion.x(), 0.25F, motion.z());
            }
        }

        if (inLeaves && cooldown <= 0) {
            if (!hiding)
                this.setHiding(stack, true);
            if (progress < this.getMaxProgress())
                this.addCurrentProgress(stack, 1);

            if (!level.isClientSide() && this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("camouflage").getRankModifierData("disappearance").isEnabled())
                entity.addEffect(new MobEffectInstance(RelicsMobEffects.VANISHING, 5, 0, false, false));

            if (entity.tickCount % 20 == 0) {
                if (entity.getHealth() < entity.getMaxHealth()) {
                    var heal = (float) Math.min(this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("camouflage").getStatData("heal").getStackedValue(), entity.getMaxHealth() - entity.getHealth());

                    entity.heal(heal);

                    if (!level.isClientSide()) {
                        this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("camouflage").getStatisticData().getMetricData("heal_amount").addValue(heal);

                        this.getRelicData(entity, stack).getLevelingData().addExperience("camouflage", "healing", heal);
                    }
                }

                if (!level.isClientSide()) {
                    this.getRelicData(entity, stack).getLevelingData().addExperience("camouflage", "hiding", 1);

                    this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("camouflage").getStatisticData().getMetricData("hide_duration").addValue(1);
                }
            }
        } else {
            if (hiding)
                this.setHiding(stack, false);

            if (progress > 0)
                this.addCurrentProgress(stack, -1);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);

        if (stack.getItem() == newStack.getItem())
            return;

        var entity = slotContext.entity();
        var attribute = entity.getAttribute(Attributes.MAX_ABSORPTION);
        var existing = attribute == null ? null : attribute.getModifier(CommonEvents.ATTRIBUTE);

        if (existing == null)
            return;

        var remaining = RelicStacks.of(entity, this, "camouflage").withRank("absorption").filter(entry -> entry.stack() != stack);
        var stacking = StatStacking.fromParticipants(remaining, "absorption");
        var remainingCap = (float) (stacking.entries().isEmpty() ? remaining.sum("absorption") : stacking.clampedTotal(0D));
        var cap = Math.min((float) existing.amount(), remainingCap);

        if (cap > 0F)
            EntityUtils.resetAttribute(entity, Attributes.MAX_ABSORPTION, cap, AttributeModifier.Operation.ADD_VALUE, CommonEvents.ATTRIBUTE);
        else
            EntityUtils.removeAttribute(entity, Attributes.MAX_ABSORPTION, AttributeModifier.Operation.ADD_VALUE, CommonEvents.ATTRIBUTE);

        entity.setAbsorptionAmount(Math.min(entity.getAbsorptionAmount(), entity.getMaxAbsorption()));
    }

    @EventBusSubscriber
    public static class CommonEvents {
        public static final ResourceLocation ATTRIBUTE = ResourceLocation.fromNamespaceAndPath(Relics.MODID, "leafy_mantle/absorption");

        @SubscribeEvent
        public static void onLivingTick(EntityTickEvent.Post event) {
            if (!(event.getEntity() instanceof LivingEntity entity) || entity.level().isClientSide())
                return;

            var entries = RelicStacks.of(entity, RelicsItems.LEAFY_MANTLE.get(), "camouflage").withRank("absorption");

            if (entries.isEmpty()) {
                if (EntityUtils.hasAttribute(entity, Attributes.MAX_ABSORPTION, ATTRIBUTE)) {
                    EntityUtils.removeAttribute(entity, Attributes.MAX_ABSORPTION, AttributeModifier.Operation.ADD_VALUE, ATTRIBUTE);
                    entity.setAbsorptionAmount(Math.min(entity.getAbsorptionAmount(), entity.getMaxAbsorption()));
                }

                return;
            }

            var total = 0F;

            for (var entry : entries) {
                var stack = entry.stack();
                var relic = (LeafyMantleItem) entry.relic();

                if (!relic.isHiding(stack) || relic.getCurrentProgress(stack) < relic.getMaxProgress())
                    continue;

                total += (float) entry.stackedStat("absorption");
            }

            var attribute = entity.getAttribute(Attributes.MAX_ABSORPTION);
            var existing = attribute == null ? null : attribute.getModifier(ATTRIBUTE);
            var current = entity.getAbsorptionAmount();
            var kept = existing == null ? 0F : Math.min(current, (float) existing.amount());
            var cap = Math.max(kept, total);

            if (cap > 0F) {
                EntityUtils.resetAttribute(entity, Attributes.MAX_ABSORPTION, cap, AttributeModifier.Operation.ADD_VALUE, ATTRIBUTE);

                if (current < total)
                    entity.setAbsorptionAmount(total);
            } else if (existing != null) {
                EntityUtils.removeAttribute(entity, Attributes.MAX_ABSORPTION, AttributeModifier.Operation.ADD_VALUE, ATTRIBUTE);
                entity.setAbsorptionAmount(Math.min(current, entity.getMaxAbsorption()));
            }
        }

        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            if (!event.getSource().is(DamageTypeTags.IS_FALL))
                return;

            var entity = event.getEntity();
            var level = entity.level();

            if (!level.getBlockState(entity.getBlockPosBelowThatAffectsMyMovement()).is(BlockTags.LEAVES))
                return;

            if (!RelicStacks.of(entity, RelicsItems.LEAFY_MANTLE.get(), "camouflage").isEmpty())
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onLivingDamage(LivingDamageEvent.Pre event) {
            var entity = event.getEntity();
            var level = entity.level();
            var random = level.getRandom();

            var damage = event.getNewDamage();
            var health = entity.getHealth();
            var absorption = entity.getAbsorptionAmount();

            if (damage < health)
                return;

            var damageToThreshold = health - 0.1F;
            var damageToNegate = damage - damageToThreshold - absorption;

            if (damageToNegate <= 0)
                return;

            for (var entry : RelicStacks.of(entity, RelicsItems.LEAFY_MANTLE.get(), "revival")) {
                var stack = entry.stack();
                var relic = (LeafyMantleItem) entry.relic();

                var radius = (int) relic.getRelicData(entity, stack).getAbilitiesData().getAbilityData("revival").getStatData("radius").getValue();
                var heal = (float) relic.getRelicData(entity, stack).getAbilitiesData().getAbilityData("revival").getStatData("heal").getValue();

                var center = entity.blockPosition();

                var positions = IntStream.rangeClosed(-radius, radius).boxed()
                        .flatMap(dx -> IntStream.rangeClosed(-radius, radius)
                                .boxed()
                                .flatMap(dy -> IntStream.rangeClosed(-radius, radius)
                                        .mapToObj(dz -> new BlockPos(center.getX() + dx, center.getY() + dy, center.getZ() + dz))))
                        .filter(pos -> level.getBlockState(pos).is(BlockTags.LEAVES))
                        .sorted(Comparator.comparingDouble(pos -> pos.distSqr(center)))
                        .toList();

                if (positions.size() * heal < damageToNegate)
                    continue;

                var blocks = 0;
                var diff = -damageToNegate;

                for (var pos : positions) {
                    ServerScheduler.schedule(blocks + random.nextInt(10), () -> {
                        var state = level.getBlockState(pos);

                        if (!state.is(BlockTags.LEAVES) || !level.destroyBlock(pos, false))
                            return;

                        var leaves = new LeavesBlockEntity(RelicsEntities.LEAVES_BLOCK.get(), level);

                        var posVec = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);

                        var toPlayer = entity.position().subtract(posVec).normalize();
                        var randomVec = new Vec3(MathUtils.randomFloat(random), MathUtils.randomFloat(random), MathUtils.randomFloat(random));
                        var perpendicular = randomVec.subtract(toPlayer.scale(randomVec.dot(toPlayer))).normalize().scale(0.5D + random.nextDouble() * 0.5D);

                        leaves.setParalysis((float) relic.getRelicData(entity, stack).getAbilitiesData().getAbilityData("revival").getStatData("paralysis").getValue());
                        leaves.setDeltaMovement(perpendicular.scale(0.5F + random.nextFloat()));
                        leaves.setFlawless(relic.getRelicData(entity, stack).isVisuallyFlawless());
                        leaves.setPos(posVec.x(), posVec.y(), posVec.z());
                        leaves.setBlockState(state);
                        leaves.setTarget(entity);
                        leaves.setOwner(entity);
                        leaves.setDamage(heal);
                        leaves.setStack(stack);

                        level.addFreshEntity(leaves);

                        if (!level.isClientSide()) {
                            relic.getRelicData(entity, stack).getAbilitiesData().getAbilityData("revival").getStatisticData().getMetricData("leaves_consumed").addValue(1);

                            relic.getRelicData(entity, stack).getLevelingData().addExperience("revival", "consuming_leaves", 1);
                        }
                    });

                    blocks++;

                    diff += heal;

                    if (diff >= 0)
                        break;
                }

                event.setNewDamage(damageToThreshold);

                if (!level.isClientSide())
                    entry.addMetric("damage_negated", damageToNegate);

                if (diff > 0) {
                    var healAmount = diff;

                    ServerScheduler.schedule(1, () -> entity.heal(healAmount));
                }

                break;
            }
        }

        private static void onInteract(LivingEntity entity) {
            if (entity.getCommandSenderWorld().isClientSide())
                return;

            for (var entry : RelicStacks.of(entity, RelicsItems.LEAFY_MANTLE.get(), "camouflage").withRank("disappearance")) {
                var stack = entry.stack();
                var relic = (LeafyMantleItem) entry.relic();

                ServerScheduler.schedule(1, () -> relic.setInvisibilityCooldown(stack, (int) (relic.getRelicData(entity, stack).getAbilitiesData().getAbilityData("camouflage").getStatData("cooldown").getValue() * 20)));
            }
        }

        @SubscribeEvent
        public static void onLivingHurt(LivingIncomingDamageEvent event) {
            if (event.getAmount() > 0) {
                var entity = event.getEntity();

                for (var stack : RelicStacks.lookup(entity, RelicsItems.LEAFY_MANTLE.get(), "camouflage").located().getStacks()) {
                    var relic = (LeafyMantleItem) stack.getItem();

                    relic.setHiding(stack, false);
                    relic.setCurrentProgress(stack, 0);
                }
            }

            CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
            CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
            CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onBlockBreakAttempt(PlayerEvent.BreakSpeed event) {
            CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onAttackEntity(AttackEntityEvent event) {
            CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onItemToss(ItemTossEvent event) {
            CommonEvents.onInteract(event.getPlayer());
        }

        @SubscribeEvent
        public static void onItemPickup(ItemEntityPickupEvent.Post event) {
            CommonEvents.onInteract(event.getPlayer());
        }
    }
}

