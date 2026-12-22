package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** S2C payload for massive Combo burst triggered while [F] Ki is active. */
public record ComboShockwavePayload(
        double x, double y, double z,
        float radius, float shakeStrength, int coreRgb, int lightningRgb
) implements CustomPacketPayload {
    public static final Type<ComboShockwavePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "combo_shockwave"));

    public static final StreamCodec<FriendlyByteBuf, ComboShockwavePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
                buf.writeFloat(p.radius);
                buf.writeFloat(p.shakeStrength);
                buf.writeInt(p.coreRgb);
                buf.writeInt(p.lightningRgb);
            },
            buf -> new ComboShockwavePayload(
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readFloat(), buf.readFloat(), buf.readInt(), buf.readInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
