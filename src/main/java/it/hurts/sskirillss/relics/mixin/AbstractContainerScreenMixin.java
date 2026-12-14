package it.hurts.sskirillss.relics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import it.hurts.sskirillss.relics.client.astral.AstralStorageOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerScreen.class)
public class AbstractContainerScreenMixin {
    @ModifyExpressionValue(method = "renderSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
    private ItemStack relics$previewDistribution(ItemStack stack, GuiGraphics graphics, Slot slot) {
        return AstralStorageOverlay.previewDistribution(graphics, slot, stack);
    }
}
