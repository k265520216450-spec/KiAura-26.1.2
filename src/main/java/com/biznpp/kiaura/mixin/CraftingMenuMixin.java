package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.StackedRecipeHelper;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Checks 3x3 CraftingMenu slots for the 91-item (30 / 1 / 30 / 30) inverted-T recipe.
 * Blocks crafting if fewer than 30 items sit in any of the 3 outer slots.
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {

    @Inject(method = "slotsChanged", at = @At("TAIL"))
    private void kiaura$enforceInvertedTCount(Container container, CallbackInfo ci) {
        if (!(container instanceof CraftingContainer craftSlots)) return;

        StackedRecipeHelper.MatchResult match = StackedRecipeHelper.inspect(craftSlots);
        if (match == null) return;

        CraftingMenu self = (CraftingMenu) (Object) this;
        if (match.hasEnoughCount()) {
            self.getSlot(0).set(new ItemStack(match.tier().getAuraItem(), 1));
        } else {
            // Prevents crafting using the preview JSON with only 1 item per outer slot
            self.getSlot(0).set(ItemStack.EMPTY);
        }
    }
}
