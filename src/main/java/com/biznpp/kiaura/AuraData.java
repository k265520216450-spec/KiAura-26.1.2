package com.biznpp.kiaura;

import net.minecraft.nbt.CompoundTag;

public final class AuraData {
    public AuraTier equippedTier = null;
    public AuraColors colors = AuraColors.defaultColors();

    public boolean chargingKi = false;          // [F] Van Ki / Flight
    public float kiCharge = 0.0f;               // 0..1

    public boolean chargingShockwave = false;   // [G] Shockwave hold
    public float shockwaveCharge = 0.0f;        // 0..1
    public int shockwaveCooldown = 0;           // ticks

    public boolean chargingLightSphere = false; // [I] Hoi tu anh sang hold
    public float lightSphereCharge = 0.0f;      // 0..1
    public int lightSphereCooldown = 0;         // ticks

    public int comboWindowTicks = 0;            // >0 when Ki active/recent burst

    public void equip(AuraTier tier) {
        this.equippedTier = tier;
        if (tier != null) {
            this.colors.copyFrom(tier.defaultColors);
        }
        this.chargingKi = false;
        this.kiCharge = 0.0f;
        this.chargingShockwave = false;
        this.shockwaveCharge = 0.0f;
        this.chargingLightSphere = false;
        this.lightSphereCharge = 0.0f;
    }

    public void resetColorsToTier() {
        if (equippedTier != null) {
            colors.copyFrom(equippedTier.defaultColors);
        } else {
            colors.copyFrom(AuraColors.defaultColors());
        }
    }

    public void copyFrom(AuraData other) {
        this.equippedTier = other.equippedTier;
        this.colors.copyFrom(other.colors);
        this.chargingKi = other.chargingKi;
        this.kiCharge = other.kiCharge;
        this.chargingShockwave = other.chargingShockwave;
        this.shockwaveCharge = other.shockwaveCharge;
        this.shockwaveCooldown = other.shockwaveCooldown;
        this.chargingLightSphere = other.chargingLightSphere;
        this.lightSphereCharge = other.lightSphereCharge;
        this.lightSphereCooldown = other.lightSphereCooldown;
        this.comboWindowTicks = other.comboWindowTicks;
    }

    public CompoundTag saveToTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Tier", equippedTier == null ? "" : equippedTier.id);
        tag.putInt("CoreRgb", colors.coreRgb);
        tag.putInt("BodyRgb", colors.bodyRgb);
        tag.putInt("RimRgb", colors.rimRgb);
        tag.putInt("LightningRgb", colors.lightningRgb);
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
    }
}
