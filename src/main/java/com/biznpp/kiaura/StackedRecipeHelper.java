package com.biznpp.kiaura;

import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;

/**
 * Validates and consumes the inverted-T 91-item crafting recipe (30 / 1 / 30 / 30):
 *   [   ] [30M] [   ]
 *   [30M] [ 1C] [30M]
 * Checked at both row offsets r = 0 (rows 0-1) and r = 1 (rows 1-2) of a 3x3 crafting table.
 */
public final class StackedRecipeHelper {
    public static final int OUTER_REQUIRED = 30;
    public static final int EXTRA_CONSUME = OUTER_REQUIRED - 1; // 29 shrunk before vanilla shrinks 1

    public record MatchResult(AuraTier tier, int rowOffset, boolean hasEnoughCount) {}

    private StackedRecipeHelper() {}

    public static MatchResult inspect(CraftingContainer grid) {
        if (grid.getWidth() < 3 || grid.getHeight() < 3) {
            return null;
        }
        for (int rowOffset = 0; rowOffset <= 1; rowOffset++) {
            int topIdx = rowOffset * 3 + 1;
            int leftIdx = (rowOffset + 1) * 3;
            int centerIdx = (rowOffset + 1) * 3 + 1;
            int rightIdx = (rowOffset + 1) * 3 + 2;

            // All other 5 slots must be empty
            boolean othersEmpty = true;
            for (int i = 0; i < 9; i++) {
                if (i == topIdx || i == leftIdx || i == centerIdx || i == rightIdx) continue;
                if (!grid.getItem(i).isEmpty()) {
                    othersEmpty = false;
                    break;
                }
            }
            if (!othersEmpty) continue;

            ItemStack top = grid.getItem(topIdx);
            ItemStack left = grid.getItem(leftIdx);
            ItemStack center = grid.getItem(centerIdx);
            ItemStack right = grid.getItem(rightIdx);

            if (top.isEmpty() || left.isEmpty() || center.isEmpty() || right.isEmpty()) continue;

            for (AuraTier tier : AuraTier.values()) {
                boolean itemsMatch =
                        top.is(tier.getMaterialItem())
                                && left.is(tier.getMaterialItem())
                                && right.is(tier.getMaterialItem())
                                && center.is(tier.getCoreItem());
                if (itemsMatch) {
                    boolean countsOk =
                            top.getCount() >= OUTER_REQUIRED
                                    && left.getCount() >= OUTER_REQUIRED
                                    && right.getCount() >= OUTER_REQUIRED
                                    && center.getCount() >= 1;
                    return new MatchResult(tier, rowOffset, countsOk);
                }
            }
        }
        return null;
    }

    /**
     * Shrinks the 3 outer material slots by 29 items (vanilla onTake shrinks 1 more -> 30 each, 91 total).
     */
    public static void consumeExtra(CraftingContainer grid, AuraTier expectedTier) {
        MatchResult res = inspect(grid);
        if (res == null || !res.hasEnoughCount()) return;
        if (expectedTier != null && res.tier() != expectedTier) return;

        int r = res.rowOffset();
        grid.getItem(r * 3 + 1).shrink(EXTRA_CONSUME);
        grid.getItem((r + 1) * 3).shrink(EXTRA_CONSUME);
        grid.getItem((r + 1) * 3 + 2).shrink(EXTRA_CONSUME);
    }
}
