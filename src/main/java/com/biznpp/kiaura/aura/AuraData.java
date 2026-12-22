package com.biznpp.kiaura.aura;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

public record AuraData(
    String tierId,
    int cooldownTicks,
    int maxCooldownTicks,
    boolean charging,
    int chargeTicks,
    int chargeDecayTicks,
    boolean barrierEnabled,
    AuraColors colors,
    boolean shockwaveCharging,
    int shockwaveHoldTicks,
    boolean lightSphereCharging,
    int lightSphereTicks,
    boolean manaUnlocked
) {
    public static final AuraData EMPTY = new AuraData(
        "", 0, 0, false, 0, 0, false, AuraColors.DEFAULT, false, 0, false, 0, false
    );

    public AuraData {
        if (tierId == null) tierId = "";
        if (cooldownTicks < 0) cooldownTicks = 0;
        if (maxCooldownTicks < 0) maxCooldownTicks = 0;
        if (chargeTicks < 0) chargeTicks = 0;
        if (chargeDecayTicks < 0) chargeDecayTicks = 0;
        if (shockwaveHoldTicks < 0) shockwaveHoldTicks = 0;
        if (lightSphereTicks < 0) lightSphereTicks = 0;
        colors = colors == null ? AuraColors.DEFAULT : colors.sanitized();
        if (chargeTicks <= 0) manaUnlocked = false;
    }

    public static final Codec<AuraData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("tier", "").forGetter(AuraData::tierId),
            Codec.INT.optionalFieldOf("cooldown", 0).forGetter(AuraData::cooldownTicks),
            Codec.INT.optionalFieldOf("maxCooldown", 0).forGetter(AuraData::maxCooldownTicks),
            Codec.BOOL.optionalFieldOf("charging", false).forGetter(AuraData::charging),
            Codec.INT.optionalFieldOf("chargeTicks", 0).forGetter(AuraData::chargeTicks),
            Codec.INT.optionalFieldOf("chargeDecay", 0).forGetter(AuraData::chargeDecayTicks),
            Codec.BOOL.optionalFieldOf("barrier", false).forGetter(AuraData::barrierEnabled),
            AuraColors.CODEC.optionalFieldOf("colors", AuraColors.DEFAULT).forGetter(AuraData::colors),
            Codec.BOOL.optionalFieldOf("swCharging", false).forGetter(AuraData::shockwaveCharging),
            Codec.INT.optionalFieldOf("swHold", 0).forGetter(AuraData::shockwaveHoldTicks),
            Codec.BOOL.optionalFieldOf("lsCharging", false).forGetter(AuraData::lightSphereCharging),
            Codec.INT.optionalFieldOf("lsTicks", 0).forGetter(AuraData::lightSphereTicks),
            Codec.BOOL.optionalFieldOf("manaUnlocked", false).forGetter(AuraData::manaUnlocked)
        ).apply(instance, AuraData::new)
    );

    public static final StreamCodec<FriendlyByteBuf, AuraData> STREAM_CODEC = StreamCodec.of(
        (buf, d) -> {
            buf.writeUtf(d.tierId());
            buf.writeVarInt(d.cooldownTicks());
            buf.writeVarInt(d.maxCooldownTicks());
            buf.writeBoolean(d.charging());
            buf.writeVarInt(d.chargeTicks());
            buf.writeVarInt(d.chargeDecayTicks());
            buf.writeBoolean(d.barrierEnabled());
            AuraColors.STREAM_CODEC.encode(buf, d.colors());
            buf.writeBoolean(d.shockwaveCharging());
            buf.writeVarInt(d.shockwaveHoldTicks());
            buf.writeBoolean(d.lightSphereCharging());
            buf.writeVarInt(d.lightSphereTicks());
            buf.writeBoolean(d.manaUnlocked());
        },
        buf -> new AuraData(
            buf.readUtf(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readBoolean(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readBoolean(),
            AuraColors.STREAM_CODEC.decode(buf),
            buf.readBoolean(),
            buf.readVarInt(),
            buf.readBoolean(),
            buf.readVarInt(),
            buf.readBoolean()
        )
    );

    public Optional<AuraTier> tier() {
        return AuraTier.fromId(tierId);
    }

    public boolean isEquipped() {
        return tier().isPresent();
    }

    public float cooldownProgress() {
        if (maxCooldownTicks <= 0 || cooldownTicks <= 0) return 0.0f;
        return Math.min(1.0f, (float) cooldownTicks / (float) maxCooldownTicks);
    }

    public int chargeSteps() {
        return chargeTicks / 10;
    }

    /** Ty le thanh Mana [F] tu 0.0 -> 1.0 */
    public float chargeRatio(AuraTier tier) {
        if (tier == null || tier.maxChargeTicks <= 0 || chargeTicks <= 0) return 0.0f;
        return Math.min(1.0f, (float) chargeTicks / (float) tier.maxChargeTicks);
    }

    public int manaPercent(AuraTier tier) {
        return Math.round(chargeRatio(tier) * 100.0f);
    }

    public float shockwaveHoldRatio() {
        if (shockwaveHoldTicks <= 0) return 0.0f;
        return Math.min(1.0f, (float) shockwaveHoldTicks / (float) AuraTier.MAX_SHOCKWAVE_HOLD_TICKS);
    }

    public float lightSphereRatio() {
        return Math.min(1.0f, (float) lightSphereTicks / (float) AuraTier.LIGHT_SPHERE_MAX_HOLD_TICKS);
    }

    public AuraColors resolvedColors(AuraTier tier) {
        return colors.resolve(tier);
    }

    public AuraData withTier(AuraTier newTier) {
        return new AuraData(
            newTier == null ? "" : newTier.itemName,
            0,
            newTier == null ? 0 : newTier.cooldownTicks,
            false,
            0,
            0,
            newTier != null && barrierEnabled,
            colors,
            false,
            0,
            false,
            0,
            false
        );
    }

    public AuraData tickCooldown() {
        if (cooldownTicks <= 0) return this;
        return new AuraData(
            tierId, cooldownTicks - 1, maxCooldownTicks,
            charging, chargeTicks, chargeDecayTicks,
            barrierEnabled, colors, shockwaveCharging, shockwaveHoldTicks,
            lightSphereCharging, lightSphereTicks, manaUnlocked
        );
    }

    public AuraData startCooldown(AuraTier activeTier) {
        return new AuraData(
            activeTier.itemName, activeTier.cooldownTicks, activeTier.cooldownTicks,
            charging, chargeTicks, chargeDecayTicks,
            barrierEnabled, colors, false, 0,
            lightSphereCharging, lightSphereTicks, manaUnlocked
        );
    }

    public AuraData withCharging(boolean isCharging) {
        if (charging == isCharging) return this;
        return new AuraData(
            tierId, cooldownTicks, maxCooldownTicks,
            isCharging, chargeTicks, chargeDecayTicks,
            barrierEnabled, colors, shockwaveCharging, shockwaveHoldTicks,
            lightSphereCharging, lightSphereTicks, manaUnlocked
        );
    }

    public AuraData withChargeState(int newChargeTicks, int newDecayTicks) {
        boolean unlocked = newChargeTicks > 0 && manaUnlocked;
        if (chargeTicks == newChargeTicks && chargeDecayTicks == newDecayTicks && manaUnlocked == unlocked) return this;
        return new AuraData(
            tierId, cooldownTicks, maxCooldownTicks,
            charging, newChargeTicks, newDecayTicks,
            barrierEnabled, colors, shockwaveCharging, shockwaveHoldTicks,
            lightSphereCharging, lightSphereTicks, unlocked
        );
    }

    public AuraData withManaState(int newChargeTicks, boolean unlocked) {
        int clamped = Math.max(0, newChargeTicks);
        boolean nextUnlocked = clamped > 0 && unlocked;
        if (chargeTicks == clamped && manaUnlocked == nextUnlocked && chargeDecayTicks == 0) return this;
        return new AuraData(
            tierId, cooldownTicks, maxCooldownTicks,
            charging, clamped, 0,
            barrierEnabled, colors, shockwaveCharging, shockwaveHoldTicks,
            lightSphereCharging, lightSphereTicks, nextUnlocked
        );
    }

    public AuraData withBarrier(boolean enabled) {
        if (barrierEnabled == enabled) return this;
        return new AuraData(
            tierId, cooldownTicks, maxCooldownTicks,
            charging, chargeTicks, chargeDecayTicks,
            enabled, colors, shockwaveCharging, shockwaveHoldTicks,
            lightSphereCharging, lightSphereTicks, manaUnlocked
        );
    }

    public AuraData withColors(AuraColors newColors) {
        AuraColors sanitized = newColors == null ? AuraColors.DEFAULT : newColors.sanitized();
        if (colors.equals(sanitized)) return this;
        return new AuraData(
            tierId, cooldownTicks, maxCooldownTicks,
            charging, chargeTicks, chargeDecayTicks,
            barrierEnabled, sanitized, shockwaveCharging, shockwaveHoldTicks,
            lightSphereCharging, lightSphereTicks, manaUnlocked
        );
    }

    public AuraData withShockwaveCharge(boolean holding, int holdTicks) {
        int clamped = Math.max(0, Math.min(AuraTier.MAX_SHOCKWAVE_HOLD_TICKS, holdTicks));
        if (shockwaveCharging == holding && shockwaveHoldTicks == clamped) return this;
        return new AuraData(
            tierId, cooldownTicks, maxCooldownTicks,
            charging, chargeTicks, chargeDecayTicks,
            barrierEnabled, colors, holding, clamped,
            lightSphereCharging, lightSphereTicks, manaUnlocked
        );
    }

    public AuraData withLightSphere(boolean holding, int ticks) {
        int clamped = Math.max(0, ticks);
        if (lightSphereCharging == holding && lightSphereTicks == clamped) return this;
        return new AuraData(
            tierId, cooldownTicks, maxCooldownTicks,
            charging, chargeTicks, chargeDecayTicks,
            barrierEnabled, colors, shockwaveCharging, shockwaveHoldTicks,
            holding, clamped, manaUnlocked
        );
    }
}
