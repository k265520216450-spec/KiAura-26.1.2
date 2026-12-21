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
    boolean barrierEnabled
) {
    public static final AuraData EMPTY = new AuraData("", 0, 0, false, 0, 0, false);

    public static final Codec<AuraData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("tier", "").forGetter(AuraData::tierId),
            Codec.INT.optionalFieldOf("cooldown", 0).forGetter(AuraData::cooldownTicks),
            Codec.INT.optionalFieldOf("maxCooldown", 0).forGetter(AuraData::maxCooldownTicks),
            Codec.BOOL.optionalFieldOf("charging", false).forGetter(AuraData::charging),
            Codec.INT.optionalFieldOf("chargeTicks", 0).forGetter(AuraData::chargeTicks),
            Codec.INT.optionalFieldOf("chargeDecay", 0).forGetter(AuraData::chargeDecayTicks),
            Codec.BOOL.optionalFieldOf("barrier", false).forGetter(AuraData::barrierEnabled)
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
        },
        buf -> new AuraData(
            buf.readUtf(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readBoolean(),
            buf.readVarInt(),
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

    public float chargeRatio(AuraTier tier) {
        if (tier == null || tier.maxChargeTicks <= 0 || chargeTicks <= 0) return 0.0f;
        return Math.min(1.0f, (float) chargeTicks / (float) tier.maxChargeTicks);
    }

    public AuraData withTier(AuraTier newTier) {
        return new AuraData(
            newTier == null ? "" : newTier.itemName,
            0,
            newTier == null ? 0 : newTier.cooldownTicks,
            false,
            0,
            0,
            newTier != null && barrierEnabled
        );
    }

    public AuraData tickCooldown() {
        if (cooldownTicks <= 0) return this;
        return new AuraData(tierId, cooldownTicks - 1, maxCooldownTicks, charging, chargeTicks, chargeDecayTicks, barrierEnabled);
    }

    public AuraData startCooldown(AuraTier activeTier) {
        return new AuraData(activeTier.itemName, activeTier.cooldownTicks, activeTier.cooldownTicks, charging, chargeTicks, chargeDecayTicks, barrierEnabled);
    }

    public AuraData withCharging(boolean isCharging) {
        if (charging == isCharging) return this;
        return new AuraData(tierId, cooldownTicks, maxCooldownTicks, isCharging, chargeTicks, chargeDecayTicks, barrierEnabled);
    }

    public AuraData withChargeState(int newChargeTicks, int newDecayTicks) {
        if (chargeTicks == newChargeTicks && chargeDecayTicks == newDecayTicks) return this;
        return new AuraData(tierId, cooldownTicks, maxCooldownTicks, charging, newChargeTicks, newDecayTicks, barrierEnabled);
    }

    public AuraData withBarrier(boolean enabled) {
        if (barrierEnabled == enabled) return this;
        return new AuraData(tierId, cooldownTicks, maxCooldownTicks, charging, chargeTicks, chargeDecayTicks, enabled);
    }
}
