package it.hurts.sskirillss.relics.network.packets.item.astral_satchel;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

@Data
@AllArgsConstructor
public class C2SMergeAstralSatchelItems implements CustomPacketPayload {
    public static final int MAX_PAIRS = Short.MAX_VALUE / (4 * Long.BYTES);

    private final List<AstralSatchelItem.MergePair> pairs;

    public static final Type<C2SMergeAstralSatchelItems> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "astral_satchel/merge"));

    public static final StreamCodec<ByteBuf, C2SMergeAstralSatchelItems> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, AstralSatchelItem.MergePair::first,
            UUIDUtil.STREAM_CODEC, AstralSatchelItem.MergePair::second,
            AstralSatchelItem.MergePair::new
    ).apply(ByteBufCodecs.list(MAX_PAIRS)).map(C2SMergeAstralSatchelItems::new, C2SMergeAstralSatchelItems::getPairs);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> AstralSatchelItem.merge(ctx.player(), this.getPairs()));
    }
}
