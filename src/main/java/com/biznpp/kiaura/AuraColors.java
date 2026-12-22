package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 4-layer customizable RGB colors for KiAura rendering and HUD:
 * Core (Loi), Body (Than), Rim (Vien), Lightning (Set).
 */
public final class AuraColors {
    public static final int LAYER_CORE = 0;
    public static final int LAYER_BODY = 1;
    public static final int LAYER_RIM = 2;
    public static final int LAYER_LIGHTNING = 3;

    public int coreRgb;
    public int bodyRgb;
    public int rimRgb;
    public int lightningRgb;

    public record Preset(String translationKey, int coreRgb, int bodyRgb, int rimRgb, int lightningRgb) {}

    public static final Preset[] PRESETS = new Preset[]{
            new Preset("preset.kiaura.ui_blue",   0xD4FFFF, 0x38C6FF, 0x226BFF, 0xF2FFFF),
            new Preset("preset.kiaura.silver_ui", 0xFFFFFF, 0xC6D8EA, 0x7A93B2, 0xEAF6FF),
            new Preset("preset.kiaura.gold_ki",   0xFFF6A0, 0xFFBE24, 0xFF6814, 0xFFFFDC),
            new Preset("preset.kiaura.crimson",   0xFFD4C4, 0xFF3A2A, 0x9C0F2E, 0xFFE696),
            new Preset("preset.kiaura.emerald",   0xC8FFD4, 0x24EA7A, 0x10B094, 0xECFFF0),
            new Preset("preset.kiaura.void",      0xFFD0FF, 0xB838FF, 0xFF5628, 0xFFE6FF)
    };

    public AuraColors(int coreRgb, int bodyRgb, int rimRgb, int lightningRgb) {
        this.coreRgb = coreRgb & 0xFFFFFF;
        this.bodyRgb = bodyRgb & 0xFFFFFF;
        this.rimRgb = rimRgb & 0xFFFFFF;
        this.lightningRgb = lightningRgb & 0xFFFFFF;
    }

    public static AuraColors defaultColors() {
        Preset p = PRESETS[0];
        return new AuraColors(p.coreRgb(), p.bodyRgb(), p.rimRgb(), p.lightningRgb());
    }

    public AuraColors copy() {
        return new AuraColors(coreRgb, bodyRgb, rimRgb, lightningRgb);
    }

    public void copyFrom(AuraColors other) {
        this.coreRgb = other.coreRgb & 0xFFFFFF;
        this.bodyRgb = other.bodyRgb & 0xFFFFFF;
        this.rimRgb = other.rimRgb & 0xFFFFFF;
        this.lightningRgb = other.lightningRgb & 0xFFFFFF;
    }

    public void applyPreset(int index) {
        if (index >= 0 && index < PRESETS.length) {
            Preset p = PRESETS[index];
            this.coreRgb = p.coreRgb();
            this.bodyRgb = p.bodyRgb();
            this.rimRgb = p.rimRgb();
            this.lightningRgb = p.lightningRgb();
        }
    }

    public int getLayer(int layerIndex) {
        return switch (layerIndex) {
            case LAYER_CORE -> coreRgb;
            case LAYER_BODY -> bodyRgb;
            case LAYER_RIM -> rimRgb;
            case LAYER_LIGHTNING -> lightningRgb;
            default -> bodyRgb;
        };
    }

    public void setLayer(int layerIndex, int rgb) {
        int masked = rgb & 0xFFFFFF;
        switch (layerIndex) {
            case LAYER_CORE -> coreRgb = masked;
            case LAYER_BODY -> bodyRgb = masked;
            case LAYER_RIM -> rimRgb = masked;
            case LAYER_LIGHTNING -> lightningRgb = masked;
            default -> bodyRgb = masked;
        }
    }

    public static int red(int rgb) { return (rgb >> 16) & 0xFF; }
    public static int green(int rgb) { return (rgb >> 8) & 0xFF; }
    public static int blue(int rgb) { return rgb & 0xFF; }

    public static int pack(int r, int g, int b) {
        return (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public static int argb(int rgb, int alpha) {
        return (clamp(alpha) << 24) | (rgb & 0xFFFFFF);
    }

    public static String toHex(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeInt(coreRgb);
        buf.writeInt(bodyRgb);
        buf.writeInt(rimRgb);
        buf.writeInt(lightningRgb);
    }

    public static AuraColors read(FriendlyByteBuf buf) {
        return new AuraColors(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt());
    }
}
