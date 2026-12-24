package it.hurts.sskirillss.relics.network.packets.research;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import lombok.AllArgsConstructor;
import lombok.Data;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

@Data
@AllArgsConstructor
public class PacketResearchAction implements CustomPacketPayload {
    private final int container;
    private final int slot;
    private final String ability;
    private final ResourceLocation game;
    private final List<Integer> input;

    public static final Type<PacketResearchAction> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "research_action"));

    public static final StreamCodec<ByteBuf, PacketResearchAction> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, PacketResearchAction::getContainer,
            ByteBufCodecs.INT, PacketResearchAction::getSlot,
            ByteBufCodecs.STRING_UTF8, PacketResearchAction::getAbility,
            ResourceLocation.STREAM_CODEC, PacketResearchAction::getGame,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), PacketResearchAction::getInput,
            PacketResearchAction::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            var player = (ServerPlayer) ctx.player();
            var research = DescriptionUtils.getActionResearch(player, container, slot, ability);

            if (research == null || !game.equals(research.getGameId()))
                return;

            var previous = research.getComponent();
            var activeGame = research.getGame();

            if (activeGame == null)
                return;

            activeGame.handleAction(research, input);

            if (previous.equals(research.getComponent()))
                return;

            if (research.isResearched()) {
                player.playNotifySound(RelicsSounds.FINISH_RESEARCH.get(), SoundSource.PLAYERS, 0.75F, 1F);

                return;
            }

            var sound = activeGame.getActionSound(research, previous.getGameState(game).progress());

            if (sound != null)
                player.playNotifySound(sound, SoundSource.PLAYERS, 0.75F, 0.75F + player.getRandom().nextFloat() * 0.5F);
        });
    }
}
