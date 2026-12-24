package it.hurts.sskirillss.relics.network.packets.research;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@Data
@AllArgsConstructor
public class PacketChangeResearchGame implements CustomPacketPayload {
    private final int container;
    private final int slot;
    private final String ability;
    private final ResourceLocation game;
    private final int step;

    public static final Type<PacketChangeResearchGame> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "change_research_game"));

    public static final StreamCodec<ByteBuf, PacketChangeResearchGame> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, PacketChangeResearchGame::getContainer,
            ByteBufCodecs.INT, PacketChangeResearchGame::getSlot,
            ByteBufCodecs.STRING_UTF8, PacketChangeResearchGame::getAbility,
            ResourceLocation.STREAM_CODEC, PacketChangeResearchGame::getGame,
            ByteBufCodecs.INT, PacketChangeResearchGame::getStep,
            PacketChangeResearchGame::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            var player = ctx.player();
            var research = DescriptionUtils.getActionResearch(player, container, slot, ability);

            if (research == null || research.getComponent().isStarsFound() || !game.equals(research.getGameId()))
                return;

            var available = research.getAvailableGames();

            if (step == 0) {
                var cost = research.getGameChangePlayerExperienceCost();

                if (EntityUtils.getPlayerTotalExperience(player) < cost)
                    return;

                if (research.changeGame(player.getRandom(), available))
                    player.giveExperiencePoints(-cost);
            } else if (step == -1 || step == 1)
                research.cycleGame(step, available);

            research.prepareLastGame(available);
            ctx.reply(new S2CResearchGames(container, slot, ability, research.getGameId(), available));
        });
    }
}
