package com.biznpp.kiaura;

import net.minecraft.network.FriendlyByteBuf;

/**
 * 4-layer signature RGB colors for KiAura (Core/Loi, Body/Than, Rim/Vien, Lightning/Set).
 * Each tier has its own locked palette growing richer, deeper, and bolder from Dirt -> Netherite.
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

    // 8 bảng màu riêng biệt theo đúng thứ tự bậc (0: Đất -> 7: Netherite), đậm dần và ngầu dần
    public static final AuraColors[] TIER_COLORS = new AuraColors[]{
            new AuraColors(0xF5E6D3, 0xB88255, 0x6E4726, 0xFFD9B0), // 1. Đất - nâu đất mộc, dịu
            new AuraColors(0xF2F6FA, 0x94A6B8, 0x4A5B6B, 0xDCEAFF), // 2. Đá - xám thép lạnh nhẹ
            new AuraColors(0xFFE6C7, 0xE66D24, 0x8F2D09, 0xFFCC5C), // 3. Đồng - cam đồng ánh kim
            new AuraColors(0xFFFFFF, 0xC2D9F0, 0x4D7094, 0xE3F4FF), // 4. Sắt - bạc thép sáng sắc
            new AuraColors(0xFFFFCC, 0xFFC400, 0xC75300, 0xFFF275), // 5. Vàng - vàng ròng rực chói
            new AuraColors(0xE0FFFF, 0x00AEFF, 0x0036A3, 0x80F4FF), // 6. Kim Cương - xanh lam điện quang đậm
            new AuraColors(0xC7FFE2, 0x00D966, 0x004D36, 0x5EFFA8), // 7. Ngọc Lục Bảo - lục bảo sâu huyền bí
            new AuraColors(0xFFD6FF, 0x8F00FF, 0xD9002B, 0xFF47DA)  // 8. Netherite - tím hắc ám pha đỏ huyết đậm nhất
    };

    // Giữ lại để tương thích nếu file cũ có gọi tới
    public static final Preset[] PRESETS = new Preset[]{
            new Preset("preset.kiaura.ui_blue",   0xE0FFFF, 0x00AEFF, 0x0036A3, 0x80F4FF),
            new Preset("preset.kiaura.silver_ui", 0xFFFFFF, 0xC2D9F0, 0x4D7094, 0xE3F4FF),
            new Preset("preset.kiaura.gold_ki",   0xFFFFCC, 0xFFC400, 0xC75300, 0xFFF275),
            new Preset("preset.kiaura.crimson",   0xFFD6D6, 0xE6192E, 0x7A0016, 0xFF99A8),
            new Preset("preset.kiaura.emerald",   0xC7FFE2, 0x00D966, 0x004D36, 0x5EFFA8),
            new Preset("preset.kiaura.void",      0xFFD6FF, 0x8F00FF, 0xD9002B, 0xFF47DA)
    };

    public AuraColors(int coreRgb, int bodyRgb, int rimRgb, int lightningRgb) {
        this.coreRgb = coreRgb & 0xFFFFFF;
        this.bodyRgb = bodyRgb & 0xFFFFFF;
        this.rimRgb = rimRgb & 0xFFFFFF;
        this.lightningRgb = lightningRgb & 0xFFFFFF;
    }

    public static AuraColors forTier(int tierOrdinal) {
        if (tierOrdinal < 0 || tierOrdinal >= TIER_COLORS.length) {
            return defaultColors();
        }
        return TIER_COLORS[tierOrdinal].copy();
    }

    public static AuraColors defaultColors() {
        return TIER_COLORS[0].copy();
    }

    public AuraColors copy() {
        return new AuraColors(coreRgb, bodyRgb, rimRgb, lightningRgb);
    }

    public void copyFrom(AuraColors other) {
        if (other == null) return;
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
