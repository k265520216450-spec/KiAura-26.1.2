package com.biznpp.kiaura.aura;

import net.minecraft.world.item.Rarity;

import java.util.Optional;

public enum AuraTier {
    IRON(
        "iron_aura",
        50.0f, 12.0, 160,
        8.0, 4.0, 0.20, 0.055f,
        3.0, 0.55, 0.15,
        2, 2.15f, 0, 0,
        0xFFFFFF, 0xDCE6F2, 0x8FA6BE, 0xEBF5FF,
        Rarity.UNCOMMON, false, false, false
    ),
    GOLD(
        "gold_aura",
        100.0f, 22.0, 200,
        16.0, 8.0, 0.35, 0.075f,
        4.0, 0.85, 0.30,
        3, 2.45f, 0, 1,
        0xFFF9CC, 0xFFD22B, 0xFF8000, 0xFFE866,
        Rarity.RARE, false, false, false
    ),
    DIAMOND(
        "diamond_aura",
        150.0f, 35.0, 240,
        30.0, 15.0, 0.55, 0.10f,
        5.5, 1.20, 0.55,
        4, 2.85f, 3, 1,
        0xECFFFF, 0x2EF2FF, 0x0070DB, 0xB8FFFF,
        Rarity.EPIC, false, true, false
    ),
    NETHERITE(
        "netherite_aura",
        200.0f, 50.0, 300,
        50.0, 25.0, 0.80, 0.13f,
        7.5, 1.65, 0.90,
        5, 3.30f, 6, 2,
        0xFFE29A, 0xA63DFF, 0xFF4500, 0xFFD54F,
        Rarity.EPIC, true, true, true
    );

    public final String itemName;
    public final float shockwaveDamage;
    public final double shockwaveRadius;
    public final int cooldownTicks;
    public final double bonusHealth;
    public final double bonusAttackDamage;
    public final double bonusSpeedMultiplier;
    public final float flySpeed;
    public final double knockbackRadius;
    public final double knockbackStrength;
    public final double knockbackResistance;
    public final int flameLayers;
    public final float flameHeight;
    public final int lightningArcs;
    public final int runeCircles;
    public final int coreColor;
    public final int midColor;
    public final int outerColor;
    public final int accentColor;
    public final Rarity rarity;
    public final boolean fireResistant;
    public final boolean slowsEnemies;
    public final boolean ignitesEnemies;

    AuraTier(
        String itemName,
        float shockwaveDamage,
        double shockwaveRadius,
        int cooldownTicks,
        double bonusHealth,
        double bonusAttackDamage,
        double bonusSpeedMultiplier,
        float flySpeed,
        double knockbackRadius,
        double knockbackStrength,
        double knockbackResistance,
        int flameLayers,
        float flameHeight,
        int lightningArcs,
        int runeCircles,
        int coreColor,
        int midColor,
        int outerColor,
        int accentColor,
        Rarity rarity,
        boolean fireResistant,
        boolean slowsEnemies,
        boolean ignitesEnemies
    ) {
        this.itemName = itemName;
        this.shockwaveDamage = shockwaveDamage;
        this.shockwaveRadius = shockwaveRadius;
        this.cooldownTicks = cooldownTicks;
        this.bonusHealth = bonusHealth;
        this.bonusAttackDamage = bonusAttackDamage;
        this.bonusSpeedMultiplier = bonusSpeedMultiplier;
        this.flySpeed = flySpeed;
        this.knockbackRadius = knockbackRadius;
        this.knockbackStrength = knockbackStrength;
        this.knockbackResistance = knockbackResistance;
        this.flameLayers = flameLayers;
        this.flameHeight = flameHeight;
        this.lightningArcs = lightningArcs;
        this.runeCircles = runeCircles;
        this.coreColor = coreColor;
        this.midColor = midColor;
        this.outerColor = outerColor;
        this.accentColor = accentColor;
        this.rarity = rarity;
        this.fireResistant = fireResistant;
        this.slowsEnemies = slowsEnemies;
        this.ignitesEnemies = ignitesEnemies;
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
}
