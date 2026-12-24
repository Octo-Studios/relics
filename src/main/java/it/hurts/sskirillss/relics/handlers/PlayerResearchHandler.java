package it.hurts.sskirillss.relics.handlers;

import it.hurts.sskirillss.relics.api.events.relic.PlayerResearchChangedEvent;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.init.RelicsAttachments;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.research.S2CSyncPlayerResearch;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber
public class PlayerResearchHandler {
    @SubscribeEvent
    public static void onPlayerLogin(PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            PlayerResearchHandler.sync(player);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            PlayerResearchHandler.sync(player);
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            PlayerResearchHandler.sync(player);
    }

    @SubscribeEvent
    public static void onPlayerStartedTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer tracker)
            PlayerResearchHandler.syncTo(tracked, tracker);
    }

    public static void sync(ServerPlayer player) {
        syncTo(player, player);
        NetworkHandler.sendToClientsTrackingEntity(trackingPacket(player), player);
    }

    public static void syncTo(ServerPlayer player, ServerPlayer target) {
        var packet = player == target
                ? new S2CSyncPlayerResearch(player.getId(), Map.copyOf(player.getData(RelicsAttachments.PLAYER_RESEARCH).getResearch()), true)
                : trackingPacket(player);

        NetworkHandler.sendToClient(packet, target);
    }

    private static ResearchComponent publicResult(ResearchComponent component) {
        return ResearchComponent.EMPTY.toBuilder()
                .lockOpen(component.isLockOpen())
                .researched(component.isResearched())
                .starsFound(component.isResearched())
                .build();
    }

    private static S2CSyncPlayerResearch trackingPacket(ServerPlayer player) {
        var results = new HashMap<String, ResearchComponent>();

        player.getData(RelicsAttachments.PLAYER_RESEARCH).getResearch().forEach((key, component) -> {
            if (component.isResearched() || component.isLockOpen())
                results.put(key, publicResult(component));
        });

        return new S2CSyncPlayerResearch(player.getId(), results, true);
    }

    public static void set(ServerPlayer player, String key, ResearchComponent component) {
        var data = player.getData(RelicsAttachments.PLAYER_RESEARCH);
        var previous = data.getResearch().getOrDefault(key, ResearchComponent.EMPTY);

        if (component.equals(previous))
            return;

        data.setResearch(key, component);
        NetworkHandler.sendToClient(new S2CSyncPlayerResearch(player.getId(), Map.of(key, component), false), player);

        if (previous.isResearched() == component.isResearched() && previous.isLockOpen() == component.isLockOpen())
            return;

        var result = publicResult(component);

        NetworkHandler.sendToClientsTrackingEntity(new S2CSyncPlayerResearch(player.getId(), Map.of(key, result), false), player);

        NeoForge.EVENT_BUS.post(new PlayerResearchChangedEvent(player));
    }
}
