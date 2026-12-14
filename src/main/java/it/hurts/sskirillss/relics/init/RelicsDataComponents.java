package it.hurts.sskirillss.relics.init;

import com.mojang.serialization.Codec;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.api.relics.RelicComponent;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.items.PetBoneItem;
import it.hurts.sskirillss.relics.items.relics.ClotOfTimeItem;
import it.hurts.sskirillss.relics.items.relics.RiderFluteItem;
import it.hurts.sskirillss.relics.items.relics.ShieldOfRetaliationItem;
import it.hurts.sskirillss.relics.items.relics.SphereOfSelfSacrifice;
import it.hurts.sskirillss.relics.items.relics.back.GhostlyMantleItem;
import it.hurts.sskirillss.relics.items.relics.feet.CutGlassBootItem;
import it.hurts.sskirillss.relics.items.relics.ring.RingOfTheSevenDeadlySinsItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;

@EventBusSubscriber
public class RelicsDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Relics.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RelicComponent>> RELIC = DATA_COMPONENTS.register("data", // TODO: Rename to "relic" instead of "data"
            () -> DataComponentType.<RelicComponent>builder()
                    .persistent(RelicComponent.CODEC)
                    .build()
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Map<String, CutGlassBootItem.FluidEntry>>> CUT_GLASS_BOOT_FLUIDS = RelicsDataComponents.construct("cut_glass_boot/fluids", Codec.unboundedMap(Codec.STRING, CutGlassBootItem.FluidEntry.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CUT_GLASS_BOOT_SELECTED_FLUID_INDEX = RelicsDataComponents.construct("cut_glass_boot/selected_fluid_index", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> CUT_GLASS_BOOT_SPEED_BLEND = RelicsDataComponents.construct("cut_glass_boot/speed_blend", Codec.FLOAT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> CUT_GLASS_BOOT_SPEED_BONUS = RelicsDataComponents.construct("cut_glass_boot/speed_bonus", Codec.DOUBLE);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<RiderFluteItem.HorseSlotData>>> RIDER_FLUTE_SLOTS = RelicsDataComponents.construct("rider_flute/slots", Codec.list(RiderFluteItem.HorseSlotData.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RIDER_FLUTE_SELECTED_SLOT_INDEX = RelicsDataComponents.construct("rider_flute/selected_slot_index", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> CLOT_OF_TIME_REWIND_CURSOR = RelicsDataComponents.construct("clot_of_time/rewind_cursor", Codec.DOUBLE);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CLOT_OF_TIME_COOLDOWN = RelicsDataComponents.construct("clot_of_time/cooldown", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<ClotOfTimeItem.PathPointData>>> CLOT_OF_TIME_PATH = RelicsDataComponents.construct("clot_of_time/path", Codec.list(ClotOfTimeItem.PathPointData.CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LEAFY_MANTLE_PROGRESS = RelicsDataComponents.construct("leafy_mantle/progress", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> LEAFY_MANTLE_HIDING = RelicsDataComponents.construct("leafy_mantle/hiding", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LEAFY_MANTLE_INVISIBILITY_COOLDOWN = RelicsDataComponents.construct("leafy_mantle/invisibility_cooldown", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PIGLIN_MASK_STACKS = RelicsDataComponents.construct("piglin_mask/stacks", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PIGLIN_MASK_DURATION = RelicsDataComponents.construct("piglin_mask/duration", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CHORUS_STAFF_CHARGE = RelicsDataComponents.construct("chorus_staff/charge", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CHORUS_STAFF_SAFE_FALL = RelicsDataComponents.construct("chorus_staff/safe_fall", Codec.BOOL);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MIDNIGHT_MANTLE_PHASE_DURATION = RelicsDataComponents.construct("midnight_mantle/duration", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MIDNIGHT_MANTLE_INVISIBILITY_COOLDOWN = RelicsDataComponents.construct("midnight_mantle/invisibility_cooldown", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MIDNIGHT_MANTLE_STARFALL_COOLDOWN = RelicsDataComponents.construct("midnight_mantle/starfall_cooldown", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GLITCHY_MANTLE_STAND_TICKS = RelicsDataComponents.construct("glitchy_mantle/stand_ticks", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GLITCHY_MANTLE_FORCED_FALL = RelicsDataComponents.construct("glitchy_mantle/forced_fall", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> GLITCHY_MANTLE_FORCED_FALL_START_Y = RelicsDataComponents.construct("glitchy_mantle/forced_fall_start_y", Codec.DOUBLE);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GLITCHY_MANTLE_FORCED_FALL_PENDING = RelicsDataComponents.construct("glitchy_mantle/forced_fall_pending", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GLITCHY_MANTLE_PHASE_TICKS = RelicsDataComponents.construct("glitchy_mantle/phase_ticks", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> GLITCHY_MANTLE_LAST_AIR_TICK = RelicsDataComponents.construct("glitchy_mantle/last_air_tick", Codec.LONG);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> GLITCHY_MANTLE_LAST_PHASE_TICK = RelicsDataComponents.construct("glitchy_mantle/last_phase_tick", Codec.LONG);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Vec3>> GLITCHY_MANTLE_LAST_SAFE_POS = RelicsDataComponents.construct("glitchy_mantle/last_safe_pos", Vec3.CODEC);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GLITCHY_MANTLE_ILLUSION_COOLDOWN = RelicsDataComponents.construct("glitchy_mantle/illusion_cooldown", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Vec3>> GHOSTLY_MANTLE_LAST_FOG_POS = RelicsDataComponents.construct("ghostly_mantle/last_fog_pos", Vec3.CODEC);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GhostlyMantleItem.FogExposure>> GHOSTLY_MANTLE_FOG_EXPOSURE = DATA_COMPONENTS.register("ghostly_mantle/fog_exposure",
            () -> DataComponentType.<GhostlyMantleItem.FogExposure>builder()
                    .networkSynchronized(StreamCodec.of((buffer, exposure) -> {}, buffer -> GhostlyMantleItem.FogExposure.EMPTY))
                    .build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Map<String, GhostlyMantleItem.GazeChargeData>>> GHOSTLY_MANTLE_GAZE_CHARGES = RelicsDataComponents.construct("ghostly_mantle/gaze_charges", Codec.unboundedMap(Codec.STRING, GhostlyMantleItem.GazeChargeData.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GHOSTLY_MANTLE_ESCAPE_COOLDOWN = RelicsDataComponents.construct("ghostly_mantle/escape_cooldown", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Map<String, Double>>> GHOSTLY_MANTLE_REPRISAL_MARKS = RelicsDataComponents.construct("ghostly_mantle/reprisal_marks", Codec.unboundedMap(Codec.STRING, Codec.DOUBLE));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHIELD_OF_RETALIATION_PARRY_TICKS = RelicsDataComponents.construct("shield_of_retaliation/parry_ticks", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHIELD_OF_RETALIATION_PARRY_DURATION = RelicsDataComponents.construct("shield_of_retaliation/parry_duration", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHIELD_OF_RETALIATION_COOLDOWN = RelicsDataComponents.construct("shield_of_retaliation/cooldown", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHIELD_OF_RETALIATION_COOLDOWN_DURATION = RelicsDataComponents.construct("shield_of_retaliation/cooldown_duration", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SHIELD_OF_RETALIATION_PARRY_SUCCEEDED = RelicsDataComponents.construct("shield_of_retaliation/parry_succeeded", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SHIELD_OF_RETALIATION_MISSED = RelicsDataComponents.construct("shield_of_retaliation/missed", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHIELD_OF_RETALIATION_MISSED_TICKS = RelicsDataComponents.construct("shield_of_retaliation/missed_ticks", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SHIELD_OF_RETALIATION_RELEASE_LOCKED = RelicsDataComponents.construct("shield_of_retaliation/release_locked", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<ShieldOfRetaliationItem.CapturedProjectileData>>> SHIELD_OF_RETALIATION_CAPTURED_PROJECTILES = RelicsDataComponents.construct("shield_of_retaliation/captured_projectiles", Codec.list(ShieldOfRetaliationItem.CapturedProjectileData.CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ROLLER_SKATE_DURATION = RelicsDataComponents.construct("roller_skate/duration", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SPRINGY_BOOT_BOUNCE_COOLDOWN = RelicsDataComponents.construct("springy_boot/bounce_cooldown", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SPRINGY_BOOT_LEAPED = RelicsDataComponents.construct("springy_boot/leaped", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SPRINGY_BOOT_LEAPS = RelicsDataComponents.construct("springy_boot/leaps", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> KINETIC_BELT_ACTIVE = RelicsDataComponents.construct("kinetic_belt/active", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> KINETIC_BELT_LANDED = RelicsDataComponents.construct("kinetic_belt/landed", Codec.BOOL);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> KINETIC_BELT_LAST_ELECTRICITY_ID = RelicsDataComponents.construct("kinetic_belt/last_electricity_id", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<String>>> JELLYFISH_NECKLACE_AFFECTED_ENTITIES = RelicsDataComponents.construct("jellyfish_necklace/affected_entities", Codec.list(Codec.STRING));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<String>>> JELLYFISH_NECKLACE_DAMAGED_ENTITIES = RelicsDataComponents.construct("jellyfish_necklace/damaged_entities", Codec.list(Codec.STRING));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> JELLYFISH_NECKLACE_COOLDOWN = RelicsDataComponents.construct("jellyfish_necklace/cooldown", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> JELLYFISH_NECKLACE_DURATION = RelicsDataComponents.construct("jellyfish_necklace/duration", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> JELLYFISH_NECKLACE_RINGS = RelicsDataComponents.construct("jellyfish_necklace/rings", Codec.INT);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RingOfTheSevenDeadlySinsItem.SlothData>> RING_OF_THE_SEVEN_DEADLY_SINS_SLOTH = RelicsDataComponents.construct("ring_of_the_seven_deadly_sins/sloth", RingOfTheSevenDeadlySinsItem.SlothData.CODEC);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RingOfTheSevenDeadlySinsItem.WrathData>> RING_OF_THE_SEVEN_DEADLY_SINS_WRATH = RelicsDataComponents.construct("ring_of_the_seven_deadly_sins/wrath", RingOfTheSevenDeadlySinsItem.WrathData.CODEC);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RING_OF_THE_SEVEN_DEADLY_SINS_HURT_TIMER = RelicsDataComponents.construct("ring_of_the_seven_deadly_sins/hurt_timer", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<SphereOfSelfSacrifice.HealingStack>>> SPHERE_OF_SELF_SACRIFICE_STACKS = RelicsDataComponents.construct("sphere_of_self_sacrifice/stacks", Codec.list(SphereOfSelfSacrifice.HealingStack.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PetBoneItem.PetBoneData>> PET_BONE_DATA = RelicsDataComponents.construct("pet_bone/data", PetBoneItem.PetBoneData.CODEC);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<AstralSatchelItem.Entry>>> ASTRAL_SATCHEL_ENTRIES = RelicsDataComponents.construct("astral_satchel/entries", Codec.list(AstralSatchelItem.Entry.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AstralSatchelItem.WindowScale>> ASTRAL_SATCHEL_WINDOW_SCALE = RelicsDataComponents.construct("astral_satchel/window_scale", AstralSatchelItem.WindowScale.CODEC);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Map<Item, AstralSatchelItem.Withdrawal>>> ASTRAL_SATCHEL_WITHDRAWALS = RelicsDataComponents.construct("astral_satchel/withdrawals", Codec.unboundedMap(BuiltInRegistries.ITEM.byNameCodec(), AstralSatchelItem.Withdrawal.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Vec3>> ASTRAL_SATCHEL_RETURN_POSITION = RelicsDataComponents.construct("astral_satchel/return_position", Vec3.CODEC);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ASTRAL_SATCHEL_COOLDOWN = RelicsDataComponents.construct("astral_satchel/cooldown", Codec.INT);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ASTRAL_SATCHEL_COOLDOWN_DURATION = RelicsDataComponents.construct("astral_satchel/cooldown_duration", Codec.INT);

    public static <T> DeferredHolder<DataComponentType<?>, DataComponentType<T>> construct(String name, Codec<T> codec) {
        return DATA_COMPONENTS.register(name, () -> DataComponentType.<T>builder()
                .persistent(codec)
                .build());
    }

    public static void register(IEventBus bus) {
        DATA_COMPONENTS.register(bus);
    }

    @SubscribeEvent
    public static void modifyComponents(ModifyDefaultComponentsEvent event) {
        event.modifyMatching(item -> item instanceof IRelicItem, builder -> builder.set(RELIC.get(), RelicComponent.EMPTY));
    }
}
