package it.hurts.sskirillss.relics.api.relics.data;

import it.hurts.sskirillss.relics.api.relic_containers.RelicContainer;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.api.relics.synergies.SynergyComponent;
import it.hurts.sskirillss.relics.api.relics.synergies.SynergyTemplate;
import it.hurts.sskirillss.relics.api.relics.synergies.conditions.AbilityConditionTemplate;
import it.hurts.sskirillss.relics.api.relics.synergies.conditions.RelicConditionTemplate;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;

public class SynergyData {
    private final AbilitiesData abilitiesData;
    private final String synergy;

    public SynergyData(AbilitiesData abilitiesData, String synergy) {
        this.abilitiesData = abilitiesData;
        this.synergy = synergy;
    }

    public AbilitiesData getAbilitiesData() {
        return this.abilitiesData;
    }

    public String getId() {
        return this.synergy;
    }

    public SynergyTemplate getTemplate() {
        return this.getAbilitiesData().getTemplate().getSynergies().get(this.getId());
    }

    public SynergyStatData getStatData(String stat) {
        return new SynergyStatData(this, stat);
    }

    public SynergyTargetingData getTargetingData() {
        return new SynergyTargetingData(this);
    }

    public double getProgress() {
        var kit = this.getPairing().kit(this.abilitiesData.getRelicData().getStack());

        return kit == null ? 0D : kit.progress();
    }

    public Pairing getPairing() {
        return this.getPairing(stack -> true);
    }

    public Pairing getPairing(Predicate<ItemStack> activeSource) {
        return this.getPairing(activeSource, null);
    }

    private Pairing getPairing(Predicate<ItemStack> activeSource, @Nullable ItemStack sourceToEnable) {
        var template = this.getTemplate();
        var data = this.abilitiesData.getRelicData();
        var entity = data.getEntity();

        if (template == null || entity == null)
            return new Pairing(List.of());

        var source = (IRelicItem) data.getStack().getItem();
        var requirements = new LinkedHashMap<IRelicItem, List<RelicConditionTemplate>>();

        requirements.put(source, new ArrayList<>());

        for (var condition : template.getRelicConditions())
            requirements.computeIfAbsent(condition.getRelic().get(), item -> new ArrayList<>()).add(condition);

        if (requirements.containsKey(null))
            return new Pairing(List.of());

        var groups = new ArrayList<List<Candidate>>();
        var totalAbilities = 0;

        for (var entry : requirements.entrySet()) {
            var relic = entry.getKey();
            var conditions = entry.getValue();
            var abilityConditions = conditions.stream().flatMap(condition -> condition.getAbilityConditions().stream()).toList();
            var containers = conditions.isEmpty() ? data.getActiveContainers()
                    : conditions.stream().flatMap(condition -> condition.getRelicContainers().stream()).distinct().toList();
            var located = RelicContainer.locate(entity, containers, stack -> stack.is(relic.getItem())).stream()
                    .filter(location -> conditions.stream().noneMatch(condition -> Collections.disjoint(location.containers(), condition.getRelicContainers())))
                    .toList();
            var candidates = new ArrayList<Candidate>();

            totalAbilities += abilityConditions.size();

            for (var location : located) {
                var stack = location.stack();
                var candidate = relic.getRelicData(entity, stack);

                if (conditions.stream().anyMatch(condition -> !this.meetsConditions(candidate, condition)))
                    continue;

                var abilities = candidate.getAbilitiesData();

                if (abilityConditions.stream().anyMatch(condition -> {
                    var ability = abilities.getAbilityData(condition.getId());

                    return !ability.isAvailable() || ability.getMode().equals("disabled");
                }))
                    continue;

                if (relic == source) {
                    var synergy = abilities.getSynergyData(this.getId());

                    if (synergy == null || (stack != sourceToEnable && (!synergy.isEnabled() || synergy.getMode().equals("disabled")))
                            || !activeSource.test(stack))
                        continue;
                }

                var progress = abilityConditions.stream().mapToDouble(condition ->
                        this.calculateAbilityProgress(abilities.getAbilityData(condition.getId()), condition)).sum();

                candidates.add(new Candidate(candidate, progress));
            }

            candidates.sort(Comparator.comparingDouble(Candidate::progress).reversed());

            groups.add(candidates);
        }

        var sources = groups.getFirst();
        var kitCount = groups.stream().mapToInt(List::size).min().orElseThrow();
        var kits = new ArrayList<Kit>();

        for (var i = 0; i < kitCount; i++) {
            var progress = 0D;

            for (var group : groups)
                progress += group.get(i).progress();

            var synergy = sources.get(i).relic().getAbilitiesData().getSynergyData(this.getId());

            kits.add(new Kit(synergy, totalAbilities == 0 ? 0D : Math.clamp(progress / totalAbilities, 0D, 1D)));
        }

        return new Pairing(kits);
    }

    private record Candidate(RelicData relic, double progress) {
    }

    public record Kit(SynergyData synergy, double progress) {
        public ItemStack stack() {
            return synergy.getAbilitiesData().getRelicData().getStack();
        }
    }

    public record Pairing(List<Kit> kits) {
        @Nullable
        public Kit kit(ItemStack stack) {
            return kits.stream().filter(kit -> kit.stack() == stack).findFirst().orElse(null);
        }
    }

    public boolean canBeUpgraded() {
        var template = getTemplate();

        return template != null && !template.getStats().isEmpty();
    }

    public SynergyComponent getComponent() {
        var template = getTemplate();

        if (template == null)
            return null;

        var abilitiesComponent = this.getAbilitiesData().getComponent();
        var synergyComponent = abilitiesComponent.getSynergies().get(this.getId());

        if (synergyComponent != null)
            return synergyComponent;

        synergyComponent = SynergyComponent.EMPTY;

        this.getAbilitiesData().setComponent(abilitiesComponent.toBuilder()
                .synergy(this.getId(), synergyComponent)
                .build());

        return synergyComponent;
    }

    public void setComponent(SynergyComponent component) {
        this.getAbilitiesData().setComponent(this.getAbilitiesData().getComponent().toBuilder()
                .synergy(this.getId(), component)
                .build());
    }

    public String getMode() {
        var template = getTemplate();

        if (template == null)
            return "";

        var modes = template.getModes();

        if (modes.isEmpty())
            return "";

        var mode = getComponent().getMode();

        return mode.isEmpty() ? modes.getFirst() : mode;
    }

    public void setMode(String mode) {
        setComponent(getComponent().toBuilder()
                .mode(mode)
                .build());
    }

    public SynergyRankModifierData getRankModifierData(String rankModifier) {
        return new SynergyRankModifierData(this, rankModifier);
    }

    public boolean isEnabled() {
        return true;
    }

    @Nullable
    public Kit getUnlockingKit() {
        var stack = this.abilitiesData.getRelicData().getStack();

        return this.getPairing(candidate -> true, stack).kit(stack);
    }

    public boolean isUnlocked() {
        var template = this.getTemplate();

        if (template == null)
            return false;

        return template.getRelicConditions().isEmpty() || this.getUnlockingKit() != null;
    }

    private boolean meetsConditions(RelicData relicData, RelicConditionTemplate condition) {
        var levelingData = relicData.getLevelingData();

        if (levelingData.getLevel() < condition.getLevel())
            return false;

        if (levelingData.getRank() < condition.getRank())
            return false;

        if (condition.getQuality() > 0 && relicData.calculateQuality() < condition.getQuality())
            return false;

        return (condition.getProgress() <= 0D || relicData.calculateProgress() >= condition.getProgress())
                && areAbilityConditionsSatisfied(relicData, condition.getAbilityConditions());
    }

    private boolean areAbilityConditionsSatisfied(RelicData relicData, List<AbilityConditionTemplate> conditions) {
        var abilitiesData = relicData.getAbilitiesData();

        for (var abilityCondition : conditions) {
            var abilityData = abilitiesData.getAbilityData(abilityCondition.getId());

            if (abilityData == null || !abilityData.isUnlocked())
                return false;

            if (abilityCondition.getProgress() > 0D && abilityData.getOverallProgress() < abilityCondition.getProgress())
                return false;

            if (abilityCondition.getQuality() > 0 && abilityData.calculateQuality() < abilityCondition.getQuality())
                return false;
        }

        return true;
    }

    private double calculateAbilityProgress(AbilityData abilityData, AbilityConditionTemplate condition) {
        var minimum = condition.getProgress();
        var progress = abilityData.getOverallProgress();

        if (minimum >= 1D)
            return progress >= minimum ? 1D : 0D;

        return Math.clamp((progress - minimum) / (1D - minimum), 0D, 1D);
    }

}
