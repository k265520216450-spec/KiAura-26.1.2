package com.biznpp.kiaura.aura;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

import java.util.Optional;
import java.util.function.Supplier;

public enum AuraTier {
    DIRT(
        "dirt_aura", 0,
        8.0f, 10.0f, 6.0, 90,
        2.0, 0.5, 0.06, 0.030f,
        0.6, 0.05,
        140, 0.5f, 0.10, 0.0015f,
        1, 1.85f, 0,
        0xD8A26B, 0x9B6A3A, 0x5A3D22, 0x7EB848, 0x2F1E10,
        Rarity.COMMON, false, false, false,
        () -> Items.DIRT, () -> Items.DIRT
    ),
    STONE(
        "stone_aura", 0,
        14.0f, 17.0f, 8.0, 100,
        4.0, 1.0, 0.11, 0.038f,
        0.75, 0.08,
        160, 0.8f, 0.15, 0.0020f,
        1, 2.00f, 0,
        0xDCE3EB, 0x8F98A3, 0x4E5763, 0xB6C2CF, 0x252B33,
        Rarity.COMMON, false, false, false,
        () -> Items.COBBLESTONE, () -> Items.STONE
    ),
    COPPER(
        "copper_aura", 0,
        20.0f, 24.0f, 10.0, 110,
        6.0, 1.5, 0.16, 0.046f,
        0.9, 0.12,
        180, 1.2f, 0.20, 0.0025f,
        2, 2.18f, 0,
        0xFFC08A, 0xD46E3C, 0x7A371E, 0x46CFA6, 0x3A1A0E,
        Rarity.UNCOMMON, false, false, false,
        () -> Items.COPPER_INGOT, () -> Items.COPPER_BLOCK
    ),
    IRON(
        "iron_aura", 0,
        25.0f, 30.0f, 12.0, 120,
        8.0, 2.0, 0.20, 0.055f,
        1.0, 0.15,
        200, 1.5f, 0.25, 0.003f,
        2, 2.35f, 0,
        0xB8D4F2, 0x5682BA, 0x26446E, 0x82B4EC, 0x162942,
        Rarity.UNCOMMON, false, false, false,
        () -> Items.IRON_INGOT, () -> Items.IRON_BLOCK
    ),
    GOLD(
        "gold_aura", 1,
        50.0f, 60.0f, 22.0, 160,
        16.0, 4.0, 0.35, 0.075f,
        1.7, 0.30,
        260, 2.5f, 0.5, 0.0045f,
        3, 2.70f, 0,
        0xFFB300, 0xE66400, 0x9E2600, 0xFFD000, 0x6E1000,
        Rarity.RARE, false, false, false,
        () -> Items.GOLD_INGOT, () -> Items.GOLD_BLOCK
    ),
    DIAMOND(
        "diamond_aura", 2,
        75.0f, 95.0f, 35.0, 200,
        30.0, 7.5, 0.55, 0.10f,
        2.4, 0.55,
        320, 4.0f, 0.75, 0.006f,
        4, 3.15f, 3,
        0x7FB8DB, 0x225B8C, 0x102945, 0x4B91BD, 0x081526,
        Rarity.EPIC, false, true, false,
        () -> Items.DIAMOND, () -> Items.DIAMOND_BLOCK
    ),
    EMERALD(
        "emerald_aura", 2,
        88.0f, 116.0f, 42.0, 230,
        40.0, 10.0, 0.68, 0.115f,
        2.7, 0.72,
        360, 5.0f, 1.00, 0.007f,
        4, 3.40f, 4,
        0xA8FFD0, 0x22C86E, 0x0B5E38, 0x5EF2A5, 0x052B19,
        Rarity.EPIC, false, true, false,
        () -> Items.EMERALD, () -> Items.EMERALD_BLOCK
    ),
    NETHERITE(
        "netherite_aura", 3,
        100.0f, 137.5f, 50.0, 260,
        50.0, 12.5, 0.80, 0.13f,
        3.0, 0.90,
        400, 6.0f, 1.25, 0.008f,
        5, 3.65f, 6,
        0x8A5699, 0x4A2259, 0x5C1922, 0xC75B2A, 0x160A1C,
        Rarity.EPIC, true, true, true,
        () -> Items.NETHERITE_INGOT, () -> Items.NETHERITE_BLOCK
    );

    public static final int MAX_SHOCKWAVE_HOLD_TICKS = 40;
    public static final double MAX_LIGHT_SPHERE_RADIUS = 50.0;

    public final String itemName;
    private final int visualRank;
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
    private final Supplier<Item> materialSupplier;
    private final Supplier<Item> coreSupplier;

    AuraTier(
        String itemName,
        int visualRank,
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
        boolean ignitesEnemies,
        Supplier<Item> materialSupplier,
        Supplier<Item> coreSupplier
    ) {
        this.itemName = itemName;
        this.visualRank = visualRank;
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
        this.materialSupplier = materialSupplier;
        this.coreSupplier = coreSupplier;
    }

    /** Visual/combat scaling rank matching original V4 (Iron=0, Gold=1, Diamond=2, Netherite=3). */
    public int rank() {
        return visualRank;
    }

    public Item getMaterialItem() {
        return materialSupplier.get();
    }

    public Item getCoreItem() {
        return coreSupplier.get();
    }

    public float chargePulseDamage() {
        return switch (this) {
            case DIRT -> 0.5f;
            case STONE -> 0.7f;
            case COPPER -> 0.85f;
            case IRON -> 1.0f;
            case GOLD -> 1.25f;
            case DIAMOND -> 1.5f;
            case EMERALD -> 1.75f;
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
