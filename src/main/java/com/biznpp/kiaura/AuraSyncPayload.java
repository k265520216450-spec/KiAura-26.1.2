package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public record AuraSyncPayload(
        UUID playerUuid,
        int tierOrdinal,
        AuraColors colors,
        boolean chargingKi,
        float kiCharge,
        int kiChargeTicks,
        boolean chargingShockwave,
        float shockwaveCharge,
        int shockwaveHoldTicks,
        int shockwaveCooldown,
        boolean chargingLightSphere,
        float lightSphereCharge,
        int lightSphereHoldTicks,
        int lightSphereCooldown,
        boolean barrierEnabled,
        int comboWindowTicks
) implements CustomPacketPayload {
    public static final Type<AuraSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_sync"));

    public static final StreamCodec<FriendlyByteBuf, AuraSyncPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.playerUuid);
                buf.writeVarInt(p.tierOrdinal);
                p.colors.write(buf);
                buf.writeBoolean(p.chargingKi);
                buf.writeFloat(p.kiCharge);
                buf.writeVarInt(p.kiChargeTicks);
                buf.writeBoolean(p.chargingShockwave);
                buf.writeFloat(p.shockwaveCharge);
                buf.writeVarInt(p.shockwaveHoldTicks);
                buf.writeVarInt(p.shockwaveCooldown);
                buf.writeBoolean(p.chargingLightSphere);
                buf.writeFloat(p.lightSphereCharge);
                buf.writeVarInt(p.lightSphereHoldTicks);
                buf.writeVarInt(p.lightSphereCooldown);
                buf.writeBoolean(p.barrierEnabled);
                buf.writeVarInt(p.comboWindowTicks);
            },
            buf -> new AuraSyncPayload(
                    buf.readUUID(),
                    buf.readVarInt(),
                    AuraColors.read(buf),
                    buf.readBoolean(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readVarInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
