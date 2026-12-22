package com.biznpp.kiaura;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class AuraServerHandler {
    private static final Identifier HP_MOD_ID = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_hp");
    private static final Identifier ATK_MOD_ID = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_atk");
    private static final Identifier SPD_MOD_ID = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_spd");
    private static final Identifier KB_RES_MOD_ID = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_kb_res");

    // Ngân sách đào hố cầu lớn mượt mà (bán kính hố tối đa 50 block = đường kính 100 block)
    private static final int CRATER_BLOCKS_PER_TICK = 4200;
    private static final int CRATER_SCANS_PER_TICK = 32000;
    private static final int MAX_PENDING_CRATERS = 3;
    private static final double MAX_CARVE_RADIUS = 50.0;
    private static final int CRATER_SET_BLOCK_FLAGS =
            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final List<PendingCrater> PENDING_CRATERS = new ArrayList<>();
    private static int lastCraterTick = -1;

    private AuraServerHandler() {}

    private static final class PendingCrater {
        final ResourceKey<Level> dimension;
        final int cx, cy, cz;
        final int worldMinY, worldMaxY;
        final int maxRi;
        final double maxRSq;
        final double skipInnerSq;
        final AuraColors colors;

        int dyIdx = -1;
        int curDy;
        int curY;
        double remY;
        int xLim = -1;
        int curDx;
        int zLim = -1;
        int curDz;
        boolean hasMore;
        int ticksAlive = 0;

        PendingCrater(ResourceKey<Level> dimension,
                      int cx, int cy, int cz,
                      int worldMinY, int worldMaxY,
                      double maxR, double skipInnerR,
                      AuraColors colors) {
            this.dimension = dimension;
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.worldMinY = worldMinY;
            this.worldMaxY = worldMaxY;
            this.maxRi = (int) Math.ceil(maxR);
            this.maxRSq = maxR * maxR;
            this.skipInnerSq = skipInnerR * skipInnerR;
            this.colors = colors;
            this.hasMore = stepNext();
        }

        boolean stepNext() {
            curDz++;
            if (curDz <= zLim) return true;
            while (true) {
                curDx++;
                while (curDx <= xLim) {
                    double remX = remY - (double) curDx * curDx;
                    if (remX >= 0.0) {
                        zLim = (int) Math.floor(Math.sqrt(remX));
                        curDz = -zLim;
                        return true;
                    }
                    curDx++;
                }
                while (true) {
                    dyIdx++;
                    if (dyIdx > maxRi * 2) return false;
                    curDy = (dyIdx == 0) ? 0 : ((dyIdx % 2 == 1) ? -((dyIdx + 1) / 2) : (dyIdx / 2));
                    curY = cy + curDy;
                    if (curY < worldMinY || curY > worldMaxY) continue;
                    remY = maxRSq - (double) curDy * curDy;
                    if (remY < 0.0) continue;
                    xLim = (int) Math.floor(Math.sqrt(remY));
                    curDx = -xLim - 1;
                    break;
                }
            }
        }
    }

    public static AuraData getData(ServerPlayer player) {
        return ((AuraSlotHolder) player).kiaura$getAuraData();
    }

    public static void equipFromItem(ServerPlayer player, AuraTier tier) {
        AuraData data = getData(player);
        data.equip(tier);
        applyAttributes(player, data);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9f, 1.15f);
        player.sendOverlayMessage(Component.literal("Đã trang bị Hào Quang " + tier.displayNameVi + "!"));
        syncToTracking(player);
    }

    public static void handleAction(ServerPlayer player, AuraActionPayload payload) {
        AuraData data = getData(player);
        switch (payload.actionType()) {
            case AuraActionPayload.ACTION_EQUIP -> {
                AuraTier tier = AuraTier.byOrdinalOrNull(payload.tierOrdinal());
                if (tier != null && hasTierItemOrCreative(player, tier)) {
                    data.equip(tier);
                    applyAttributes(player, data);
                    player.level().playSound(null, player.blockPosition(),
                            SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85f, 1.15f);
                    player.sendOverlayMessage(Component.literal("Đã kích hoạt Hào Quang " + tier.displayNameVi));
                }
            }
            case AuraActionPayload.ACTION_UNEQUIP -> {
                data.equip(null);
                applyAttributes(player, data);
                resetFlightIfNeeded(player);
                player.sendOverlayMessage(Component.literal("Đã tháo Hào Quang."));
            }
            case AuraActionPayload.ACTION_SET_COLORS -> {
                if (payload.colors() != null) {
                    data.colors.copyFrom(payload.colors());
                }
            }
            case AuraActionPayload.ACTION_KI_START -> {
                if (data.equippedTier != null) {
                    data.chargingKi = true;
                    data.comboWindowTicks = Math.max(data.comboWindowTicks, 80);
                    player.level().playSound(null, player.blockPosition(),
                            SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7f, 0.75f);
                } else {
                    player.sendOverlayMessage(Component.literal("Bạn chưa trang bị Hào Quang! Nhấn [O] để mở menu."));
                }
            }
            case AuraActionPayload.ACTION_KI_STOP -> {
                if (data.chargingKi && data.equippedTier != null && data.kiChargeTicks >= 20) {
                    releaseKiBurst(player, data, data.equippedTier);
                }
                data.chargingKi = false;
                data.kiChargeTicks = Math.max(0, data.kiChargeTicks - 10);
                data.kiCharge = data.kiChargeRatio();
            }
            case AuraActionPayload.ACTION_TOGGLE_BARRIER -> {
                AuraTier tier = data.equippedTier;
                if (tier == null) {
                    player.sendOverlayMessage(Component.literal("Bạn chưa trang bị Hào Quang!"));
                } else if (!tier.hasInherited(AuraTier.IRON)) {
                    player.sendOverlayMessage(Component.literal("Rào chắn đẩy quái mở khóa từ bậc Sắt trở lên!"));
                } else {
                    data.barrierEnabled = !data.barrierEnabled;
                    player.sendOverlayMessage(Component.literal(data.barrierEnabled
                            ? String.format("Rào chắn Hào Quang: BẬT (%.1fm)", tier.barrierRadius)
                            : "Rào chắn Hào Quang: TẮT"));
                }
            }
            default -> {}
        }
        syncToTracking(player);
    }

    private static void releaseKiBurst(ServerPlayer player, AuraData data, AuraTier tier) {
        ServerLevel level = player.level();
        Vec3 origin = player.position();
        float ratio = data.kiChargeRatio();
        data.comboWindowTicks = 80;

        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.85f, 0.65f + ratio * 0.25f);
        float visualR = (float) (3.0 + tier.ordinal() * 0.7 + ratio * 3.5);
        broadcastToNearby(level, origin, Math.max(64.0, visualR * 4.0), new ShockwaveVisualPayload(
                origin.x, origin.y + 0.2, origin.z,
                visualR, 0.25f + 0.35f * ratio, 16,
                data.colors.bodyRgb, data.colors.lightningRgb, false
        ));
    }

    public static void handleShockwave(ServerPlayer player, ShockwavePayload payload) {
        AuraData data = getData(player);
        AuraTier tier = data.equippedTier;
        if (tier == null) {
            player.sendOverlayMessage(Component.literal("Bạn chưa trang bị Hào Quang!"));
            return;
        }

        if (!payload.releasing()) {
            if (data.shockwaveCooldown > 0) {
                player.sendOverlayMessage(Component.literal(
                        String.format("Sóng xung kích [G] đang hồi (%.1fs)", data.shockwaveCooldown / 20.0f)));
                return;
            }
            data.chargingShockwave = true;
            data.shockwaveHoldTicks = 0;
            data.shockwaveCharge = 0.0f;
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.85f, 0.65f);
            syncToTracking(player);
            return;
        }

        if (!data.chargingShockwave && data.shockwaveCooldown > 0) return;
        if (data.shockwaveCooldown > 0) return;

        float ratio = Math.max(data.shockwaveHoldRatio(), Math.max(0.0f, Math.min(1.0f, payload.chargeRatio())));
        boolean isCombo = data.chargingKi || data.comboWindowTicks > 0;

        data.chargingShockwave = false;
        data.shockwaveCharge = 0.0f;
        data.shockwaveHoldTicks = 0;
        data.shockwaveCooldown = tier.shockwaveCooldownTicks;

        double radius = tier.computeShockwaveRadius(ratio, isCombo);
        double damage = tier.computeShockwaveDamage(ratio, isCombo);
        double knockback = 1.25 + ratio * 1.65 + (isCombo ? 0.85 : 0.0);

        ServerLevel level = player.level();
        Vec3 origin = player.position();
        AABB box = player.getBoundingBox().inflate(radius);
        DamageSource source = level.damageSources().playerAttack(player);

        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && !isFriendlyPet(player, e));
        for (LivingEntity target : targets) {
            double dist = target.position().distanceTo(origin);
            if (dist > radius) continue;

            double falloff = Math.max(0.40, 1.0 - dist / (radius + 1.0));
            target.hurtServer(level, source, (float) (damage * falloff));

            Vec3 delta = target.position().subtract(origin);
            Vec3 horiz = new Vec3(delta.x, 0.0, delta.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(1.0, 0.0, 0.0);

            target.push(horiz.x * knockback * falloff, 0.45 + 0.40 * ratio, horiz.z * knockback * falloff);
            target.hurtMarked = true;

            if (tier.slowsEnemies) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
            }
            if (tier.ignitesEnemies) {
                target.igniteForSeconds(4.0f);
            }
        }

        level.playSound(null, origin.x, origin.y, origin.z,
                isCombo ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.PLAYERS, 1.6f, isCombo ? 0.72f : 0.95f);
        if (isCombo) {
            level.playSound(null, origin.x, origin.y, origin.z,
                    SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.3f, 0.70f);
        }

        DustParticleOptions bodyDust = new DustParticleOptions(data.colors.bodyRgb, 2.4f);
        DustParticleOptions coreDust = new DustParticleOptions(data.colors.coreRgb, 1.9f);
        int pts = 40 + tier.ordinal() * 14 + Math.round(ratio * 24.0f);
        for (int i = 0; i < pts; i++) {
            double ang = (2.0 * Math.PI * i) / pts;
            double spd = 0.8 + ratio * 0.9 + tier.ordinal() * 0.14;
            level.sendParticles(i % 2 == 0 ? bodyDust : coreDust,
                    origin.x, origin.y + 0.4, origin.z, 0, Math.cos(ang) * spd, 0.08, Math.sin(ang) * spd, 1.0);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, origin.x, origin.y + 0.8, origin.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, origin.x, origin.y + 0.8, origin.z, 24, 0.8, 1.0, 0.8, 0.35);

        float shake = (float) ((0.55 + 0.85 * ratio) * (isCombo ? 1.35 : 1.0));
        broadcastToNearby(level, origin, Math.max(96.0, radius * 3.5), new ShockwaveVisualPayload(
                origin.x, origin.y + 0.15, origin.z,
                (float) radius, shake, isCombo ? 26 : 20,
                data.colors.bodyRgb, data.colors.rimRgb, false
        ));

        if (isCombo) {
            data.comboWindowTicks = 0;
            broadcastComboToNearby(level, origin, Math.max(112.0, radius * 3.5), new ComboShockwavePayload(
                    origin.x, origin.y + 0.6, origin.z,
                    (float) (radius * 1.18), shake * 1.15f,
                    data.colors.coreRgb, data.colors.lightningRgb
            ));
        }

        player.sendOverlayMessage(Component.literal(String.format(
                "%sSóng xung kích [G]! ST: %.0f | BK: %.1fm",
                isCombo ? "COMBO " : "", damage, radius)));
        syncToTracking(player);
    }

    public static void handleLightSphere(ServerPlayer player, LightSpherePayload payload) {
        AuraData data = getData(player);
        AuraTier tier = data.equippedTier;
        if (tier == null) {
            player.sendOverlayMessage(Component.literal("Bạn chưa trang bị Hào Quang!"));
            return;
        }

        if (!payload.releasing()) {
            if (data.lightSphereCooldown > 0) {
                player.sendOverlayMessage(Component.literal(
                        String.format("Mặt Trời mini [I] đang hồi (%.1fs)", data.lightSphereCooldown / 20.0f)));
                return;
            }
            data.chargingLightSphere = true;
            data.lightSphereHoldTicks = 0;
            data.lightSphereCharge = 0.0f;
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.3f, 0.72f);
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.1f, 0.52f);
            player.sendOverlayMessage(Component.literal("Đang hội tụ Quả cầu Mặt Trời [I]..."));
            syncToTracking(player);
            return;
        }

        if (data.lightSphereCooldown > 0) return;

        int holdTicks = Math.max(0, data.lightSphereHoldTicks);
        double seconds = holdTicks / 20.0;
        boolean isCombo = data.chargingKi || data.comboWindowTicks > 0;

        data.chargingLightSphere = false;
        data.lightSphereHoldTicks = 0;
        data.lightSphereCharge = 0.0f;
        data.lightSphereCooldown = tier.lightSphereCooldownTicks;

        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        double aimDist = 28.0 + Math.min(82.0, seconds * 5.0);
        BlockHitResult hit = level.clip(new ClipContext(
                eye, eye.add(look.scale(aimDist)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 impact;
        if (hit.getType() == HitResult.Type.BLOCK) {
            impact = hit.getLocation();
        } else {
            Vec3 horiz = new Vec3(look.x, 0.0, look.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(1.0, 0.0, 0.0);
            impact = player.position().add(horiz.scale(Math.min(58.0, 14.0 + seconds * 2.8)));
        }

        // Sát thương khóa cứng theo bậc (Netherite tối đa 500) & bán kính nổ/sóng phình dần (Netherite max 100)
        double damage = tier.computeLightSphereDamage(holdTicks, isCombo);
        double radius = tier.computeLightSphereRadius(holdTicks, isCombo);
        double craterRadius = Math.min(MAX_CARVE_RADIUS, Math.max(3.5, radius * 0.50));

        // Âm thanh đa lớp bùng nổ
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4.0f, 0.42f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.6f, 0.72f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 4.0f, 0.45f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 3.8f, 0.48f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 3.2f, 0.40f);

        // Sát thương & đẩy lùi diện rộng (lên tới bán kính 100 cho Netherite)
        DamageSource source = level.damageSources().playerAttack(player);
        AABB box = new AABB(
                impact.x - radius, impact.y - radius, impact.z - radius,
                impact.x + radius, impact.y + radius, impact.z + radius
        );
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && !isFriendlyPet(player, e))) {
            double dist = target.position().distanceTo(impact);
            if (dist > radius) continue;

            double falloff = Math.max(0.45, 1.0 - dist / (radius + 2.0));
            target.hurtServer(level, source, (float) (damage * falloff));

            Vec3 dir = target.position().subtract(impact);
            Vec3 horiz = new Vec3(dir.x, 0.0, dir.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(0.0, 0.0, 1.0);
            double impulse = (2.4 + Math.min(4.0, seconds * 0.28)) * Math.max(0.45, 1.0 - (dist / radius) * 0.45);
            target.push(horiz.x * impulse, 0.95 + Math.min(1.4, seconds * 0.12), horiz.z * impulse);
            target.hurtMarked = true;

            if (tier.slowsEnemies) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 3));
            }
            if (tier.ignitesEnemies || seconds >= 4.0) {
                target.igniteForSeconds(6.0f);
            }
        }

        // Hạt năng lượng bùng phát
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impact.x, impact.y + 1.2, impact.z, 6, 4.0, 2.5, 4.0, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, impact.x, impact.y + 2.0, impact.z, 64, 4.0, 5.0, 4.0, 0.65);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, impact.x, impact.y + 1.8, impact.z, 48, 4.5, 2.8, 4.5, 0.22);

        DustParticleOptions coreDust = new DustParticleOptions(data.colors.coreRgb, 3.0f);
        DustParticleOptions bodyDust = new DustParticleOptions(data.colors.bodyRgb, 3.4f);
        int pts = 72;
        for (int i = 0; i < pts; i++) {
            double ang = (2.0 * Math.PI * i) / pts;
            double spd = 1.25 + Math.min(2.2, seconds * 0.16);
            level.sendParticles(i % 2 == 0 ? coreDust : bodyDust,
                    impact.x, impact.y + 1.0, impact.z, 0, Math.cos(ang) * spd, 0.14, Math.sin(ang) * spd, 1.0);
        }

        // Đào hố cầu mượt mà: lõi đào tức thì, phần còn lại đưa vào hàng đợi theo tick
        int cx = (int) Math.floor(impact.x);
        int cy = (int) Math.floor(impact.y);
        int cz = (int) Math.floor(impact.z);
        double instantR = Math.min(9.0, craterRadius);
        carveInstantSphere(level, cx, cy, cz, instantR);

        if (craterRadius > instantR + 0.5) {
            if (PENDING_CRATERS.size() >= MAX_PENDING_CRATERS) {
                PENDING_CRATERS.remove(0);
            }
            PENDING_CRATERS.add(new PendingCrater(
                    level.dimension(), cx, cy, cz,
                    level.getMinY(), level.getMaxY() - 1,
                    craterRadius, instantR, data.colors.copy()
            ));
        }

        // Sóng xung kích kép + rung màn hình
        double broadcastRange = Math.max(128.0, radius * 2.5);
        float shake = (float) Math.min(2.0, (0.85 + 1.05 * Math.min(1.0, seconds / 10.0)) * (isCombo ? 1.2 : 1.0));
        int waveDuration = (int) Math.min(70, 32 + radius * 0.35);

        broadcastToNearby(level, impact, broadcastRange, new ShockwaveVisualPayload(
                impact.x, impact.y + 0.25, impact.z,
                (float) radius, shake, waveDuration,
                data.colors.coreRgb, data.colors.bodyRgb, true
        ));
        broadcastToNearby(level, impact, broadcastRange, new ShockwaveVisualPayload(
                impact.x, impact.y + 1.6, impact.z,
                (float) (radius * 0.68), shake * 0.7f, Math.max(24, waveDuration - 8),
                data.colors.lightningRgb, data.colors.rimRgb, true
        ));

        if (isCombo) {
            data.comboWindowTicks = 0;
            broadcastComboToNearby(level, impact, broadcastRange, new ComboShockwavePayload(
                    impact.x, impact.y + 0.8, impact.z,
                    (float) Math.min(AuraTier.MAX_LIGHT_SPHERE_RADIUS * 1.15, radius * 1.12),
                    Math.min(2.0f, shake * 1.1f),
                    data.colors.coreRgb, data.colors.lightningRgb
            ));
        }

        player.sendOverlayMessage(Component.literal(String.format(
                "%sMẶT TRỜI [I] NỔ! ST: %.0f | BK: %.0fm | Hố: d≈%.0fm",
                isCombo ? "COMBO " : "", damage, radius, craterRadius * 2.0)));
        syncToTracking(player);
    }

    public static void tickPlayer(ServerPlayer player) {
        AuraData data = getData(player);
        boolean dirty = false;

        MinecraftServer server = player.level().getServer();
        if (server != null && lastCraterTick != server.getTickCount()) {
            lastCraterTick = server.getTickCount();
            tickPendingCraters(server);
        }

        if (data.shockwaveCooldown > 0) {
            data.shockwaveCooldown--;
            dirty = true;
        }
        if (data.lightSphereCooldown > 0) {
            data.lightSphereCooldown--;
            dirty = true;
        }
        if (data.comboWindowTicks > 0) {
            data.comboWindowTicks--;
            dirty = true;
        }
        if (data.pulseCooldown > 0) {
            data.pulseCooldown--;
        }

        AuraTier tier = data.equippedTier;
        if (tier != null) {
            if (data.chargingKi) {
                data.kiChargeTicks = Math.min(tier.maxChargeTicks, data.kiChargeTicks + 2);
                data.kiCharge = data.kiChargeRatio();
                data.comboWindowTicks = 60;
                dirty = true;

                // Xung lực [F] kế thừa từ bậc Sắt trở lên
                if (tier.hasInherited(AuraTier.IRON) && data.pulseCooldown <= 0) {
                    data.pulseCooldown = 20;
                    applyKiChargePulse(player, tier, data);
                }
            } else if (data.kiChargeTicks > 0) {
                data.kiChargeTicks = Math.max(0, data.kiChargeTicks - 1);
                data.kiCharge = data.kiChargeRatio();
                dirty = true;
            }

            if (data.chargingShockwave) {
                data.shockwaveHoldTicks = Math.min(AuraTier.MAX_SHOCKWAVE_HOLD_TICKS, data.shockwaveHoldTicks + 1);
                data.shockwaveCharge = data.shockwaveHoldRatio();
                dirty = true;
            }

            if (data.chargingLightSphere) {
                // Tăng liên tục không khóa trần cứng để sóng xung kích & quả cầu phình to dần khi giữ tụ
                data.lightSphereHoldTicks = Math.min(AuraTier.LIGHT_SPHERE_RADIUS_MAX_TICKS * 4, data.lightSphereHoldTicks + 1);
                data.lightSphereCharge = data.lightSphereRadiusRatio();
                dirty = true;

                if (data.lightSphereHoldTicks % 20 == 0) {
                    double curDmg = tier.computeLightSphereDamage(data.lightSphereHoldTicks, data.chargingKi || data.comboWindowTicks > 0);
                    double curRad = tier.computeLightSphereRadius(data.lightSphereHoldTicks, data.chargingKi || data.comboWindowTicks > 0);
                    player.sendOverlayMessage(Component.literal(String.format(
                            "Tụ [I] %.0fs | ST: %.0f/%.0f | BK: %.0f/%.0fm",
                            data.lightSphereHoldTicks / 20.0,
                            curDmg, tier.lightSphereMaxDamage,
                            curRad, tier.lightSphereMaxRadius)));
                }
                if (data.lightSphereHoldTicks % 15 == 0) {
                    player.level().playSound(null, player.blockPosition(),
                            SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.55f,
                            Math.min(1.4f, 0.55f + data.lightSphereRadiusRatio() * 0.7f));
                    player.level().sendParticles(ParticleTypes.END_ROD,
                            player.getX(), player.getY() + 2.6, player.getZ(), 6, 0.9, 0.9, 0.9, 0.08);
                }
            }

            // Nội tại kế thừa
            if (tier.hasInherited(AuraTier.IRON) && data.barrierEnabled && !player.isSpectator() && player.tickCount % 2 == 0) {
                applyBarrier(player, tier);
            }
            applyTierPassives(player, tier);
            updateFlightAndBoost(player, data);
        } else {
            resetFlightIfNeeded(player);
        }

        if (dirty && player.tickCount % 2 == 0) {
            syncToTracking(player);
        }
    }

    private static void applyKiChargePulse(ServerPlayer player, AuraTier tier, AuraData data) {
        ServerLevel level = player.level();
        double radius = tier.barrierRadius + 1.8;
        DamageSource source = level.damageSources().playerAttack(player);
        AABB box = player.getBoundingBox().inflate(radius, 2.5, radius);

        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                en -> en != player && en.isAlive() && !isFriendlyPet(player, en)
                        && (isHostileTarget(player, en) || (en instanceof ServerPlayer other && !player.isAlliedTo(other))))) {
            e.hurtServer(level, source, tier.chargePulseDamage);
            Vec3 delta = e.position().subtract(player.position());
            Vec3 horiz = new Vec3(delta.x, 0.0, delta.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(1.0, 0.0, 0.0);
            e.push(horiz.x * 0.55, 0.16, horiz.z * 0.55);
            e.hurtMarked = true;

            if (tier.slowsEnemies) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, true, false));
            }
            if (tier.ignitesEnemies && data.kiCharge > 0.30f) {
                e.igniteForSeconds(2.0f);
            }
        }
    }

    private static void applyTierPassives(ServerPlayer player, AuraTier tier) {
        if (tier.fireResistant && player.isOnFire()) {
            player.clearFire();
        }
        if (player.tickCount % 20 == 0) {
            if (tier.fireResistant) {
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 0, true, false, false));
            }
            if (tier.hasInherited(AuraTier.DIAMOND)) {
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 80, 0, true, false, false));
            }
        }
        if (tier.regeneratesHealth && player.tickCount % 30 == 0 && player.getHealth() < player.getMaxHealth()) {
            player.heal(1.5f);
        }
    }

    private static void applyBarrier(ServerPlayer player, AuraTier tier) {
        double r = tier.barrierRadius;
        AABB box = player.getBoundingBox().inflate(r + 0.6, 2.0, r + 0.6);
        List<LivingEntity> targets = player.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e != player && e.isAlive() && !isFriendlyPet(player, e)
                        && (e instanceof Mob || (e instanceof ServerPlayer other && !player.isAlliedTo(other)))
        );

        for (LivingEntity target : targets) {
            double dx = target.getX() - player.getX();
            double dz = target.getZ() - player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist >= r) continue;

            double nx = dist < 0.001 ? 1.0 : dx / dist;
            double nz = dist < 0.001 ? 0.0 : dz / dist;
            double pushPower = Math.min(0.95, 0.28 + (r - dist) * 0.45);

            Vec3 vel = target.getDeltaMovement();
            double inward = vel.x * nx + vel.z * nz;
            double vx = (inward < 0.0 ? vel.x - nx * inward : vel.x) + nx * pushPower;
            double vz = (inward < 0.0 ? vel.z - nz * inward : vel.z) + nz * pushPower;
            target.setDeltaMovement(vx, Math.max(vel.y, 0.06), vz);
            target.hurtMarked = true;

            if (isHostileTarget(player, target)) {
                if (tier.slowsEnemies) {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 1, true, false));
                }
                if (tier.ignitesEnemies) {
                    target.igniteForSeconds(2.5f);
                }
            }
        }
    }

    private static void carveInstantSphere(ServerLevel level, int cx, int cy, int cz, double instantR) {
        double rSq = instantR * instantR;
        int ir = (int) Math.ceil(instantR);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int lastChunkX = Integer.MIN_VALUE;
        int lastChunkZ = Integer.MIN_VALUE;
        boolean lastChunkLoaded = false;

        for (int y = cy - ir; y <= cy + ir; y++) {
            if (y < level.getMinY() || y >= level.getMaxY()) continue;
            for (int x = cx - ir; x <= cx + ir; x++) {
                for (int z = cz - ir; z <= cz + ir; z++) {
                    double dx = x - cx, dy = y - cy, dz = z - cz;
                    if (dx * dx + dy * dy + dz * dz > rSq) continue;
                    int chX = x >> 4, chZ = z >> 4;
                    if (chX != lastChunkX || chZ != lastChunkZ) {
                        lastChunkX = chX;
                        lastChunkZ = chZ;
                        mpos.set(x, y, z);
                        lastChunkLoaded = level.isLoaded(mpos);
                    }
                    if (!lastChunkLoaded) continue;
                    mpos.set(x, y, z);
                    BlockState st = level.getBlockState(mpos);
                    if (st.isAir() || st.getDestroySpeed(level, mpos) < 0.0f) continue;
                    level.setBlock(mpos, Blocks.AIR.defaultBlockState(), CRATER_SET_BLOCK_FLAGS);
                }
            }
        }
    }

    private static void tickPendingCraters(MinecraftServer server) {
        if (PENDING_CRATERS.isEmpty()) return;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int totalBroken = 0;
        int totalScanned = 0;

        Iterator<PendingCrater> it = PENDING_CRATERS.iterator();
        while (it.hasNext()) {
            PendingCrater c = it.next();
            ServerLevel level = server.getLevel(c.dimension);
            if (level == null || !c.hasMore) {
                it.remove();
                continue;
            }

            c.ticksAlive++;
            int lastChunkX = Integer.MIN_VALUE;
            int lastChunkZ = Integer.MIN_VALUE;
            boolean lastChunkLoaded = false;

            while (totalBroken < CRATER_BLOCKS_PER_TICK && totalScanned < CRATER_SCANS_PER_TICK && c.hasMore) {
                totalScanned++;
                double distSq = (double) c.curDx * c.curDx + (double) c.curDy * c.curDy + (double) c.curDz * c.curDz;
                if (distSq > c.skipInnerSq) {
                    int bx = c.cx + c.curDx;
                    int bz = c.cz + c.curDz;
                    int chX = bx >> 4;
                    int chZ = bz >> 4;
                    if (chX != lastChunkX || chZ != lastChunkZ) {
                        lastChunkX = chX;
                        lastChunkZ = chZ;
                        mpos.set(bx, c.curY, bz);
                        lastChunkLoaded = level.isLoaded(mpos);
                    }
                    if (lastChunkLoaded) {
                        mpos.set(bx, c.curY, bz);
                        BlockState st = level.getBlockState(mpos);
                        if (!st.isAir() && st.getDestroySpeed(level, mpos) >= 0.0f) {
                            level.setBlock(mpos, Blocks.AIR.defaultBlockState(), CRATER_SET_BLOCK_FLAGS);
                            totalBroken++;
                        }
                    }
                }
                c.hasMore = c.stepNext();
            }

            if (c.ticksAlive % 10 == 0 && c.ticksAlive <= 90) {
                Vec3 center = new Vec3(c.cx + 0.5, c.cy + 0.5, c.cz + 0.5);
                float waveR = (float) Math.min(AuraTier.MAX_LIGHT_SPHERE_RADIUS, c.maxRi * (0.95 + c.ticksAlive * 0.025));
                broadcastToNearby(level, center, Math.max(128.0, waveR * 2.5), new ShockwaveVisualPayload(
                        center.x, center.y, center.z, waveR, 0.35f, 24,
                        c.colors.bodyRgb, c.colors.rimRgb, true
                ));
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.0f, 0.46f);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + 2.5, center.z,
                        18, c.maxRi * 0.4, 3.0, c.maxRi * 0.4, 0.16);
            }

            if (!c.hasMore) {
                it.remove();
            }
        }
    }

    public static void applyAttributes(ServerPlayer player, AuraData data) {
        AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance atk = player.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance spd = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance kbRes = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);

        if (maxHp != null) maxHp.removeModifier(HP_MOD_ID);
        if (atk != null) atk.removeModifier(ATK_MOD_ID);
        if (spd != null) spd.removeModifier(SPD_MOD_ID);
        if (kbRes != null) kbRes.removeModifier(KB_RES_MOD_ID);

        AuraTier tier = data.equippedTier;
        if (tier != null) {
            double kiMul = 1.0 + data.kiCharge * 0.35;
            if (maxHp != null) {
                maxHp.addTransientModifier(new AttributeModifier(HP_MOD_ID, tier.bonusHealth, AttributeModifier.Operation.ADD_VALUE));
            }
            if (atk != null) {
                atk.addTransientModifier(new AttributeModifier(ATK_MOD_ID, tier.bonusAttack * kiMul, AttributeModifier.Operation.ADD_VALUE));
            }
            if (spd != null) {
                spd.addTransientModifier(new AttributeModifier(SPD_MOD_ID, tier.bonusSpeed * kiMul, AttributeModifier.Operation.ADD_VALUE));
            }
            if (kbRes != null && tier.hasInherited(AuraTier.STONE)) {
                kbRes.addTransientModifier(new AttributeModifier(KB_RES_MOD_ID, tier.knockbackResistance, AttributeModifier.Operation.ADD_VALUE));
            }
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void updateFlightAndBoost(ServerPlayer player, AuraData data) {
        AuraTier tier = data.equippedTier;
        if (tier == null) return;
        if (!player.isCreative() && !player.isSpectator()) {
            boolean allowFlight = data.chargingKi || data.kiCharge > 0.12f || data.chargingLightSphere;
            float flySpeed = (float) Math.min(0.45, 0.05 + tier.bonusFlightSpeed * (0.45 + 0.55 * data.kiCharge));
            if (player.getAbilities().mayfly != allowFlight || Math.abs(player.getAbilities().getFlyingSpeed() - flySpeed) > 0.005f) {
                player.getAbilities().mayfly = allowFlight;
                if (!allowFlight) player.getAbilities().flying = false;
                player.getAbilities().setFlyingSpeed(flySpeed);
                player.onUpdateAbilities();
            }
        }
        if (player.tickCount % 10 == 0) {
            applyAttributes(player, data);
        }
    }

    private static void resetFlightIfNeeded(ServerPlayer player) {
        if (!player.isCreative() && !player.isSpectator() && player.getAbilities().mayfly) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.getAbilities().setFlyingSpeed(0.05f);
            player.onUpdateAbilities();
        }
    }

    public static void syncToTracking(ServerPlayer player) {
        AuraData d = getData(player);
        AuraSyncPayload pkt = new AuraSyncPayload(
                player.getUUID(),
                d.equippedTier == null ? -1 : d.equippedTier.ordinal(),
                d.colors.copy(),
                d.chargingKi, d.kiCharge, d.kiChargeTicks,
                d.chargingShockwave, d.shockwaveCharge, d.shockwaveHoldTicks, d.shockwaveCooldown,
                d.chargingLightSphere, d.lightSphereCharge, d.lightSphereHoldTicks, d.lightSphereCooldown,
                d.barrierEnabled,
                d.comboWindowTicks
        );
        ServerPlayNetworking.send(player, pkt);
        for (ServerPlayer other : player.level().players()) {
            if (other != player && other.distanceToSqr(player) <= 128.0 * 128.0) {
                ServerPlayNetworking.send(other, pkt);
            }
        }
    }

    private static void broadcastToNearby(ServerLevel level, Vec3 origin, double range, ShockwaveVisualPayload payload) {
        double r2 = range * range;
        for (ServerPlayer sp : level.players()) {
            if (sp.position().distanceToSqr(origin) <= r2) {
                ServerPlayNetworking.send(sp, payload);
            }
        }
    }

    private static void broadcastComboToNearby(ServerLevel level, Vec3 origin, double range, ComboShockwavePayload payload) {
        double r2 = range * range;
        for (ServerPlayer sp : level.players()) {
            if (sp.position().distanceToSqr(origin) <= r2) {
                ServerPlayNetworking.send(sp, payload);
            }
        }
    }

    private static boolean isHostileTarget(ServerPlayer owner, LivingEntity entity) {
        if (entity instanceof Enemy) return true;
        return entity.getLastHurtByMob() == owner && !isFriendlyPet(owner, entity);
    }

    private static boolean isFriendlyPet(ServerPlayer owner, LivingEntity entity) {
        if (entity instanceof OwnableEntity ownable) {
            EntityReference<LivingEntity> ownerRef = ownable.getOwnerReference();
            if (ownerRef != null && owner.getUUID().equals(ownerRef.getUUID())) {
                return true;
            }
        }
        return entity instanceof ServerPlayer other && owner.isAlliedTo(other);
    }

    private static boolean hasTierItemOrCreative(ServerPlayer player, AuraTier tier) {
        if (player.isCreative()) return true;
        AuraItem item = tier.getAuraItem();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }
}
