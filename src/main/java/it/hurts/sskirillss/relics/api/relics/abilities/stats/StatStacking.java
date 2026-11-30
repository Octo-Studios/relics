package it.hurts.sskirillss.relics.api.relics.abilities.stats;

import it.hurts.sskirillss.relics.api.relic_containers.RelicContainer;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.misc.ThresholdValue;
import it.hurts.sskirillss.relics.api.relics.data.AbilityStatData;
import it.hurts.sskirillss.relics.init.RelicsRegistries;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.function.DoubleUnaryOperator;

public final class StatStacking<T> {
    private final AbilityStatStackingTemplate stacking;
    private final ThresholdValue threshold;
    private final DoubleUnaryOperator rounding;
    private final List<Entry<T>> entries;

    private StatStacking(AbilityStatStackingTemplate stacking, ThresholdValue threshold, DoubleUnaryOperator rounding, List<Entry<T>> entries) {
        this.stacking = stacking;
        this.threshold = threshold;
        this.rounding = rounding;
        this.entries = List.copyOf(entries);
    }

    public static <T> StatStacking<T> empty() {
        return new StatStacking<>(null, null, null, List.of());
    }

    public static StatStacking<RelicStacks.Entry> of(AbilityStatData stat) {
        var template = stat.getTemplate();

        if (template == null || !template.getStacking().getType().ranksCopiesByStat())
            return empty();

        var ability = stat.getAbilityData();
        var relic = ability.getAbilitiesData().getRelicData();

        if (template.getStacking().getGroup() != null)
            return fromGroup(relic.getEntity(), template);

        var copies = RelicStacks.forStat(relic.getEntity(), relic.getStack().getItem(), ability.getId(), stat.getId());
        return of(copies, stat.getId(), template);
    }

    private static StatStacking<RelicStacks.Entry> fromGroup(LivingEntity entity, AbilityStatTemplate requested) {
        var values = new ArrayList<Value<RelicStacks.Entry>>();
        var groupTemplate = requested;

        for (var located : RelicContainer.locate(entity, RelicsRegistries.RELIC_CONTAINER_REGISTRY, stack -> stack.getItem() instanceof IRelicItem)) {
            var stack = located.stack();
            var relic = (IRelicItem) stack.getItem();
            var abilities = relic.getRelicData(entity, stack).getAbilitiesData();

            for (var abilityTemplate : abilities.getTemplate().getAbilities().values()) {
                for (var candidate : abilityTemplate.getStats().values()) {
                    if (!requested.canStackWith(candidate))
                        continue;

                    var ability = abilities.getAbilityData(abilityTemplate.getId());
                    var stat = ability.getStatData(candidate.getId());

                    if (Collections.disjoint(located.containers(), stat.getActiveContainers()) || !candidate.getStacking().isAvailable(ability))
                        continue;

                    if (values.isEmpty())
                        groupTemplate = candidate;

                    var source = new RelicStacks.Entry(entity, stack, relic, ability, stat.getId());

                    values.add(new Value<>(source, stack, stat.getRawValue()));
                }
            }
        }

        return rank(values, groupTemplate.getStacking(), groupTemplate.getThresholdValue(), groupTemplate.getRounding(), groupTemplate.isLowerBetter());
    }

    public static StatStacking<RelicStacks.Entry> fromParticipants(RelicStacks copies, String id) {
        var participants = copies.filter(entry -> entry.ability().getStatData(id).getTemplate() != null);
        var template = participants.isEmpty() ? null : participants.getController().ability().getStatData(id).getTemplate();

        return of(participants, id, template);
    }

    private static StatStacking<RelicStacks.Entry> of(RelicStacks copies, String id, AbilityStatTemplate template) {
        if (template == null || !template.getStacking().getType().ranksCopiesByStat())
            return empty();

        var values = new ArrayList<Value<RelicStacks.Entry>>();
        var groupTemplate = template;

        for (var entry : copies) {
            var candidate = entry.ability().getStatData(id);
            var candidateTemplate = candidate.getTemplate();

            if (!template.canStackWith(candidateTemplate))
                continue;

            if (values.isEmpty())
                groupTemplate = candidateTemplate;

            values.add(new Value<>(entry, entry.stack(), candidate.getRawValue()));
        }

        return rank(values, groupTemplate.getStacking(), groupTemplate.getThresholdValue(), groupTemplate.getRounding(), groupTemplate.isLowerBetter());
    }

    public static <T> StatStacking<T> rank(List<Value<T>> values, AbilityStatStackingTemplate stacking, ThresholdValue threshold, DoubleUnaryOperator rounding, boolean lowerBetter) {
        var sorted = new ArrayList<>(values);
        var order = Comparator.comparingDouble(Value<T>::value);

        sorted.sort(lowerBetter ? order : order.reversed());

        var entries = new ArrayList<Entry<T>>();
        var counts = new HashMap<Item, Integer>();
        var runningSum = rounding != null && stacking.getType() == StatStackingType.ADDITIVE && stacking.getReducer() == null
                ? new DoubleSummaryStatistics() : null;
        var allocated = 0D;

        for (var value : sorted) {
            var position = stacking.getGroup() == null ? counts.merge(value.stack().getItem(), 1, Integer::sum) : entries.size() + 1;
            var efficiency = Math.scalb(1D, 1 - position);
            var contribution = weightedValue(value.value(), efficiency, stacking.getNeutralValue());

            if (runningSum != null) {
                runningSum.accept(contribution);
                var rounded = rounding.applyAsDouble(runningSum.getSum());
                contribution = rounded - allocated;
                allocated = rounded;
            } else if (rounding != null)
                contribution = rounding.applyAsDouble(contribution);

            entries.add(new Entry<>(value.source(), value.stack(), value.value(), efficiency, contribution));
        }
        return new StatStacking<>(stacking, threshold, rounding, entries);
    }

    private static double weightedValue(double value, double efficiency, double neutralValue) {
        return efficiency == 1D ? value : Mth.lerp(efficiency, neutralValue, value);
    }

    public List<Entry<T>> entries() {
        return entries;
    }

    public Optional<Entry<T>> entry(AbilityStatData stat) {
        var ability = stat.getAbilityData();
        var stack = ability.getAbilitiesData().getRelicData().getStack();

        return entries.stream().filter(entry -> entry.stack() == stack && entry.source() instanceof RelicStacks.Entry source
                && source.ability().getId().equals(ability.getId()) && (source.statId() == null || source.statId().equals(stat.getId()))).findFirst();
    }

    public OptionalDouble efficiency(ItemStack stack) {
        return entries.stream().filter(entry -> entry.stack() == stack).mapToDouble(Entry<T>::efficiency).findFirst();
    }

    public OptionalDouble contribution(ItemStack stack) {
        return entries.stream().filter(entry -> entry.stack() == stack).mapToDouble(Entry<T>::contribution).findFirst();
    }

    private OptionalDouble rawTotal() {
        if (entries.isEmpty())
            return OptionalDouble.empty();

        var values = entries.stream().mapToDouble(entry -> weightedValue(entry.value(), entry.efficiency(), stacking.getNeutralValue()));
        var reducer = stacking.getReducer();

        if (reducer != null)
            return values.reduce(reducer);

        return switch (stacking.getType()) {
            case ADDITIVE -> OptionalDouble.of(values.sum());
            case MULTIPLICATIVE -> {
                var neutralValue = stacking.getNeutralValue();

                yield values.reduce((a, b) -> a + (b - neutralValue) + (a - neutralValue) * (b - neutralValue));
            }
            case SEQUENTIAL -> values.reduce(StatStackingType::combineReductions);
            case BEST -> values.findFirst();
            default -> OptionalDouble.empty();
        };
    }

    public OptionalDouble total() {
        var rawTotal = rawTotal();

        return rawTotal.isPresent() ? OptionalDouble.of(resolveValue(rawTotal.getAsDouble())) : OptionalDouble.empty();
    }

    public double clampedTotal(double fallback) {
        var rawTotal = rawTotal();

        if (rawTotal.isEmpty())
            return fallback;

        return resolveValue(Math.clamp(rawTotal.getAsDouble(), threshold.getMinValue(), threshold.getMaxValue()));
    }

    private double resolveValue(double value) {
        return rounding == null ? value : rounding.applyAsDouble(value);
    }

    public record Value<T>(T source, ItemStack stack, double value) {
    }

    public record Entry<T>(T source, ItemStack stack, double value, double efficiency, double contribution) {
    }
}
