package it.hurts.sskirillss.relics.network.packets.research;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.api.research.ResearchGameState;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.init.RelicsSounds;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;

@Data
@AllArgsConstructor
public class PacketResearchHint implements CustomPacketPayload {
    private final int container;
    private final int slot;
    private final String ability;
    private final ResourceLocation game;
    private final int amount;
    private final boolean all;

    public static final Type<PacketResearchHint> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "research_hint"));

    public static final StreamCodec<ByteBuf, PacketResearchHint> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, PacketResearchHint::getContainer,
            ByteBufCodecs.INT, PacketResearchHint::getSlot,
            ByteBufCodecs.STRING_UTF8, PacketResearchHint::getAbility,
            ResourceLocation.STREAM_CODEC, PacketResearchHint::getGame,
            ByteBufCodecs.INT, PacketResearchHint::getAmount,
            ByteBufCodecs.BOOL, PacketResearchHint::isAll,
            PacketResearchHint::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            var player = (ServerPlayer) ctx.player();
            var research = DescriptionUtils.getActionResearch(player, container, slot, ability);

            if (research == null || amount <= 0 || !game.equals(research.getGameId()))
                return;

            var available = research.getAvailableHints();

            if (available.isEmpty() || amount != (all ? available.size() : 1))
                return;

            if (!all && research.getGame().isHintActive(research))
                return;

            var cost = (long) research.getHintPlayerExperienceCost() * amount;

            if (cost > Integer.MAX_VALUE || EntityUtils.getPlayerTotalExperience(player) < cost)
                return;

            var state = research.getGameState();
            var hints = new ArrayList<>(state.hints());

            hints.addAll(available.subList(0, amount));

            if (cost > 0)
                player.giveExperiencePoints(-(int) cost);

            research.setGameState(new ResearchGameState(state.progress(), hints, all));

            player.playNotifySound(RelicsSounds.CONNECT_STARS.get(), SoundSource.PLAYERS, 0.75F, 0.75F + player.getRandom().nextFloat() * 0.5F);
        });
    }
}
