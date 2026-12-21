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
        boolean isChargePulse = maxRadius < 10.0f;
        long duration = isChargePulse ? 520L : (900L + tier.ordinal() * 240L);
        SHOCKWAVES.add(new ActiveShockwave(x, y, z, tier, maxRadius, System.currentTimeMillis(), duration));
        float shakeBoost = isChargePulse ? 0.12f : (0.35f + tier.ordinal() * 0.2f);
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
