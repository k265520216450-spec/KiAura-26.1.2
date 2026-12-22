package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Clean bottom-left HUD showing equipped Aura tier, [F] Van Ki, [G] Shockwave, [I] Hoi tu anh sang,
 * active Combo indicator, and [O] RGB menu shortcut without blocking center crosshair.
 */
public final class AuraHudOverlay {
    private AuraHudOverlay() {}

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        AuraData data = ClientAuraState.get(mc.player.getUUID());
        if (data == null || data.equippedTier == null) return;

        Font font = mc.font;
        int x = 12;
        int h = mc.getWindow().getGuiScaledHeight();
        int y = h - 78;
        int panelW = 148;
        int panelH = 66;

        // Translucent dark backing with custom rim border
        g.fill(x - 3, y - 3, x + panelW + 3, y + panelH + 3, 0xA80B101B);
        int rim = AuraColors.argb(data.colors.rimRgb, 210);
        g.fill(x - 3, y - 3, x + panelW + 3, y - 2, rim);
        g.fill(x - 3, y + panelH + 2, x + panelW + 3, y + panelH + 3, rim);

        // Item icon + tier name + [O] hint
        g.renderItem(new ItemStack(data.equippedTier.getAuraItem()), x, y);
        g.drawString(font, data.equippedTier.displayNameVi, x + 20, y + 1, AuraColors.argb(data.colors.coreRgb, 255), true);
        g.drawString(font, Component.translatable("hud.kiaura.menu_hint"), x + 20, y + 10, 0xFFAABBD0, false);

        // Combo badge
        if (data.comboWindowTicks > 0) {
            int flash = (mc.player.tickCount % 6 < 3) ? data.colors.lightningRgb : data.colors.coreRgb;
            g.drawString(font, Component.translatable("hud.kiaura.combo"), x + 84, y + 1, AuraColors.argb(flash, 255), true);
        }

        // Skill bars: [F] Van Ki, [G] Shockwave, [I] Hoi tu anh sang
        drawSkillBar(g, font, x, y + 23, panelW, Component.translatable("hud.kiaura.ki_charge").getString(),
                data.kiCharge, 0, data.chargingKi, data.colors.bodyRgb, data.colors.coreRgb);

        float gMaxCd = Math.max(1, data.equippedTier.shockwaveCooldownTicks);
        float gFill = data.shockwaveCooldown > 0 ? 1.0f - data.shockwaveCooldown / gMaxCd : (data.chargingShockwave ? data.shockwaveCharge : 1.0f);
        drawSkillBar(g, font, x, y + 38, panelW, Component.translatable("hud.kiaura.shockwave").getString(),
                gFill, data.shockwaveCooldown, data.chargingShockwave, data.colors.rimRgb, data.colors.lightningRgb);

        float iMaxCd = Math.max(1, data.equippedTier.lightSphereCooldownTicks);
        float iFill = data.lightSphereCooldown > 0 ? 1.0f - data.lightSphereCooldown / iMaxCd : (data.chargingLightSphere ? data.lightSphereCharge : 1.0f);
        drawSkillBar(g, font, x, y + 53, panelW, Component.translatable("hud.kiaura.light_sphere").getString(),
                iFill, data.lightSphereCooldown, data.chargingLightSphere, data.colors.coreRgb, data.colors.lightningRgb);
    }

    private static void drawSkillBar(GuiGraphics g, Font font, int x, int y, int width,
                                     String label, float fillRatio, int cooldownTicks,
                                     boolean active, int colorRgb, int hiRgb) {
        int barW = width;
        int barH = 11;
        g.fill(x, y, x + barW, y + barH, 0x9918202E);

        float clamped = Math.max(0.0f, Math.min(1.0f, fillRatio));
        int fillW = (int) (barW * clamped);
        int fillColor = cooldownTicks > 0 ? 0xAA4A5568 : AuraColors.argb(active ? hiRgb : colorRgb, 225);
        g.fill(x, y, x + fillW, y + barH, fillColor);

        String status;
        if (cooldownTicks > 0) {
            status = String.format("%.1fs", cooldownTicks / 20.0f);
        } else if (active) {
            status = Component.translatable("hud.kiaura.charging").getString();
        } else {
            status = Component.translatable("hud.kiaura.ready").getString();
        }
        g.drawString(font, label, x + 3, y + 2, 0xFFFFFFFF, true);
        int sw = font.width(status);
        g.drawString(font, status, x + barW - sw - 3, y + 2, cooldownTicks > 0 ? 0xFFD0D8E4 : 0xFFFFFFE0, true);
    }
}
