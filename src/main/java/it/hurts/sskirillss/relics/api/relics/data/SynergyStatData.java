package it.hurts.sskirillss.relics.api.relics.data;

import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStacking;
import it.hurts.sskirillss.relics.api.relics.synergies.stats.SynergyStatTemplate;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

public class SynergyStatData {
    private final SynergyData synergyData;
    private final String stat;

    public SynergyStatData(SynergyData synergyData, String stat) {
        this.synergyData = synergyData;
        this.stat = stat;
    }

    public SynergyData getSynergyData() {
        return this.synergyData;
    }

    public String getId() {
        return this.stat;
    }

    public SynergyStatTemplate getTemplate() {
        var synergyTemplate = this.getSynergyData().getTemplate();

        return synergyTemplate == null ? null : synergyTemplate.getStats().get(this.getId());
    }

    public double getValue() {
        return this.getValue(synergyData.getPairing().kit(synergyData.getAbilitiesData().getRelicData().getStack()));
    }

    public double getValue(@Nullable SynergyData.Kit kit) {
        var template = this.getTemplate();

        return kit == null || template == null ? 0D : template.resolveValue(this.getValueForProgress(kit.progress()));
    }

    public StatStacking<SynergyData.Kit> getStacking(SynergyData.Pairing pairing) {
        var template = this.getTemplate();

        if (template == null || !template.getStacking().getType().ranksCopiesByStat())
            return StatStacking.empty();

        var rule = template.getStacking();
        var values = new ArrayList<StatStacking.Value<SynergyData.Kit>>();
        var groupTemplate = template;

        for (var kit : pairing.kits()) {
            var stat = kit.synergy().getStatData(this.getId());
            var candidate = stat.getTemplate();

            if (candidate == null || candidate.getStacking().getType() != rule.getType()
                    || candidate.getStacking().getNeutralValue() != rule.getNeutralValue()
                    || candidate.isLowerBetter() != template.isLowerBetter()
                    || (candidate.getRounding() == null) != (template.getRounding() == null))
                continue;

            if (values.isEmpty())
                groupTemplate = candidate;

            values.add(new StatStacking.Value<>(kit, kit.stack(), stat.getValueForProgress(kit.progress())));
        }

        return StatStacking.rank(values, groupTemplate.getStacking(), groupTemplate.getThresholdValue(), groupTemplate.getRounding(), groupTemplate.isLowerBetter());
    }

    public double getValueForProgress(double progress) {
        var template = getTemplate();

        if (template == null)
            return 0D;

        var threshold = template.getThresholdValue();
        var min = threshold.getMinValue();
        var max = threshold.getMaxValue();

        if (min == max)
            return min;

        var clamped = Math.clamp(progress, 0D, 1D);

        return min + (max - min) * clamped;
    }
}
