package com.biznpp.kiaura.client.render;

import com.biznpp.kiaura.aura.AuraAttachments;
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
        int screenH = mc.getWindow().getGuiScaledHeight();
        int x = 10;
        int y = screenH - 56;
        int w = 136;
        int h = 46;

        graphics.fill(x, y, x + w, y + h, 0xCC10121A);
        graphics.fill(x, y, x + w, y + 2, 0xFF000000 | tier.midColor);
        graphics.fill(x, y + h - 1, x + w, y + h, 0x88485578);

        graphics.item(ModItems.stackForTier(tier), x + 6, y + 14);

        String title = switch (tier) {
            case IRON -> "IRON";
            case GOLD -> "GOLD";
            case DIAMOND -> "DIAMOND";
            case NETHERITE -> "NETHERITE";
        };
        graphics.text(mc.font, title, x + 28, y + 5, 0xFFFFFFFF, false);

        float remain = data.cooldownProgress();
        String cdText = remain <= 0.0f ? "[G]" : String.format("%.1fs", data.cooldownTicks() / 20.0f);
        graphics.text(mc.font, cdText, x + w - 8 - mc.font.width(cdText), y + 5,
            remain <= 0.0f ? (0xFF000000 | tier.accentColor) : 0xFFCCCCCC, false);

        // [G] Cooldown bar
        int barX = x + 28;
        int barW = w - 36;
        graphics.fill(barX, y + 16, barX + barW, y + 21, 0xFF222532);
        int fillW = (int) (barW * (1.0f - remain));
        graphics.fill(barX, y + 16, barX + fillW, y + 21,
            remain <= 0.0f ? (0xFF000000 | tier.midColor) : 0xFF8892AA);

        // [F] Ki charge bar
        float chargeRatio = data.chargeRatio(tier);
        graphics.fill(barX, y + 25, barX + barW, y + 30, 0xFF222532);
        int chargeW = (int) (barW * chargeRatio);
        int chargeColor = data.charging() ? (0xFF000000 | tier.accentColor) : (0xFF000000 | tier.coreColor);
        graphics.fill(barX, y + 25, barX + chargeW, y + 30, chargeColor);

        // Bottom status line: [F] steps + [R] barrier
        String kiLabel = String.format("[F] x%d", data.chargeSteps());
        graphics.text(mc.font, kiLabel, barX, y + 34,
            data.charging() ? (0xFF000000 | tier.accentColor) : 0xFFD0D8EA, false);

        String barrierLabel = data.barrierEnabled() ? "[R] ON" : "[R] OFF";
        graphics.text(mc.font, barrierLabel, x + w - 8 - mc.font.width(barrierLabel), y + 34,
            data.barrierEnabled() ? 0xFF55FF88 : 0xFF7D8599, false);
    }
}
