package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraTier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * HUD góc dưới trái hiển thị bậc Hào Quang, [F] Vận Ki, [G] Sóng xung kích,
 * [I] Mặt Trời mini (kèm bảng đo ST/BK trực tiếp khi tụ), rào chắn [B] và Combo.
 */
public final class AuraHudOverlay {
    private AuraHudOverlay() {}

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        AuraData data = ClientAuraState.get(mc.player.getUUID());
        if (data == null || data.equippedTier == null) return;

        AuraTier tier = data.equippedTier;
        Font font = mc.font;
        int x = 12;
        int h = mc.getWindow().getGuiScaledHeight();
        int panelW = 196;
        int panelH = 82;
        int y = h - panelH - 13;
        boolean isCombo = data.chargingKi || data.comboWindowTicks > 0;

        // Nền tối trong mờ + viền 4 cạnh theo màu rimRgb
        int rim = AuraColors.argb(data.colors.rimRgb, 210);
        drawFramedBox(g, x, y, panelW, panelH, 0xA80B101B, rim);

        // Icon + tên bậc + gợi ý mở menu [O]
        g.item(new ItemStack(tier.getAuraItem()), x, y + 1);
        g.text(font, tier.displayNameVi, x + 20, y + 1, AuraColors.argb(data.colors.coreRgb, 255), true);
        g.text(font, Component.translatable("hud.kiaura.menu_hint"), x + 20, y + 11, 0xFFAABBD0, false);

        // Nhãn COMBO canh lề phải tránh đè tên bậc dài
        if (data.comboWindowTicks > 0) {
            Component combo = Component.translatable("hud.kiaura.combo");
            int flash = (mc.player.tickCount % 6 < 3) ? data.colors.lightningRgb : data.colors.coreRgb;
            g.text(font, combo, x + panelW - font.width(combo), y + 1, AuraColors.argb(flash, 255), true);
        }

        // Thanh [F] Vận Ki
        float kiRatio = data.kiChargeRatio();
        String kiStatus;
        if (data.chargingKi) {
            kiStatus = String.format("Gồng %.0f%%", kiRatio * 100.0f);
        } else if (kiRatio > 0.01f) {
            kiStatus = String.format("%.0f%%", kiRatio * 100.0f);
        } else {
            kiStatus = Component.translatable("hud.kiaura.ready").getString();
        }
        drawSkillBar(g, font, x, y + 23, panelW,
                Component.translatable("hud.kiaura.ki_charge").getString(),
                kiRatio, 0, data.chargingKi, kiStatus, data.colors.bodyRgb, data.colors.coreRgb);

        // Thanh [G] Sóng xung kích
        float gMaxCd = Math.max(1, tier.shockwaveCooldownTicks);
        float gRatio = data.shockwaveHoldRatio();
        float gFill = data.shockwaveCooldown > 0
                ? 1.0f - data.shockwaveCooldown / gMaxCd
                : (data.chargingShockwave ? gRatio : 1.0f);
        String gStatus = data.shockwaveCooldown > 0
                ? String.format("%.1fs", data.shockwaveCooldown / 20.0f)
                : (data.chargingShockwave
                    ? String.format("%.0f%% %.0fm", gRatio * 100.0f, tier.computeShockwaveRadius(gRatio, isCombo))
                    : Component.translatable("hud.kiaura.ready").getString());
        drawSkillBar(g, font, x, y + 37, panelW,
                Component.translatable("hud.kiaura.shockwave").getString(),
                gFill, data.shockwaveCooldown, data.chargingShockwave, gStatus, data.colors.rimRgb, data.colors.lightningRgb);

        // Thanh [I] Quả cầu Mặt Trời mini
        float iMaxCd = Math.max(1, tier.lightSphereCooldownTicks);
        float iRadRatio = data.lightSphereRadiusRatio();
        float iFill = data.lightSphereCooldown > 0
                ? 1.0f - data.lightSphereCooldown / iMaxCd
                : (data.chargingLightSphere ? iRadRatio : 1.0f);
        String iStatus = data.lightSphereCooldown > 0
                ? String.format("%.1fs", data.lightSphereCooldown / 20.0f)
                : (data.chargingLightSphere
                    ? String.format("Tụ %.1fs", data.lightSphereHoldTicks / 20.0f)
                    : Component.translatable("hud.kiaura.ready").getString());
        drawSkillBar(g, font, x, y + 51, panelW,
                Component.translatable("hud.kiaura.light_sphere").getString(),
                iFill, data.lightSphereCooldown, data.chargingLightSphere, iStatus, data.colors.coreRgb, data.colors.lightningRgb);

        // Dòng trạng thái rào chắn [B] + số thứ tự bậc
        String barrierText;
        int barrierColor;
        if (!tier.hasInherited(AuraTier.IRON)) {
            barrierText = "[B] Rào chắn: Mở ở bậc Sắt";
            barrierColor = 0xFF8896AA;
        } else if (data.barrierEnabled) {
            barrierText = String.format("[B] Rào chắn: BẬT (%.1fm)", tier.barrierRadius);
            barrierColor = AuraColors.argb(data.colors.coreRgb, 255);
        } else {
            barrierText = "[B] Rào chắn: TẮT";
            barrierColor = 0xFFB0B8C8;
        }
        g.text(font, barrierText, x + 2, y + 68, barrierColor, true);

        String tierIdx = "Bậc " + (tier.ordinal() + 1) + "/8";
        g.text(font, tierIdx, x + panelW - font.width(tierIdx) - 2, y + 68, 0xFFD0DCEB, true);

        // Bảng đo chi tiết ST / BK nổi ngay phía trên HUD khi đang giữ tụ [I]
        if (data.chargingLightSphere) {
            int popH = 25;
            int popY = y - popH - 11;
            float dmgRatio = data.lightSphereDamageRatio();
            boolean dmgMaxed = dmgRatio >= 1.0f;
            int popBorder = dmgMaxed && (mc.player.tickCount % 6 < 3)
                    ? 0xFFFFE57F
                    : AuraColors.argb(data.colors.lightningRgb, 235);
            drawFramedBox(g, x, popY, panelW, popH, 0xC40B101B, popBorder);

            double curDmg = tier.computeLightSphereDamage(data.lightSphereHoldTicks, isCombo);
            double curRad = tier.computeLightSphereRadius(data.lightSphereHoldTicks, isCombo);
            String dmgLine = String.format("ST: %.0f/%.0f%s", curDmg, tier.lightSphereMaxDamage, dmgMaxed ? " (MAX)" : "");
            String radLine = String.format("BK: %.0f/%.0fm", curRad, tier.lightSphereMaxRadius);

            g.text(font, dmgLine, x + 2, popY + 2, dmgMaxed ? 0xFFFFE57F : 0xFFFFB86B, true);
            g.text(font, radLine, x + panelW - font.width(radLine) - 2, popY + 2, 0xFF9EE8FF, true);

            // Thanh trên: tiến độ Sát thương (khóa trần 500)
            drawMiniBar(g, x + 2, popY + 13, panelW - 4, 4, dmgRatio, dmgMaxed ? 0xFFFFE57F : 0xFFFFA726);
            // Thanh dưới: tiến độ Bán kính nổ & sóng (phình tới max 100m)
            drawMiniBar(g, x + 2, popY + 19, panelW - 4, 4, iRadRatio, AuraColors.argb(data.colors.coreRgb, 255));
        }
    }

    private static void drawFramedBox(GuiGraphicsExtractor g, int x, int y, int w, int h, int bgColor, int borderColor) {
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, bgColor);
        g.fill(x - 3, y - 3, x + w + 3, y - 2, borderColor);
        g.fill(x - 3, y + h + 2, x + w + 3, y + h + 3, borderColor);
        g.fill(x - 3, y - 3, x - 2, y + h + 3, borderColor);
        g.fill(x + w + 2, y - 3, x + w + 3, y + h + 3, borderColor);
    }

    private static void drawMiniBar(GuiGraphicsExtractor g, int x, int y, int w, int h, float ratio, int color) {
        g.fill(x, y, x + w, y + h, 0x9918202E);
        int fillW = (int) (w * Math.max(0.0f, Math.min(1.0f, ratio)));
        if (fillW > 0) {
            g.fill(x, y, x + fillW, y + h, color);
        }
    }

    private static void drawSkillBar(GuiGraphicsExtractor g, Font font, int x, int y, int width,
                                     String label, float fillRatio, int cooldownTicks,
                                     boolean active, String status, int colorRgb, int hiRgb) {
        int barH = 11;
        g.fill(x, y, x + width, y + barH, 0x9918202E);

        float clamped = Math.max(0.0f, Math.min(1.0f, fillRatio));
        int fillW = (int) (width * clamped);
        int fillColor = cooldownTicks > 0 ? 0xAA4A5568 : AuraColors.argb(active ? hiRgb : colorRgb, 225);
        g.fill(x, y, x + fillW, y + barH, fillColor);

        g.text(font, label, x + 3, y + 2, 0xFFFFFFFF, true);
        int sw = font.width(status);
        g.text(font, status, x + width - sw - 3, y + 2, cooldownTicks > 0 ? 0xFFD0D8E4 : 0xFFFFFFE0, true);
    }
}
