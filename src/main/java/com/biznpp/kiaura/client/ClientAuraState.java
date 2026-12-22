package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraSyncPayload;
import com.biznpp.kiaura.AuraTier;
import com.biznpp.kiaura.ComboShockwavePayload;
import com.biznpp.kiaura.ShockwaveVisualPayload;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientAuraState {
    public static final class ActiveShockwave {
        public final double x, y, z;
        public final float maxRadius;
        public final int maxTicks;
        public final int bodyRgb, rimRgb;
        public final boolean isLightSphere;
        public int ageTicks = 0;

        public ActiveShockwave(double x, double y, double z, float maxRadius, int maxTicks,
                               int bodyRgb, int rimRgb, boolean isLightSphere) {
            this.x = x; this.y = y; this.z = z;
            this.maxRadius = maxRadius;
            this.maxTicks = Math.max(1, maxTicks);
            this.bodyRgb = bodyRgb;
            this.rimRgb = rimRgb;
            this.isLightSphere = isLightSphere;
        }
    }

    private static final Map<UUID, AuraData> PLAYER_AURA = new ConcurrentHashMap<>();
    private static final List<ActiveShockwave> SHOCKWAVES = new ArrayList<>();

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
        data.chargingShockwave = pkt.chargingShockwave();
        data.shockwaveCharge = pkt.shockwaveCharge();
        data.shockwaveCooldown = pkt.shockwaveCooldown();
        data.chargingLightSphere = pkt.chargingLightSphere();
        data.lightSphereCharge = pkt.lightSphereCharge();
        data.lightSphereCooldown = pkt.lightSphereCooldown();
        data.comboWindowTicks = pkt.comboWindowTicks();
    }

    public static void addShockwave(ShockwaveVisualPayload p) {
        SHOCKWAVES.add(new ActiveShockwave(
                p.x(), p.y(), p.z(), p.radius(), p.durationTicks(),
                p.bodyRgb(), p.rimRgb(), p.isLightSphere()
        ));
        triggerShake(p.shakeStrength(), p.durationTicks());
    }

    public static void addComboBurst(ComboShockwavePayload p) {
        SHOCKWAVES.add(new ActiveShockwave(
                p.x(), p.y(), p.z(), p.radius(), 26,
                p.coreRgb(), p.lightningRgb(), false
        ));
        triggerShake(p.shakeStrength(), 26);
    }

    public static void triggerShake(float strength, int ticks) {
        if (strength >= shakeAmplitude || shakeTicksRemaining <= 0) {
            shakeAmplitude = Math.min(2.0f, strength);
            shakeTotalTicks = Math.max(1, ticks);
            shakeTicksRemaining = shakeTotalTicks;
        }
    }

    public static float currentShakeFactor() {
        if (shakeTicksRemaining <= 0) return 0.0f;
        float t = (float) shakeTicksRemaining / (float) shakeTotalTicks;
        return shakeAmplitude * t * t; // damped quadratic falloff
    }

    public static void tick() {
        if (shakeTicksRemaining > 0) {
            shakeTicksRemaining--;
            if (shakeTicksRemaining == 0) shakeAmplitude = 0.0f;
        }
        Iterator<ActiveShockwave> it = SHOCKWAVES.iterator();
        while (it.hasNext()) {
            ActiveShockwave sw = it.next();
            sw.ageTicks++;
            if (sw.ageTicks >= sw.maxTicks) {
                it.remove();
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
}
