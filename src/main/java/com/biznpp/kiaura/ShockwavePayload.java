package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S payload for [G] Shockwave hold / release. */
public record ShockwavePayload(boolean releasing, float chargeRatio) implements CustomPacketPayload {
    public static final Type<ShockwavePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "shockwave_action"));

    public static final StreamCodec<FriendlyByteBuf, ShockwavePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBoolean(p.releasing);
                buf.writeFloat(p.chargeRatio);
            },
            buf -> new ShockwavePayload(buf.readBoolean(), buf.readFloat())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
