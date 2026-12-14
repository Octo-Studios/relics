package it.hurts.sskirillss.relics.network.packets.item.astral_satchel;

import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.client.screen.description.misc.DescriptionUtils;
import it.hurts.sskirillss.relics.init.RelicsDataComponents;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.items.AstralSatchelItem.WindowScale;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashSet;
import java.util.UUID;

public record C2SManageAstralSatchel(int container, int slot, Action action, int[] slots, UUID entry, UUID held, float x, float y) implements CustomPacketPayload {
    public static final Type<C2SManageAstralSatchel> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "astral_satchel/manage"));

    public static final StreamCodec<FriendlyByteBuf, C2SManageAstralSatchel> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> {
                buffer.writeVarInt(packet.container);
                buffer.writeVarInt(packet.slot);
                buffer.writeEnum(packet.action);
                buffer.writeVarIntArray(packet.slots);
                buffer.writeNullable(packet.entry, UUIDUtil.STREAM_CODEC);
                buffer.writeNullable(packet.held, UUIDUtil.STREAM_CODEC);
                buffer.writeFloat(packet.x);
                buffer.writeFloat(packet.y);
            },
            buffer -> new C2SManageAstralSatchel(
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readEnum(Action.class),
                    buffer.readVarIntArray(Inventory.SLOT_OFFHAND + 1),
                    buffer.readNullable(UUIDUtil.STREAM_CODEC), buffer.readNullable(UUIDUtil.STREAM_CODEC),
                    buffer.readFloat(), buffer.readFloat()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> apply(ctx.player()));
    }

    public void apply(Player player) {
        if (action == Action.CLOSE) {
            if (!AstralSatchelItem.isActive(player))
                AstralSatchelItem.setOpenSlot(player, -1);

            return;
        }

        var source = DescriptionUtils.getEditableRelicSlot(player, container, slot);

        if (!AstralSatchelItem.canManage(player, source) || !Float.isFinite(x) || !Float.isFinite(y))
            return;

        AstralSatchelItem.setOpenSlot(player, source.getContainerSlot());

        if (action == Action.OPEN)
            return;

        var menu = DescriptionUtils.getContainerMenu(player);
        var satchel = source.getItem();
        var placing = action == Action.PLACE || action == Action.PLACE_ONE;

        if (action == Action.RESIZE) {
            var area = AstralSatchelItem.getMaxWindowArea(player, satchel);

            satchel.set(RelicsDataComponents.ASTRAL_SATCHEL_WINDOW_SCALE, WindowScale.fit(x, y, area));
        } else if (action == Action.COLLECT) {
            if (entry == null)
                return;

            AstralSatchelItem.collect(player, satchel, entry);
        } else if (placing && held == null) {
            AstralSatchelItem.store(player, satchel, null, entry, action == Action.PLACE_ONE, x, y);
        } else if (!menu.getCarried().isEmpty()) {
            return;
        } else if (placing || action == Action.QUICK_MOVE && slots.length == 1) {
            var targets = new LinkedHashSet<Slot>();

            for (var index : slots) {
                if (index < 0 || index >= menu.slots.size() || index == slot)
                    return;

                var target = menu.getSlot(index);

                if (target.container != player.getInventory() || !target.isActive() || target.isFake() || placing && !menu.canDragTo(target))
                    return;

                targets.add(target);
            }

            if (placing)
                AstralSatchelItem.move(player, satchel, held, entry, targets, action == Action.PLACE_ONE, x, y);
            else
                AstralSatchelItem.store(player, satchel, targets.getFirst(), null, false, x, y);
        } else if (held == null && entry != null) {
            if (action == Action.SWAP) {
                if (slots.length != 1)
                    return;

                AstralSatchelItem.swap(player, satchel, entry, slots[0], x, y);
            } else
                AstralSatchelItem.take(player, satchel, entry, action);
        }

        menu.broadcastChanges();
    }

    public enum Action {
        PICKUP, PICKUP_ONE, QUICK_MOVE, PLACE, PLACE_ONE, CLONE, SWAP, THROW_ONE, THROW_STACK, COLLECT, OPEN, CLOSE, RESIZE
    }
}
