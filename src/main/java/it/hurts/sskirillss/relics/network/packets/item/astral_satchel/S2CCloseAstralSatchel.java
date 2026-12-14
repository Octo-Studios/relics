package it.hurts.sskirillss.relics.network.packets.item.astral_satchel;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.astral.AstralSpace;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CCloseAstralSatchel(boolean emergency) implements CustomPacketPayload {
    public static final Type<S2CCloseAstralSatchel> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "astral_satchel/close"));
    public static final StreamCodec<ByteBuf, S2CCloseAstralSatchel> STREAM_CODEC = ByteBufCodecs.BOOL.map(S2CCloseAstralSatchel::new, S2CCloseAstralSatchel::emergency);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(emergency ? AstralSpace::beginExit : AstralSpace::reset);
    }
}
