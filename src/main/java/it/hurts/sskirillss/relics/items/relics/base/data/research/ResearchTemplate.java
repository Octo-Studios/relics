package it.hurts.sskirillss.relics.items.relics.base.data.research;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.hash.Hashing;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import net.neoforged.neoforge.registries.DeferredHolder;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder(toBuilder = true)
public class ResearchTemplate {
    public static final int CARD_WIDTH = 22;
    public static final int CARD_HEIGHT = 31;
    public static final int CARD_SCALE = 5;

    @Nullable
    private DeferredHolder<ResearchGame, ?> game;

    private Map<Integer, StarData> stars;
    private Multimap<Integer, Integer> links;

    @Getter(lazy = true)
    @EqualsAndHashCode.Exclude
    private final long layoutId = calculateLayoutId();

    private long calculateLayoutId() {
        var hash = Hashing.murmur3_128().newHasher().putInt(stars.size());

        stars.keySet().stream().sorted().forEach(id -> {
            var star = stars.get(id);

            hash.putInt(id).putInt(star.getX()).putInt(star.getY());
        });

        links.keySet().stream().sorted().forEach(from ->
                links.get(from).stream().sorted().forEach(to -> hash.putInt(from).putInt(to)));

        return hash.hash().asLong();
    }

    public List<StarData> getConnectedStars(StarData star) {
        List<StarData> connectedStars = new ArrayList<>();

        int starIndex = star.getIndex();

        if (links.containsKey(starIndex)) {
            for (Integer connectedIndex : links.get(starIndex)) {
                connectedStars.add(stars.get(connectedIndex));
            }
        }

        for (Map.Entry<Integer, Integer> entry : links.entries()) {
            if (entry.getValue().equals(starIndex)) {
                connectedStars.add(stars.get(entry.getKey()));
            }
        }

        return connectedStars;
    }

    public static class ResearchTemplateBuilder {
        private Map<Integer, StarData> stars = new HashMap<>();
        private Multimap<Integer, Integer> links = LinkedHashMultimap.create();

        public ResearchTemplateBuilder star(int index, int x, int y) {
            stars.put(index, new StarData(index, x, y));

            return this;
        }

        public ResearchTemplateBuilder link(int first, int second) {
            links.put(Math.min(first, second), Math.max(first, second));

            return this;
        }
    }
}