package it.hurts.sskirillss.relics.items.relics.ring;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.events.utility.ContainerSlotClickEvent;
import it.hurts.sskirillss.relics.api.relics.*;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilitiesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourceTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourcesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStacking;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStackingType;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.AbilityTargetingTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.SelectorType;
import it.hurts.sskirillss.relics.init.*;
import it.hurts.sskirillss.relics.items.misc.ICreativeTabContent;
import it.hurts.sskirillss.relics.items.relics.base.WearableRelicItem;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.LootTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.misc.LootEntries;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.ring_of_the_seven_deadly_sins.C2SHurtPlayer;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.ServerScheduler;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.common.inventory.CurioSlot;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;

public class RingOfTheSevenDeadlySinsItem extends WearableRelicItem implements ICreativeTabContent {
    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder("pride")
                                .levelContribution(10)
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("multiplier")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.025D, 0.05D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.1D)
                                        .formatValue(value -> (int) MathUtils.round(value * 100, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("height_advantage")
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("additional_damage")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("damage_received")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 20, 4).star(1, 20, 18).star(2, 20, 28).star(3, 6, 25).star(4, 2, 14).star(5, 8, 10).star(6, 14, 3).star(7, 3, 4)
                                        .link(5, 4).link(4, 3).link(3, 2).link(3, 1).link(3, 0).link(3, 6).link(5, 7)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder("envy")
                                .levelContribution(10)
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("outgoing_damage_multiplier")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.005D, 0.015D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.025D)
                                        .formatValue(value -> MathUtils.round(value * 100, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("incoming_damage_multiplier")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.75D, 0.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.25D)
                                        .formatValue(value -> MathUtils.round(value * 100, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("health_gap")
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("offensive_shift")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("defensive_shift")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 5, 21).star(1, 5, 14).star(2, 12, 7).star(3, 19, 12).star(4, 19, 20).star(5, 16, 28)
                                        .link(0, 1).link(1, 2).link(2, 3).link(3, 4).link(4, 5)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder("wrath")
                                .levelContribution(10)
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("window")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(1D, 2D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 5D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("early_multiplier")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.1D, 0.25D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 1D)
                                        .formatValue(value -> MathUtils.round(value * 100, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("late_multiplier")
                                        .stacking(StatStackingType.SEQUENTIAL)
                                        .initialValue(1D, 0.75D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.25D)
                                        .formatValue(value -> MathUtils.round(value * 100, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("timing")
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("windows")
                                                .formatValue((value) -> String.valueOf(value.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("bonus_damage")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("reduced_damage")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 4).star(1, 19, 5).star(2, 18, 19).star(3, 11, 28).star(4, 10, 10)
                                        .link(3, 2).link(4, 2).link(4, 0).link(4, 1)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder("sloth")
                                .levelContribution(10)
                                .stat(AbilityStatTemplate.builder("time")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(10D, 7.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.9975D)
                                        .formatValue(value -> MathUtils.round(value, 2))
                                        .build())
                                .stat(AbilityStatTemplate.builder("speed")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(1D, 0.75D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.24975D)
                                        .formatValue(value -> (int) MathUtils.round(value * 100, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("immortality")
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("immortality_duration")
                                                .formatValue((value) -> MathUtils.formatTime(value.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("damage_from_moving")
                                                .formatValue((value) -> String.valueOf(MathUtils.round(value, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 13, 3).star(1, 5, 25).star(2, 11, 14).star(3, 3, 19).star(4, 13, 23).star(5, 7, 7).star(6, 18, 9)
                                        .link(0, 2).link(2, 1).link(2, 5).link(2, 3).link(2, 4).link(2, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder("greed")
                                .levelContribution(10)
                                .stat(AbilityStatTemplate.builder("luck")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(1D, 3D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 10D)
                                        .rounding(Math::round)
                                        .build())
                                .stat(AbilityStatTemplate.builder("looting")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(1D, 3D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 10D)
                                        .rounding(Math::round)
                                        .build())
                                .stat(AbilityStatTemplate.builder("chance")
                                        .stacking(StatStackingType.SEQUENTIAL)
                                        .initialValue(0.1D, 0.075D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.00998D)
                                        .formatValue(value -> MathUtils.round(value * 100, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("ore")
                                                .build())
                                        .source(ExperienceSourceTemplate.builder("mob")
                                                .build())
                                        .source(ExperienceSourceTemplate.builder("nullification")
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("nullified_tables")
                                                .formatValue((value) -> String.valueOf(value.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 12, 4).star(1, 19, 10).star(2, 6, 16).star(3, 13, 22).star(4, 19, 17).star(5, 4, 7).star(6, 7, 10)
                                        .link(0, 1).link(1, 2).link(2, 3).link(3, 4).link(5, 0).link(5, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder("gluttony")
                                .levelContribution(10)
                                .stat(AbilityStatTemplate.builder("early_multiplier")
                                        .stacking(StatStackingType.MULTIPLICATIVE)
                                        .initialValue(0.0025, 0.005D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.1D)
                                        .formatValue(value -> MathUtils.round(value * 100, 2))
                                        .build())
                                .stat(AbilityStatTemplate.builder("late_multiplier")
                                        .stacking(StatStackingType.SEQUENTIAL)
                                        .initialValue(0.1D, 0.05)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.01D)
                                        .formatValue(value -> MathUtils.round(value * 100, 2))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("food")
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("positive_duration")
                                                .formatValue((value) -> MathUtils.formatTime(value.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("negative_duration")
                                                .formatValue((value) -> MathUtils.formatTime(value.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 2, 14).star(1, 5, 22).star(2, 11, 21).star(3, 12, 14).star(4, 9, 12).star(5, 5, 12).star(6, 13, 8).star(7, 4, 8)
                                        .link(0, 1).link(2, 3).link(0, 5).link(3, 4).link(5, 7).link(4, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder("lust")
                                .levelContribution(10)
                                .stat(AbilityStatTemplate.builder("amount")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(1D, 3D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 13D)
                                        .rounding(Math::round)
                                        .build())
                                .stat(AbilityStatTemplate.builder("time")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(360D, 420D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 720D)
                                        .formatValue(value -> MathUtils.round(value, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source(ExperienceSourceTemplate.builder("offspring")
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("extra_offspring")
                                                .formatValue((value) -> String.valueOf(value.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("breeding_attempts")
                                                .formatValue((value) -> String.valueOf(value.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 13, 7).star(1, 11, 12).star(2, 7, 7).star(3, 7, 14).star(4, 15, 12).star(5, 19, 7).star(6, 19, 13).star(7, 2, 16).star(8, 13, 23).star(9, 20, 17)
                                        .link(6, 5).link(5, 4).link(4, 0).link(0, 1).link(1, 2).link(2, 3).link(3, 7).link(7, 8).link(8, 9).link(9, 6)
                                        .build())
                                .build())
                        .build())
                .statistic(RelicStatisticTemplate.builder()
                        .metric(RelicMetricTemplate.builder("retention_time") // FIXME @RelicTemplate
                                .formatValue((value) -> MathUtils.formatTime(value.intValue()))
                                .component((entity, stack) -> Component.translatable("relics.description.statistic.relic.retention_time"))
                                .build())
                        .metric(RelicMetricTemplate.builder("unequip_attempts")
                                .formatValue((value) -> String.valueOf(value.intValue()))
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .maxRank(0)
                        .step(200)
                        .build())
                .loot(LootTemplate.builder()
                        .entry(LootEntries.THE_NETHER, LootEntries.NETHER_LIKE)
                        .build())
                .build();
    }

    public int getHurtTimer(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_HURT_TIMER.get(), 0);
    }

    public void setHurtTimer(ItemStack stack, int value) {
        stack.set(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_HURT_TIMER.get(), Math.max(0, value));
    }

    public void addHurtTimer(ItemStack stack, int value) {
        this.setHurtTimer(stack, Math.max(this.getHurtTimer(stack), value));
    }

    public static int getHurtTimer(Player player) {
        var max = 0;

        for (var stack : EntityUtils.findEquippedCurios(player, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get()))
            max = Math.max(max, stack.getOrDefault(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_HURT_TIMER.get(), 0));

        return max;
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        var entity = slotContext.entity();

        if (entity instanceof Player player && !player.level().isClientSide()) {
            if (this.getRelicData(player, stack).getAbilitiesData().getAbilityData("gluttony").isAvailable()) {
                var hungerDifference = player.getFoodData().getFoodLevel() - 10;
                var stat = hungerDifference >= 0 ? "early_multiplier" : "late_multiplier";
                var modifier = Math.clamp(hungerDifference * this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("gluttony").getStatData(stat).getStackedValue(), -0.9D, 1D);

                if (modifier > 0.0001D)
                    this.getRelicData(player, stack).getAbilitiesData().getAbilityData("gluttony").getStatisticData().getMetricData("positive_duration").addValue(1D / 20D);
                else if (modifier < -0.0001D)
                    this.getRelicData(player, stack).getAbilitiesData().getAbilityData("gluttony").getStatisticData().getMetricData("negative_duration").addValue(1D / 20D);

                var blacklist = RelicsConfigs.RELICS_CONFIG.getRingOfSDSGluttonyAttributesBlacklist();

                for (var instance : entity.getAttributes().attributes.values()) {
                    var attribute = instance.getAttribute();

                    if (blacklist.contains(attribute.getRegisteredName()))
                        continue;

                    EntityUtils.resetAttribute(entity, attribute, (float) modifier, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, EntityUtils.getAttributeId(slotContext, stack, attribute.value(), "gluttony"));
                }
            }
        }

        if (this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("sloth").isAvailable()) {
            var slothData = stack.getOrDefault(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_SLOTH.get(), SlothData.create(entity.position(), entity.getYRot(), entity.getXRot(), 0));

            var positionDelta = entity.position().distanceToSqr(new Vec3(slothData.x(), slothData.y(), slothData.z()));
            var rotationDelta = Math.abs(entity.getYRot() - slothData.yaw()) + Math.abs(entity.getXRot() - slothData.pitch());

            var stillTicks = slothData.stillTicks();
            var hadImmortality = entity.hasEffect(RelicsMobEffects.IMMORTALITY);

            var appliedImmortality = false;

            if (positionDelta > 0.0001D || rotationDelta > 0.001F) {
                stillTicks = 0;
            } else {
                stillTicks++;

                var requiredTicks = Math.max(1, (int) Math.round(this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("sloth").getStatData("time").getValue() * 20D));

                if (stillTicks >= requiredTicks && !entity.level().isClientSide())
                    appliedImmortality = entity.addEffect(new MobEffectInstance(RelicsMobEffects.IMMORTALITY, 5, 0, false, false, true));
            }

            stack.set(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_SLOTH.get(), slothData.with(entity.position(), entity.getYRot(), entity.getXRot(), stillTicks));

            if (appliedImmortality) {
                var relicData = this.getRelicData(entity, stack);

                if (!hadImmortality)
                    relicData.getLevelingData().addExperience("sloth", "immortality", 1);

                relicData.getAbilitiesData().getAbilityData("sloth").getStatisticData().getMetricData("immortality_duration").addValue(1D / 20D);
            }
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);

        var timer = this.getHurtTimer(stack);

        if (timer > 0)
            this.setHurtTimer(stack, timer - 1);
    }

    @Override
    public int getFortuneLevel(SlotContext slotContext, LootContext lootContext, ItemStack stack) {
        var entity = slotContext.entity();

        if (entity == null || !this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("greed").isAvailable())
            return super.getFortuneLevel(slotContext, lootContext, stack);

        return (int) this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("greed").getStatData("luck").getStackedValue();
    }

    @Override
    public int getLootingLevel(SlotContext slotContext, LootContext lootContext, ItemStack stack) {
        var entity = slotContext.entity();

        if (entity == null || !this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("greed").isAvailable())
            return super.getLootingLevel(slotContext, lootContext, stack);

        return (int) this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("greed").getStatData("looting").getStackedValue();
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);

        if (stack.getItem() == newStack.getItem())
            return;

        var entity = slotContext.entity();

        for (var instance : entity.getAttributes().attributes.values())
            EntityUtils.removeAttribute(entity, instance.getAttribute(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, EntityUtils.getAttributeId(slotContext, stack, instance.getAttribute().value(), "gluttony"));
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack) {
        var entity = slotContext.entity();

        var hasFreeSlot = false;

        var curios = CuriosApi.getCuriosInventory(entity);

        if (curios.isPresent()) {
            var handler = curios.get();

            var rings = handler.getStacksHandler("ring");

            if (rings.isPresent()) {
                var stacks = rings.get().getStacks();

                for (var i = 0; i < stacks.getSlots(); i++) {
                    if (stacks.getStackInSlot(i).isEmpty()) {
                        hasFreeSlot = true;

                        break;
                    }
                }
            }
        }

        return hasFreeSlot;
    }

    @EventBusSubscriber
    public static class CommonEvents {
        private static final String LUST_DEADLINE = Relics.MODID + "LustDeadline";

        @SubscribeEvent
        public static void onLivingHurt1(LivingDamageEvent.Pre event) {
            var target = event.getEntity();
            var sourceEntity = event.getSource().getEntity();

            if (!(sourceEntity instanceof LivingEntity attacker) || attacker == target)
                return;

            var original = event.getNewDamage();
            var targetEye = target.getEyeY();
            var attackerEye = attacker.getEyeY();
            var verticalDelta = attackerEye - targetEye;

            if (verticalDelta <= 0)
                return;

            var attackerRings = RelicStacks.of(attacker, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "pride");

            if (!attackerRings.isEmpty()) {
                var totalBonus = 0D;
                var ringBonuses = new ArrayList<Double>(attackerRings.size());

                for (var entry : attackerRings) {
                    if (!TargetingUtils.canHarm(attacker, target, entry.stack(), "pride")) {
                        ringBonuses.add(0D);
                        continue;
                    }

                    var perBlock = entry.stackedStat("multiplier");
                    var bonus = verticalDelta * perBlock;

                    ringBonuses.add(bonus);
                    totalBonus += bonus;
                }

                if (totalBonus > 0) {
                    event.setNewDamage((float) (original * (1 + totalBonus)));

                    for (var i = 0; i < attackerRings.size(); i++) {
                        var entry = attackerRings.getEntries().get(i);
                        var extraDamage = original * ringBonuses.get(i);

                        entry.addExperience("height_advantage", extraDamage);
                        entry.addMetric("additional_damage", extraDamage);
                    }

                    return;
                }
            }

            if (target instanceof LivingEntity victim) {
                var victimRings = RelicStacks.of(victim, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "pride");

                if (victimRings.isEmpty())
                    return;

                var totalPenalty = 0D;
                var ringPenalties = new ArrayList<Double>(victimRings.size());

                for (var entry : victimRings) {
                    var perBlock = entry.stackedStat("multiplier");
                    var penalty = verticalDelta * perBlock;

                    ringPenalties.add(penalty);
                    totalPenalty += penalty;
                }

                if (totalPenalty <= 0)
                    return;

                event.setNewDamage((float) (original * (1 + totalPenalty)));

                for (var i = 0; i < victimRings.size(); i++) {
                    var entry = victimRings.getEntries().get(i);
                    var extraDamage = original * ringPenalties.get(i);

                    entry.addExperience("height_advantage", Math.abs(extraDamage));
                    entry.addMetric("damage_received", extraDamage);
                }
            }
        }

        @SubscribeEvent
        public static void onLivingHurt2(LivingDamageEvent.Pre event) {
            var target = event.getEntity();
            var speed = target.getKnownMovement().multiply(1, 0, 1).length();

            if (speed <= 0)
                return;

            var rings = RelicStacks.lookup(target, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "sloth").stacking("speed");
            var penalty = speed * rings.total().orElse(0D);

            if (penalty <= 0D)
                return;

            var baseDamage = event.getNewDamage();

            event.setNewDamage((float) (baseDamage * (1D + penalty)));

            for (var entry : rings.entries())
                entry.source().addMetric("damage_from_moving", baseDamage * speed * entry.contribution());
        }

        @SubscribeEvent
        public static void onLivingHurt3(LivingDamageEvent.Pre event) {
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker))
                return;

            var rings = RelicStacks.of(attacker, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "wrath");

            if (rings.isEmpty())
                return;

            var now = attacker.level().getGameTime();
            var baseDamage = event.getNewDamage();
            var damage = (double) baseDamage;

            var damageChanges = new IdentityHashMap<ItemStack, Double>();
            var multipliers = new LinkedHashMap<ItemStack, Double>();
            var orderedRings = new LinkedHashSet<RelicStacks.Entry>();

            for (var ranked : StatStacking.fromParticipants(rings, "early_multiplier").entries())
                orderedRings.add(ranked.source());

            orderedRings.addAll(rings.getEntries());

            for (var entry : orderedRings) {
                var stack = entry.stack();

                if (!TargetingUtils.canHarm(attacker, event.getEntity(), stack, "wrath"))
                    continue;

                var windowTicks = Math.max(1, (int) Math.round(entry.stat("window") * 20D));
                var state = stack.getOrDefault(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_WRATH.get(), WrathData.create(now));
                var delta = now - state.lastHitTick();

                if (delta >= windowTicks)
                    continue;

                var mid = windowTicks / 2D;

                if (delta <= mid) {
                    var stat = entry.ability().getStatData("early_multiplier");
                    var bonus = stat.getStackedValue() * (1D - delta / mid);

                    if (stat.getTemplate() != null && stat.getTemplate().getStacking().getType() == StatStackingType.ADDITIVE) {
                        var extraDamage = baseDamage * bonus;

                        damage += extraDamage;
                        damageChanges.put(stack, extraDamage);
                    } else
                        multipliers.put(stack, 1D + bonus);
                } else {
                    var t = (delta - mid) / Math.max(1D, windowTicks - mid);

                    multipliers.put(stack, 1D - entry.stackedStat("late_multiplier") * t);
                }
            }

            for (var ring : multipliers.entrySet()) {
                var previousDamage = damage;

                damage *= ring.getValue();
                damageChanges.put(ring.getKey(), damage - previousDamage);
            }

            event.setNewDamage((float) damage);

            for (var entry : orderedRings) {
                var stack = entry.stack();
                var extraDamage = damageChanges.getOrDefault(stack, 0D);

                entry.addMetric("windows", 1);
                entry.addExperience("timing", Math.abs(extraDamage));

                if (extraDamage > 0)
                    entry.addMetric("bonus_damage", extraDamage);
                else if (extraDamage < 0)
                    entry.addMetric("reduced_damage", Math.abs(extraDamage));

                stack.set(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_WRATH.get(), new WrathData(now));
            }
        }

        @SubscribeEvent
        public static void onLivingHurt4(LivingDamageEvent.Pre event) {
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker))
                return;

            var target = event.getEntity();

            if (CommonEvents.applyEnvy(event, attacker, target, true))
                return;

            CommonEvents.applyEnvy(event, target, attacker, false);
        }

        private static boolean applyEnvy(LivingDamageEvent.Pre event, LivingEntity wearer, LivingEntity other, boolean wearerIsAttacker) {
            var rings = RelicStacks.of(wearer, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "envy");

            if (rings.isEmpty())
                return false;

            var wearerHp = wearer.getHealth();
            var otherHp = other.getHealth();
            var diff = (otherHp - wearerHp) / 5F;
            var stat = wearerIsAttacker ? "outgoing_damage_multiplier" : "incoming_damage_multiplier";
            var modifiers = new ArrayList<Double>(rings.size());
            var totalModifier = 0D;

            for (var entry : rings) {
                if (wearerIsAttacker && !TargetingUtils.canHarm(wearer, other, entry.stack(), "envy")) {
                    modifiers.add(0D);
                    continue;
                }

                var perPoint = Math.abs(entry.stackedStat(stat));
                var modifier = (wearerIsAttacker ? diff : -diff) * perPoint;

                modifiers.add(modifier);

                if (modifier > 0)
                    totalModifier += modifier;
            }

            if (totalModifier <= 0)
                return false;

            var baseDamage = event.getNewDamage();

            event.setNewDamage((float) (baseDamage * (1 + totalModifier)));

            for (var i = 0; i < rings.size(); i++) {
                var modifier = modifiers.get(i);

                if (modifier <= 0)
                    continue;

                var entry = rings.getEntries().get(i);
                var extraDamage = baseDamage * modifier;

                entry.addExperience("health_gap", extraDamage);

                if (wearerIsAttacker)
                    entry.addMetric("offensive_shift", extraDamage);
                else
                    entry.addMetric("defensive_shift", extraDamage);
            }

            return true;
        }

        @SubscribeEvent
        public static void onBabySpawn(BabyEntitySpawnEvent event) {
            var player = event.getCausedByPlayer();

            if (player == null)
                return;

            long totalDeadlineExtension = 0L;

            for (var entry : RelicStacks.of(player, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "lust")) {
                var parentA = event.getParentA();
                var parentB = event.getParentB();
                var child = event.getChild();

                var level = player.level();
                var random = level.getRandom();

                if (child != null) {
                    var maxOffspring = Math.max(1, (int) entry.stat("amount"));
                    var count = random.nextInt(maxOffspring + 1);

                    for (int i = 0; i < count; i++) {
                        var extra = (AgeableMob) child.getType().create(level);

                        if (extra == null)
                            continue;

                        extra.setBaby(true);
                        extra.moveTo(parentA.getX(), parentA.getY(), parentA.getZ(), random.nextFloat() * 360F, 0F);
                        level.addFreshEntity(extra);
                    }

                    entry.addExperience("offspring", count);
                    entry.addMetric("extra_offspring", count);
                }

                entry.addMetric("breeding_attempts", 1);

                totalDeadlineExtension += (long) (entry.stackedStat("time") * 20);
            }

            if (totalDeadlineExtension > 0L) {
                var deadline = player.level().getGameTime() + totalDeadlineExtension;

                CommonEvents.applyLustDeadline(event.getParentA(), deadline);
                CommonEvents.applyLustDeadline(event.getParentB(), deadline);
            }
        }

        @SubscribeEvent
        public static void onEntityTick(EntityTickEvent.Post event) {
            if (!(event.getEntity() instanceof Animal animal) || animal.level().isClientSide())
                return;

            var data = animal.getPersistentData();

            if (!data.contains(LUST_DEADLINE))
                return;

            var deadline = data.getLong(LUST_DEADLINE);

            if (animal.level().getGameTime() > deadline && animal.isAlive())
                animal.kill();
        }

        @SubscribeEvent
        public static void onBlockBreak(BlockEvent.BreakEvent event) {
            var player = event.getPlayer();
            var state = event.getState();

            if (!state.is(Tags.Blocks.ORES))
                return;

            for (var entry : RelicStacks.of(player, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "greed"))
                entry.addExperience("ore", 1);
        }

        @SubscribeEvent
        public static void onLivingDeath(LivingDeathEvent event) {
            if (!(event.getSource().getEntity() instanceof Player player))
                return;

            for (var entry : RelicStacks.of(player, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "greed"))
                entry.addExperience("mob", 1);
        }

        @SubscribeEvent
        public static void onFoodEaten(LivingEntityUseItemEvent.Finish event) {
            var entity = event.getEntity();

            if (!(entity instanceof Player player))
                return;

            var consumed = event.getItem();
            var foodProperties = consumed.getFoodProperties(entity);

            if (foodProperties == null)
                return;

            var nutrition = foodProperties.nutrition();

            if (nutrition <= 0)
                return;

            for (var entry : RelicStacks.of(player, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "gluttony"))
                entry.addExperience("food", nutrition);
        }

        @SubscribeEvent
        public static void onSlotClick(ContainerSlotClickEvent event) {
            var entity = event.getEntity();

            if (entity.isCreative() || !(event.getSlot() instanceof CurioSlot slot)
                    || !(event.getSlotStack().getItem() instanceof RingOfTheSevenDeadlySinsItem))
                return;

            if (entity.level().isClientSide())
                NetworkHandler.sendToServer(new C2SHurtPlayer(slot.getIdentifier(), slot.getSlotIndex()));

            event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onLivingHurt4(LivingDamageEvent.Post event) {
            RingOfTheSevenDeadlySinsItem.CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
            RingOfTheSevenDeadlySinsItem.CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
            RingOfTheSevenDeadlySinsItem.CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onBlockBreakAttempt(PlayerEvent.BreakSpeed event) {
            RingOfTheSevenDeadlySinsItem.CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onAttackEntity(AttackEntityEvent event) {
            RingOfTheSevenDeadlySinsItem.CommonEvents.onInteract(event.getEntity());
        }

        @SubscribeEvent
        public static void onItemToss(ItemTossEvent event) {
            RingOfTheSevenDeadlySinsItem.CommonEvents.onInteract(event.getPlayer());
        }

        @SubscribeEvent
        public static void onItemPickup(ItemEntityPickupEvent.Post event) {
            RingOfTheSevenDeadlySinsItem.CommonEvents.onInteract(event.getPlayer());
        }

        private static void onInteract(LivingEntity entity) {
            if (entity.getCommandSenderWorld().isClientSide())
                return;

            for (var entry : RelicStacks.of(entity, RelicsItems.RING_OF_THE_SEVEN_DEADLY_SINS.get(), "sloth")) {
                var stack = entry.stack();

                ServerScheduler.schedule(1, () -> stack.set(RelicsDataComponents.RING_OF_THE_SEVEN_DEADLY_SINS_SLOTH.get(), SlothData.create(entity.position(), entity.getYRot(), entity.getXRot(), 0)));
            }
        }

        private static void applyLustDeadline(Mob entity, long deadline) {
            if (!(entity instanceof Animal animal))
                return;

            animal.getPersistentData().putLong(LUST_DEADLINE, deadline);
        }
    }

    public record SlothData(double x, double y, double z, float yaw, float pitch, int stillTicks) {
        public static final Codec<SlothData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("x").forGetter(SlothData::x),
                Codec.DOUBLE.fieldOf("y").forGetter(SlothData::y),
                Codec.DOUBLE.fieldOf("z").forGetter(SlothData::z),
                Codec.FLOAT.fieldOf("yaw").forGetter(SlothData::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(SlothData::pitch),
                Codec.INT.fieldOf("still_ticks").forGetter(SlothData::stillTicks)
        ).apply(instance, SlothData::new));

        public static SlothData create(Vec3 pos, float yaw, float pitch, int stillTicks) {
            return new SlothData(pos.x, pos.y, pos.z, yaw, pitch, stillTicks);
        }

        public SlothData with(Vec3 pos, float yaw, float pitch, int stillTicks) {
            return new SlothData(pos.x, pos.y, pos.z, yaw, pitch, stillTicks);
        }
    }

    public record WrathData(long lastHitTick) {
        public static final Codec<WrathData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("last_hit_tick").forGetter(WrathData::lastHitTick)
        ).apply(instance, WrathData::new));

        public static WrathData create(long tick) {
            return new WrathData(tick);
        }
    }
}
