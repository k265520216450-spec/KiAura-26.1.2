package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraSyncPayload;
import com.biznpp.kiaura.AuraTier;
import com.biznpp.kiaura.ComboShockwavePayload;
import com.biznpp.kiaura.ShockwaveVisualPayload;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ClientAuraState {
    private static final int MAX_SHOCKWAVES = 24;
    private static final int MAX_SHAKE_TICKS = 45;

    public static final class ActiveShockwave {
        public final double x, y, z;
        public final float maxRadius;
        public final int maxTicks;
        public final int bodyRgb, rimRgb;
        public final boolean isLightSphere;
        public final boolean isCombo;
        public int ageTicks = 0;

        public ActiveShockwave(double x, double y, double z, float maxRadius, int maxTicks,
                               int bodyRgb, int rimRgb, boolean isLightSphere) {
            this(x, y, z, maxRadius, maxTicks, bodyRgb, rimRgb, isLightSphere, false);
        }

        public ActiveShockwave(double x, double y, double z, float maxRadius, int maxTicks,
                               int bodyRgb, int rimRgb, boolean isLightSphere, boolean isCombo) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.maxRadius = maxRadius;
            this.maxTicks = Math.max(1, maxTicks);
            this.bodyRgb = bodyRgb;
            this.rimRgb = rimRgb;
            this.isLightSphere = isLightSphere;
            this.isCombo = isCombo;
        }

        public float progress(float partialTick) {
            return Math.max(0.0f, Math.min(1.0f, (ageTicks + partialTick) / (float) maxTicks));
        }
    }

    private static final Map<UUID, AuraData> PLAYER_AURA = new ConcurrentHashMap<>();
    private static final List<ActiveShockwave> SHOCKWAVES = new CopyOnWriteArrayList<>();

    public static float shakeAmplitude = 0.0f;
    public static int shakeTicksRemaining = 0;
    public static int shakeTotalTicks = 1;

    private ClientAuraState() {}

    public static AuraData getOrCreate(UUID uuid) {
        return PLAYER_AURA.computeIfAbsent(uuid, k -> new AuraData());
    }

    public static AuraData get(UUID uuid) {
        return PLAYER_AURA.get(uuid);
    }

    public static void applySync(AuraSyncPayload pkt) {
        AuraData data = getOrCreate(pkt.playerUuid());
        data.equippedTier = AuraTier.byOrdinalOrNull(pkt.tierOrdinal());
        data.colors.copyFrom(pkt.colors());
        data.chargingKi = pkt.chargingKi();
        data.kiCharge = pkt.kiCharge();
        data.kiChargeTicks = pkt.kiChargeTicks();
        data.chargingShockwave = pkt.chargingShockwave();
        data.shockwaveCharge = pkt.shockwaveCharge();
        data.shockwaveHoldTicks = pkt.shockwaveHoldTicks();
        data.shockwaveCooldown = pkt.shockwaveCooldown();
        data.chargingLightSphere = pkt.chargingLightSphere();
        data.lightSphereCharge = pkt.lightSphereCharge();
        data.lightSphereHoldTicks = pkt.lightSphereHoldTicks();
        data.lightSphereCooldown = pkt.lightSphereCooldown();
        data.barrierEnabled = pkt.barrierEnabled();
        data.comboWindowTicks = pkt.comboWindowTicks();
    }

    public static void addShockwave(ShockwaveVisualPayload p) {
        trimShockwaves();
        SHOCKWAVES.add(new ActiveShockwave(
                p.x(), p.y(), p.z(), p.radius(), p.durationTicks(),
                p.bodyRgb(), p.rimRgb(), p.isLightSphere(), false
        ));
        triggerShake(p.shakeStrength(), Math.min(MAX_SHAKE_TICKS, p.durationTicks()));
    }

    public static void addComboBurst(ComboShockwavePayload p) {
        trimShockwaves();
        SHOCKWAVES.add(new ActiveShockwave(
                p.x(), p.y(), p.z(), p.radius(), 28,
                p.coreRgb(), p.lightningRgb(), false, true
        ));
        triggerShake(p.shakeStrength(), 28);
    }

    private static void trimShockwaves() {
        while (SHOCKWAVES.size() >= MAX_SHOCKWAVES) {
            SHOCKWAVES.remove(0);
        }
    }

    public static void triggerShake(float strength, int ticks) {
        if (strength >= shakeAmplitude || shakeTicksRemaining <= 0) {
            shakeAmplitude = Math.min(2.0f, strength);
            shakeTotalTicks = Math.max(1, Math.min(MAX_SHAKE_TICKS, ticks));
            shakeTicksRemaining = shakeTotalTicks;
        }
    }

    public static float currentShakeFactor() {
        if (shakeTicksRemaining <= 0) return 0.0f;
        float t = (float) shakeTicksRemaining / (float) shakeTotalTicks;
        return shakeAmplitude * t * t;
    }

    public static void tick() {
        if (shakeTicksRemaining > 0) {
            shakeTicksRemaining--;
            if (shakeTicksRemaining == 0) shakeAmplitude = 0.0f;
        }

        SHOCKWAVES.removeIf(sw -> ++sw.ageTicks >= sw.maxTicks);

        // Dự đoán tăng mượt số tick đang tụ giữa các nhịp sync của server
        for (AuraData data : PLAYER_AURA.values()) {
            if (data.equippedTier == null) continue;
            if (data.chargingKi && data.kiChargeTicks < data.equippedTier.maxChargeTicks) {
                data.kiChargeTicks = Math.min(data.equippedTier.maxChargeTicks, data.kiChargeTicks + 2);
                data.kiCharge = data.kiChargeRatio();
            }
            if (data.chargingShockwave && data.shockwaveHoldTicks < AuraTier.MAX_SHOCKWAVE_HOLD_TICKS) {
                data.shockwaveHoldTicks++;
                data.shockwaveCharge = data.shockwaveHoldRatio();
            }
            if (data.chargingLightSphere && data.lightSphereHoldTicks < AuraTier.LIGHT_SPHERE_RADIUS_MAX_TICKS * 4) {
                data.lightSphereHoldTicks++;
                data.lightSphereCharge = data.lightSphereRadiusRatio();
            }
        }
    }

    public static List<ActiveShockwave> getShockwaves() {
        return SHOCKWAVES;
    }

    public static AuraColors localColors(UUID localUuid) {
        AuraData d = PLAYER_AURA.get(localUuid);
        return d != null ? d.colors : AuraColors.defaultColors();
    }

    public static void clear() {
        PLAYER_AURA.clear();
        SHOCKWAVES.clear();
        shakeAmplitude = 0.0f;
        shakeTicksRemaining = 0;
        shakeTotalTicks = 1;
    }
}
