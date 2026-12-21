package com.biznpp.kiaura.client.render;

import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraColors;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.item.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Optional;

public final class AuraHudOverlay {
    private AuraHudOverlay() {}

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        AuraData data = AuraAttachments.get(mc.player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) return;

        AuraTier tier = tierOpt.get();
        AuraColors resolved = data.resolvedColors(tier);
        int coreArgb = 0xFF000000 | resolved.coreColor();
        int bodyArgb = 0xFF000000 | resolved.bodyColor();
        int edgeArgb = 0xFF000000 | resolved.edgeColor();
        int sparkArgb = 0xFF000000 | resolved.sparkColor();

        int screenH = mc.getWindow().getGuiScaledHeight();
        int x = 10;
        int y = screenH - 56;
        int w = 136;
        int h = 46;

        graphics.fill(x, y, x + w, y + h, 0xCC10121A);
        graphics.fill(x, y, x + w, y + 2, bodyArgb);
        graphics.fill(x, y + h - 1, x + w, y + h, edgeArgb);

        graphics.item(ModItems.stackForTier(tier), x + 6, y + 14);

        String title = switch (tier) {
            case IRON -> "IRON";
            case GOLD -> "GOLD";
            case DIAMOND -> "DIAMOND";
            case NETHERITE -> "NETHERITE";
        };
        graphics.text(mc.font, title, x + 28, y + 5, 0xFFFFFFFF, false);

        float remain = data.cooldownProgress();
        boolean swCharging = data.shockwaveCharging();
        float holdRatio = data.shockwaveHoldRatio();

        String cdText;
        int cdColor;
        if (remain > 0.0f) {
            cdText = String.format("%.1fs", data.cooldownTicks() / 20.0f);
            cdColor = 0xFFCCCCCC;
        } else if (swCharging) {
            cdText = holdRatio >= 1.0f ? "MAX" : String.format("%d%%", Math.round(holdRatio * 100.0f));
            cdColor = holdRatio >= 1.0f ? coreArgb : sparkArgb;
        } else {
            cdText = "[G]";
            cdColor = sparkArgb;
        }
        graphics.text(mc.font, cdText, x + w - 8 - mc.font.width(cdText), y + 5, cdColor, false);

        // [G] Cooldown / Hold-to-charge bar
        int barX = x + 28;
        int barW = w - 36;
        graphics.fill(barX, y + 16, barX + barW, y + 21, 0xFF222532);
        if (swCharging && remain <= 0.0f) {
            int holdW = (int) (barW * holdRatio);
            graphics.fill(barX, y + 16, barX + holdW, y + 21, holdRatio >= 1.0f ? coreArgb : sparkArgb);
        } else {
            int fillW = (int) (barW * (1.0f - remain));
            graphics.fill(barX, y + 16, barX + fillW, y + 21, remain <= 0.0f ? bodyArgb : 0xFF8892AA);
        }

        // [F] Ki charge bar
        float chargeRatio = data.chargeRatio(tier);
        graphics.fill(barX, y + 25, barX + barW, y + 30, 0xFF222532);
        int chargeW = (int) (barW * chargeRatio);
        graphics.fill(barX, y + 25, barX + chargeW, y + 30, data.charging() ? sparkArgb : coreArgb);

        // Bottom status line: [F] steps + [R] barrier
        String kiLabel = String.format("[F] x%d", data.chargeSteps());
        graphics.text(mc.font, kiLabel, barX, y + 34,
            data.charging() ? sparkArgb : 0xFFD0D8EA, false);

        String barrierLabel = data.barrierEnabled() ? "[R] ON" : "[R] OFF";
        graphics.text(mc.font, barrierLabel, x + w - 8 - mc.font.width(barrierLabel), y + 34,
            data.barrierEnabled() ? 0xFF55FF88 : 0xFF7D8599, false);
    }
}
