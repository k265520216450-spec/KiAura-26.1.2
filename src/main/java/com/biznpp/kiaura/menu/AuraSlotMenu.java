package com.biznpp.kiaura.menu;

import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.item.AuraItem;
import com.biznpp.kiaura.item.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class AuraSlotMenu extends AbstractContainerMenu {
    private final Player owner;
    private final Container auraContainer;
    private boolean syncing = false;

    public AuraSlotMenu(int containerId, Inventory playerInventory) {
        super(ModMenus.AURA_SLOT_MENU, containerId);
        this.owner = playerInventory.player;

        this.auraContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                if (!syncing && !owner.level().isClientSide()) {
                    syncToAttachment(this.getItem(0));
                }
            }
        };

        // Load currently equipped aura into slot 0
        syncing = true;
        AuraAttachments.get(owner).tier()
            .map(ModItems::stackForTier)
            .ifPresent(stack -> auraContainer.setItem(0, stack));
        syncing = false;

        // Slot 0: Dedicated Aura Equipment Slot (aligns with textures/gui/aura_slot_bg.png)
        this.addSlot(new Slot(auraContainer, 0, 27, 41) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof AuraItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player Inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Player Hotbar (9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    private void syncToAttachment(ItemStack stack) {
        AuraData current = AuraAttachments.get(owner);
        if (stack.getItem() instanceof AuraItem auraItem) {
            AuraAttachments.set(owner, current.withTier(auraItem.getTier()));
            owner.level().playSound(
                null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7f, 1.1f
            );
        } else {
            AuraAttachments.set(owner, AuraData.EMPTY);
            owner.level().playSound(
                null, owner.getX(), owner.getY(), owner.getZ(),
                SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6f, 0.9f
            );
        }
    }

    public ItemStack getEquippedAuraStack() {
        return auraContainer.getItem(0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack original = slot.getItem();
            copy = original.copy();
            if (index == 0) {
                if (!this.moveItemStackTo(original, 1, 37, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (original.getItem() instanceof AuraItem) {
                if (!this.moveItemStackTo(original, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < 28) {
                if (!this.moveItemStackTo(original, 28, 37, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(original, 1, 28, false)) {
                return ItemStack.EMPTY;
            }

            if (original.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
