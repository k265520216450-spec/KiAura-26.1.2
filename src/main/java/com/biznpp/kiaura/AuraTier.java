package com.biznpp.kiaura;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.function.Supplier;

public enum AuraTier {
    DIRT("dirt_aura", "Đất",
            4.0, 1.5, 0.02, 0.020, 0.05, 1.0,
            10.0, 4.0, 8.0,
            18.0, 40.0, 5.0, 12.0, 2.8,
            0.50f, 1, 1.90f, 0, 120,
            60, 120,
            false, false, false, false,
            new AuraColors(0xE8B87D, 0xA86B32, 0x67B23E, 0xFFE5B4),
            () -> Items.DIRT, () -> Items.DIRT),

    STONE("stone_aura", "Đá",
            10.0, 3.0, 0.04, 0.035, 0.15, 1.3,
            18.0, 5.5, 11.0,
            30.0, 70.0, 7.0, 18.0, 3.8,
            0.75f, 2, 2.10f, 0, 140,
            55, 112,
            false, false, false, false,
            new AuraColors(0xEDF3FA, 0x8F9BA8, 0x566475, 0xFFFFFF),
            () -> Items.COBBLESTONE, () -> Items.STONE),

    COPPER("copper_aura", "Đồng",
            18.0, 5.0, 0.06, 0.050, 0.25, 1.6,
            28.0, 7.0, 14.0,
            45.0, 110.0, 9.0, 26.0, 5.0,
            1.00f, 2, 2.25f, 1, 160,
            50, 104,
            false, false, false, false,
            new AuraColors(0xFFC999, 0xD96D36, 0x3FD0A8, 0xFFEAD1),
            () -> Items.COPPER_INGOT, () -> Items.COPPER_BLOCK),

    IRON("iron_aura", "Sắt",
            28.0, 8.0, 0.08, 0.065, 0.35, 2.0,
            42.0, 9.0, 18.0,
            65.0, 165.0, 12.0, 36.0, 6.5,
            1.50f, 3, 2.40f, 2, 200,
            46, 96,
            false, false, false, false,
            new AuraColors(0xFFFFFF, 0x9BCBFF, 0x4A86CC, 0xE3F5FF),
            () -> Items.IRON_INGOT, () -> Items.IRON_BLOCK),

    GOLD("gold_aura", "Vàng",
            40.0, 12.0, 0.10, 0.085, 0.45, 2.3,
            60.0, 11.0, 23.0,
            90.0, 230.0, 15.0, 48.0, 8.2,
            2.00f, 3, 2.70f, 3, 240,
            42, 88,
            true, false, false, false,
            new AuraColors(0xFFF7A8, 0xFFBC1C, 0xFF5E0E, 0xFFFFE0),
            () -> Items.GOLD_INGOT, () -> Items.GOLD_BLOCK),

    DIAMOND("diamond_aura", "Kim Cương",
            56.0, 17.0, 0.13, 0.110, 0.60, 2.6,
            85.0, 14.0, 30.0,
            125.0, 310.0, 19.0, 64.0, 10.2,
            2.75f, 4, 3.10f, 4, 280,
            38, 80,
            true, true, false, false,
            new AuraColors(0xD8FFFF, 0x26CCFF, 0x3866FF, 0xF2FFFF),
            () -> Items.DIAMOND, () -> Items.DIAMOND_BLOCK),

    EMERALD("emerald_aura", "Ngọc Lục Bảo",
            76.0, 23.0, 0.16, 0.135, 0.75, 3.0,
            115.0, 17.0, 38.0,
            165.0, 400.0, 23.0, 82.0, 12.2,
            3.50f, 4, 3.40f, 5, 320,
            34, 72,
            true, true, true, false,
            new AuraColors(0xCCFFD8, 0x1BE674, 0x0A9B82, 0xEEFFF2),
            () -> Items.EMERALD, () -> Items.EMERALD_BLOCK),

    NETHERITE("netherite_aura", "Netherite",
            100.0, 32.0, 0.20, 0.165, 0.90, 3.4,
            155.0, 20.0, 48.0,
            220.0, 500.0, 28.0, 100.0, 14.5,
            4.50f, 5, 3.80f, 6, 380,
            30, 64,
            true, true, true, true,
            new AuraColors(0xFFD6FF, 0xA92BFF, 0xFF471F, 0xFFE8FF),
            () -> Items.NETHERITE_INGOT, () -> Items.NETHERITE_BLOCK);

    // Giới hạn toàn cục theo yêu cầu
    public static final double MAX_LIGHT_SPHERE_DAMAGE = 500.0;
    public static final double MAX_LIGHT_SPHERE_RADIUS = 100.0;
    public static final int MAX_SHOCKWAVE_HOLD_TICKS = 60;
    public static final int LIGHT_SPHERE_DAMAGE_FULL_TICKS = 100; // 5 giây đạt max damage của bậc
    public static final int LIGHT_SPHERE_RADIUS_MAX_TICKS = 360;  // 18 giây tụ tối đa bán kính sóng & nổ

    public final String id;
    public final String displayNameVi;

    // Chỉ số nền cộng dồn theo cấp bậc
    public final double bonusHealth;
    public final double bonusAttack;
    public final double bonusSpeed;
    public final double bonusFlightSpeed;
    public final double knockbackResistance;
    public final double barrierRadius;

    // Chiêu [G] Sóng xung kích
    public final double shockwaveDamage;
    public final double shockwaveRadius;
    public final double shockwaveMaxRadius;

    // Chiêu [I] Quả cầu Mặt Trời mini
    public final double lightSphereDamage;
    public final double lightSphereMaxDamage;
    public final double lightSphereRadius;
    public final double lightSphereMaxRadius;
    public final double lightSphereVisualMaxRadius;

    // Thông số đồ họa & xung lực [F]
    public final float chargePulseDamage;
    public final int flameLayers;
    public final float flameHeight;
    public final int lightningArcs;
    public final int maxChargeTicks;

    // Hồi chiêu
    public final int shockwaveCooldownTicks;
    public final int lightSphereCooldownTicks;

    // Nội tại kế thừa cộng dồn (mở rồi là bậc cao hơn giữ nguyên hết)
    public final boolean ignitesEnemies;
    public final boolean slowsEnemies;
    public final boolean regeneratesHealth;
    public final boolean fireResistant;

    public final AuraColors defaultColors;
    private final Supplier<Item> materialSupplier;
    private final Supplier<Item> coreSupplier;

    AuraTier(String id, String displayNameVi,
             double bonusHealth, double bonusAttack, double bonusSpeed, double bonusFlightSpeed,
             double knockbackResistance, double barrierRadius,
             double shockwaveDamage, double shockwaveRadius, double shockwaveMaxRadius,
             double lightSphereDamage, double lightSphereMaxDamage,
             double lightSphereRadius, double lightSphereMaxRadius, double lightSphereVisualMaxRadius,
             float chargePulseDamage, int flameLayers, float flameHeight, int lightningArcs, int maxChargeTicks,
             int shockwaveCooldownTicks, int lightSphereCooldownTicks,
             boolean ignitesEnemies, boolean slowsEnemies, boolean regeneratesHealth, boolean fireResistant,
             AuraColors defaultColors,
             Supplier<Item> materialSupplier, Supplier<Item> coreSupplier) {
        this.id = id;
        this.displayNameVi = displayNameVi;
        this.bonusHealth = bonusHealth;
        this.bonusAttack = bonusAttack;
        this.bonusSpeed = bonusSpeed;
        this.bonusFlightSpeed = bonusFlightSpeed;
        this.knockbackResistance = knockbackResistance;
        this.barrierRadius = barrierRadius;
        this.shockwaveDamage = shockwaveDamage;
        this.shockwaveRadius = shockwaveRadius;
        this.shockwaveMaxRadius = shockwaveMaxRadius;
        this.lightSphereDamage = lightSphereDamage;
        this.lightSphereMaxDamage = Math.min(MAX_LIGHT_SPHERE_DAMAGE, lightSphereMaxDamage);
        this.lightSphereRadius = lightSphereRadius;
        this.lightSphereMaxRadius = Math.min(MAX_LIGHT_SPHERE_RADIUS, lightSphereMaxRadius);
        this.lightSphereVisualMaxRadius = lightSphereVisualMaxRadius;
        this.chargePulseDamage = chargePulseDamage;
        this.flameLayers = flameLayers;
        this.flameHeight = flameHeight;
        this.lightningArcs = lightningArcs;
        this.maxChargeTicks = maxChargeTicks;
        this.shockwaveCooldownTicks = shockwaveCooldownTicks;
        this.lightSphereCooldownTicks = lightSphereCooldownTicks;
        this.ignitesEnemies = ignitesEnemies;
        this.slowsEnemies = slowsEnemies;
        this.regeneratesHealth = regeneratesHealth;
        this.fireResistant = fireResistant;
        this.defaultColors = defaultColors;
        this.materialSupplier = materialSupplier;
        this.coreSupplier = coreSupplier;
    }

    public boolean hasInherited(AuraTier other) {
        return other != null && this.ordinal() >= other.ordinal();
    }

    public double computeShockwaveDamage(float ratio, boolean isCombo) {
        double r = clamp01(ratio);
        double dmg = shockwaveDamage * (0.70 + 0.95 * r);
        return isCombo ? dmg * 1.45 : dmg;
    }

    public double computeShockwaveRadius(float ratio, boolean isCombo) {
        double r = clamp01(ratio);
        double rad = shockwaveRadius + (shockwaveMaxRadius - shockwaveRadius) * r;
        if (isCombo) rad *= 1.20;
        return Math.min(shockwaveMaxRadius * 1.25, rad);
    }

    /**
     * Sát thương quả cầu [I]: chạm trần đúng lightSphereMaxDamage của bậc (Netherite = 500 max).
     */
    public double computeLightSphereDamage(int holdTicks, boolean isCombo) {
        double t = clamp01((double) Math.max(0, holdTicks) / LIGHT_SPHERE_DAMAGE_FULL_TICKS);
        double dmg = lightSphereDamage + (lightSphereMaxDamage - lightSphereDamage) * t;
        if (isCombo) dmg *= 1.25;
        return Math.min(MAX_LIGHT_SPHERE_DAMAGE, Math.min(lightSphereMaxDamage, dmg));
    }

    /**
     * Bán kính sóng xung kích & vụ nổ [I]: tụ càng lâu càng phình to (Netherite = 100 max).
     */
    public double computeLightSphereRadius(int holdTicks, boolean isCombo) {
        double t = clamp01((double) Math.max(0, holdTicks) / LIGHT_SPHERE_RADIUS_MAX_TICKS);
        double eased = Math.pow(t, 0.85);
        double rad = lightSphereRadius + (lightSphereMaxRadius - lightSphereRadius) * eased;
        if (isCombo) rad *= 1.10;
        return Math.min(MAX_LIGHT_SPHERE_RADIUS, Math.min(lightSphereMaxRadius, rad));
    }

    /**
     * Bán kính hiển thị 3D quả cầu Mặt Trời mini trên tay phải khi đang tụ [I].
     */
    public float computeLightSphereOrbRadius(float holdTicks) {
        double t = clamp01((double) Math.max(0.0f, holdTicks) / LIGHT_SPHERE_RADIUS_MAX_TICKS);
        double baseOrb = 0.85 + ordinal() * 0.14;
        return (float) (baseOrb + (lightSphereVisualMaxRadius - baseOrb) * Math.pow(t, 0.82));
    }

    public String getNewPassiveVi() {
        return switch (this) {
            case DIRT -> "Bay, Hào quang cơ bản, Combo";
            case STONE -> "Kháng đẩy lùi";
            case COPPER -> "Tia sét Ki quanh thân";
            case IRON -> "Rào chắn đẩy quái & Xung lực [F]";
            case GOLD -> "Thiêu đốt kẻ địch";
            case DIAMOND -> "Làm chậm kẻ địch";
            case EMERALD -> "Tự hồi phục sinh lực";
            case NETHERITE -> "Kháng lửa & dung nham";
        };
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

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
