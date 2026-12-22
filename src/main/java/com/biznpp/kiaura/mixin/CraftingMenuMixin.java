package com.biznpp.kiaura.mixin;

import com.biznpp.kiaura.item.ModItems;
import com.biznpp.kiaura.recipe.StackedRecipeHelper;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enforces the 91-item (30 / 1 / 30 / 30) inverted-T recipe on both manual placement and Recipe Book.
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
    private static void kiaura$enforceInvertedTCount(
        AbstractContainerMenu menu,
        ServerLevel level,
        Player player,
        CraftingContainer craftSlots,
        ResultContainer resultSlots,
        RecipeHolder<CraftingRecipe> recipe,
        CallbackInfo ci
    ) {
        StackedRecipeHelper.MatchResult match = StackedRecipeHelper.inspect(craftSlots);
        if (match == null) return;

        ItemStack result = match.hasEnoughCount()
            ? ModItems.stackForTier(match.tier())
            : ItemStack.EMPTY;
        resultSlots.setItem(0, result);
        menu.setRemoteSlot(0, result);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                menu.containerId, menu.incrementStateId(), 0, result
            ));
        }
    }
}
