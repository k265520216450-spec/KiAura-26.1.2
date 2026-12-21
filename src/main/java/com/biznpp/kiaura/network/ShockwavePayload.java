package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ShockwavePayload(boolean holding) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ShockwavePayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("trigger_shockwave"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShockwavePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, ShockwavePayload::holding,
        ShockwavePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
