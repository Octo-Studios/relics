package it.hurts.sskirillss.relics.items;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.EncoderException;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.events.utility.ContainerSlotClickEvent;
import it.hurts.sskirillss.relics.api.relics.AbilityMetricTemplate;
import it.hurts.sskirillss.relics.api.relics.AbilityStatisticTemplate;
import it.hurts.sskirillss.relics.api.relics.RelicTemplate;
import it.hurts.sskirillss.relics.api.relics.VisibilityState;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilitiesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourcesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStackingType;
import it.hurts.sskirillss.relics.api.relics.data.AbilityData;
import it.hurts.sskirillss.relics.client.astral.AstralSpace;
import it.hurts.sskirillss.relics.init.RelicsAttachments;
import it.hurts.sskirillss.relics.init.RelicsDataComponents;
import it.hurts.sskirillss.relics.init.RelicsMobEffects;
import it.hurts.sskirillss.relics.init.RelicsScalingModels;
import it.hurts.sskirillss.relics.items.relics.base.RelicItem;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.LootTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.loot.misc.LootEntries;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SManageAstralSatchel.Action;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.S2CAstralSatchelInventoryFull;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.S2CAstralSatchelMotion;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.S2CCloseAstralSatchel;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtAccounterException;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;

public class AstralSatchelItem extends RelicItem {
    public static final int MAX_AMOUNT = 1_000_000_000;
    public static final double DEFAULT_RADIUS = 8D;
    public static final double MERGE_RANGE = 5D;
    public static final double REACH_MULTIPLIER = 2D;
    public static final double MIN_ENTRY_GAP = 1.3D;
    public static final int PUSH_BOUNCES = 3;
    private static final int RETURN_TIME = 30 * 20;
    private static final int STORAGE_NBT_DEPTH_OVERHEAD = 13;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder("subspace")
                                .levelContribution(10)
                                .rankModifier(1, "emergency_exit")
                                .rankModifier(3, "storage_management")
                                .rankModifier(5, "infinite_stacks")
                                .stat(AbilityStatTemplate.builder("radius")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(8D, 12D)
                                        .thresholdValue(4D, 48D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 32D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(60D, 60D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 30D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("window_scale")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(10D, 25D)
                                        .thresholdValue(5D, Double.MAX_VALUE)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 100D)
                                        .rounding(value -> Math.round(value / 5D) * 5D)
                                        .build())
                                .stat(AbilityStatTemplate.builder("immortality_duration")
                                        .stacking(StatStackingType.PARALLEL)
                                        .initialValue(1D, 3D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 7.5D)
                                        .formatValue(value -> MathUtils.round(value, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("storing")
                                        .source("movement")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("stored_items")
                                                .formatValue(value -> String.valueOf(value.longValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("withdrawn_items")
                                                .formatValue(value -> String.valueOf(value.longValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("subspace_visits")
                                                .formatValue(value -> String.valueOf(value.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("subspace_duration")
                                                .formatValue(value -> MathUtils.formatTime(value.longValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("prevented_deaths")
                                                .rankModifierVisibilityState("emergency_exit", VisibilityState.OBFUSCATED)
                                                .formatValue(value -> String.valueOf(value.intValue()))
                                                .build())
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .step(100)
                        .build())
                .loot(LootTemplate.builder()
                        .entry(LootEntries.THE_END, LootEntries.END_LIKE)
                        .build())
                .build();
    }

    public AbilityData getAbility(LivingEntity entity, ItemStack stack) {
        return this.getRelicData(entity, stack).getAbilitiesData().getAbilityData("subspace");
    }

    public boolean isRankModifierEnabled(LivingEntity entity, ItemStack stack, String modifier) {
        var ability = this.getAbility(entity, stack);

        return ability.canPlayerUse(entity) && ability.getRankModifierData(modifier).isEnabled();
    }

    public double getRadius(LivingEntity entity, ItemStack stack) {
        return this.getAbility(entity, stack).getStatData("radius").getValue();
    }

    public static int getMaxWindowArea(Player player, ItemStack satchel) {
        var relic = (AstralSatchelItem) satchel.getItem();

        return (int) relic.getAbility(player, satchel).getStatData("window_scale").getValue();
    }

    public static ItemStack find(Player player) {
        var inventory = player.getInventory();
        var slot = getState(player).slot;

        if (slot >= 0) {
            var stack = inventory.getItem(slot);

            return stack.getItem() instanceof AstralSatchelItem ? stack : ItemStack.EMPTY;
        }

        return RelicStacks.lookup(player, candidate -> candidate.getItem() instanceof AstralSatchelItem, "subspace").located().getControllerStack();
    }

    public static boolean canUse(Player player, ItemStack stack) {
        return stack.getItem() instanceof AstralSatchelItem relic && getCooldown(stack) == 0 && relic.getAbility(player, stack).isAvailable();
    }

    public static boolean canManage(Player player, Slot slot) {
        if (slot == null || slot.container != player.getInventory() || !(slot.getItem().getItem() instanceof AstralSatchelItem relic))
            return false;

        return !isActive(player) && getCooldown(slot.getItem()) == 0 && relic.isRankModifierEnabled(player, slot.getItem(), "storage_management");
    }

    private static int getCooldown(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN, 0);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCooldown(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        var remaining = getCooldown(stack);
        var duration = stack.getOrDefault(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN_DURATION, Math.max(1, remaining));

        return Mth.ceil(13F * remaining / duration);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x55AAFF;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);

        if (!level.isClientSide() && entity instanceof Player && stack.has(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN)) {
            var remaining = getCooldown(stack) - 1;

            if (remaining > 0)
                stack.set(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN, remaining);
            else {
                stack.remove(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN);
                stack.remove(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN_DURATION);
            }
        }
    }

    public static int getSlot(Player player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
    }

    public static void setSlot(Player player, int slot) {
        getState(player).slot = slot;
    }

    public static boolean isLocked(Player player, int slot) {
        return slot >= 0 && getState(player).slot == slot;
    }

    public static boolean isLocked(Player player, Slot slot) {
        return slot.container == player.getInventory() && isLocked(player, slot.getContainerSlot());
    }

    public static double getRadius(Player player) {
        var stack = find(player);

        return stack.getItem() instanceof AstralSatchelItem relic ? relic.getRadius(player, stack) : DEFAULT_RADIUS;
    }

    public static State getState(Player player) {
        return player.getData(RelicsAttachments.ASTRAL_SATCHEL_STATE.get());
    }

    public static boolean isActive(Player player) {
        return getState(player).active;
    }

    public static void setOpenSlot(Player player, int slot) {
        var state = getState(player);

        if (state.openSlot == slot)
            return;

        var now = player.level().getGameTime();

        if (state.openSlot >= 0) {
            var satchel = player.getInventory().getItem(state.openSlot);
            var withdrawals = satchel.get(RelicsDataComponents.ASTRAL_SATCHEL_WITHDRAWALS);

            if (withdrawals != null) {
                var remaining = new HashMap<Item, Withdrawal>();
                var elapsed = now - state.openedAt;

                withdrawals.forEach((item, withdrawal) -> {
                    if (withdrawal.expiresAt > state.openedAt)
                        remaining.put(item, new Withdrawal(withdrawal.amount, withdrawal.expiresAt + elapsed));
                });

                setWithdrawals(satchel, remaining);
            }
        }

        state.openSlot = slot;
        state.openedAt = now;
    }

    public static void setActive(Player player, boolean active) {
        setActive(player, active, -1);
    }

    public static void setActive(Player player, boolean active, int slot) {
        var state = getState(player);

        if (active && state.active)
            return;

        state.aimed = null;
        state.flights.clear();

        if (!active) {
            if (state.active) {
                var satchel = find(player);

                if (!satchel.isEmpty())
                    satchel.set(RelicsDataComponents.ASTRAL_SATCHEL_RETURN_POSITION.get(), state.camera);
            }

            setOpenSlot(player, -1);

            state.active = false;
            state.slot = -1;

            return;
        }

        if (slot < 0 || slot >= player.getInventory().getContainerSize())
            return;

        var satchel = player.getInventory().getItem(slot);

        if (!canUse(player, satchel)) {
            if (player instanceof ServerPlayer serverPlayer)
                NetworkHandler.sendToClient(new S2CCloseAstralSatchel(false), serverPlayer);

            return;
        }

        setOpenSlot(player, slot);

        state.slot = slot;

        var relic = (AstralSatchelItem) satchel.getItem();
        var radius = relic.getRadius(player, satchel);

        setEntries(satchel, getEntries(satchel).stream()
                .map(entry -> entry.withPosition(clamp(entry.position(), radius)))
                .toList());

        state.camera = getReturnPosition(satchel, radius);
        state.lastCamera = state.camera;
        state.active = true;

        relic.getAbility(player, satchel).getStatisticData().getMetricData("subspace_visits").addValue(1);
    }

    public static Vec3 getReturnPosition(ItemStack satchel, double radius) {
        return clamp(satchel.getOrDefault(RelicsDataComponents.ASTRAL_SATCHEL_RETURN_POSITION.get(), Vec3.ZERO), radius);
    }

    public static Vec3 getCamera(Player player) {
        return getState(player).camera;
    }

    public static void syncCamera(Player player, Vec3 camera) {
        if (!isActive(player) || !Double.isFinite(camera.x) || !Double.isFinite(camera.y) || !Double.isFinite(camera.z))
            return;

        getState(player).camera = clamp(camera, getRadius(player));
    }

    public static void setAimed(Player player, UUID id) {
        if (isActive(player))
            getState(player).aimed = id;
    }

    public static List<Entry> getEntries(ItemStack stack) {
        return stack.getOrDefault(RelicsDataComponents.ASTRAL_SATCHEL_ENTRIES.get(), List.of());
    }

    public static void setEntries(ItemStack stack, List<Entry> entries) {
        stack.set(RelicsDataComponents.ASTRAL_SATCHEL_ENTRIES.get(), List.copyOf(entries));
    }

    private static boolean canStoreEntries(Player player, List<Entry> entries) {
        var component = RelicsDataComponents.ASTRAL_SATCHEL_ENTRIES.get();
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var tag = component.codecOrThrow().encodeStart(ops, entries).result();

        if (tag.isPresent()) {
            var limit = FriendlyByteBuf.DEFAULT_NBT_QUOTA - 1;
            var buffer = Unpooled.buffer(0, limit);

            try {
                FriendlyByteBuf.writeNbt(buffer, tag.get());
                FriendlyByteBuf.readNbt(buffer, new NbtAccounter(limit, Tag.MAX_DEPTH - STORAGE_NBT_DEPTH_OVERHEAD));

                return true;
            } catch (NbtAccounterException | EncoderException | IndexOutOfBoundsException ignored) {
            } finally {
                buffer.release();
            }
        }

        player.displayClientMessage(Component.translatable("relics.message.astral_satchel.contents_too_large"), true);

        return false;
    }

    public static Vec3 clamp(Vec3 position, double radius) {
        return position.length() > radius - 1D ? position.normalize().scale(radius - 1D) : position;
    }

    public static int getStackLimit(Player player, ItemStack stack) {
        return getStackLimit(player, find(player), stack);
    }

    public static int getStackLimit(Player player, ItemStack satchel, ItemStack stack) {
        return getStackLimit(stack, hasInfiniteStacks(player, satchel));
    }

    public static boolean hasInfiniteStacks(Player player, ItemStack satchel) {
        return satchel.getItem() instanceof AstralSatchelItem relic && relic.isRankModifierEnabled(player, satchel, "infinite_stacks");
    }

    public static int getStackLimit(ItemStack stack, boolean infiniteStacks) {
        return infiniteStacks ? MAX_AMOUNT : stack.getMaxStackSize();
    }

    private static int indexOf(List<Entry> entries, UUID id) {
        for (var i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(id))
                return i;
        }

        return -1;
    }

    private static boolean isReachable(Player player, Entry entry) {
        var state = getState(player);

        return state.camera.distanceTo(state.positionOf(entry)) <= player.entityInteractionRange() * REACH_MULTIPLIER + 1.5D;
    }

    private static void sendMotion(Player player, UUID id, List<Vec3> path, boolean thrown) {
        if (player instanceof ServerPlayer serverPlayer) {
            getState(player).flights.put(id, new Flight(path, thrown));

            NetworkHandler.sendToClient(new S2CAstralSatchelMotion(id, path, thrown), serverPlayer);
        }
    }

    private static void tickFlights(Player player, ItemStack satchel) {
        var state = getState(player);
        var flights = state.flights;

        flights.values().removeIf(flight -> flight.progress() >= 1F);

        var entries = getEntries(satchel);

        if (flights.isEmpty() || entries.size() < 2)
            return;

        var infiniteStacks = hasInfiniteStacks(player, satchel);
        var caught = new HashMap<UUID, Vec3>();

        for (var a : entries) {
            var flight = flights.get(a.id());

            if (flight == null || caught.containsKey(a.id()))
                continue;

            var limit = getStackLimit(a.stack(), infiniteStacks);

            if (a.amount() >= limit)
                continue;

            var position = flight.position(flight.fraction());

            for (var b : entries) {
                if (a == b || (long) a.amount() + b.amount() > limit || caught.containsKey(b.id()) || !ItemStack.isSameItemSameComponents(a.stack(), b.stack()))
                    continue;

                var target = state.positionOf(b);

                if (position.distanceToSqr(target) > Mth.square(MIN_ENTRY_GAP))
                    continue;

                caught.put(a.id(), position);
                caught.put(b.id(), target);
                break;
            }
        }

        if (caught.isEmpty())
            return;

        flights.keySet().removeAll(caught.keySet());

        var radius = getRadius(player);

        setEntries(satchel, entries.stream().map(entry -> caught.containsKey(entry.id()) ? entry.withPosition(clamp(caught.get(entry.id()), radius)) : entry).toList());
    }

    private static List<Vec3> getDropPath(Player player, List<Entry> entries, double radius) {
        var look = player.getLookAngle();
        var yaw = Math.toRadians(player.getYRot());
        var side = new Vec3(-Math.cos(yaw), 0D, -Math.sin(yaw));
        var up = side.cross(look);
        var origin = getCamera(player).add(look);
        var path = trajectory(clamp(origin, radius), look, radius - 1D, 6D, PUSH_BOUNCES);

        path.set(0, origin.add(side.scale(player.getMainArm() == HumanoidArm.RIGHT ? 0.35D : -0.35D)).subtract(up.scale(0.3D)));
        path.set(path.size() - 1, findDropPosition(entries, path.getLast(), side, up, radius));

        return path;
    }

    private static Vec3 findDropPosition(List<Entry> entries, Vec3 center, Vec3 right, Vec3 up, double radius) {
        var best = center;
        var bestGap = 0D;
        var step = 1.4D;

        for (var ring = 0; ring * step <= 2D * (radius - 1D); ring++) {
            var samples = Math.max(1, ring * 6);

            for (var i = 0; i < samples; i++) {
                var angle = 2D * Math.PI * i / samples;
                var point = clamp(center.add(right.scale(Math.cos(angle) * ring * step)).add(up.scale(Math.sin(angle) * ring * step)), radius);
                var gap = Double.MAX_VALUE;

                for (var entry : entries) {
                    gap = Math.min(gap, point.distanceToSqr(entry.position()));

                    if (gap <= bestGap)
                        break;
                }

                if (gap >= MIN_ENTRY_GAP * MIN_ENTRY_GAP)
                    return point;

                if (gap > bestGap) {
                    bestGap = gap;
                    best = point;
                }
            }
        }

        return best;
    }

    public static void merge(Player player, UUID firstId, UUID secondId) {
        merge(player, List.of(new MergePair(firstId, secondId)));
    }

    public static void merge(Player player, List<MergePair> pairs) {
        var satchel = find(player);

        if (!isActive(player) || !(satchel.getItem() instanceof AstralSatchelItem) || pairs.isEmpty())
            return;

        var entries = getEntries(satchel);
        var merged = mergeEntries(entries, pairs, hasInfiniteStacks(player, satchel));

        if (merged.size() < entries.size())
            setEntries(satchel, merged);
    }

    private static List<Entry> mergeEntries(List<Entry> entries, List<MergePair> pairs, boolean infiniteStacks) {
        var remaining = new LinkedHashMap<UUID, Entry>();
        var merged = new HashSet<UUID>();

        for (var entry : entries)
            remaining.put(entry.id(), entry);

        for (var pair : pairs) {
            var a = remaining.get(pair.first());
            var b = remaining.get(pair.second());

            if (a == null || b == null || a == b || merged.contains(a.id()) || merged.contains(b.id()))
                continue;

            var total = (long) a.amount() + b.amount();

            if (total > getStackLimit(a.stack(), infiniteStacks) || !ItemStack.isSameItemSameComponents(a.stack(), b.stack()) || a.position().distanceToSqr(b.position()) > Mth.square(MERGE_RANGE + 0.5D))
                continue;

            remaining.put(a.id(), new Entry(a.id(), a.stack(), a.position().lerp(b.position(), 0.5D), (int) total));
            remaining.remove(b.id());

            merged.add(a.id());
        }

        return merged.isEmpty() ? entries : List.copyOf(remaining.values());
    }

    private static Vec3 storagePosition(Player player, ItemStack satchel, float u, float v, double z) {
        var radius = ((AstralSatchelItem) satchel.getItem()).getRadius(player, satchel) - 1D;

        var x = Mth.clamp(u, -1D, 1D);
        var y = Mth.clamp(v, -1D, 1D);

        var depth = radius * Math.sqrt((1D - x * x) * (1D - y * y));

        return new Vec3(radius * x * Math.sqrt(1D - y * y / 2D), radius * y * Math.sqrt(1D - x * x / 2D), Mth.clamp(z, -depth, depth));
    }

    public static void move(Player player, ItemStack satchel, UUID id, UUID target, Set<Slot> slots, boolean split, float x, float y) {
        var contents = getEntries(satchel);
        var index = indexOf(contents, id);

        if (index < 0)
            return;

        var entry = contents.get(index);
        var stack = entry.stack();

        if (!slots.isEmpty()) {
            var moved = 0;

            for (var slot : slots) {
                var count = Math.min(entry.amount() - moved, entry.distributionCount(slot, slots.size(), split));

                if (count > 0)
                    moved += count - slot.safeInsert(stack.copyWithCount(count)).getCount();
            }

            if (moved > 0)
                finishWithdrawal(player, satchel, new ArrayList<>(contents), index, moved);

            return;
        }

        var entries = new ArrayList<>(contents);
        var limit = stack.getMaxStackSize();
        var count = split ? (entry.amount() > limit ? limit : 1) : entry.amount();

        entries.remove(index);

        var destination = target == null ? -1 : indexOf(entries, target);

        if (destination >= 0 && ItemStack.isSameItemSameComponents(stack, entries.get(destination).stack())) {
            var other = entries.get(destination);

            count = Math.min(count, getStackLimit(player, satchel, stack) - other.amount());

            if (count <= 0)
                return;

            entries.set(destination, other.withAmount(other.amount() + count));
        } else {
            var position = storagePosition(player, satchel, x, y, entry.position().z);

            entries.add(count == entry.amount() ? entry.withPosition(position) : Entry.create(stack, position, count));
        }

        if (count < entry.amount())
            entries.add(index, entry.withAmount(entry.amount() - count));

        if (entries.size() <= contents.size() || canStoreEntries(player, entries))
            setEntries(satchel, entries);
    }

    public static void store(Player player, ItemStack satchel, Slot source, UUID target, boolean single, float x, float y) {
        if (source != null && (source.container != player.getInventory() || !source.mayPickup(player)))
            return;

        var stack = source == null ? player.containerMenu.getCarried() : source.getItem();

        if (stack.isEmpty() || stack == satchel)
            return;

        var limit = getStackLimit(player, satchel, stack);
        var count = single ? 1 : Math.min(stack.getCount(), limit);
        var entries = new ArrayList<>(getEntries(satchel));

        var state = getState(player);
        var pickup = state.pickup;
        var fromSatchel = source == null && pickup != null && pickup.satchel == satchel && pickup.carried == stack;
        var returning = fromSatchel && pickup.isWhole() && count == pickup.amount;

        var position = storagePosition(player, satchel, x, y, returning ? pickup.entry.position().z : 0D);
        var nearestDistanceSqr = source == null ? Mth.square(MERGE_RANGE) : Double.POSITIVE_INFINITY;
        var index = -1;

        for (var i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);

            if (!ItemStack.isSameItemSameComponents(entry.stack(), stack))
                continue;

            if (entry.id().equals(target)) {
                index = i;

                break;
            }

            var distanceSqr = position.distanceToSqr(entry.position());

            if (distanceSqr <= nearestDistanceSqr && count <= limit - entry.amount()) {
                nearestDistanceSqr = distanceSqr;
                index = i;
            }
        }

        if (index >= 0) {
            var entry = entries.get(index);

            count = Math.min(count, limit - entry.amount());

            if (count <= 0)
                return;

            entries.set(index, entry.withAmount(entry.amount() + count));
        } else {
            entries.add(returning ? new Entry(pickup.entry.id(), stack, position, count) : Entry.create(stack, position, count));

            if (!canStoreEntries(player, entries))
                return;
        }

        var item = stack.getItem();

        if (source == null)
            stack.shrink(count);
        else if (source.safeTake(count, count, player).isEmpty())
            return;

        setEntries(satchel, entries);

        var returned = fromSatchel ? Math.min(count, pickup.amount) : 0;

        if (fromSatchel)
            state.pickup = returned == pickup.amount ? null : new Pickup(satchel, stack, pickup.entry, pickup.amount - returned);

        recordTransfer(player, satchel, item, count - returned, -returned);

        if (!returning)
            playStorageSound(player);
    }

    public static boolean isDepositSlot(Player player, Slot slot) {
        if (slot instanceof ResultSlot)
            return true;

        return !slot.isFake() && (slot.container == player.getInventory() || slot.container instanceof CraftingContainer);
    }

    public static boolean canDepositCreativeStack(Player player, ItemStack stack) {
        var entries = new ArrayList<>(getEntries(find(player)));

        entries.add(Entry.create(stack, Vec3.ZERO, stack.getCount()));

        return canStoreEntries(player, entries);
    }

    public static boolean deposit(Player player, ItemStack stack, boolean fullStack, Slot source) {
        var satchel = find(player);

        if (!(satchel.getItem() instanceof AstralSatchelItem relic) || stack == satchel || stack.isEmpty())
            return false;

        var entries = new ArrayList<>(getEntries(satchel));
        var count = fullStack || source instanceof ResultSlot ? stack.getCount() : 1;
        var moved = count;
        var aimedId = getState(player).aimed;
        var aimed = aimedId == null ? -1 : indexOf(entries, aimedId);

        if (aimed >= 0 && isReachable(player, entries.get(aimed)) && ItemStack.isSameItemSameComponents(entries.get(aimed).stack(), stack)) {
            var entry = entries.get(aimed);
            var transfer = Math.min(moved, getStackLimit(player, stack) - entry.amount());

            if (transfer > 0) {
                entries.set(aimed, entry.withAmount(entry.amount() + transfer));

                moved -= transfer;
            }
        }

        Entry thrown = null;
        List<Vec3> path = List.of();

        if (moved > 0) {
            path = getDropPath(player, entries, relic.getRadius(player, satchel));
            thrown = Entry.create(stack, path.getLast(), moved);

            entries.add(thrown);

            if (!canStoreEntries(player, entries))
                return false;
        }

        var item = stack.getItem();

        if (source == null) {
            stack.shrink(count);
        } else {
            var taken = source.safeTake(count, Integer.MAX_VALUE, player);

            if (taken.isEmpty())
                return false;

            var expected = thrown == null ? entries.get(aimed) : thrown;

            if (taken.getCount() != count || !ItemStack.isSameItemSameComponents(taken, expected.stack())) {
                if (!deposit(player, taken, true, null))
                    player.containerMenu.setCarried(taken);

                return true;
            }
        }

        setEntries(satchel, entries);

        if (thrown != null)
            sendMotion(player, thrown.id(), path, true);

        recordTransfer(player, satchel, item, count, 0);
        playStorageSound(player);

        return true;
    }

    private static void playStorageSound(Player player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    public static void withdraw(Player player, UUID id, int amount) {
        var satchel = find(player);

        if (!isActive(player) || !(satchel.getItem() instanceof AstralSatchelItem))
            return;

        var entries = new ArrayList<>(getEntries(satchel));
        var index = indexOf(entries, id);

        if (index < 0 || !isReachable(player, entries.get(index)))
            return;

        withdrawToInventory(player, satchel, entries, index, amount);
    }

    public static void collect(Player player, ItemStack satchel, UUID id) {
        var contents = getEntries(satchel);
        var entries = new ArrayList<>(contents);
        var carried = player.containerMenu.getCarried();
        var state = getState(player);
        var pickup = state.pickup;
        var unlimited = hasInfiniteStacks(player, satchel);
        var index = indexOf(entries, id);

        if (carried.isEmpty()) {
            if (!unlimited || index < 0)
                return;
        } else if (index >= 0 || pickup == null || pickup.satchel != satchel || pickup.carried != carried || !pickup.isWhole()
                || !pickup.entry.id().equals(id) || !ItemStack.isSameItemSameComponents(pickup.entry.stack(), carried))
            return;

        var source = carried.isEmpty() ? entries.remove(index) : pickup.entry;
        var limit = getStackLimit(source.stack(), unlimited);
        var total = source.amount();

        for (var pass = 0; pass < 2 && total < limit; pass++) {
            for (var i = entries.size() - 1; i >= 0 && total < limit; i--) {
                var entry = entries.get(i);

                if ((pass == 0 && entry.amount() >= limit) || !ItemStack.isSameItemSameComponents(entry.stack(), source.stack()))
                    continue;

                var count = Math.min(entry.amount(), limit - total);

                shrinkEntry(entries, i, count);

                total += count;
            }
        }

        if (unlimited) {
            entries.add(source.withAmount(total));

            if (entries.size() <= contents.size() || canStoreEntries(player, entries)) {
                setEntries(satchel, entries);

                if (!carried.isEmpty())
                    recordTransfer(player, satchel, carried.getItem(), 0, -carried.getCount());

                player.containerMenu.setCarried(ItemStack.EMPTY);
                state.pickup = null;
            }
        } else if (total > source.amount()) {
            carried.setCount(total);
            state.pickup = new Pickup(satchel, carried, source.withAmount(total), total);

            setEntries(satchel, entries);
            recordTransfer(player, satchel, carried.getItem(), 0, total - source.amount());
        }
    }

    public static void swap(Player player, ItemStack satchel, UUID id, int button, float x, float y) {
        if (!Inventory.isHotbarSlot(button) && button != Inventory.SLOT_OFFHAND)
            return;

        var inventory = player.getInventory();
        var other = inventory.getItem(button);

        if (other == satchel || other.getCount() > other.getMaxStackSize())
            return;

        var entries = new ArrayList<>(getEntries(satchel));
        var index = indexOf(entries, id);

        if (index < 0)
            return;

        var entry = entries.get(index);
        var count = Math.min(entry.amount(), entry.stack().getMaxStackSize());

        if (ItemStack.isSameItemSameComponents(entry.stack(), other)) {
            if (count == other.getCount())
                return;

            entries.set(index, entry.withAmount(entry.amount() - count + other.getCount()));
        } else {
            shrinkEntry(entries, index, count);

            if (!other.isEmpty()) {
                var position = count == entry.amount() ? entry.position() : storagePosition(player, satchel, x, y, 0D);

                entries.add(Entry.create(other, position, other.getCount()));

                if (!canStoreEntries(player, entries))
                    return;
            }
        }

        inventory.setItem(button, entry.stack().copyWithCount(count));

        setEntries(satchel, entries);
        recordTransfer(player, satchel, entry.stack().getItem(), 0, count);

        if (!other.isEmpty())
            recordTransfer(player, satchel, other.getItem(), other.getCount(), 0);
    }

    public static void take(Player player, ItemStack satchel, UUID id, Action action) {
        var contents = getEntries(satchel);
        var index = indexOf(contents, id);

        if (index < 0)
            return;

        var entry = contents.get(index);

        if (action == Action.CLONE) {
            if (player.hasInfiniteMaterials())
                player.containerMenu.setCarried(entry.stack().copyWithCount(entry.stack().getMaxStackSize()));

            return;
        }

        var entries = new ArrayList<>(contents);

        if (action == Action.QUICK_MOVE) {
            withdrawToInventory(player, satchel, entries, index, 0);

            return;
        }

        var count = action == Action.PICKUP_ONE || action == Action.THROW_ONE ? 1 : Math.min(entry.amount(), entry.stack().getMaxStackSize());
        var stack = entry.stack().copyWithCount(count);

        if (action == Action.THROW_ONE || action == Action.THROW_STACK) {
            if (player.drop(stack, true) != null)
                finishWithdrawal(player, satchel, entries, index, count);

            return;
        }

        player.containerMenu.setCarried(stack);

        getState(player).pickup = new Pickup(satchel, stack, entry, count);

        finishWithdrawal(player, satchel, entries, index, count);
    }

    private static void withdrawToInventory(Player player, ItemStack satchel, List<Entry> entries, int index, int amount) {
        var entry = entries.get(index);
        var inventory = player.getInventory();
        var limit = entry.stack().getMaxStackSize();
        var wanted = amount < 0 ? entry.amount() : Math.min(entry.amount(), amount == 0 ? limit : amount);
        var withdrawn = 0;

        while (withdrawn < wanted) {
            var slot = inventory.getSlotWithRemainingSpace(entry.stack());

            if (slot < 0)
                slot = inventory.getFreeSlot();

            if (slot < 0)
                break;

            var previousCount = inventory.getItem(slot).getCount();

            inventory.add(slot, entry.stack().copyWithCount(Math.min(wanted - withdrawn, limit)));

            var moved = inventory.getItem(slot).getCount() - previousCount;

            if (moved <= 0)
                break;

            withdrawn += moved;
        }

        if (withdrawn <= 0) {
            if (player instanceof ServerPlayer serverPlayer)
                NetworkHandler.sendToClient(new S2CAstralSatchelInventoryFull(entry.id()), serverPlayer);

            return;
        }

        finishWithdrawal(player, satchel, entries, index, withdrawn);
    }

    private static void shrinkEntry(List<Entry> entries, int index, int count) {
        var entry = entries.get(index);

        if (count >= entry.amount())
            entries.remove(index);
        else
            entries.set(index, entry.withAmount(entry.amount() - count));
    }

    private static void finishWithdrawal(Player player, ItemStack satchel, List<Entry> entries, int index, int withdrawn) {
        var item = entries.get(index).stack().getItem();

        shrinkEntry(entries, index, withdrawn);
        setEntries(satchel, entries);
        recordTransfer(player, satchel, item, 0, withdrawn);
    }

    private static void setWithdrawals(ItemStack satchel, Map<Item, Withdrawal> withdrawals) {
        if (withdrawals.isEmpty())
            satchel.remove(RelicsDataComponents.ASTRAL_SATCHEL_WITHDRAWALS);
        else
            satchel.set(RelicsDataComponents.ASTRAL_SATCHEL_WITHDRAWALS, withdrawals);
    }

    private static long updateWithdrawals(ItemStack satchel, Item item, int stored, int withdrawn, long openedAt) {
        var withdrawals = satchel.getOrDefault(RelicsDataComponents.ASTRAL_SATCHEL_WITHDRAWALS, Map.<Item, Withdrawal>of());
        var previous = withdrawals.get(item);

        if (previous == null && withdrawn <= 0)
            return stored;

        var amount = previous != null && previous.expiresAt > openedAt ? previous.amount : 0L;
        var balance = Math.max(0L, amount + withdrawn);
        var updated = new HashMap<>(withdrawals);

        if (balance > stored)
            updated.put(item, new Withdrawal(balance - stored, withdrawn > 0 ? openedAt + RETURN_TIME : previous.expiresAt));
        else
            updated.remove(item);

        setWithdrawals(satchel, updated);

        return Math.max(0L, stored - balance);
    }

    private static void recordTransfer(Player player, ItemStack satchel, Item item, int stored, int withdrawn) {
        var relic = (AstralSatchelItem) satchel.getItem();
        var ability = relic.getAbility(player, satchel);

        if (ability.canPlayerUse(player)) {
            var stats = ability.getStatisticData();
            var added = updateWithdrawals(satchel, item, stored, withdrawn, getState(player).openedAt);

            if (stored > 0)
                stats.getMetricData("stored_items").addValue(stored);

            if (withdrawn != 0)
                stats.getMetricData("withdrawn_items").addValue(withdrawn);

            if (added > 0)
                relic.getRelicData(player, satchel).getLevelingData().addExperience("subspace", "storing", added * 0.1D);
        }

        if (withdrawn > 0)
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 0.8F);
    }

    public static List<Vec3> trajectory(Vec3 origin, Vec3 heading, double limit) {
        return trajectory(origin, heading, limit, 7D, PUSH_BOUNCES);
    }

    public static List<Vec3> trajectory(Vec3 origin, Vec3 heading, double limit, double distance, int bounces) {
        var points = new ArrayList<Vec3>();
        var position = origin;
        var direction = heading.normalize();
        var remaining = distance;

        points.add(position);

        for (var bounce = 0; bounce <= bounces && remaining > 0.05D; bounce++) {
            var along = position.dot(direction);
            var exit = -along + Math.sqrt(Math.max(along * along - (position.lengthSqr() - limit * limit), 0D));

            if (exit >= remaining) {
                points.add(position.add(direction.scale(remaining)));

                break;
            }

            position = position.add(direction.scale(exit));

            points.add(position);

            var normal = position.normalize();

            direction = direction.subtract(normal.scale(2D * direction.dot(normal)));
            remaining = (remaining - exit) * 0.6D;
        }

        return points;
    }

    public static void push(Player player, UUID id, Vec3 direction) {
        var satchel = find(player);
        var lengthSqr = direction.lengthSqr();

        if (!isActive(player) || !(satchel.getItem() instanceof AstralSatchelItem relic) || !Double.isFinite(lengthSqr) || lengthSqr < 1.0E-6D)
            return;

        var entries = new ArrayList<>(getEntries(satchel));
        var index = indexOf(entries, id);

        if (index < 0 || !isReachable(player, entries.get(index)))
            return;

        var entry = entries.get(index);
        var radius = relic.getRadius(player, satchel);
        var path = trajectory(clamp(getState(player).positionOf(entry), radius), direction, radius - 1D);

        if (path.getLast().distanceToSqr(path.getFirst()) < 0.01D)
            return;

        entries.set(index, entry.withPosition(path.getLast()));

        setEntries(satchel, entries);

        sendMotion(player, id, path, false);
    }

    public record MergePair(UUID first, UUID second) {
    }

    public static class Flight {
        protected static final float SLIDE_SHARPNESS = 6F;

        public final List<Vec3> path;
        public final long born = System.nanoTime();
        protected final boolean thrown;
        protected final double length;

        public Flight(List<Vec3> path, boolean thrown) {
            this.path = path;
            this.thrown = thrown;

            var length = 0D;

            for (var i = 1; i < path.size(); i++)
                length += path.get(i - 1).distanceTo(path.get(i));

            this.length = length;
        }

        public float progress() {
            return Mth.clamp((System.nanoTime() - born) / 1.0E9F / (thrown ? 0.9F : 1.25F), 0F, 1F);
        }

        public double fraction() {
            var progress = progress();

            if (thrown) {
                var remaining = 1D - progress;

                return 1D - remaining * remaining * remaining;
            }

            return (1D - Math.exp(-progress * SLIDE_SHARPNESS) * (1D + progress * SLIDE_SHARPNESS)) / (1D - Math.exp(-SLIDE_SHARPNESS) * (1D + SLIDE_SHARPNESS));
        }

        public Vec3 position(double fraction) {
            var remaining = length * fraction;

            for (var i = 1; i < path.size(); i++) {
                var from = path.get(i - 1);
                var to = path.get(i);
                var segment = from.distanceTo(to);

                if (segment > 0D && remaining <= segment) {
                    var t = remaining / segment;
                    var point = from.lerp(to, t);

                    if (thrown && i == 1)
                        point = point.add(0D, Math.min(segment, 4D) * 0.45D * t * (1D - t), 0D);

                    return point;
                }

                remaining -= segment;
            }

            return path.getLast();
        }
    }

    public record WindowScale(float width, float height) {
        private static final int BASE_COLUMNS = 11;
        private static final int BASE_ROWS = 6;

        public static final Codec<WindowScale> CODEC = Codec.withAlternative(RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("width").forGetter(WindowScale::width),
                Codec.FLOAT.fieldOf("height").forGetter(WindowScale::height)
        ).apply(instance, WindowScale::new)), Codec.FLOAT, scale -> new WindowScale(scale, scale)).xmap(
                scale -> new WindowScale(scale.width * BASE_COLUMNS, scale.height * BASE_ROWS),
                size -> new WindowScale(size.width / BASE_COLUMNS, size.height / BASE_ROWS)
        );

        public static WindowScale fit(float width, float height, int area) {
            width = Mth.clamp(width, 1F, area);

            return new WindowScale(width, Mth.clamp(height, 1F, area / width));
        }
    }

    public record Withdrawal(long amount, long expiresAt) {
        public static final Codec<Withdrawal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("amount").forGetter(Withdrawal::amount),
                Codec.LONG.fieldOf("expires_at").forGetter(Withdrawal::expiresAt)
        ).apply(instance, Withdrawal::new));
    }

    private record Pickup(ItemStack satchel, ItemStack carried, Entry entry, int amount) {
        boolean isWhole() {
            return amount == entry.amount() && amount == carried.getCount();
        }
    }

    public static class State {
        private final Map<UUID, Flight> flights = new HashMap<>();

        private Pickup pickup;
        private int openSlot = -1;
        private long openedAt;
        private boolean active;
        private Vec3 camera = Vec3.ZERO;
        private Vec3 lastCamera;
        private UUID aimed;
        private int slot = -1;

        private Vec3 positionOf(Entry entry) {
            var flight = flights.get(entry.id());

            return flight == null ? entry.position() : flight.position(flight.fraction());
        }
    }

    public record Entry(UUID id, ItemStack stack, Vec3 position, int amount) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Entry::id),
                ItemStack.CODEC.fieldOf("stack").forGetter(Entry::stack),
                Vec3.CODEC.fieldOf("position").forGetter(Entry::position),
                Codec.intRange(1, MAX_AMOUNT).fieldOf("amount").forGetter(Entry::amount)
        ).apply(instance, Entry::new));

        public Entry {
            stack = stack.copyWithCount(1);
        }

        public static Entry create(ItemStack stack, Vec3 position, int amount) {
            return new Entry(UUID.randomUUID(), stack, position, amount);
        }

        public Entry withPosition(Vec3 position) {
            return new Entry(id, stack, position, amount);
        }

        public Entry withAmount(int amount) {
            return new Entry(id, stack, position, amount);
        }

        public int distributionCount(Slot slot, int slots, boolean single) {
            if (!slot.mayPlace(stack) || slot.hasItem() && !ItemStack.isSameItemSameComponents(slot.getItem(), stack))
                return 0;

            return Math.min(single ? 1 : amount / slots, slot.getMaxStackSize(stack) - slot.getItem().getCount());
        }
    }

    @EventBusSubscriber(modid = Relics.MODID)
    public static class CommonEvents {
        @SubscribeEvent
        public static void onSwapHands(LivingSwapItemsEvent.Hands event) {
            if (!(event.getEntity() instanceof ServerPlayer player))
                return;

            if (isLocked(player, player.getInventory().selected) || isLocked(player, Inventory.SLOT_OFFHAND))
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onSlotClick(ContainerSlotClickEvent event) {
            var player = event.getEntity();

            if (isLocked(player, event.getSlot()) || event.getType() == ClickType.SWAP && isLocked(player, event.getButton()))
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
            if (isActive(event.getEntity()))
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
            if (isActive(event.getEntity()))
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
            if (isActive(event.getEntity()))
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
            if (isActive(event.getEntity()))
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onAttackEntity(AttackEntityEvent event) {
            if (isActive(event.getEntity()))
                event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onPlayerTick(PlayerTickEvent.Post event) {
            var player = event.getEntity();
            var state = getState(player);
            var pickup = state.pickup;

            if (pickup != null) {
                if (pickup.carried != player.containerMenu.getCarried())
                    state.pickup = null;
                else if (pickup.carried.getCount() < pickup.amount)
                    state.pickup = new Pickup(pickup.satchel, pickup.carried, pickup.entry, pickup.carried.getCount());
            }

            if (!(player instanceof ServerPlayer) || !state.active)
                return;

            var flying = !state.flights.isEmpty();

            if (!flying && player.tickCount % 2 != 0)
                return;

            var satchel = find(player);

            if (!(satchel.getItem() instanceof AstralSatchelItem relic)) {
                setActive(player, false);

                return;
            }

            if (player.tickCount % 20 == 0) {
                relic.getAbility(player, satchel).getStatisticData().getMetricData("subspace_duration").addValue(1);

                if (state.camera.distanceToSqr(state.lastCamera) >= Mth.square(LivingEntity.MIN_MOVEMENT_DISTANCE))
                    relic.getRelicData(player, satchel).getLevelingData().addExperience("subspace", "movement", 1);

                state.lastCamera = state.camera;
            }

            if (flying)
                tickFlights(player, satchel);
        }

        @SubscribeEvent
        public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            setActive(event.getEntity(), false);
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onPlayerDeath(LivingDeathEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer player) || !isActive(player))
                return;

            var satchel = find(player);

            setActive(player, false);

            if (!(satchel.getItem() instanceof AstralSatchelItem relic) || !relic.isRankModifierEnabled(player, satchel, "emergency_exit") || getCooldown(satchel) > 0)
                return;

            event.setCanceled(true);
            player.setHealth(1F);

            player.deathTime = 0;

            var ability = relic.getAbility(player, satchel);
            var cooldown = Math.max(1, (int) Math.round(ability.getStatData("cooldown").getValue() * 20D));
            var duration = Math.max(1, (int) Math.round(ability.getStatData("immortality_duration").getValue() * 20D));

            ability.getStatisticData().getMetricData("prevented_deaths").addValue(1);

            satchel.set(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN, cooldown);
            satchel.set(RelicsDataComponents.ASTRAL_SATCHEL_COOLDOWN_DURATION, cooldown);

            player.addEffect(new MobEffectInstance(RelicsMobEffects.IMMORTALITY, duration, 0, false, false, true));

            NetworkHandler.sendToClient(new S2CCloseAstralSatchel(true), player);
        }

        @SubscribeEvent
        public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
            setActive(event.getEntity(), false);
        }

        @SubscribeEvent
        public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
            setActive(event.getEntity(), false);
        }

        @SubscribeEvent
        public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
            setActive(event.getEntity(), false);
        }
    }

    @EventBusSubscriber(modid = Relics.MODID, value = Dist.CLIENT)
    public static class ClientEvents {
        @SubscribeEvent
        public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
            var player = event.getEntity();

            if (!event.getLevel().isClientSide() || AstralSpace.isEngaged() || !canUse(player, event.getItemStack()))
                return;

            AstralSpace.enter(getSlot(player, event.getHand()));
        }
    }
}
