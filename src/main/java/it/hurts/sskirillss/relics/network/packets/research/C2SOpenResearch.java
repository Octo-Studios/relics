package it.hurts.sskirillss.relics.network.packets.research;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SOpenResearch(int container, int slot, Item item, String ability) implements CustomPacketPayload {
    public static final Type<C2SOpenResearch> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "open_research"));
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SOpenResearch> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, C2SOpenResearch::container,
            ByteBufCodecs.VAR_INT, C2SOpenResearch::slot,
            ByteBufCodecs.registry(Registries.ITEM), C2SOpenResearch::item,
            ByteBufCodecs.STRING_UTF8, C2SOpenResearch::ability,
            C2SOpenResearch::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            var research = DescriptionUtils.getActionResearch(ctx.player(), container, slot, ability, item);

            if (research == null)
                return;

            var available = research.beginGame();

            if (available.isEmpty())
                return;

            research.prepareLastGame(available);
            ctx.reply(new S2CResearchGames(container, slot, ability, research.getGameId(), available));
        });
    }
}
