package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.StackedRecipeHelper;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Checks 3x3 CraftingMenu slots for the 91-item (30 / 1 / 30 / 30) inverted-T recipe.
 * Blocks crafting if fewer than 30 items sit in any of the 3 outer slots.
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @Shadow @Final private CraftingContainer craftSlots;
    @Shadow @Final private ResultContainer resultSlots;

    @Inject(method = "slotsChanged", at = @At("TAIL"))
    private void kiaura$enforceInvertedTCount(Container container, CallbackInfo ci) {
        StackedRecipeHelper.MatchResult match = StackedRecipeHelper.inspect(this.craftSlots);
        if (match == null) return;

        if (match.hasEnoughCount()) {
            this.resultSlots.setItem(0, new ItemStack(match.tier().getAuraItem(), 1));
        } else {
            // Prevents crafting using the preview JSON with only 1 item per outer slot
            this.resultSlots.setItem(0, ItemStack.EMPTY);
        }
    }
}
