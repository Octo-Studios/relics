package it.hurts.sskirillss.relics.init;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.research.ResearchGame;
import it.hurts.sskirillss.relics.research.CrossroadsResearchGame;
import it.hurts.sskirillss.relics.research.DetailResearchGame;
import it.hurts.sskirillss.relics.research.PuzzleResearchGame;
import it.hurts.sskirillss.relics.research.RecallResearchGame;
import it.hurts.sskirillss.relics.research.RingResearchGame;
import it.hurts.sskirillss.relics.research.ShardResearchGame;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class RelicsResearchGames {
    public static final DeferredRegister<ResearchGame> GAMES = DeferredRegister.create(RelicsRegistries.RESEARCH_GAME_REGISTRY, Relics.MODID);

    public static final DeferredHolder<ResearchGame, DetailResearchGame> DETAILS = GAMES.register("details", DetailResearchGame::new);
    public static final DeferredHolder<ResearchGame, PuzzleResearchGame> PUZZLE = GAMES.register("puzzle", PuzzleResearchGame::new);
    public static final DeferredHolder<ResearchGame, ShardResearchGame> SHARDS = GAMES.register("shards", ShardResearchGame::new);
    public static final DeferredHolder<ResearchGame, RecallResearchGame> RECALL = GAMES.register("recall", RecallResearchGame::new);
    public static final DeferredHolder<ResearchGame, CrossroadsResearchGame> CROSSROADS = GAMES.register("crossroads", CrossroadsResearchGame::new);
    public static final DeferredHolder<ResearchGame, RingResearchGame> RINGS = GAMES.register("rings", RingResearchGame::new);

    public static void register(IEventBus bus) {
        GAMES.register(bus);
    }
}
