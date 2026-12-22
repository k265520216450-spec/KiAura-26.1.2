package com.biznpp.kiaura;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.function.Supplier;

public enum AuraTier {
    DIRT("dirt_aura", "Đất", 4.0, 1.0, 0.01, 0.02, 8.0, 4.0, 14.0, 5.0,
            new AuraColors(0xD89B56, 0xB87333, 0x86C64C, 0xFFE2A8),
            () -> Items.DIRT, () -> Items.DIRT, 60, 120),
    STONE("stone_aura", "Đá", 8.0, 2.5, 0.02, 0.03, 12.0, 5.0, 20.0, 6.0,
            new AuraColors(0xE6EEF8, 0x9BA6B4, 0x6C7E98, 0xFFFFFF),
            () -> Items.COBBLESTONE, () -> Items.STONE, 56, 115),
    COPPER("copper_aura", "Đồng", 12.0, 4.0, 0.03, 0.04, 18.0, 6.0, 28.0, 7.0,
            new AuraColors(0xFFBD84, 0xDE7442, 0x48DAB0, 0xFFEAB8),
            () -> Items.COPPER_INGOT, () -> Items.COPPER_BLOCK, 52, 110),
    IRON("iron_aura", "Sắt", 18.0, 6.0, 0.04, 0.06, 26.0, 7.5, 40.0, 8.5,
            new AuraColors(0xFFFFFF, 0xB0D8FF, 0x5C9CE6, 0xE0F6FF),
            () -> Items.IRON_INGOT, () -> Items.IRON_BLOCK, 48, 100),
    GOLD("gold_aura", "Vàng", 24.0, 8.5, 0.06, 0.08, 36.0, 9.0, 56.0, 10.0,
            new AuraColors(0xFFF6A0, 0xFFBE24, 0xFF6814, 0xFFFFDC),
            () -> Items.GOLD_INGOT, () -> Items.GOLD_BLOCK, 44, 92),
    DIAMOND("diamond_aura", "Kim Cương", 36.0, 12.0, 0.08, 0.11, 52.0, 11.0, 80.0, 12.5,
            new AuraColors(0xD4FFFF, 0x32CFFF, 0x4B72FF, 0xF0FFFF),
            () -> Items.DIAMOND, () -> Items.DIAMOND_BLOCK, 40, 84),
    EMERALD("emerald_aura", "Ngọc Lục Bảo", 48.0, 16.0, 0.10, 0.13, 68.0, 12.5, 104.0, 14.0,
            new AuraColors(0xC8FFD4, 0x24EA7A, 0x10B094, 0xECFFF0),
            () -> Items.EMERALD, () -> Items.EMERALD_BLOCK, 36, 76),
    NETHERITE("netherite_aura", "Netherite", 68.0, 22.0, 0.12, 0.16, 95.0, 15.0, 145.0, 17.0,
            new AuraColors(0xFFD0FF, 0xB838FF, 0xFF5628, 0xFFE6FF),
            () -> Items.NETHERITE_INGOT, () -> Items.NETHERITE_BLOCK, 30, 68);

    public final String id;
    public final String displayNameVi;
    public final double bonusHealth;
    public final double bonusAttack;
    public final double bonusSpeed;
    public final double bonusFlightSpeed;
    public final double shockwaveDamage;
    public final double shockwaveRadius;
    public final double lightSphereDamage;
    public final double lightSphereRadius;
    public final AuraColors defaultColors;
    private final Supplier<Item> materialSupplier;
    private final Supplier<Item> coreSupplier;
    public final int shockwaveCooldownTicks;
    public final int lightSphereCooldownTicks;

    AuraTier(String id, String displayNameVi,
             double bonusHealth, double bonusAttack, double bonusSpeed, double bonusFlightSpeed,
             double shockwaveDamage, double shockwaveRadius,
             double lightSphereDamage, double lightSphereRadius,
             AuraColors defaultColors,
             Supplier<Item> materialSupplier, Supplier<Item> coreSupplier,
             int shockwaveCooldownTicks, int lightSphereCooldownTicks) {
        this.id = id;
        this.displayNameVi = displayNameVi;
        this.bonusHealth = bonusHealth;
        this.bonusAttack = bonusAttack;
        this.bonusSpeed = bonusSpeed;
        this.bonusFlightSpeed = bonusFlightSpeed;
        this.shockwaveDamage = shockwaveDamage;
        this.shockwaveRadius = shockwaveRadius;
        this.lightSphereDamage = lightSphereDamage;
        this.lightSphereRadius = lightSphereRadius;
        this.defaultColors = defaultColors;
        this.materialSupplier = materialSupplier;
        this.coreSupplier = coreSupplier;
        this.shockwaveCooldownTicks = shockwaveCooldownTicks;
        this.lightSphereCooldownTicks = lightSphereCooldownTicks;
    }

    public Item getMaterialItem() {
        return materialSupplier.get();
    }

    public Item getCoreItem() {
        return coreSupplier.get();
    }

    public AuraItem getAuraItem() {
        return ModItems.byTier(this);
    }

    public static AuraTier byId(String id) {
        if (id == null || id.isEmpty()) return null;
        for (AuraTier tier : values()) {
            if (tier.id.equals(id)) return tier;
        }
        return null;
    }

    public static AuraTier byOrdinalOrNull(int ordinal) {
        if (ordinal < 0 || ordinal >= values().length) return null;
        return values()[ordinal];
    }
}
