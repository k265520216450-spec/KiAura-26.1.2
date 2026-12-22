package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record AuraActionPayload(int actionType, int tierOrdinal, AuraColors colors) implements CustomPacketPayload {
    public static final int ACTION_EQUIP = 0;
    public static final int ACTION_UNEQUIP = 1;
    public static final int ACTION_SET_COLORS = 2;
    public static final int ACTION_KI_START = 3;
    public static final int ACTION_KI_STOP = 4;
    public static final int ACTION_TOGGLE_BARRIER = 5;

    public static final Type<AuraActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_action"));

    public static final StreamCodec<FriendlyByteBuf, AuraActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.actionType);
                buf.writeVarInt(p.tierOrdinal);
                AuraColors safeColors = p.colors != null ? p.colors : AuraColors.defaultColors();
                safeColors.write(buf);
            },
            buf -> new AuraActionPayload(buf.readVarInt(), buf.readVarInt(), AuraColors.read(buf))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
