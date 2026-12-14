package it.hurts.sskirillss.relics.mixin;

import it.hurts.sskirillss.relics.client.astral.AstralSpace;
import it.hurts.sskirillss.relics.client.astral.AstralStorageOverlay;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SDepositAstralSatchelItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public class CreativeModeInventoryScreenMixin {
    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void relics$onDrop(Slot slot, int index, int button, ClickType type, CallbackInfo ci) {
        if (index == AbstractContainerMenu.SLOT_CLICKED_OUTSIDE && type == ClickType.PICKUP)
            type = ClickType.THROW;

        if (type != ClickType.THROW || !AstralSpace.isActive())
            return;

        var player = Minecraft.getInstance().player;
        var source = AstralStorageOverlay.resolveSlot((CreativeModeInventoryScreen) (Object) this, slot);

        if (source != null && source.hasItem() && AstralSatchelItem.isDepositSlot(player, source)) {
            if (!AstralSatchelItem.isLocked(player, source))
                NetworkHandler.sendToServer(new C2SDepositAstralSatchelItem(player.inventoryMenu.containerId, source.index, button == 1));

            ci.cancel();

            return;
        }

        var stack = slot == null ? player.containerMenu.getCarried() : slot.getItem();

        if (!stack.isEmpty() && !AstralSatchelItem.canDepositCreativeStack(player, stack))
            ci.cancel();
    }
}
