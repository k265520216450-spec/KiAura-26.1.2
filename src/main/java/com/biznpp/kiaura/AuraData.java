package com.biznpp.kiaura;

import net.minecraft.nbt.CompoundTag;

public final class AuraData {
    public AuraTier equippedTier = null;
    public AuraColors colors = AuraColors.defaultColors();

    public boolean chargingKi = false;          // [F] Van Ki / Bay / Xung luc
    public float kiCharge = 0.0f;               // 0..1
    public int kiChargeTicks = 0;               // So tick dang gong [F]

    public boolean chargingShockwave = false;   // [G] Giu song xung kich
    public float shockwaveCharge = 0.0f;        // 0..1
    public int shockwaveHoldTicks = 0;          // So tick dang giu [G]
    public int shockwaveCooldown = 0;           // ticks

    public boolean chargingLightSphere = false; // [I] Giu qua cau Mat Troi mini
    public float lightSphereCharge = 0.0f;      // 0..1 (theo tien do ban kinh)
    public int lightSphereHoldTicks = 0;        // Dem lien tuc de vu no & qua cau phinh to dan
    public int lightSphereCooldown = 0;         // ticks

    public boolean barrierEnabled = true;       // Rao chan day quai (tu bac Sat tro len)
    public int pulseCooldown = 0;               // Nhip xung luc [F] / hoi mau (Ngoc Luc Bao+)
    public int comboWindowTicks = 0;            // >0 khi Ki dang kich hoat / vua dung chieu

    public void equip(AuraTier tier) {
        this.equippedTier = tier;
        if (tier != null) {
            this.colors.copyFrom(tier.defaultColors);
        }
        this.chargingKi = false;
        this.kiCharge = 0.0f;
        this.kiChargeTicks = 0;
        this.chargingShockwave = false;
        this.shockwaveCharge = 0.0f;
        this.shockwaveHoldTicks = 0;
        this.chargingLightSphere = false;
        this.lightSphereCharge = 0.0f;
        this.lightSphereHoldTicks = 0;
        this.pulseCooldown = 0;
    }

    public void resetColorsToTier() {
        if (equippedTier != null) {
            colors.copyFrom(equippedTier.defaultColors);
        } else {
            colors.copyFrom(AuraColors.defaultColors());
        }
    }

    public float kiChargeRatio() {
        if (equippedTier != null) {
            return Math.min(1.0f, (float) kiChargeTicks / Math.max(1, equippedTier.maxChargeTicks));
        }
        return Math.max(0.0f, Math.min(1.0f, kiCharge));
    }

    public float shockwaveHoldRatio() {
        return Math.min(1.0f, (float) shockwaveHoldTicks / AuraTier.MAX_SHOCKWAVE_HOLD_TICKS);
    }

    public float lightSphereDamageRatio() {
        return Math.min(1.0f, (float) lightSphereHoldTicks / AuraTier.LIGHT_SPHERE_DAMAGE_FULL_TICKS);
    }

    public float lightSphereRadiusRatio() {
        return Math.min(1.0f, (float) lightSphereHoldTicks / AuraTier.LIGHT_SPHERE_RADIUS_MAX_TICKS);
    }

    public void copyFrom(AuraData other) {
        this.equippedTier = other.equippedTier;
        this.colors.copyFrom(other.colors);
        this.chargingKi = other.chargingKi;
        this.kiCharge = other.kiCharge;
        this.kiChargeTicks = other.kiChargeTicks;
        this.chargingShockwave = other.chargingShockwave;
        this.shockwaveCharge = other.shockwaveCharge;
        this.shockwaveHoldTicks = other.shockwaveHoldTicks;
        this.shockwaveCooldown = other.shockwaveCooldown;
        this.chargingLightSphere = other.chargingLightSphere;
        this.lightSphereCharge = other.lightSphereCharge;
        this.lightSphereHoldTicks = other.lightSphereHoldTicks;
        this.lightSphereCooldown = other.lightSphereCooldown;
        this.barrierEnabled = other.barrierEnabled;
        this.pulseCooldown = other.pulseCooldown;
        this.comboWindowTicks = other.comboWindowTicks;
    }

    public CompoundTag saveToTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Tier", equippedTier == null ? "" : equippedTier.id);
        tag.putInt("CoreRgb", colors.coreRgb);
        tag.putInt("BodyRgb", colors.bodyRgb);
        tag.putInt("RimRgb", colors.rimRgb);
        tag.putInt("LightningRgb", colors.lightningRgb);
        tag.putInt("BarrierEnabled", barrierEnabled ? 1 : 0);
        return tag;
    }

    public void loadFromTag(CompoundTag tag) {
        String id = tag.getStringOr("Tier", "");
        this.equippedTier = AuraTier.byId(id);
        if (tag.contains("CoreRgb")) {
            this.colors = new AuraColors(
                    tag.getIntOr("CoreRgb", AuraColors.PRESETS[0].coreRgb()),
                    tag.getIntOr("BodyRgb", AuraColors.PRESETS[0].bodyRgb()),
                    tag.getIntOr("RimRgb", AuraColors.PRESETS[0].rimRgb()),
                    tag.getIntOr("LightningRgb", AuraColors.PRESETS[0].lightningRgb())
            );
        } else if (this.equippedTier != null) {
            this.colors.copyFrom(this.equippedTier.defaultColors);
        }
        this.barrierEnabled = tag.getIntOr("BarrierEnabled", 1) != 0;
    }
}
