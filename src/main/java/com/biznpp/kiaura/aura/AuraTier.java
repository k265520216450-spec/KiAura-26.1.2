package com.biznpp.kiaura.aura;

import net.minecraft.world.item.Rarity;

import java.util.Optional;

public enum AuraTier {
    IRON(
        "iron_aura",
        25.0f, 30.0f, 12.0, 120,
        8.0, 2.0, 0.20, 0.055f,
        1.0, 0.15,
        200, 1.5f, 0.25, 0.003f,
        2, 2.35f, 0,
        0xB8D4F2, 0x5682BA, 0x26446E, 0x82B4EC, 0x162942,
        Rarity.UNCOMMON, false, false, false
    ),
    GOLD(
        "gold_aura",
        50.0f, 60.0f, 22.0, 160,
        16.0, 4.0, 0.35, 0.075f,
        1.7, 0.30,
        260, 2.5f, 0.5, 0.0045f,
        3, 2.70f, 0,
        0xFFB300, 0xE66400, 0x9E2600, 0xFFD000, 0x6E1000,
        Rarity.RARE, false, false, false
    ),
    DIAMOND(
        "diamond_aura",
        75.0f, 95.0f, 35.0, 200,
        30.0, 7.5, 0.55, 0.10f,
        2.4, 0.55,
        320, 4.0f, 0.75, 0.006f,
        4, 3.15f, 3,
        0x7FB8DB, 0x225B8C, 0x102945, 0x4B91BD, 0x081526,
        Rarity.EPIC, false, true, false
    ),
    NETHERITE(
        "netherite_aura",
        100.0f, 137.5f, 50.0, 260,
        50.0, 12.5, 0.80, 0.13f,
        3.0, 0.90,
        400, 6.0f, 1.25, 0.008f,
        5, 3.65f, 6,
        0x8A5699, 0x4A2259, 0x5C1922, 0xC75B2A, 0x160A1C,
        Rarity.EPIC, true, true, true
    );

    public static final int MAX_SHOCKWAVE_HOLD_TICKS = 40;
    public static final double MAX_LIGHT_SPHERE_RADIUS = 50.0;

    public final String itemName;
    public final float shockwaveDamage;
    public final float chargeBurstDamage;
    public final double shockwaveRadius;
    public final int cooldownTicks;
    public final double bonusHealth;
    public final double bonusAttackDamage;
    public final double bonusSpeedMultiplier;
    public final float flySpeed;
    public final double barrierRadius;
    public final double knockbackResistance;
    public final int maxChargeTicks;
    public final float chargeDamageStep;
    public final double chargeAttackStep;
    public final float chargeFlySpeedStep;
    public final int flameLayers;
    public final float flameHeight;
    public final int lightningArcs;
    public final int coreColor;
    public final int midColor;
    public final int outerColor;
    public final int accentColor;
    public final int deepColor;
    public final Rarity rarity;
    public final boolean fireResistant;
    public final boolean slowsEnemies;
    public final boolean ignitesEnemies;

    AuraTier(
        String itemName,
        float shockwaveDamage,
        float chargeBurstDamage,
        double shockwaveRadius,
        int cooldownTicks,
        double bonusHealth,
        double bonusAttackDamage,
        double bonusSpeedMultiplier,
        float flySpeed,
        double barrierRadius,
        double knockbackResistance,
        int maxChargeTicks,
        float chargeDamageStep,
        double chargeAttackStep,
        float chargeFlySpeedStep,
        int flameLayers,
        float flameHeight,
        int lightningArcs,
        int coreColor,
        int midColor,
        int outerColor,
        int accentColor,
        int deepColor,
        Rarity rarity,
        boolean fireResistant,
        boolean slowsEnemies,
        boolean ignitesEnemies
    ) {
        this.itemName = itemName;
        this.shockwaveDamage = shockwaveDamage;
        this.chargeBurstDamage = chargeBurstDamage;
        this.shockwaveRadius = shockwaveRadius;
        this.cooldownTicks = cooldownTicks;
        this.bonusHealth = bonusHealth;
        this.bonusAttackDamage = bonusAttackDamage;
        this.bonusSpeedMultiplier = bonusSpeedMultiplier;
        this.flySpeed = flySpeed;
        this.barrierRadius = barrierRadius;
        this.knockbackResistance = knockbackResistance;
        this.maxChargeTicks = maxChargeTicks;
        this.chargeDamageStep = chargeDamageStep;
        this.chargeAttackStep = chargeAttackStep;
        this.chargeFlySpeedStep = chargeFlySpeedStep;
        this.flameLayers = flameLayers;
        this.flameHeight = flameHeight;
        this.lightningArcs = lightningArcs;
        this.coreColor = coreColor;
        this.midColor = midColor;
        this.outerColor = outerColor;
        this.accentColor = accentColor;
        this.deepColor = deepColor;
        this.rarity = rarity;
        this.fireResistant = fireResistant;
        this.slowsEnemies = slowsEnemies;
        this.ignitesEnemies = ignitesEnemies;
    }

    public float chargePulseDamage() {
        return switch (this) {
            case IRON -> 1.0f;
            case GOLD -> 1.25f;
            case DIAMOND -> 1.5f;
            case NETHERITE -> 2.0f;
        };
    }

    public static Optional<AuraTier> fromId(String id) {
        if (id == null || id.isEmpty()) return Optional.empty();
        for (AuraTier tier : values()) {
            if (tier.itemName.equals(id) || ("kiaura:" + tier.itemName).equals(id)) {
                return Optional.of(tier);
            }
        }
        return Optional.empty();
    }

    public static float red(int rgb) { return ((rgb >> 16) & 0xFF) / 255.0f; }
    public static float green(int rgb) { return ((rgb >> 8) & 0xFF) / 255.0f; }
    public static float blue(int rgb) { return (rgb & 0xFF) / 255.0f; }

    public static int lerpColor(int rgbA, int rgbB, float t) {
        float c = Math.max(0.0f, Math.min(1.0f, t));
        int rA = (rgbA >> 16) & 0xFF, gA = (rgbA >> 8) & 0xFF, bA = rgbA & 0xFF;
        int rB = (rgbB >> 16) & 0xFF, gB = (rgbB >> 8) & 0xFF, bB = rgbB & 0xFF;
        int r = Math.round(rA + (rB - rA) * c);
        int g = Math.round(gA + (gB - gA) * c);
        int b = Math.round(bA + (bB - bA) * c);
        return (r << 16) | (g << 8) | b;
    }
}
