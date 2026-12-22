package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraTier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** HUD siêu gọn góc trên trái (dưới dòng FPS), không che tim máu, hotbar hay chat. */
public final class AuraHudOverlay {
    private AuraHudOverlay() {}

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        AuraData data = ClientAuraState.get(mc.player.getUUID());
        if (data == null || data.equippedTier == null) return;

        AuraTier tier = data.equippedTier;
        AuraColors colors = AuraColors.forTier(tier.ordinal());
        Font font = mc.font;

        int x = 6;
        int y = 14;
        int panelW = 126;
        int panelH = 59;
        boolean isCombo = data.chargingKi || data.comboWindowTicks > 0;

        int rim = AuraColors.argb(colors.rimRgb, 215);
        drawFramedBox(g, x, y, panelW, panelH, 0xA80B101B, rim);

        // Hàng đầu: icon + tên bậc + bậc x/8 / COMBO
        g.item(new ItemStack(tier.getAuraItem()), x + 1, y + 1);
        g.text(font, tier.displayNameVi, x + 20, y + 1, AuraColors.argb(colors.coreRgb, 255), true);
        g.text(font, "Bậc " + (tier.ordinal() + 1) + "/8", x + 20, y + 10, 0xFFCBD5E1, false);
        if (data.comboWindowTicks > 0) {
            int flash = (mc.player.tickCount % 6 < 3) ? colors.lightningRgb : colors.coreRgb;
            String cb = "COMBO!";
            g.text(font, cb, x + panelW - font.width(cb) - 2, y + 10, AuraColors.argb(flash, 255), true);
        }

        // 3 thanh kỹ năng gọn (cao 9px)
        float kiRatio = data.kiChargeRatio();
        String kiTxt = data.chargingKi ? String.format("%.0f%%", kiRatio * 100.0f)
                : (kiRatio > 0.02f ? String.format("%.0f%%", kiRatio * 100.0f) : "SẴN");
        drawSkillBar(g, font, x + 1, y + 19, panelW - 2, "[F] Ki", kiRatio, 0, data.chargingKi,
                kiTxt, colors.bodyRgb, colors.coreRgb);

        float gMaxCd = Math.max(1, tier.shockwaveCooldownTicks);
        float gRatio = data.shockwaveHoldRatio();
        float gFill = data.shockwaveCooldown > 0
                ? 1.0f - data.shockwaveCooldown / gMaxCd
                : (data.chargingShockwave ? gRatio : 1.0f);
        String gTxt = data.shockwaveCooldown > 0
                ? String.format("%.1fs", data.shockwaveCooldown / 20.0f)
                : (data.chargingShockwave ? String.format("%.0f%%", gRatio * 100.0f) : "SẴN");
        drawSkillBar(g, font, x + 1, y + 29, panelW - 2, "[G] Xung", gFill, data.shockwaveCooldown,
                data.chargingShockwave, gTxt, colors.rimRgb, colors.lightningRgb);

        float iMaxCd = Math.max(1, tier.lightSphereCooldownTicks);
        float iRadRatio = data.lightSphereRadiusRatio();
        float iFill = data.lightSphereCooldown > 0
                ? 1.0f - data.lightSphereCooldown / iMaxCd
                : (data.chargingLightSphere ? iRadRatio : 1.0f);
        String iTxt = data.lightSphereCooldown > 0
                ? String.format("%.1fs", data.lightSphereCooldown / 20.0f)
                : (data.chargingLightSphere ? String.format("%.1fs", data.lightSphereHoldTicks / 20.0f) : "SẴN");
        drawSkillBar(g, font, x + 1, y + 39, panelW - 2, "[I] Cầu", iFill, data.lightSphereCooldown,
                data.chargingLightSphere, iTxt, colors.coreRgb, colors.lightningRgb);

        // Đáy: trạng thái rào chắn [B] + phím mở [O]
        String bTxt;
        int bCol;
        if (!tier.hasInherited(AuraTier.IRON)) {
            bTxt = "[B] Sắt+";
            bCol = 0xFF8896AA;
        } else if (data.barrierEnabled) {
            bTxt = String.format("[B] BẬT %.0fm", tier.barrierRadius);
            bCol = AuraColors.argb(colors.coreRgb, 255);
        } else {
            bTxt = "[B] TẮT";
            bCol = 0xFFB0B8C8;
        }
        g.text(font, bTxt, x + 2, y + 50, bCol, true);
        String oHint = "[O] Xem";
        g.text(font, oHint, x + panelW - font.width(oHint) - 2, y + 50, 0xFFAABBD0, false);

        // Bảng ST / BK gọn nổi ngay dưới HUD khi giữ tụ [I]
        if (data.chargingLightSphere) {
            int popY = y + panelH + 6;
            int popH = 22;
            float dmgRatio = data.lightSphereDamageRatio();
            boolean dmgMaxed = dmgRatio >= 1.0f;
            int popBorder = dmgMaxed && (mc.player.tickCount % 6 < 3)
                    ? 0xFFFFE57F
                    : AuraColors.argb(colors.lightningRgb, 235);
            drawFramedBox(g, x, popY, panelW, popH, 0xC40B101B, popBorder);

            double curDmg = tier.computeLightSphereDamage(data.lightSphereHoldTicks, isCombo);
            double curRad = tier.computeLightSphereRadius(data.lightSphereHoldTicks, isCombo);
            String dStr = String.format("ST %.0f", curDmg) + (dmgMaxed ? " MAX" : "");
            String rStr = String.format("BK %.0fm", curRad);
            g.text(font, dStr, x + 2, popY + 1, dmgMaxed ? 0xFFFFE57F : 0xFFFFB86B, true);
            g.text(font, rStr, x + panelW - font.width(rStr) - 2, popY + 1, 0xFF9EE8FF, true);

            drawMiniBar(g, x + 2, popY + 11, panelW - 4, 4, dmgRatio, dmgMaxed ? 0xFFFFE57F : 0xFFFFA726);
            drawMiniBar(g, x + 2, popY + 17, panelW - 4, 4, iRadRatio, AuraColors.argb(colors.coreRgb, 255));
        }
    }

    private static void drawFramedBox(GuiGraphicsExtractor g, int x, int y, int w, int h, int bgColor, int borderColor) {
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, bgColor);
        g.fill(x - 2, y - 2, x + w + 2, y - 1, borderColor);
        g.fill(x - 2, y + h + 1, x + w + 2, y + h + 2, borderColor);
        g.fill(x - 2, y - 2, x - 1, y + h + 2, borderColor);
        g.fill(x + w + 1, y - 2, x + w + 2, y + h + 2, borderColor);
    }

    private static void drawMiniBar(GuiGraphicsExtractor g, int x, int y, int w, int h, float ratio, int color) {
        g.fill(x, y, x + w, y + h, 0x9918202E);
        int fillW = (int) (w * Math.max(0.0f, Math.min(1.0f, ratio)));
        if (fillW > 0) g.fill(x, y, x + fillW, y + h, color);
    }

    private static void drawSkillBar(GuiGraphicsExtractor g, Font font, int x, int y, int width,
                                     String label, float fillRatio, int cooldownTicks,
                                     boolean active, String status, int colorRgb, int hiRgb) {
        int barH = 9;
        g.fill(x, y, x + width, y + barH, 0x9918202E);
        float clamped = Math.max(0.0f, Math.min(1.0f, fillRatio));
        int fillW = (int) (width * clamped);
        int fillColor = cooldownTicks > 0 ? 0xAA4A5568 : AuraColors.argb(active ? hiRgb : colorRgb, 225);
        g.fill(x, y, x + fillW, y + barH, fillColor);
        g.text(font, label, x + 2, y + 1, 0xFFFFFFFF, true);
        g.text(font, status, x + width - font.width(status) - 2, y + 1,
                cooldownTicks > 0 ? 0xFFD0D8E4 : 0xFFFFFFE0, true);
    }
}
