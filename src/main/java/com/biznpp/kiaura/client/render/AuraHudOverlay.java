package com.biznpp.kiaura.client.render;

import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.item.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

/**
 * Compact sleek HUD badge displaying the active Aura tier and [G] Shockwave cooldown bar.
 */
public final class AuraHudOverlay {
    private AuraHudOverlay() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        AuraData data = AuraAttachments.get(mc.player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) return;

        AuraTier tier = tierOpt.get();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int x = 10;
        int y = screenH - 42;
        int w = 114;
        int h = 32;

        // Sleek obsidian card with ore-colored accent line
        graphics.fill(x, y, x + w, y + h, 0xBB10121A);
        int borderColor = 0xFF000000 | tier.midColor;
        graphics.fill(x, y, x + w, y + 2, borderColor);
        graphics.fill(x, y + h - 1, x + w, y + h, 0x88485578);

        // Item icon
        graphics.renderItem(ModItems.stackForTier(tier), x + 6, y + 8);

        // Label + status
        String title = switch (tier) {
            case IRON -> "IRON AURA";
            case GOLD -> "GOLD AURA";
            case DIAMOND -> "DIAMOND";
            case NETHERITE -> "NETHERITE";
        };
        graphics.drawString(mc.font, title, x + 28, y + 6, 0xFFFFFFFF, false);

        // Cooldown bar for [G]
        int barX = x + 28;
        int barY = y + 19;
        int barW = 78;
        int barH = 6;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF222532);

        float remain = data.cooldownProgress();
        int fillW = (int) (barW * (1.0f - remain));
        int fillColor = remain <= 0.0f ? (0xFF000000 | tier.midColor) : 0xFF8892AA;
        graphics.fill(barX, barY, barX + fillW, barY + barH, fillColor);

        String cdText = remain <= 0.0f ? "[G]" : String.format("%.1fs", data.cooldownTicks() / 20.0f);
        graphics.drawString(mc.font, cdText, x + 28 + barW - mc.font.width(cdText), y + 6, remain <= 0.0f ? (0xFF000000 | tier.accentColor) : 0xFFCCCCCC, false);
    }
}
