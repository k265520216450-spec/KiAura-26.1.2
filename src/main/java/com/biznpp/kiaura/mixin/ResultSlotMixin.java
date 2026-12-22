package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.item.AuraItem;
import com.biznpp.kiaura.recipe.StackedRecipeHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Consumes the extra 29 items from each outer slot (30/1/30/30 -> 91 total) before vanilla shrinks 1.
 */
@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
    @Shadow @Final private CraftingContainer craftSlots;

    @Inject(method = "onTake", at = @At("HEAD"))
    private void kiaura$consumeExtraMaterials(Player player, ItemStack stack, CallbackInfo ci) {
        if (stack.getItem() instanceof AuraItem auraItem) {
            StackedRecipeHelper.consumeExtra(this.craftSlots, auraItem.getTier());
        }
    }
}
