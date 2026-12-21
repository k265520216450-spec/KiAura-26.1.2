package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraColors;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record UpdateAuraColorPayload(AuraColors colors) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<UpdateAuraColorPayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("update_aura_color"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateAuraColorPayload> CODEC = StreamCodec.of(
        (buf, payload) -> AuraColors.STREAM_CODEC.encode(buf, payload.colors()),
        buf -> new UpdateAuraColorPayload(AuraColors.STREAM_CODEC.decode(buf))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
