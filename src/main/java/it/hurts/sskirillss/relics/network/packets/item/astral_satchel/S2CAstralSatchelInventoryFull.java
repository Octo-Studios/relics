package it.hurts.sskirillss.relics.network.packets.item.astral_satchel;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.astral.AstralTooltip;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record S2CAstralSatchelInventoryFull(UUID id) implements CustomPacketPayload {
    public static final Type<S2CAstralSatchelInventoryFull> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "astral_satchel/inventory_full"));
    public static final StreamCodec<ByteBuf, S2CAstralSatchelInventoryFull> STREAM_CODEC = UUIDUtil.STREAM_CODEC.map(S2CAstralSatchelInventoryFull::new, S2CAstralSatchelInventoryFull::id);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> AstralTooltip.inventoryFull(id));
    }
}
