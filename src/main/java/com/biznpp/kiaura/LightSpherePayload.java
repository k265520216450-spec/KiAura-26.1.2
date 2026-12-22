package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S payload for [I] Hoi tu anh sang hold / detonation release. */
public record LightSpherePayload(boolean releasing, float chargeRatio) implements CustomPacketPayload {
    public static final Type<LightSpherePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "light_sphere"));

    public static final StreamCodec<FriendlyByteBuf, LightSpherePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBoolean(p.releasing);
                buf.writeFloat(p.chargeRatio);
            },
            buf -> new LightSpherePayload(buf.readBoolean(), buf.readFloat())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
