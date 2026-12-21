package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ToggleBarrierPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ToggleBarrierPayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("toggle_barrier"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleBarrierPayload> CODEC =
        StreamCodec.unit(new ToggleBarrierPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
