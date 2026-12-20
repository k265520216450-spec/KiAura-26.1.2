package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ShockwaveVisualPayload(
    double x,
    double y,
    double z,
    String tierId,
    float maxRadius
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ShockwaveVisualPayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("shockwave_visual"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShockwaveVisualPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.DOUBLE, ShockwaveVisualPayload::x,
        ByteBufCodecs.DOUBLE, ShockwaveVisualPayload::y,
        ByteBufCodecs.DOUBLE, ShockwaveVisualPayload::z,
        ByteBufCodecs.STRING_UTF8, ShockwaveVisualPayload::tierId,
        ByteBufCodecs.FLOAT, ShockwaveVisualPayload::maxRadius,
        ShockwaveVisualPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
