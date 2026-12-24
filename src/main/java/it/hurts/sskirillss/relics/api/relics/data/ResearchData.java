package it.hurts.sskirillss.relics.api.relics.data;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.MultimapBuilder;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import it.hurts.sskirillss.relics.api.research.ResearchGameContext;
import it.hurts.sskirillss.relics.api.research.ResearchGameState;
import it.hurts.sskirillss.relics.handlers.PlayerResearchHandler;
import it.hurts.sskirillss.relics.init.RelicsAttachments;
import it.hurts.sskirillss.relics.init.RelicsRegistries;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.research.ConstellationStage;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ResearchData {
    private static final int GAME_CHANGE_COST = 50;

    private final AbilityData abilityData;

    public ResearchData(AbilityData abilityData) {
        this.abilityData = abilityData;
    }

    public AbilityData getAbilityData() {
        return this.abilityData;
    }

    public ResearchTemplate getTemplate() {
        return abilityData.getTemplate().getResearchTemplate();
    }

    @Nullable
    public ResourceLocation getGameId() {
        var component = getComponent();

        if (component.isStarsFound() || component.isResearched())
            return ConstellationStage.ID;

        var history = component.getGameHistory();

        return history.isEmpty() ? null : history.get(component.getGameIndex());
    }

    @Nullable
    public ResearchGame getGame() {
        var id = getGameId();

        if (id == null)
            return null;

        return id.equals(ConstellationStage.ID) ? ConstellationStage.INSTANCE : RelicsRegistries.RESEARCH_GAME_REGISTRY.get(id);
    }

    public List<ResourceLocation> getAvailableGames() {
        if (isResearched() || getComponent().isStarsFound())
            return List.of();

        var registry = RelicsRegistries.RESEARCH_GAME_REGISTRY;
        var template = getTemplate();
        var component = getComponent();

        return registry.keySet().stream()
                .filter(id -> registry.get(id).isAvailable(gameContext(id, template, component)))
                .sorted()
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private ResearchGameContext gameContext(ResourceLocation game, ResearchTemplate template, ResearchComponent component) {
        var relic = BuiltInRegistries.ITEM.getKey(abilityData.getAbilitiesData().getRelicData().getStack().getItem());

        return new ResearchGameContext(game, relic, abilityData.getId(), template, component.getGameState(game).progress());
    }

    public List<ResourceLocation> beginGame() {
        var available = getAvailableGames();

        if (available.isEmpty())
            return available;

        var current = getGameId();

        if (current != null && available.contains(current) && selectGame(current, available))
            return available;

        var preset = getTemplate().getGame();

        if (preset != null && available.contains(preset.getId()) && selectGame(preset.getId(), available))
            return available;

        var random = RandomSource.create(getGameSeed());

        while (!available.isEmpty()) {
            if (selectGame(Util.getRandom(available, random), available))
                break;
        }

        return available;
    }

    public Stream<ResourceLocation> getRemainingGames(List<ResourceLocation> available) {
        var history = getComponent().getGameHistory();
        var current = getGameId();

        return available.stream().filter(id -> !id.equals(current) && !history.contains(id));
    }

    public void prepareLastGame(List<ResourceLocation> available) {
        var remaining = getRemainingGames(available).limit(2).toList();

        if (remaining.size() == 1)
            prepareGame(gameContext(remaining.getFirst(), getTemplate(), getComponent()), available);
    }

    @Nullable
    public ResourceLocation getAdjacentGame(int step, List<ResourceLocation> available) {
        var current = getGameId();

        if (current == null || current.equals(ConstellationStage.ID))
            return null;

        var games = getComponent().getGameHistory().stream()
                .filter(id -> id.equals(current) || available.contains(id))
                .toList();

        return games.size() > 1 ? games.get(Math.floorMod(games.indexOf(current) + step, games.size())) : null;
    }

    public boolean changeGame(RandomSource random, List<ResourceLocation> available) {
        var candidates = getRemainingGames(available).toList();

        while (!candidates.isEmpty()) {
            if (selectGame(Util.getRandom(candidates, random), available))
                return true;

            candidates = getRemainingGames(available).toList();
        }

        return false;
    }

    public void cycleGame(int step, List<ResourceLocation> available) {
        var game = getAdjacentGame(step, available);

        while (game != null && !selectGame(game, available))
            game = getAdjacentGame(step, available);
    }

    private boolean prepareGame(ResearchGameContext context, List<ResourceLocation> available) {
        if (RelicsRegistries.RESEARCH_GAME_REGISTRY.get(context.gameId()).prepare(context))
            return true;

        available.remove(context.gameId());

        return false;
    }

    private boolean selectGame(ResourceLocation game, List<ResourceLocation> available) {
        var component = getComponent();
        var template = getTemplate();

        if (!prepareGame(gameContext(game, template, component), available))
            return false;

        var history = new ArrayList<>(component.getGameHistory());

        if (!history.contains(game))
            history.add(game);

        setComponent(component.toBuilder()
                .gameHistory(List.copyOf(history))
                .gameIndex(history.indexOf(game))
                .layoutId(template.getLayoutId())
                .build());

        return true;
    }

    public long getGameSeed() {
        var entity = abilityData.getAbilitiesData().getRelicData().getEntity();

        return Objects.hash(getResearchKey(), entity == null ? null : entity.getUUID());
    }

    public List<Integer> getStarOrder() {
        var order = new ArrayList<>(getTemplate().getStars().keySet());

        Collections.sort(order);
        Collections.shuffle(order, new Random(getGameSeed()));

        return order;
    }

    public ResearchGameState getGameState() {
        var game = getGameId();

        return game == null ? ResearchGameState.EMPTY : getComponent().getGameState(game);
    }

    public List<Integer> getGameProgress() {
        return getGameState().progress();
    }

    public List<Integer> getGameProgress(ResourceLocation game) {
        return getComponent().getGameState(game).progress();
    }

    public void setGameProgress(List<Integer> progress) {
        var state = getGameState();

        setGameState(new ResearchGameState(progress, state.hints(), state.guided()));
    }

    public void setGameProgress(List<Integer> progress, List<Integer> hints) {
        setGameState(new ResearchGameState(progress, hints, getGameState().guided()));
    }

    public void setGameState(ResearchGameState state) {
        var game = getGameId();

        if (game == null)
            throw new IllegalStateException("Cannot save progress before selecting a research game");

        var component = getComponent();
        var games = new HashMap<>(component.getGames());

        games.put(game, state);

        setComponent(component.toBuilder().games(games).build());
    }

    public ResearchComponent getComponent() {
        var entity = this.getAbilityData().getAbilitiesData().getRelicData().getEntity();

        if (!(entity instanceof Player player))
            return ResearchComponent.EMPTY;

        var component = player.getData(RelicsAttachments.PLAYER_RESEARCH)
                .getResearch()
                .getOrDefault(this.getResearchKey(), ResearchComponent.EMPTY);

        if (component.isResearched() || component.getGameHistory().isEmpty() && !component.isStarsFound())
            return component;

        if (component.getLayoutId() == getTemplate().getLayoutId())
            return component;

        return ResearchComponent.EMPTY.toBuilder()
                .lockOpen(component.isLockOpen())
                .gameHistory(component.getGameHistory())
                .gameIndex(component.getGameIndex())
                .layoutId(getTemplate().getLayoutId())
                .build();
    }

    public void setComponent(ResearchComponent component) {
        var entity = this.getAbilityData().getAbilitiesData().getRelicData().getEntity();

        if (entity instanceof ServerPlayer player)
            PlayerResearchHandler.set(player, getResearchKey(), component);
    }

    public Multimap<Integer, Integer> getLinks() {
        return getComponent().getLinks().entrySet().stream()
                .collect(MultimapBuilder.hashKeys().arrayListValues()::build, (multimap, entry) -> multimap.putAll(Integer.parseInt(entry.getKey()), entry.getValue()), Multimap::putAll);
    }

    public void setLinks(Map<String, List<Integer>> links) {
        setComponent(getComponent().toBuilder()
                .links(links)
                .build());
    }

    public void setLinks(Multimap<Integer, Integer> links) {
        setLinks(toLinkMap(links));
    }

    private static Map<String, List<Integer>> toLinkMap(Multimap<Integer, Integer> links) {
        return links.asMap().entrySet().stream()
                .collect(Collectors.toMap(
                        entry -> String.valueOf(entry.getKey()),
                        entry -> new ArrayList<>(entry.getValue())
                ));
    }

    public void addLink(int from, int to) {
        var links = getLinks();

        links.put(from, to);

        setLinks(links);
    }

    public void removeLink(int from, int to) {
        var links = getLinks();

        links.remove(from, to);

        setLinks(links);
    }

    public boolean hasLock() {
        var template = abilityData.getTemplate();

        return template.getRequiredLevel() > 0 || template.getRequiredRank() > 0;
    }

    public boolean isLockOpen() {
        return !hasLock() || getComponent().isLockOpen();
    }

    public void setLockOpen(boolean open) {
        var component = getComponent();

        if (component.isLockOpen() != open)
            setComponent(component.toBuilder().lockOpen(open).build());
    }

    public boolean isResearched() {
        return abilityData.getTemplate().getResearchTemplate().getStars().isEmpty() || getComponent().isResearched();
    }

    public void setResearched(boolean researched) {
        if (researched)
            complete();
        else
            resetResearch();
    }

    public void revealStars() {
        if (getTemplate().getLinks().isEmpty()) {
            complete();

            return;
        }

        setComponent(getComponent().toBuilder()
                .starsFound(true)
                .games(Map.of())
                .layoutId(getTemplate().getLayoutId())
                .build());
    }

    public void complete() {
        var template = this.getAbilityData().getTemplate();

        if (template == null)
            return;

        setComponent(ResearchComponent.builder()
                .links(toLinkMap(template.getResearchTemplate().getLinks()))
                .starsFound(true)
                .researched(true)
                .lockOpen(true)
                .build());
    }

    public void resetResearch() {
        setComponent(ResearchComponent.EMPTY.toBuilder().lockOpen(getComponent().isLockOpen()).build());
    }

    private String getResearchKey() {
        var stack = this.getAbilityData().getAbilitiesData().getRelicData().getStack();
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();

        return itemId + "#" + this.getAbilityData().getId();
    }

    public Multimap<Integer, Integer> getCorrectLinks() {
        return filterLinks(true);
    }

    public Multimap<Integer, Integer> getIncorrectLinks() {
        return filterLinks(false);
    }

    private Multimap<Integer, Integer> filterLinks(boolean correct) {
        var schema = getTemplate().getLinks();
        var result = LinkedHashMultimap.<Integer, Integer>create();

        if (schema.isEmpty())
            return result;

        getLinks().forEach((from, to) -> {
            if (hasLink(schema, from, to) == correct)
                result.put(from, to);
        });

        return result;
    }

    public static boolean hasLink(Multimap<Integer, Integer> links, int from, int to) {
        return links.containsEntry(from, to) || links.containsEntry(to, from);
    }

    public double getResearchPercentage() {
        if (isResearched())
            return 1D;

        var game = getGame();

        if (game == null)
            return 0D;

        var progress = game.getProgress(this);

        if (getTemplate().getLinks().isEmpty())
            return progress;

        return (getComponent().isStarsFound() ? 1D + progress : progress) / 2D;
    }

    public boolean isComplete() {
        return getResearchPercentage() >= 1D;
    }

    public List<Integer> getAvailableHints() {
        var game = getGame();

        return game == null || isResearched() || getGameState().guided() ? List.of() : game.getAvailableHints(this);
    }

    public int getHintPlayerExperienceCost() {
        var game = getGame();

        return game == null ? 0 : game.getHintCost();
    }

    public int getGameChangePlayerExperienceCost() {
        return GAME_CHANGE_COST;
    }
}
