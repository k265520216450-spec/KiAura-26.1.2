package com.biznpp.kiaura.client;

import com.biznpp.kiaura.aura.AuraTier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class AuraClientState {
    public record ActiveShockwave(
        double x,
        double y,
        double z,
        AuraTier tier,
        float maxRadius,
        int coreColor,
        int bodyColor,
        int edgeColor,
        int sparkColor,
        boolean bigBlast,
        long startTimeMs,
        long durationMs
    ) {
        public float progress(long nowMs) {
            return Math.min(1.0f, Math.max(0.0f, (nowMs - startTimeMs) / (float) durationMs));
        }

        public float currentRadius(long nowMs) {
            float t = progress(nowMs);
            float eased = 1.0f - (float) Math.pow(1.0 - t, 3.0);
            return maxRadius * eased;
        }
    }

    private static final List<ActiveShockwave> SHOCKWAVES = new ArrayList<>();
    private static float shakeTrauma = 0.0f;

    private AuraClientState() {}

    public static void addShockwave(double x, double y, double z, AuraTier tier, float maxRadius) {
        boolean bigBlast = maxRadius >= 10.0f;
        int core = tier != null ? tier.coreColor : 0xFFFFFF;
        int body = tier != null ? tier.midColor : 0x88CCFF;
        int edge = tier != null ? tier.outerColor : 0x2244AA;
        int spark = tier != null ? tier.accentColor : 0xFFFFFF;
        addShockwave(x, y, z, tier, maxRadius, core, body, edge, spark, bigBlast);
    }

    public static void addShockwave(
        double x,
        double y,
        double z,
        AuraTier tier,
        float maxRadius,
        int coreColor,
        int bodyColor,
        int edgeColor,
        int sparkColor,
        boolean bigBlast
    ) {
        int tierOrd = tier != null ? tier.ordinal() : 0;
        long duration = bigBlast ? (900L + tierOrd * 240L) : 520L;
        SHOCKWAVES.add(new ActiveShockwave(
            x, y, z, tier, maxRadius,
            coreColor, bodyColor, edgeColor, sparkColor, bigBlast,
            System.currentTimeMillis(), duration
        ));
        float shakeBoost = bigBlast ? (0.35f + tierOrd * 0.2f) : 0.12f;
        shakeTrauma = Math.min(1.0f, shakeTrauma + shakeBoost);
    }

    public static void bumpShake(float targetMin) {
        shakeTrauma = Math.max(shakeTrauma, Math.min(0.65f, targetMin));
    }

    public static List<ActiveShockwave> getActiveShockwaves() {
        long now = System.currentTimeMillis();
        Iterator<ActiveShockwave> it = SHOCKWAVES.iterator();
        while (it.hasNext()) {
            if (it.next().progress(now) >= 1.0f) {
                it.remove();
            }
        }
        return SHOCKWAVES;
    }

    public static void tickShake() {
        if (shakeTrauma > 0.0f) {
            shakeTrauma = Math.max(0.0f, shakeTrauma - 0.055f);
        }
    }

    public static float getShakeTrauma() {
        return shakeTrauma;
    }
}
