package com.biznpp.kiaura.aura;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record AuraColors(
    int presetId,
    int coreColor,
    int bodyColor,
    int edgeColor,
    int sparkColor
) {
    public static final int PRESET_CUSTOM = -1;
    public static final int PRESET_DEFAULT = 0;
    public static final int PRESET_UI_EXPLOSIVE = 1;
    public static final int PRESET_SILVER_UI = 2;
    public static final int PRESET_SSJ_GOLD = 3;
    public static final int PRESET_ULTRA_EGO = 4;
    public static final int PRESET_BLACK_FLAME = 5;
    public static final int PRESET_COUNT = 6;

    public static final AuraColors DEFAULT = new AuraColors(
        PRESET_DEFAULT, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF
    );

    public static final Codec<AuraColors> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.INT.optionalFieldOf("preset", PRESET_DEFAULT).forGetter(AuraColors::presetId),
            Codec.INT.optionalFieldOf("core", 0xFFFFFF).forGetter(AuraColors::coreColor),
            Codec.INT.optionalFieldOf("body", 0xFFFFFF).forGetter(AuraColors::bodyColor),
            Codec.INT.optionalFieldOf("edge", 0xFFFFFF).forGetter(AuraColors::edgeColor),
            Codec.INT.optionalFieldOf("spark", 0xFFFFFF).forGetter(AuraColors::sparkColor)
        ).apply(instance, AuraColors::new)
    );

    public static final StreamCodec<FriendlyByteBuf, AuraColors> STREAM_CODEC = StreamCodec.of(
        (buf, c) -> {
            buf.writeVarInt(c.presetId());
            buf.writeInt(c.coreColor());
            buf.writeInt(c.bodyColor());
            buf.writeInt(c.edgeColor());
            buf.writeInt(c.sparkColor());
        },
        buf -> new AuraColors(
            buf.readVarInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt()
        )
    );

    public static AuraColors preset(int id, AuraTier tier) {
        return switch (id) {
            case PRESET_UI_EXPLOSIVE -> new AuraColors(id, 0xF0FFFF, 0x2BB8FF, 0x6D1BFF, 0xFF6A2B);
            case PRESET_SILVER_UI -> new AuraColors(id, 0xFFFFFF, 0xC8DCF5, 0x2864E6, 0xDCEEFF);
            case PRESET_SSJ_GOLD -> new AuraColors(id, 0xFFF6B3, 0xFFD000, 0xFF6A00, 0xFFF275);
            case PRESET_ULTRA_EGO -> new AuraColors(id, 0xF4B8FF, 0x9E1BFF, 0x2B0059, 0xFF3399);
            case PRESET_BLACK_FLAME -> new AuraColors(id, 0xFF4D2E, 0x1A1024, 0x4D0A14, 0xFF2200);
            default -> tier != null
                ? new AuraColors(PRESET_DEFAULT, tier.coreColor, tier.midColor, tier.outerColor, tier.accentColor)
                : DEFAULT;
        };
    }

    public static String presetName(int id) {
        return switch (id) {
            case PRESET_DEFAULT -> "Mac dinh";
            case PRESET_UI_EXPLOSIVE -> "UI Xanh";
            case PRESET_SILVER_UI -> "Silver UI";
            case PRESET_SSJ_GOLD -> "SSJ Vang";
            case PRESET_ULTRA_EGO -> "Ultra Ego";
            case PRESET_BLACK_FLAME -> "Hac Hoa";
            default -> "Tuy chinh";
        };
    }

    public AuraColors resolve(AuraTier tier) {
        if (presetId == PRESET_DEFAULT && tier != null) {
            return new AuraColors(PRESET_DEFAULT, tier.coreColor, tier.midColor, tier.outerColor, tier.accentColor);
        }
        return this;
    }

    public int layerColor(int layer) {
        return switch (layer) {
            case 0 -> coreColor;
            case 1 -> bodyColor;
            case 2 -> edgeColor;
            default -> sparkColor;
        };
    }

    public AuraColors withLayer(int layer, int rgb) {
        int c = clampRgb(rgb);
        return switch (layer) {
            case 0 -> new AuraColors(PRESET_CUSTOM, c, bodyColor, edgeColor, sparkColor);
            case 1 -> new AuraColors(PRESET_CUSTOM, coreColor, c, edgeColor, sparkColor);
            case 2 -> new AuraColors(PRESET_CUSTOM, coreColor, bodyColor, c, sparkColor);
            default -> new AuraColors(PRESET_CUSTOM, coreColor, bodyColor, edgeColor, c);
        };
    }

    public AuraColors sanitized() {
        int clampedId = (presetId >= PRESET_CUSTOM && presetId < PRESET_COUNT) ? presetId : PRESET_DEFAULT;
        return new AuraColors(
            clampedId,
            clampRgb(coreColor),
            clampRgb(bodyColor),
            clampRgb(edgeColor),
            clampRgb(sparkColor)
        );
    }

    public static int clampRgb(int rgb) {
        return rgb & 0xFFFFFF;
    }

    public static String formatHex(int rgb) {
        return String.format("#%06X", clampRgb(rgb));
    }
}
