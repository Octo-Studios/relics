package it.hurts.sskirillss.relics.client.astral;

import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.items.AstralSatchelItem.MergePair;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SMergeAstralSatchelItems;
import it.unimi.dsi.fastutil.objects.Object2IntOpenCustomHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class AstralMotion {
    private static final float BIRTH_DURATION = 0.24F;
    private static final float FLY_DURATION = 0.48F;
    private static final float PULSE_DURATION = 0.28F;
    private static final float DEPOSIT_DURATION = 0.4F;
    public static final float CHANGE_DURATION = 0.85F;
    public static final float TICK_DELTA = 0.05F;
    public static final double ATTRACT_MIN_SPEED = 0.7D;
    public static final double ATTRACT_MAX_SPEED = 7D;
    public static final double ATTRACT_CONTACT = 0.35D;
    public static final double OFFSET_DECAY = 2.5D;
    public static final long MERGE_TIMEOUT = 1_500_000_000L;

    private static final Minecraft MC = Minecraft.getInstance();
    private static final Map<UUID, Long> BIRTHS = new HashMap<>();
    private static final Map<UUID, Slide> SLIDES = new HashMap<>();
    private static final Map<UUID, Vec3> OFFSETS = new HashMap<>();
    private static final Map<UUID, Vec3> PREVIOUS_OFFSETS = new HashMap<>();
    private static final Map<UUID, Change> CHANGES = new HashMap<>();
    private static final List<Deposit> DEPOSITS = new ArrayList<>();
    private static final List<Flyer> FLYERS = new ArrayList<>();

    private static final List<MergePair> ATTRACTIONS = new ArrayList<>();
    private static final Set<UUID> ATTRACTED = new HashSet<>();
    private static final Map<UUID, PendingMerge> PENDING = new HashMap<>();
    private static List<AstralSatchelItem.Entry> lastEntries = List.of();
    private static Map<UUID, AstralSatchelItem.Entry> entriesById = Map.of();
    private static boolean infiniteStacks;

    public record Change(long born, long updated, int amount, Vec3 position, float initialPulse) {
        private Change(long now, int amount, Vec3 position) {
            this(now, now, amount, position, 0F);
        }

        public float age() {
            return (System.nanoTime() - born) / 1.0E9F;
        }

        public float opacity() {
            return 1F - (System.nanoTime() - updated) / 1.0E9F / CHANGE_DURATION;
        }

        private float pulse(long now) {
            var progress = Mth.clamp((now - updated) / 1.0E9F / PULSE_DURATION, 0F, 1F);

            return initialPulse * Mth.square(1F - progress) + (amount > 0 ? 0.08F : -0.06F) * Mth.sin(Mth.PI * progress);
        }
    }

    public record Deposit(UUID id, long born, int amount, Vec3 source, Vec3 position) {
        public float progress() {
            return Math.min(1F, (System.nanoTime() - born) / 1.0E9F / DEPOSIT_DURATION);
        }
    }

    public record Flyer(ItemStack stack, Vec3 start, long born) {
    }

    private record PendingMerge(MergePair pair, long born) {
    }

    private static class Slide extends AstralSatchelItem.Flight {
        private int nextBounce = 1;

        private Slide(List<Vec3> path, boolean thrown) {
            super(path, thrown);
        }

        private float energy() {
            var progress = progress();

            if (thrown)
                return (1F - progress) * (1F - progress);

            var scaled = progress * SLIDE_SHARPNESS;

            return Math.min(1F, scaled * (float) Math.exp(1D - scaled));
        }

        private void tick() {
            var fraction = fraction();
            var remaining = length * fraction;

            for (var i = 1; i < path.size() - 1; i++) {
                remaining -= path.get(i - 1).distanceTo(path.get(i));

                if (remaining < 0D)
                    break;

                if (i == nextBounce) {
                    AstralFX.flash(path.get(i));
                    nextBounce++;
                }
            }

            if (fraction < 1D)
                AstralFX.trail(position(fraction));
        }
    }

    public static void begin(List<AstralSatchelItem.Entry> entries) {
        reset();

        for (var entry : entries)
            BIRTHS.put(entry.id(), -1L);

        refreshEntries(entries, System.nanoTime());
    }

    public static void reset() {
        BIRTHS.clear();
        SLIDES.clear();
        OFFSETS.clear();
        PREVIOUS_OFFSETS.clear();
        CHANGES.clear();
        DEPOSITS.clear();
        FLYERS.clear();

        ATTRACTIONS.clear();
        ATTRACTED.clear();
        PENDING.clear();

        lastEntries = List.of();
        entriesById = Map.of();
        infiniteStacks = false;
    }

    public static void onMotion(UUID id, List<Vec3> path, boolean thrown) {
        if (!AstralSpace.isEngaged() || path.isEmpty())
            return;

        var points = new ArrayList<>(path);

        if (!thrown) {
            var offset = OFFSETS.remove(id);
            var existing = SLIDES.get(id);

            PREVIOUS_OFFSETS.remove(id);

            if (existing != null)
                points.set(0, existing.position(existing.fraction()));
            else if (offset != null)
                points.set(0, path.getFirst().add(offset));
        }

        SLIDES.put(id, new Slide(points, thrown));
    }

    public static void tick(List<AstralSatchelItem.Entry> entries) {
        var now = System.nanoTime();

        PREVIOUS_OFFSETS.clear();
        PREVIOUS_OFFSETS.putAll(OFFSETS);

        refreshEntries(entries, now);

        PENDING.values().removeIf(merge -> now - merge.born() > MERGE_TIMEOUT);
        SLIDES.values().forEach(Slide::tick);

        if (SLIDES.values().removeIf(slide -> slide.progress() >= 1F))
            findAttractions(entries, infiniteStacks);

        CHANGES.values().removeIf(change -> change.opacity() <= 0F);
        DEPOSITS.removeIf(deposit -> {
            var change = CHANGES.get(deposit.id());

            if (!entriesById.containsKey(deposit.id()) || change != null && change.amount() < 0 && change.born() >= deposit.born())
                return true;

            if (deposit.progress() < 1F)
                return false;

            if (change != null && change.amount() > 0)
                CHANGES.put(deposit.id(), new Change(change.born(), now, change.amount() + deposit.amount(), change.position(), change.pulse(now)));
            else
                CHANGES.put(deposit.id(), new Change(now, deposit.amount(), deposit.position()));

            return true;
        });

        FLYERS.removeIf(flyer -> (now - flyer.born()) / 1.0E9F > FLY_DURATION);

        var ready = attract(now, AstralSpace.isActive());

        if (!ready.isEmpty())
            NetworkHandler.sendToServer(new C2SMergeAstralSatchelItems(ready));
    }

    private static void refreshEntries(List<AstralSatchelItem.Entry> entries, long now) {
        var changed = !sameEntries(entries, lastEntries);
        lastEntries = entries;

        if (changed)
            updateEntries(entries, now);

        var unlimited = entries.size() >= 2 && AstralSatchelItem.hasInfiniteStacks(MC.player, AstralSatchelItem.find(MC.player));

        if (changed || unlimited != infiniteStacks) {
            infiniteStacks = unlimited;

            findAttractions(entries, unlimited);
        }
    }

    private static boolean sameEntries(List<AstralSatchelItem.Entry> entries, List<AstralSatchelItem.Entry> oldEntries) {
        if (entries == oldEntries)
            return true;

        if (entries.size() != oldEntries.size())
            return false;

        for (var i = 0; i < entries.size(); i++) {
            var a = entries.get(i);
            var b = oldEntries.get(i);

            if (!a.id().equals(b.id()) || a.amount() != b.amount() || !a.position().equals(b.position()) || !ItemStack.isSameItemSameComponents(a.stack(), b.stack()))
                return false;
        }

        return true;
    }

    private static void updateEntries(List<AstralSatchelItem.Entry> entries, long now) {
        var current = new HashMap<UUID, AstralSatchelItem.Entry>();

        for (var entry : entries)
            current.put(entry.id(), entry);

        for (var old : entriesById.values()) {
            if (current.containsKey(old.id()))
                continue;

            var pending = PENDING.get(old.id());

            if (pending != null && pending.pair().second().equals(old.id()) && current.containsKey(pending.pair().first())
                    && current.get(pending.pair().first()).amount() > entriesById.get(pending.pair().first()).amount())
                continue;

            var position = getPosition(old, 1F);

            FLYERS.add(new Flyer(old.stack(), position, now));
            CHANGES.put(old.id(), new Change(now, -old.amount(), position));
            SLIDES.remove(old.id());
        }

        for (var entry : entries) {
            var old = entriesById.get(entry.id());
            var slide = SLIDES.get(entry.id());

            if (old == null) {
                BIRTHS.putIfAbsent(entry.id(), slide == null ? now : slide.born);

                if (slide != null && !slide.path.getLast().equals(entry.position()))
                    SLIDES.remove(entry.id());

                continue;
            }

            if (!old.position().equals(entry.position()) && (slide == null || !slide.path.getLast().equals(entry.position()))) {
                var offset = getPosition(old, 1F).subtract(getSettled(entry.position()));

                SLIDES.remove(entry.id());
                OFFSETS.put(entry.id(), offset);
                PREVIOUS_OFFSETS.put(entry.id(), offset);
            }

            if (old.amount() == entry.amount())
                continue;

            var amount = entry.amount() - old.amount();
            var pending = PENDING.get(entry.id());
            var merged = pending != null && !current.containsKey(pending.pair().second());
            var position = getPosition(entry, 1F);

            if (amount > 0 && !merged) {
                DEPOSITS.add(new Deposit(entry.id(), now, amount, handPosition(1F), position));

                continue;
            }

            if (amount < 0)
                FLYERS.add(new Flyer(entry.stack(), position, now));
            else
                AstralFX.flash(position);

            CHANGES.put(entry.id(), new Change(now, amount, position));
        }

        PENDING.values().removeIf(merge -> !current.containsKey(merge.pair().first()) || !current.containsKey(merge.pair().second()));
        BIRTHS.keySet().retainAll(current.keySet());
        OFFSETS.keySet().retainAll(current.keySet());

        entriesById = current;
    }

    private static void findAttractions(List<AstralSatchelItem.Entry> entries, boolean unlimited) {
        ATTRACTIONS.clear();
        ATTRACTED.clear();

        var nextMatching = new int[entries.size()];
        var nextByStack = new Object2IntOpenCustomHashMap<ItemStack>(ItemStackLinkedSet.TYPE_AND_TAG);

        nextByStack.defaultReturnValue(-1);

        for (var i = entries.size() - 1; i >= 0; i--) {
            var entry = entries.get(i);

            nextMatching[i] = SLIDES.containsKey(entry.id()) ? -1 : nextByStack.put(entry.stack(), i);
        }

        pairEntries(entries, nextMatching, unlimited, AstralSatchelItem.MIN_ENTRY_GAP);
        pairEntries(entries, nextMatching, unlimited, AstralSatchelItem.MERGE_RANGE);
    }

    private static void pairEntries(List<AstralSatchelItem.Entry> entries, int[] nextMatching, boolean unlimited, double range) {
        for (var i = 0; i < entries.size(); i++) {
            var a = entries.get(i);

            if (nextMatching[i] < 0 || ATTRACTED.contains(a.id()))
                continue;

            var limit = AstralSatchelItem.getStackLimit(a.stack(), unlimited);

            if (a.amount() >= limit)
                continue;

            for (var j = nextMatching[i]; j >= 0; j = nextMatching[j]) {
                var b = entries.get(j);

                if ((long) a.amount() + b.amount() > limit || ATTRACTED.contains(b.id()) || a.position().distanceToSqr(b.position()) > Mth.square(range))
                    continue;

                ATTRACTIONS.add(new MergePair(a.id(), b.id()));
                ATTRACTED.add(a.id());
                ATTRACTED.add(b.id());
                break;
            }
        }
    }

    private static List<MergePair> attract(long now, boolean active) {
        if (ATTRACTIONS.isEmpty() && OFFSETS.isEmpty())
            return List.of();

        var ready = new ArrayList<MergePair>();

        for (var pair : ATTRACTIONS) {
            if (!isAttracting(pair))
                continue;

            var gap = getPosition(entriesById.get(pair.second()), 1F).subtract(getPosition(entriesById.get(pair.first()), 1F));
            var distance = gap.length();

            if (distance < ATTRACT_CONTACT) {
                if (active && ready.size() < C2SMergeAstralSatchelItems.MAX_PAIRS) {
                    var pending = new PendingMerge(pair, now);

                    PENDING.put(pair.first(), pending);
                    PENDING.put(pair.second(), pending);

                    ready.add(pair);
                }

                continue;
            }

            var closeness = Mth.clamp(1D - distance / AstralSatchelItem.MERGE_RANGE, 0D, 1D);
            var speed = Mth.lerp(closeness * closeness, ATTRACT_MIN_SPEED, ATTRACT_MAX_SPEED);
            var step = gap.scale(Math.min(speed * TICK_DELTA, distance) / distance * 0.5D);

            OFFSETS.merge(pair.first(), step, Vec3::add);
            OFFSETS.merge(pair.second(), step.reverse(), Vec3::add);
        }

        var decay = Math.exp(-OFFSET_DECAY * TICK_DELTA);

        OFFSETS.replaceAll((id, offset) -> ATTRACTED.contains(id) ? offset : offset.scale(decay));
        OFFSETS.entrySet().removeIf(entry -> !ATTRACTED.contains(entry.getKey()) && entry.getValue().lengthSqr() < 1.0E-4D);

        return ready;
    }

    public static List<AstralSatchelItem.Entry> getRenderEntries() {
        return lastEntries;
    }

    public static List<MergePair> getAttractions() {
        return ATTRACTIONS;
    }

    public static boolean isAttracting(MergePair pair) {
        return !PENDING.containsKey(pair.first()) && !PENDING.containsKey(pair.second())
                && !SLIDES.containsKey(pair.first()) && !SLIDES.containsKey(pair.second());
    }

    public static Collection<Change> getChanges() {
        return CHANGES.values();
    }

    public static List<Deposit> getDeposits() {
        return DEPOSITS;
    }

    public static float getBirth(AstralSatchelItem.Entry entry) {
        var born = BIRTHS.get(entry.id());

        if (born == null)
            return 0F;

        if (born < 0L)
            return 1F;

        var progress = Mth.clamp((System.nanoTime() - born) / 1.0E9F / BIRTH_DURATION, 0F, 1F);
        var remaining = 1F - progress;

        return 1F - remaining * remaining * remaining * remaining;
    }

    public static float getPulse(UUID id) {
        var change = CHANGES.get(id);

        return change == null ? 1F : 1F + change.pulse(System.nanoTime());
    }

    public static float getSlideEnergy(UUID id) {
        var slide = SLIDES.get(id);

        return slide == null ? 0F : slide.energy();
    }

    public static Vec3 getPosition(AstralSatchelItem.Entry entry, float partialTick) {
        return getPosition(entry, partialTick, 0F);
    }

    public static Vec3 getPosition(AstralSatchelItem.Entry entry, float partialTick, float hover) {
        var id = entry.id();
        var position = entry.position();
        var slide = SLIDES.get(id);
        var offset = OFFSETS.getOrDefault(id, Vec3.ZERO);
        var drift = getDrift(position).scale(1F - hover);

        if (slide == null) {
            position = AstralSatchelItem.clamp(position, AstralSpace.getRadius());
        } else {
            var fraction = slide.fraction();

            position = slide.position(fraction);
            drift = getDrift(slide.path.getFirst()).lerp(drift, fraction);
        }

        return position.add(drift).add(PREVIOUS_OFFSETS.getOrDefault(id, offset).lerp(offset, partialTick));
    }

    private static Vec3 getSettled(Vec3 position) {
        return AstralSatchelItem.clamp(position, AstralSpace.getRadius()).add(getDrift(position));
    }

    private static Vec3 getDrift(Vec3 position) {
        var phase = (float) (position.x * 12.9898D + position.y * 78.233D + position.z * 37.719D);
        var time = AstralSpace.getTime();

        return new Vec3(
                Mth.sin(time * 0.7F + phase) * 0.06D,
                Mth.sin(time * 0.9F + phase * 1.3F) * 0.08D,
                Mth.cos(time * 0.6F + phase * 0.7F) * 0.06D
        );
    }

    public static List<Flyer> getFlyers() {
        return FLYERS;
    }

    public static float getFlyerProgress(Flyer flyer) {
        var progress = Mth.clamp((System.nanoTime() - flyer.born()) / 1.0E9F / FLY_DURATION, 0F, 1F);

        return progress * progress * (3F - 2F * progress);
    }

    private static Vec3 handPosition(float partialTick) {
        var player = MC.player;
        var yaw = Math.toRadians(player.getYRot());
        var look = player.getViewVector(1F);
        var right = new Vec3(-Math.cos(yaw), 0D, -Math.sin(yaw));

        return AstralSpace.getCamera(partialTick).add(look.scale(0.7D)).add(right.scale(player.getMainArm() == HumanoidArm.RIGHT ? 0.26D : -0.26D))
                .add(look.cross(right).scale(0.55D));
    }

    public static Vec3 getFlyerPosition(Flyer flyer, float partialTick) {
        var t = getFlyerProgress(flyer);

        return flyer.start().lerp(handPosition(partialTick), t).add(0D, 1.6D * t * (1D - t), 0D);
    }
}
