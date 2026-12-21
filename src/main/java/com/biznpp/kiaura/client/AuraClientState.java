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
            float eased = 1.0f - (float) Math.pow(1.0 - t, 3.2);
            return maxRadius * eased;
        }
    }

    private static final List<ActiveShockwave> SHOCKWAVES = new ArrayList<>();
    private static float shakeTrauma = 0.0f;
    private static float lightSphereCameraZoom = 0.0f;
    private static float lightSphereCameraBonus = 0.0f;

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
        long duration;
        if (bigBlast) {
            if (maxRadius >= 55.0f) {
                duration = 3200L + tierOrd * 350L;
            } else {
                duration = (maxRadius >= 22.0f ? 1650L : 1050L) + tierOrd * 260L;
            }
        } else {
            duration = 560L;
        }
        SHOCKWAVES.add(new ActiveShockwave(
            x, y, z, tier, maxRadius,
            coreColor, bodyColor, edgeColor, sparkColor, bigBlast,
            System.currentTimeMillis(), duration
        ));
        float shakeBoost = bigBlast
            ? (0.55f + tierOrd * 0.18f + (maxRadius >= 55.0f ? 0.55f : (maxRadius >= 22.0f ? 0.35f : 0.0f)))
            : 0.22f;
        shakeTrauma = Math.min(1.0f, shakeTrauma + shakeBoost);
    }

    public static void bumpShake(float targetMin) {
        shakeTrauma = Math.max(shakeTrauma, Math.min(0.75f, targetMin));
    }

    public static void updateLightSphereCamera(boolean active, float ratio, int ticks) {
        float targetZoom = active ? Math.min(1.0f, 0.45f + ratio * 0.55f) : 0.0f;
        float extraGrowth = ticks > 80 ? Math.min(18.0f, (ticks - 80) / 9.0f) : 0.0f;
        float targetBonus = active ? (3.5f + ratio * 6.5f + extraGrowth) : 0.0f;

        float lerp = active ? 0.14f : 0.10f;
        lightSphereCameraZoom += (targetZoom - lightSphereCameraZoom) * lerp;
        lightSphereCameraBonus += (targetBonus - lightSphereCameraBonus) * lerp;

        if (!active && lightSphereCameraZoom < 0.002f) lightSphereCameraZoom = 0.0f;
        if (!active && lightSphereCameraBonus < 0.002f) lightSphereCameraBonus = 0.0f;
    }

    public static float getLightSphereCameraZoom() {
        return lightSphereCameraZoom;
    }

    public static float getLightSphereCameraBonus() {
        return lightSphereCameraBonus;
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
            shakeTrauma = Math.max(0.0f, shakeTrauma - 0.040f);
        }
    }

    public static float getShakeTrauma() {
        return shakeTrauma;
    }
}
