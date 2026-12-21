package com.biznpp.kiaura.network;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ShockwaveVisualPayload(
    double x,
    double y,
    double z,
    String tierId,
    float maxRadius,
    int coreColor,
    int bodyColor,
    int edgeColor,
    int sparkColor,
    boolean bigBlast
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ShockwaveVisualPayload> TYPE =
        new CustomPacketPayload.Type<>(KiAuraMod.id("shockwave_visual"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShockwaveVisualPayload> CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeDouble(p.x());
            buf.writeDouble(p.y());
            buf.writeDouble(p.z());
            buf.writeUtf(p.tierId());
            buf.writeFloat(p.maxRadius());
            buf.writeInt(p.coreColor());
            buf.writeInt(p.bodyColor());
            buf.writeInt(p.edgeColor());
            buf.writeInt(p.sparkColor());
            buf.writeBoolean(p.bigBlast());
        },
        buf -> new ShockwaveVisualPayload(
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readUtf(),
            buf.readFloat(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readBoolean()
        )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
