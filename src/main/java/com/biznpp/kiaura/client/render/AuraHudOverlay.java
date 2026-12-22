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
        int y = screenH - 76;
        int w = 176;
        int h = 66;

        graphics.fill(x, y, x + w, y + h, 0xCC10121A);
        graphics.fill(x, y, x + w, y + 2, bodyArgb);
        graphics.fill(x, y + h - 1, x + w, y + h, edgeArgb);

        graphics.item(ModItems.stackForTier(tier), x + 6, y + 22);

        String title = switch (tier) {
            case DIRT -> "DIRT";
            case STONE -> "STONE";
            case COPPER -> "COPPER";
            case IRON -> "IRON";
            case GOLD -> "GOLD";
            case DIAMOND -> "DIAMOND";
            case EMERALD -> "EMERALD";
            case NETHERITE -> "NETHERITE";
        };
        graphics.text(mc.font, title, x + 28, y + 5, 0xFFFFFFFF, false);

        boolean unlocked = data.manaFlightActive() && data.chargeTicks() > 0;
        boolean canUseSw = unlocked && data.chargeTicks() >= tier.minShockwaveMana();
        float remain = data.cooldownProgress();
        boolean swCharging = data.shockwaveCharging();
        float holdRatio = data.shockwaveHoldRatio();
        boolean lsCharging = data.lightSphereCharging();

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
            cdColor = canUseSw ? sparkArgb : 0xFF7D8599;
        }
        graphics.text(mc.font, cdText, x + w - 8 - mc.font.width(cdText), y + 5, cdColor, false);

        int barX = x + 28;
        int barW = w - 36;

        // Thanh [G]: Xung Kich
        graphics.fill(barX, y + 16, barX + barW, y + 21, 0xFF222532);
        if (swCharging && remain <= 0.0f) {
            int holdW = (int) (barW * holdRatio);
            graphics.fill(barX, y + 16, barX + holdW, y + 21, holdRatio >= 1.0f ? coreArgb : sparkArgb);
        } else {
            int fillW = (int) (barW * (1.0f - remain));
            int swBarCol = (remain <= 0.0f && canUseSw) ? bodyArgb : 0xFF5A6378;
            graphics.fill(barX, y + 16, barX + fillW, y + 21, swBarCol);
        }

        // Thanh [F]: Mana / Ki (100% moi mo khoa bay & ky nang)
        float chargeRatio = data.chargeRatio(tier);
        graphics.fill(barX, y + 25, barX + barW, y + 30, 0xFF222532);
        int chargeW = (int) (barW * chargeRatio);
        int manaCol = data.charging() ? sparkArgb : (unlocked ? 0xFF38BDF8 : 0xFFF59E0B);
        graphics.fill(barX, y + 25, barX + chargeW, y + 30, manaCol);

        // Thanh [I]: Hoi tu Qua Cau Anh Sang theo dung thoi gian max cua tung bac
        graphics.fill(barX, y + 34, barX + barW, y + 39, 0xFF222532);
        if (lsCharging) {
            float lsRatio = data.lightSphereRatio(tier);
            int lsW = Math.max(4, (int) (barW * lsRatio));
            graphics.fill(barX, y + 34, barX + lsW, y + 39, lsRatio >= 1.0f ? sparkArgb : bodyArgb);
        }

        // Dong 1 duoi thanh: % Mana + [I] + [R]
        int manaPct = Math.round(chargeRatio * 100.0f);
        String kiLabel = String.format("[F] %d%%", manaPct);
        graphics.text(mc.font, kiLabel, barX, y + 43,
            data.charging() ? sparkArgb : (unlocked ? 0xFF7DD3FC : 0xFFD0D8EA), false);

        String lsLabel = lsCharging
            ? String.format("[I] %.1fs", data.lightSphereTicks() / 20.0f)
            : "[I]";
        graphics.text(mc.font, lsLabel, barX + (barW - mc.font.width(lsLabel)) / 2, y + 43,
            lsCharging ? coreArgb : (unlocked ? 0xFFD0D8EA : 0xFF6B7280), false);

        String barrierLabel = data.barrierEnabled() ? "[R] ON" : "[R] OFF";
        graphics.text(mc.font, barrierLabel, x + w - 8 - mc.font.width(barrierLabel), y + 43,
            data.barrierEnabled() ? 0xFF55FF88 : 0xFF7D8599, false);

        // Dong 2 duoi thanh: Trang thai Bay + Giap
        String flyLabel = unlocked ? "BAY: MO" : "BAY: KHOA (F=100%)";
        graphics.text(mc.font, flyLabel, barX, y + 53,
            unlocked ? 0xFF4ADE80 : 0xFF94A3B8, false);

        String armorLabel = String.format("+%dG", (int) tier.bonusArmor);
        graphics.text(mc.font, armorLabel, x + w - 8 - mc.font.width(armorLabel), y + 53,
            0xFFFDE68A, false);
    }
}
