package it.hurts.sskirillss.relics.network.packets.research;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.description.ability.AbilityDescriptionScreen;
import it.hurts.sskirillss.relics.client.screen.description.research.AbilityResearchScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record S2CResearchGames(int container, int slot, String ability, ResourceLocation game, List<ResourceLocation> available) implements CustomPacketPayload {
    public static final Type<S2CResearchGames> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "research_games"));
    public static final StreamCodec<ByteBuf, S2CResearchGames> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, S2CResearchGames::container,
            ByteBufCodecs.VAR_INT, S2CResearchGames::slot,
            ByteBufCodecs.STRING_UTF8, S2CResearchGames::ability,
            ResourceLocation.STREAM_CODEC, S2CResearchGames::game,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), S2CResearchGames::available,
            S2CResearchGames::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> apply());
    }

    @OnlyIn(Dist.CLIENT)
    private void apply() {
        var screen = Minecraft.getInstance().screen;

        if (screen instanceof AbilityDescriptionScreen description && description.container == container && description.slot == slot)
            description.openResearch(ability, game, available);
        else if (screen instanceof AbilityResearchScreen research && research.container == container && research.slot == slot && research.ability.equals(ability))
            research.updateGames(game, available);
    }
}
