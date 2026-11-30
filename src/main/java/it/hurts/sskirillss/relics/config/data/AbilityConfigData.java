package it.hurts.sskirillss.relics.config.data;

import it.hurts.octostudios.octolib.module.config.annotation.Prop;
import it.hurts.sskirillss.relics.api.relics.IRelicItem;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AbilityConfigData {
    @Prop(comment = "Weight of this ability in the relic level cap")
    private int levelWeight;
    @Prop(comment = "Relic level at which the ability becomes unlocked")
    private int requiredLevel;
    @Prop(comment = "Base level contribution of this ability to the relic level cap")
    private int levelContribution;

    private Map<String, StatConfigData> stats = new LinkedHashMap<>();

    public AbilityTemplate toData(IRelicItem relic, String ability) {
        var template = relic.getDefaultAbilityTemplate(ability);

        var builder = template.toBuilder()
                .levelWeight(levelWeight)
                .requiredLevel(requiredLevel)
                .levelContribution(levelContribution);

        for (var id : template.getStats().keySet()) {
            var stat = stats.get(id);

            if (stat != null)
                builder.stat(stat.toData(relic, ability, id));
        }

        return builder.build();
    }
}
