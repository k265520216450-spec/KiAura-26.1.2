package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraSyncPayload;
import com.biznpp.kiaura.AuraTier;
import com.biznpp.kiaura.ComboShockwavePayload;
import com.biznpp.kiaura.ShockwaveVisualPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ClientAuraState {
    private static final int MAX_SHOCKWAVES = 28;
    private static final int MAX_SHAKE_TICKS = 45;
    public static final float LIGHT_SPHERE_FLIGHT_SPEED = 2.2f;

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

    public static final class FlyingLightSphere {
        public Vec3 prevPos;
        public Vec3 pos;
        public final Vec3 dir;
        public final float speed;
        public final float orbRadius;
        public final int coreRgb, bodyRgb, rimRgb, lightningRgb;
        public int ageTicks = 0;
        public final int maxTicks;
        public final List<Vec3> trail = new CopyOnWriteArrayList<>();

        public FlyingLightSphere(Vec3 start, Vec3 dir, float speed, float orbRadius, int maxTicks, AuraColors c) {
            this.prevPos = start;
            this.pos = start;
            this.dir = dir.normalize();
            this.speed = speed;
            this.orbRadius = Math.max(0.8f, orbRadius);
            this.maxTicks = maxTicks;
            this.coreRgb = c.coreRgb;
            this.bodyRgb = c.bodyRgb;
            this.rimRgb = c.rimRgb;
            this.lightningRgb = c.lightningRgb;
            this.trail.add(start);
        }

        public Vec3 renderPos(float partialTick) {
            return prevPos.lerp(pos, partialTick);
        }
    }

    private static final Map<UUID, AuraData> PLAYER_AURA = new ConcurrentHashMap<>();
    private static final List<ActiveShockwave> SHOCKWAVES = new CopyOnWriteArrayList<>();
    private static final List<FlyingLightSphere> FLYING_SPHERES = new CopyOnWriteArrayList<>();

    public static float shakeAmplitude = 0.0f;
    public static int shakeTicksRemaining = 0;
    public static int shakeTotalTicks = 1;

    private static float lightSphereCameraBonus = 0.0f;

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
        // Khóa màu theo đúng bậc vật phẩm
        if (data.equippedTier != null) {
            data.colors.copyFrom(AuraColors.forTier(data.equippedTier.ordinal()));
        } else {
            data.colors.copyFrom(pkt.colors());
        }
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

    public static void updateLightSphereCamera(boolean active, float orbRadius) {
        float targetBonus = active ? Math.min(36.0f, 4.5f + orbRadius * 2.1f) : 0.0f;
        float lerp = active ? 0.14f : 0.08f;
        lightSphereCameraBonus += (targetBonus - lightSphereCameraBonus) * lerp;
        if (!active && lightSphereCameraBonus < 0.01f) {
            lightSphereCameraBonus = 0.0f;
        }
    }

    public static float getLightSphereCameraBonus() {
        return lightSphereCameraBonus;
    }

    public static void launchLocalSphere(Player player, AuraTier tier, float holdTicks) {
        if (player == null || tier == null) return;
        float orbR = tier.computeLightSphereOrbRadius(holdTicks);
        Vec3 look = player.getLookAngle().normalize();
        Vec3 start = player.getEyePosition().add(look.scale(1.6 + Math.min(3.5, orbR * 0.45))).add(0, Math.min(3.0, orbR * 0.35), 0);
        AuraColors c = AuraColors.forTier(tier.ordinal());
        FLYING_SPHERES.add(new FlyingLightSphere(start, look, LIGHT_SPHERE_FLIGHT_SPEED, Math.min(7.5f, orbR), 42, c));
    }

    public static List<FlyingLightSphere> getFlyingSpheres() {
        return FLYING_SPHERES;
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

        // Cập nhật đường bay của quả cầu Mặt Trời mini trên client cho mượt
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            FLYING_SPHERES.removeIf(fs -> {
                fs.prevPos = fs.pos;
                Vec3 next = fs.pos.add(fs.dir.scale(fs.speed));
                BlockHitResult hit = mc.level.clip(new ClipContext(
                        fs.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                fs.ageTicks++;
                if (hit.getType() != HitResult.Type.MISS || fs.ageTicks >= fs.maxTicks) {
                    Vec3 end = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : next;
                    fs.pos = end;
                    return true;
                }
                fs.pos = next;
                fs.trail.add(next);
                while (fs.trail.size() > 14) {
                    fs.trail.remove(0);
                }
                return false;
            });
        }

        // Tăng mượt số tick tụ chiêu giữa các lần đồng bộ server
        for (AuraData data : PLAYER_AURA.values()) {
            if (data.equippedTier == null) continue;
            if (data.chargingKi && data.kiChargeTicks < data.equippedTier.maxChargeTicks) {
                data.kiChargeTicks = Math.min(data.equippedTier.maxChargeTicks, data.kiChargeTicks + 1);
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
        if (d != null && d.equippedTier != null) {
            return AuraColors.forTier(d.equippedTier.ordinal());
        }
        return AuraColors.defaultColors();
    }

    public static void clear() {
        PLAYER_AURA.clear();
        SHOCKWAVES.clear();
        FLYING_SPHERES.clear();
        lightSphereCameraBonus = 0.0f;
        shakeAmplitude = 0.0f;
        shakeTicksRemaining = 0;
        shakeTotalTicks = 1;
    }
}
