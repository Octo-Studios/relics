package it.hurts.sskirillss.relics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.hurts.sskirillss.relics.items.AstralSatchelItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {
    @WrapOperation(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity relics$onCreativeDrop(ServerPlayer player, ItemStack stack, boolean includeThrowerName, Operation<ItemEntity> original) {
        if (!AstralSatchelItem.isActive(player))
            return original.call(player, stack, includeThrowerName);

        if (!AstralSatchelItem.deposit(player, stack, true, null))
            player.getInventory().placeItemBackInInventory(stack, false);

        player.containerMenu.broadcastChanges();

        return null;
    }
}
