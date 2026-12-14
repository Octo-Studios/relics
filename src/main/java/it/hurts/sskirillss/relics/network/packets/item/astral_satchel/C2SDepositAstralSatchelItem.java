package it.hurts.sskirillss.relics.network.packets.item.astral_satchel;

import io.netty.buffer.ByteBuf;
import it.hurts.sskirillss.relics.Relics;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SDepositAstralSatchelItem(int container, int slot, boolean fullStack) implements CustomPacketPayload {
    public static final int MAIN_HAND = -1;
    public static final Type<C2SDepositAstralSatchelItem> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Relics.MODID, "astral_satchel/deposit"));

    public static final StreamCodec<ByteBuf, C2SDepositAstralSatchelItem> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, C2SDepositAstralSatchelItem::container,
            ByteBufCodecs.VAR_INT, C2SDepositAstralSatchelItem::slot,
            ByteBufCodecs.BOOL, C2SDepositAstralSatchelItem::fullStack,
            C2SDepositAstralSatchelItem::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> apply(ctx.player()));
    }

    private void apply(Player player) {
        var menu = player.containerMenu;

        if (!AstralSatchelItem.isActive(player) || player.isSpectator() || menu.containerId != container || !menu.stillValid(player))
            return;

        var source = slot >= 0 && slot < menu.slots.size() ? menu.getSlot(slot) : null;
        var stack = menu.getCarried();

        if (slot == MAIN_HAND) {
            stack = player.getMainHandItem();

            if (AstralSatchelItem.isLocked(player, player.getInventory().selected) || stack.isEmpty() || !stack.onDroppedByPlayer(player))
                return;

            if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND && (fullStack || stack.getCount() == 1))
                player.stopUsingItem();
        } else if (slot != AbstractContainerMenu.SLOT_CLICKED_OUTSIDE) {
            if (source == null || !stack.isEmpty() || !AstralSatchelItem.isDepositSlot(player, source))
                return;

            if (!source.isActive() || !source.mayPickup(player) || AstralSatchelItem.isLocked(player, source))
                return;

            stack = source.getItem();
        }

        if (AstralSatchelItem.deposit(player, stack, fullStack, source))
            menu.broadcastChanges();
    }
}
