package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** S2C broadcast payload triggering expanding 3D shockwave + damped camera shake. */
public record ShockwaveVisualPayload(
        double x, double y, double z,
        float radius, float shakeStrength, int durationTicks,
        int bodyRgb, int rimRgb, boolean isLightSphere
) implements CustomPacketPayload {
    public static final Type<ShockwaveVisualPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "shockwave_visual"));

    public static final StreamCodec<FriendlyByteBuf, ShockwaveVisualPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.radius);
                buf.writeFloat(p.shakeStrength);
                buf.writeVarInt(p.durationTicks);
                buf.writeInt(p.bodyRgb);
                buf.writeInt(p.rimRgb);
                buf.writeBoolean(p.isLightSphere);
            },
            buf -> new ShockwaveVisualPayload(
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readFloat(), buf.readFloat(), buf.readVarInt(),
                    buf.readInt(), buf.readInt(), buf.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
