package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenAuraMenuPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenAuraMenuPayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("open_aura_menu"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenAuraMenuPayload> CODEC =
        StreamCodec.unit(new OpenAuraMenuPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
