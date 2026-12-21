package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ChargeStatePayload(boolean charging) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ChargeStatePayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("charge_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChargeStatePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, ChargeStatePayload::charging,
        ChargeStatePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
