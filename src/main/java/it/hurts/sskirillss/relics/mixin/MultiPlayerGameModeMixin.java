package it.hurts.sskirillss.relics.mixin;

import it.hurts.sskirillss.relics.api.events.utility.ContainerSlotClickEvent;
import it.hurts.sskirillss.relics.client.astral.AstralSpace;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SDepositAstralSatchelItem;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ResultSlot;
import net.neoforged.neoforge.common.NeoForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {
    @Inject(method = "handleInventoryMouseClick", at = @At("HEAD"), cancellable = true)
    private void relics$onInventoryClick(int containerId, int index, int button, ClickType clickType, Player player, CallbackInfo ci) {
        var menu = player.containerMenu;

        if (containerId != menu.containerId || index >= menu.slots.size())
            return;

        if (index < 0) {
            if (index == AbstractContainerMenu.SLOT_CLICKED_OUTSIDE && clickType == ClickType.PICKUP && AstralSpace.isActive() && !menu.getCarried().isEmpty()) {
                NetworkHandler.sendToServer(new C2SDepositAstralSatchelItem(containerId, index, button == 0));
                ci.cancel();
            }

            return;
        }

        var slot = menu.slots.get(index);

        if (clickType == ClickType.THROW && AstralSatchelItem.isDepositSlot(player, slot)) {
            if (AstralSatchelItem.isLocked(player, slot))
                ci.cancel();
            else if (AstralSpace.isActive() && menu.getCarried().isEmpty() && slot.hasItem()) {
                NetworkHandler.sendToServer(new C2SDepositAstralSatchelItem(containerId, index, button == 1));
                ci.cancel();
            }

            return;
        }

        if (clickType != ClickType.PICKUP && clickType != ClickType.QUICK_MOVE && clickType != ClickType.SWAP)
            return;

        if (!(slot instanceof ResultSlot) && slot.allowModification(player) && menu.canTakeItemForPickAll(menu.getCarried(), slot) && slot.isActive()) {
            var event = new ContainerSlotClickEvent(player, menu, slot, clickType, button == 0 ? ClickAction.PRIMARY : ClickAction.SECONDARY, button, menu.getCarried(), slot.getItem());

            NeoForge.EVENT_BUS.post(event);

            if (event.isCanceled())
                ci.cancel();
        }
    }
}
