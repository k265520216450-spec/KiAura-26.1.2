package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record LightSpherePayload(boolean holding) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<LightSpherePayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("light_sphere"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LightSpherePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, LightSpherePayload::holding,
        LightSpherePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
