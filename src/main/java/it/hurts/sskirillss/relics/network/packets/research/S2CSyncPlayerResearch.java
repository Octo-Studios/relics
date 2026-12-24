package it.hurts.sskirillss.relics.network.packets.research;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.relics.PlayerResearchComponent;
import it.hurts.sskirillss.relics.api.relics.ResearchComponent;
import it.hurts.sskirillss.relics.api.research.ResearchGameState;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.init.RelicsAttachments;
import lombok.AllArgsConstructor;
import lombok.Data;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@AllArgsConstructor
public class S2CSyncPlayerResearch implements CustomPacketPayload {
    private final int entityId;
    private final Map<String, ResearchComponent> research;
    private final boolean full;

    public static final Type<S2CSyncPlayerResearch> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "sync_player_research"));

    private static final StreamCodec<ByteBuf, List<Integer>> INDICES = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list());
    private static final StreamCodec<ByteBuf, ResearchGameState> GAME_STATE = StreamCodec.composite(
            INDICES, ResearchGameState::progress,
            INDICES, ResearchGameState::hints,
            ByteBufCodecs.BOOL, ResearchGameState::guided,
            ResearchGameState::new
    );
    private static final StreamCodec<FriendlyByteBuf, ResearchComponent> RESEARCH_COMPONENT_CODEC = StreamCodec.of(
            (buffer, component) -> {
                buffer.writeMap(component.getLinks(), FriendlyByteBuf::writeUtf, INDICES);
                buffer.writeBoolean(component.isResearched());
                buffer.writeBoolean(component.isLockOpen());
                buffer.writeMap(component.getGames(), ResourceLocation.STREAM_CODEC, GAME_STATE);
                buffer.writeBoolean(component.isStarsFound());
                buffer.writeCollection(component.getGameHistory(), ResourceLocation.STREAM_CODEC);
                buffer.writeVarInt(component.getGameIndex());
                buffer.writeLong(component.getLayoutId());
            },
            buffer -> new ResearchComponent(
                    buffer.readMap(FriendlyByteBuf::readUtf, INDICES),
                    buffer.readBoolean(), buffer.readBoolean(),
                    buffer.readMap(ResourceLocation.STREAM_CODEC, GAME_STATE),
                    buffer.readBoolean(), buffer.readList(ResourceLocation.STREAM_CODEC),
                    buffer.readVarInt(), buffer.readLong()
            )
    );

    public static final StreamCodec<FriendlyByteBuf, S2CSyncPlayerResearch> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, S2CSyncPlayerResearch::getEntityId,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, RESEARCH_COMPONENT_CODEC), S2CSyncPlayerResearch::getResearch,
            ByteBufCodecs.BOOL, S2CSyncPlayerResearch::isFull,
            S2CSyncPlayerResearch::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> doSync());
    }

    @OnlyIn(Dist.CLIENT)
    private void doSync() {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var entity = level == null ? null : level.getEntity(entityId);
        var player = entity instanceof Player foundPlayer ? foundPlayer : null;

        if (player == null && minecraft.player != null && minecraft.player.getId() == entityId)
            player = minecraft.player;

        if (player == null)
            return;

        if (full)
            player.setData(RelicsAttachments.PLAYER_RESEARCH, new PlayerResearchComponent(research));
        else
            research.forEach(player.getData(RelicsAttachments.PLAYER_RESEARCH)::setResearch);

        if (player == minecraft.player && minecraft.screen instanceof AbilityDescriptionScreen screen)
            screen.onResearchSync();
    }
}
