package com.biznpp.kiaura.aura;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

public record AuraData(String tierId, int cooldownTicks, int maxCooldownTicks) {
    public static final AuraData EMPTY = new AuraData("", 0, 0);

    public static final Codec<AuraData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("tier", "").forGetter(AuraData::tierId),
            Codec.INT.optionalFieldOf("cooldown", 0).forGetter(AuraData::cooldownTicks),
            Codec.INT.optionalFieldOf("maxCooldown", 0).forGetter(AuraData::maxCooldownTicks)
        ).apply(instance, AuraData::new)
    );

    public static final StreamCodec<FriendlyByteBuf, AuraData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, AuraData::tierId,
        ByteBufCodecs.VAR_INT, AuraData::cooldownTicks,
        ByteBufCodecs.VAR_INT, AuraData::maxCooldownTicks,
        AuraData::new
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

    public AuraData withTier(AuraTier newTier) {
        return new AuraData(newTier == null ? "" : newTier.itemName, 0, newTier == null ? 0 : newTier.cooldownTicks);
    }

    public AuraData tickCooldown() {
        if (cooldownTicks <= 0) return this;
        return new AuraData(tierId, cooldownTicks - 1, maxCooldownTicks);
    }

    public AuraData startCooldown(AuraTier activeTier) {
        return new AuraData(activeTier.itemName, activeTier.cooldownTicks, activeTier.cooldownTicks);
    }
}
