package it.hurts.sskirillss.relics.mixin;

import it.hurts.sskirillss.relics.client.astral.AstralSpace;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import it.hurts.sskirillss.relics.network.NetworkHandler;
import it.hurts.sskirillss.relics.network.packets.item.astral_satchel.C2SDepositAstralSatchelItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void relics$onDrop(boolean fullStack, CallbackInfoReturnable<Boolean> cir) {
        var player = (LocalPlayer) (Object) this;

        if (AstralSatchelItem.isLocked(player, player.getInventory().selected)) {
            cir.setReturnValue(false);

            return;
        }

        if (!AstralSpace.isActive() || player.getMainHandItem().isEmpty())
            return;

        if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND && (fullStack || player.getUseItem().getCount() == 1))
            player.stopUsingItem();

        NetworkHandler.sendToServer(new C2SDepositAstralSatchelItem(player.containerMenu.containerId, C2SDepositAstralSatchelItem.MAIN_HAND, fullStack));

        cir.setReturnValue(true);
    }
}
