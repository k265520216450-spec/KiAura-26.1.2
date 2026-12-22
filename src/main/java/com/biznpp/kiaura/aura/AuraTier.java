package com.biznpp.kiaura.aura;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

import java.util.Optional;
import java.util.function.Supplier;

public enum AuraTier {
    // Tham so: id, visualRank, swDmg, swMaxDmg, swRadius, cooldownTicks,
    // bonusHealth, bonusArmor, bonusAttackDamage (ADD_VALUE, max tay khong = 1+9=10), bonusSpeedMult, flySpeed,
    // barrierRadius, kbRes, maxMana (chargeTicks), manaChargePerTick, chargeDmgStep, chargeAtkStep (0 de giu tran 10), chargeFlyStep,
    // lightSphereMaxRadius (ban kinh no ho [I] toi da),
    // regenAmp (tu Dat+), hasteAmp (tu Sat+), resistanceAmp (tu Sat+), speedAmp (tu Sat+),
    // flameLayers, flameHeight, lightningArcs, colors..., rarity, fireRes, slows, ignites, mat, core
    DIRT(
        "dirt_aura", 0,
        8.0f, 12.0f, 6.0, 90,
        4.0, 2.0, 1.0, 0.03, 0.030f,
        0.6, 0.05,
        200, 3, 0.5f, 0.0, 0.0005f,
        10.0,
        0, -1, -1, -1,
        1, 1.85f, 0,
        0xD8A26B, 0x9B6A3A, 0x5A3D22, 0x7EB848, 0x2F1E10,
        Rarity.COMMON, false, false, false,
        () -> Items.DIRT, () -> Items.DIRT
    ),
    STONE(
        "stone_aura", 0,
        14.0f, 20.0f, 8.0, 100,
        8.0, 4.0, 2.0, 0.05, 0.038f,
        0.75, 0.08,
        260, 4, 0.8f, 0.0, 0.0007f,
        16.0,
        0, -1, -1, -1,
        1, 2.00f, 0,
        0xDCE3EB, 0x8F98A3, 0x4E5763, 0xB6C2CF, 0x252B33,
        Rarity.COMMON, false, false, false,
        () -> Items.COBBLESTONE, () -> Items.STONE
    ),
    COPPER(
        "copper_aura", 0,
        20.0f, 28.0f, 11.0, 110,
        12.0, 6.0, 3.0, 0.08, 0.046f,
        0.9, 0.12,
        320, 5, 1.2f, 0.0, 0.0009f,
        24.0,
        0, -1, -1, -1,
        2, 2.18f, 0,
        0xFFC08A, 0xD46E3C, 0x7A371E, 0x46CFA6, 0x3A1A0E,
        Rarity.UNCOMMON, false, false, false,
        () -> Items.COPPER_INGOT, () -> Items.COPPER_BLOCK
    ),
    IRON(
        "iron_aura", 0,
        28.0f, 40.0f, 15.0, 120,
        18.0, 10.0, 4.0, 0.10, 0.055f,
        1.0, 0.15,
        400, 6, 1.5f, 0.0, 0.0012f,
        36.0,
        1, 0, 0, 0,
        2, 2.35f, 0,
        0xB8D4F2, 0x5682BA, 0x26446E, 0x82B4EC, 0x162942,
        Rarity.UNCOMMON, false, false, false,
        () -> Items.IRON_INGOT, () -> Items.IRON_BLOCK
    ),
    GOLD(
        "gold_aura", 1,
        50.0f, 68.0f, 20.0, 150,
        24.0, 14.0, 5.0, 0.12, 0.075f,
        1.7, 0.30,
        500, 8, 2.5f, 0.0, 0.0016f,
        55.0,
        1, 1, 0, 0,
        3, 2.70f, 0,
        0xFFB300, 0xE66400, 0x9E2600, 0xFFD000, 0x6E1000,
        Rarity.RARE, false, false, false,
        () -> Items.GOLD_INGOT, () -> Items.GOLD_BLOCK
    ),
    DIAMOND(
        "diamond_aura", 2,
        75.0f, 100.0f, 26.0, 180,
        34.0, 20.0, 6.5, 0.14, 0.10f,
        2.4, 0.55,
        620, 10, 4.0f, 0.0, 0.0020f,
        85.0,
        2, 1, 1, 1,
        4, 3.15f, 3,
        0x7FB8DB, 0x225B8C, 0x102945, 0x4B91BD, 0x081526,
        Rarity.EPIC, false, true, false,
        () -> Items.DIAMOND, () -> Items.DIAMOND_BLOCK
    ),
    EMERALD(
        "emerald_aura", 2,
        90.0f, 122.0f, 34.0, 210,
        46.0, 25.0, 7.5, 0.16, 0.115f,
        2.7, 0.72,
        760, 12, 5.0f, 0.0, 0.0024f,
        130.0,
        2, 2, 1, 1,
        4, 3.40f, 4,
        0xA8FFD0, 0x22C86E, 0x0B5E38, 0x5EF2A5, 0x052B19,
        Rarity.EPIC, false, true, false,
        () -> Items.EMERALD, () -> Items.EMERALD_BLOCK
    ),
    NETHERITE(
        "netherite_aura", 3,
        110.0f, 150.0f, 45.0, 240,
        60.0, 30.0, 9.0, 0.18, 0.13f,
        3.0, 0.90,
        1000, 15, 6.0f, 0.0, 0.0028f,
        200.0,
        3, 3, 2, 2,
        5, 3.65f, 6,
        0x8A5699, 0x4A2259, 0x5C1922, 0xC75B2A, 0x160A1C,
        Rarity.EPIC, true, true, true,
        () -> Items.NETHERITE_INGOT, () -> Items.NETHERITE_BLOCK
    );

    public static final int MAX_SHOCKWAVE_HOLD_TICKS = 40;
    public static final int LIGHT_SPHERE_MAX_HOLD_TICKS = 240; // 12s dat ban kinh toi da cua bac
    public static final double LIGHT_SPHERE_MAX_SECONDS = LIGHT_SPHERE_MAX_HOLD_TICKS / 20.0;
    public static final double MAX_LIGHT_SPHERE_RADIUS = 200.0; // Tran toan cuc cho Netherite

    public final String itemName;
    private final int visualRank;
    public final float shockwaveDamage;
    public final float chargeBurstDamage;
    public final double shockwaveRadius;
    public final int cooldownTicks;
    public final double bonusHealth;
    public final double bonusArmor;
    public final double bonusAttackDamage;
    public final double bonusSpeedMultiplier;
    public final float flySpeed;
    public final double barrierRadius;
    public final double knockbackResistance;
    public final int maxChargeTicks; // Dung luong thanh Mana toi da cua bac
    public final int manaChargePerTick; // Toc do hoi Mana moi tick khi giu [F]
    public final float chargeDamageStep;
    public final double chargeAttackStep;
    public final float chargeFlySpeedStep;
    public final double lightSphereMaxRadius; // Ban kinh no ho [I] toi da theo bac
    public final int regenAmp; // -1 = khong co, 0 = I, 1 = II, 2 = III, 3 = IV
    public final int hasteAmp;
    public final int resistanceAmp;
    public final int speedAmp;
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
        double bonusArmor,
        double bonusAttackDamage,
        double bonusSpeedMultiplier,
        float flySpeed,
        double barrierRadius,
        double knockbackResistance,
        int maxChargeTicks,
        int manaChargePerTick,
        float chargeDamageStep,
        double chargeAttackStep,
        float chargeFlySpeedStep,
        double lightSphereMaxRadius,
        int regenAmp,
        int hasteAmp,
        int resistanceAmp,
        int speedAmp,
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
        this.bonusArmor = bonusArmor;
        this.bonusAttackDamage = bonusAttackDamage;
        this.bonusSpeedMultiplier = bonusSpeedMultiplier;
        this.flySpeed = flySpeed;
        this.barrierRadius = barrierRadius;
        this.knockbackResistance = knockbackResistance;
        this.maxChargeTicks = maxChargeTicks;
        this.manaChargePerTick = manaChargePerTick;
        this.chargeDamageStep = chargeDamageStep;
        this.chargeAttackStep = chargeAttackStep;
        this.chargeFlySpeedStep = chargeFlySpeedStep;
        this.lightSphereMaxRadius = Math.min(MAX_LIGHT_SPHERE_RADIUS, lightSphereMaxRadius);
        this.regenAmp = regenAmp;
        this.hasteAmp = hasteAmp;
        this.resistanceAmp = resistanceAmp;
        this.speedAmp = speedAmp;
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

    public int shockwaveManaCost(float holdRatio) {
        float clamped = Math.max(0.0f, Math.min(1.0f, holdRatio));
        return Math.max(1, Math.round(maxChargeTicks * (0.20f + 0.15f * clamped)));
    }

    public int lightSphereStartManaCost() {
        return Math.max(1, Math.round(maxChargeTicks * 0.25f));
    }

    public int lightSphereUpfrontManaCost() {
        return Math.max(1, Math.round(maxChargeTicks * 0.10f));
    }

    public int lightSphereHoldDrainBudget() {
        return Math.max(1, Math.round(maxChargeTicks * 0.80f));
    }

    public double computeLightSphereCraterRadius(double seconds) {
        double t = Math.min(1.0, Math.max(0.0, seconds / LIGHT_SPHERE_MAX_SECONDS));
        double minR = Math.min(lightSphereMaxRadius, 3.0 + ordinal() * 0.6);
        return Math.min(lightSphereMaxRadius, minR + (lightSphereMaxRadius - minR) * Math.pow(t, 0.85));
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
