package com.biznpp.kiaura.server;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraColors;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.network.ShockwaveVisualPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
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
import java.util.Optional;
import java.util.UUID;

public final class AuraServerHandler {
    private static final Identifier HEALTH_MOD = KiAuraMod.id("aura_health");
    private static final Identifier ARMOR_MOD = KiAuraMod.id("aura_armor");
    private static final Identifier DAMAGE_MOD = KiAuraMod.id("aura_damage");
    private static final Identifier SPEED_MOD = KiAuraMod.id("aura_speed");
    private static final Identifier KB_RES_MOD = KiAuraMod.id("aura_kb_res");
    private static final float DEFAULT_FLY_SPEED = 0.05f;
    private static final float MAX_FLY_SPEED = 0.45f;
    private static final double MAX_MELEE_BONUS_DAMAGE = 9.0; // +1 tay khong = dung 10 dame danh thuong
    private static final int MAX_BREAK_PER_TICK = 32;

    // Ngan sach dao ho muot cho ban kinh toi da 200 block (khong load chunk chua mo)
    private static final int CRATER_BLOCKS_PER_TICK = 7500;
    private static final int CRATER_SCANS_PER_TICK = 90000;
    private static final int MAX_PENDING_CRATERS = 2;
    private static final int CRATER_SET_BLOCK_FLAGS =
        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final List<PendingCrater> PENDING_CRATERS = new ArrayList<>();

    private AuraServerHandler() {}

    private static final class PendingCrater {
        final ResourceKey<Level> dimension;
        final UUID ownerUuid;
        final int cx, cy, cz;
        final int worldMinY, worldMaxY;
        final int maxRi;
        final double maxRSq;
        final double skipInnerSq;
        final String tierId;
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

        PendingCrater(
            ResourceKey<Level> dimension,
            UUID ownerUuid,
            int cx, int cy, int cz,
            int worldMinY, int worldMaxY,
            double maxR, double skipInnerR,
            String tierId, AuraColors colors
        ) {
            this.dimension = dimension;
            this.ownerUuid = ownerUuid;
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.worldMinY = worldMinY;
            this.worldMaxY = worldMaxY;
            this.maxRi = (int) Math.ceil(maxR);
            this.maxRSq = maxR * maxR;
            this.skipInnerSq = skipInnerR * skipInnerR;
            this.tierId = tierId;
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

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                tickPlayer(player);
            }
            tickPendingCraters(server);
        });
    }

    public static void setColors(ServerPlayer player, AuraColors colors) {
        AuraData data = AuraAttachments.get(player);
        AuraColors sanitized = colors == null ? AuraColors.DEFAULT : colors.sanitized();
        AuraData updated = data.withColors(sanitized);
        if (!updated.equals(data)) {
            AuraAttachments.set(player, updated);
        }
    }

    public static void setCharging(ServerPlayer player, boolean charging) {
        AuraData data = AuraAttachments.get(player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) {
            if (data.charging()) AuraAttachments.set(player, data.withCharging(false));
            return;
        }
        if (charging && data.lightSphereCharging()) return;
        if (data.charging() == charging) return;

        AuraTier tier = tierOpt.get();
        AuraData updated = data.withCharging(charging);
        if (charging) {
            AuraAttachments.set(player, updated);
            if (player.level() instanceof ServerLevel level) {
                double x = player.getX(), y = player.getY(), z = player.getZ();
                level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.3f, 0.58f + tier.rank() * 0.08f);
                level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.7f + tier.rank() * 0.15f, 0.72f);
            }
        } else {
            AuraAttachments.set(player, updated);
            int pct = Math.round(updated.chargeRatio(tier) * 100.0f);
            String state = updated.manaFlightActive() ? "§aBay & Ky nang: MO" : "§7Bay & Ky nang: KHOA (can 100%)";
            player.sendOverlayMessage(Component.literal(String.format("§bMana: %d%% §7| %s", pct, state)));
        }
    }

    public static void setShockwaveCharging(ServerPlayer player, boolean holding) {
        AuraData data = AuraAttachments.get(player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) {
            if (data.shockwaveCharging() || data.shockwaveHoldTicks() > 0) {
                AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
            }
            if (holding) {
                player.sendOverlayMessage(Component.translatable("message.kiaura.no_aura"));
            }
            return;
        }

        AuraTier tier = tierOpt.get();
        if (holding) {
            if (!data.manaFlightActive()) {
                if (data.shockwaveCharging() || data.shockwaveHoldTicks() > 0) {
                    AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
                }
                player.sendOverlayMessage(Component.literal("§cGong [F] len 100% Mana de mo khoa Bay & Ky nang!"));
                return;
            }
            if (data.chargeTicks() < tier.minShockwaveMana()) {
                if (data.shockwaveCharging() || data.shockwaveHoldTicks() > 0) {
                    AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
                }
                player.sendOverlayMessage(Component.literal("§cKhong du Mana! Can >= 25% Mana de dung [G]."));
                return;
            }
            if (data.cooldownTicks() > 0) {
                if (data.shockwaveCharging() || data.shockwaveHoldTicks() > 0) {
                    AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
                }
                player.sendOverlayMessage(Component.translatable("message.kiaura.cooldown", data.cooldownTicks() / 20.0f));
                return;
            }
            if (!data.shockwaveCharging()) {
                AuraAttachments.set(player, data.withShockwaveCharge(true, 0));
                if (player.level() instanceof ServerLevel level) {
                    double x = player.getX(), y = player.getY(), z = player.getZ();
                    level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.1f, 0.56f + tier.rank() * 0.08f);
                    level.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9f, 0.55f);
                }
            }
        } else if (data.shockwaveCharging()) {
            triggerShockwave(player, data.shockwaveHoldTicks());
        }
    }

    public static void setLightSphereCharging(ServerPlayer player, boolean holding) {
        AuraData data = AuraAttachments.get(player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) {
            if (data.lightSphereCharging() || data.lightSphereTicks() > 0) {
                AuraAttachments.set(player, data.withLightSphere(false, 0));
            }
            if (holding) {
                player.sendOverlayMessage(Component.translatable("message.kiaura.no_aura"));
            }
            return;
        }

        AuraTier tier = tierOpt.get();
        if (holding) {
            if (!data.manaFlightActive()) {
                player.sendOverlayMessage(Component.literal("§cGong [F] len 100% Mana de mo khoa Qua Cau [I]!"));
                return;
            }
            if (data.chargeTicks() < tier.minLightSphereMana()) {
                player.sendOverlayMessage(Component.literal("§cCan >= 25% Mana de tu Qua Cau [I]!"));
                return;
            }
            if (!data.lightSphereCharging()) {
                AuraData next = data.withCharging(false).withShockwaveCharge(false, 0).withLightSphere(true, 0);
                AuraAttachments.set(player, next);
                if (player.level() instanceof ServerLevel level) {
                    double x = player.getX(), y = player.getY(), z = player.getZ();
                    level.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.8f, 0.72f);
                    level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.2f, 0.58f);
                    level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.2f, 0.62f);
                }
            }
        } else if (data.lightSphereCharging()) {
            int heldTicks = data.lightSphereTicks();
            AuraAttachments.set(player, data.withLightSphere(false, 0));
            if (heldTicks >= 10 && player.level() instanceof ServerLevel level) {
                detonateLightSphere(level, player, tier, data, heldTicks);
            } else {
                player.sendOverlayMessage(Component.literal("§eGiu [I] lau hon (>=0.5s) de hoi tu!"));
            }
        }
    }

    public static void toggleBarrier(ServerPlayer player) {
        AuraData data = AuraAttachments.get(player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.kiaura.no_aura"));
            return;
        }
        AuraTier tier = tierOpt.get();
        boolean next = !data.barrierEnabled();
        AuraAttachments.set(player, data.withBarrier(next));

        player.level().playSound(
            null, player.getX(), player.getY(), player.getZ(),
            next ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
            SoundSource.PLAYERS, 0.7f, next ? 1.35f : 0.85f
        );
        player.sendOverlayMessage(next
            ? Component.translatable("message.kiaura.barrier_on", tier.barrierRadius)
            : Component.translatable("message.kiaura.barrier_off"));
    }

    public static void tickPlayer(ServerPlayer player) {
        AuraData data = AuraAttachments.get(player);
        AuraData next = data;
        if (next.cooldownTicks() > 0) {
            next = next.tickCooldown();
        }

        Optional<AuraTier> tierOpt = next.tier();
        if (tierOpt.isEmpty()) {
            AuraData cleared = data.withTier(null);
            if (!data.equals(cleared)) {
                AuraAttachments.set(player, cleared);
            }
            removeModifiers(player);
            restoreFlight(player);
            return;
        }

        AuraTier tier = tierOpt.get();
        // Cat gioi han cho file save cu neu chargeTicks cu cao hon max moi
        if (next.chargeTicks() > tier.maxChargeTicks) {
            next = next.withManaState(tier.maxChargeTicks, 0, next.manaFlightActive());
        }

        // Co che Mana [F]: nap len 100% moi mo khoa bay & ky nang, KHONG tu tut theo thoi gian
        if (next.charging() && !next.lightSphereCharging()) {
            int prevTicks = next.chargeTicks();
            int newTicks = Math.min(tier.maxChargeTicks, prevTicks + tier.chargeGainPerTick());
            boolean justUnlocked = !next.manaFlightActive() && newTicks >= tier.maxChargeTicks;
            boolean active = next.manaFlightActive() || newTicks >= tier.maxChargeTicks;
            next = next.withManaState(newTicks, 0, active);
            if (player.level() instanceof ServerLevel level) {
                if (justUnlocked) {
                    triggerChargeReleaseBlast(level, player, tier, next);
                    player.sendOverlayMessage(Component.literal("§aKi/Mana 100%! Da mo khoa Bay & Ky nang!"));
                } else {
                    tickChargingBurst(level, player, tier, next);
                }
            }
        } else if (!next.lightSphereCharging()
            && player.getAbilities().flying
            && !player.isCreative()
            && !player.isSpectator()) {
            // Bay ton mana (Sprint ton nhanh hon)
            int drain = player.isSprinting() ? 1 : (player.tickCount % 3 == 0 ? 1 : 0);
            if (drain > 0) {
                int remain = Math.max(0, next.chargeTicks() - drain);
                boolean stillActive = remain > 0;
                next = next.withManaState(remain, 0, stillActive);
                if (!stillActive) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false, false));
                    player.sendOverlayMessage(Component.literal("§cHet Mana! Giu [F] len 100% de bay tiep!"));
                }
            }
        }

        if (next.shockwaveCharging()) {
            if (next.cooldownTicks() > 0 || !next.manaFlightActive() || next.chargeTicks() < tier.minShockwaveMana()) {
                next = next.withShockwaveCharge(false, 0);
            } else {
                int prevHold = next.shockwaveHoldTicks();
                int newHold = Math.min(AuraTier.MAX_SHOCKWAVE_HOLD_TICKS, prevHold + 1);
                next = next.withShockwaveCharge(true, newHold);
                if (player.level() instanceof ServerLevel level) {
                    boolean justMaxed = prevHold < AuraTier.MAX_SHOCKWAVE_HOLD_TICKS
                        && newHold >= AuraTier.MAX_SHOCKWAVE_HOLD_TICKS;
                    tickShockwaveCharge(level, player, tier, next, justMaxed);
                }
            }
        }

        boolean autoDetonated = false;
        if (next.lightSphereCharging()) {
            int prevHold = next.lightSphereTicks();
            int newTicks = prevHold + 1;
            int targetTicks = tier.lightSphereTargetTicks();
            int spentBefore = (int) Math.round(tier.maxChargeTicks * 0.90 * Math.min(1.0, (double) prevHold / targetTicks));
            int spentNow = (int) Math.round(tier.maxChargeTicks * 0.90 * Math.min(1.0, (double) newTicks / targetTicks));
            int drain = Math.max(0, spentNow - spentBefore);
            int remain = Math.max(0, next.chargeTicks() - drain);

            if (remain <= 0) {
                next = next.withLightSphere(false, 0).withManaState(0, 0, false);
                AuraAttachments.set(player, next);
                autoDetonated = true;
                if (!player.onGround() && !player.isCreative() && !player.isSpectator()) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false, false));
                }
                if (newTicks >= 10 && player.level() instanceof ServerLevel level) {
                    detonateLightSphere(level, player, tier, next, newTicks);
                    player.sendOverlayMessage(Component.literal("§eHet Mana — Qua Cau [I] tu kich no!"));
                } else {
                    player.sendOverlayMessage(Component.literal("§cHet Mana khi tu [I]!"));
                }
            } else {
                next = next.withLightSphere(true, newTicks).withManaState(remain, 0, next.manaFlightActive());
                if (player.level() instanceof ServerLevel level) {
                    tickLightSphereCharge(level, player, tier, next);
                }
            }
        }

        if (!autoDetonated && !next.equals(data)) {
            AuraAttachments.set(player, next);
        }

        // Chi cong thang sat thuong (MAX_MELEE_BONUS_DAMAGE = 9.0 -> tay khong dung 10 dame max), giap toi da 30
        double clampedAtk = Math.min(MAX_MELEE_BONUS_DAMAGE, tier.bonusAttackDamage);
        applyModifiers(player, tier, clampedAtk);

        // Bay mo khoa cho moi loai Aura khi da gong len 100% va con Mana
        float chargeRatio = next.chargeRatio(tier);
        float targetFly = Math.min(MAX_FLY_SPEED, tier.flySpeed + next.chargeSteps() * tier.chargeFlySpeedStep);
        if (next.manaFlightActive() && next.chargeTicks() > 0) {
            grantFlight(player, targetFly);
        } else {
            restoreFlight(player);
        }
        applyTierPassives(player, tier);

        player.fallDistance = 0.0f;

        if (next.barrierEnabled() && !player.isSpectator() && player.tickCount % 2 == 0) {
            applyBarrier(player, tier);
        }

        if (player.getAbilities().flying && !player.isSpectator() && player.level() instanceof ServerLevel level) {
            Vec3 vel = player.getDeltaMovement();
            double speedSq = vel.x * vel.x + vel.y * vel.y + vel.z * vel.z;
            if (player.isSprinting() || (next.chargeTicks() > 0 && (speedSq > 0.008 || player.horizontalCollision || player.verticalCollision))) {
                smashTerrain(level, player, tier, chargeRatio);
            }
        }
    }

    private static void tickChargingBurst(ServerLevel level, ServerPlayer player, AuraTier tier, AuraData data) {
        int steps = data.chargeSteps();
        float ratio = data.chargeRatio(tier);
        int pulseEvery = Math.max(6, 12 - steps / 4);
        if (player.tickCount % pulseEvery != 0) return;

        double x = player.getX(), y = player.getY(), z = player.getZ();
        level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.1f + ratio * 0.8f, 0.56f + ratio * 0.42f);
        level.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.95f + ratio * 0.65f, 0.54f + ratio * 0.4f);

        if (steps > 0 && player.tickCount % (pulseEvery * 2) == 0) {
            level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.9f + ratio * 0.85f, 0.54f + ratio * 0.34f);
            level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.7f + ratio * 0.75f, 0.62f + ratio * 0.28f);
            if (tier.rank() >= AuraTier.GOLD.rank() && ratio > 0.35f) {
                level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.65f + ratio * 0.65f, 0.68f + ratio * 0.22f);
            }
        }

        AuraColors resolved = data.resolvedColors(tier);
        float pulseRadius = Math.min(9.5f, 3.0f + tier.rank() * 0.8f + ratio * 4.8f);
        broadcastVisual(level, player, new ShockwaveVisualPayload(
            x, y + 0.12, z, tier.itemName, pulseRadius,
            resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(), resolved.sparkColor(),
            false
        ), 48.0);

        double pushR = 3.2 + tier.rank() * 0.8 + ratio * 3.8;
        float pulseDmg = tier.chargePulseDamage();
        DamageSource source = level.damageSources().playerAttack(player);
        AABB box = player.getBoundingBox().inflate(pushR, 2.4, pushR);
        for (LivingEntity e : level.getEntitiesOfClass(
            LivingEntity.class, box,
            en -> en != player && en.isAlive() && !isFriendlyPet(player, en)
                && (isHostileTarget(player, en) || (en instanceof ServerPlayer other && !player.isAlliedTo(other)))
        )) {
            Vec3 delta = e.position().subtract(player.position());
            double dist = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            if (dist < 0.001 || dist > pushR) continue;
            e.hurtServer(level, source, pulseDmg);
            double strength = (0.75 + tier.rank() * 0.18 + ratio * 0.75) * Math.max(0.55, 1.0 - (dist / pushR) * 0.35);
            e.push((delta.x / dist) * strength, 0.22 + ratio * 0.16, (delta.z / dist) * strength);
            e.hurtMarked = true;
            if (tier.ignitesEnemies && ratio > 0.35f) {
                e.igniteForSeconds(2.0f);
            }
        }
    }

    private static void triggerChargeReleaseBlast(ServerLevel level, ServerPlayer player, AuraTier tier, AuraData data) {
        int steps = data.chargeSteps();
        float ratio = data.chargeRatio(tier);
        float blastDamage = 8.0f + tier.rank() * 6.0f + steps * tier.chargeDamageStep * 0.85f;
        double radius = Math.min(28.0, Math.max(6.0, tier.shockwaveRadius * 0.45));
        Vec3 center = player.position().add(0.0, 0.9, 0.0);

        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
            1.8f + tier.rank() * 0.35f, 0.54f - ratio * 0.06f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS,
            1.6f + ratio * 0.6f, 0.56f + tier.rank() * 0.06f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS,
            1.4f + ratio * 0.8f, 0.62f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS,
            1.5f, 0.48f);

        DamageSource source = level.damageSources().playerAttack(player);
        AABB area = player.getBoundingBox().inflate(radius);
        for (LivingEntity target : level.getEntitiesOfClass(
            LivingEntity.class, area,
            e -> e != player && e.isAlive() && !isFriendlyPet(player, e) && e.position().distanceTo(center) <= radius
        )) {
            double dist = target.position().distanceTo(center);
            target.hurtServer(level, source, blastDamage);

            Vec3 dir = target.position().subtract(center);
            Vec3 horiz = new Vec3(dir.x, 0, dir.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(1, 0, 0);
            double impulse = (1.55 + tier.rank() * 0.55 + ratio * 1.15) * Math.max(0.45, 1.0 - (dist / radius) * 0.40);
            target.push(horiz.x * impulse, 0.65 + tier.rank() * 0.16 + ratio * 0.25, horiz.z * impulse);
            target.hurtMarked = true;

            if (tier.slowsEnemies) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
            if (tier.ignitesEnemies) target.igniteForSeconds(4.0f);
        }

        AuraColors resolved = data.resolvedColors(tier);
        DustParticleOptions coreDust = new DustParticleOptions(resolved.coreColor(), 1.9f);
        DustParticleOptions bodyDust = new DustParticleOptions(resolved.bodyColor(), 2.4f);
        DustParticleOptions sparkDust = new DustParticleOptions(resolved.sparkColor(), 1.5f);
        int ringPoints = 44 + tier.rank() * 18 + Math.round(ratio * 22.0f);
        for (int i = 0; i < ringPoints; i++) {
            double angle = (2.0 * Math.PI * i) / ringPoints;
            double speed = 0.72 + tier.rank() * 0.22 + ratio * 0.35;
            level.sendParticles(bodyDust, center.x, center.y, center.z, 0, Math.cos(angle) * speed, 0.05, Math.sin(angle) * speed, 1.0);
            if (i % 2 == 0) {
                level.sendParticles(coreDust, center.x + Math.cos(angle) * 1.2, center.y, center.z + Math.sin(angle) * 1.2, 1, 0.15, 0.3, 0.15, 0.08);
            }
            if (i % 3 == 0) {
                level.sendParticles(sparkDust, center.x + Math.cos(angle) * 1.6, center.y + 0.4, center.z + Math.sin(angle) * 1.6, 1, 0.2, 0.45, 0.2, 0.12);
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + 0.4, center.z, 18, 1.2, 0.6, 1.2, 0.14);

        broadcastVisual(level, player, new ShockwaveVisualPayload(
            center.x, player.getY() + 0.15, center.z, tier.itemName, (float) radius,
            resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(), resolved.sparkColor(),
            true
        ), radius + 52.0);
        broadcastVisual(level, player, new ShockwaveVisualPayload(
            center.x, player.getY() + 0.25, center.z, tier.itemName, (float) Math.max(4.0, radius * 0.58),
            resolved.sparkColor(), resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(),
            false
        ), radius + 40.0);
    }

    private static void tickShockwaveCharge(ServerLevel level, ServerPlayer player, AuraTier tier, AuraData data, boolean justMaxed) {
        float holdRatio = data.shockwaveHoldRatio();
        AuraColors resolved = data.resolvedColors(tier);
        double x = player.getX(), y = player.getY(), z = player.getZ();

        if (justMaxed) {
            level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.3f, 0.92f);
            level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.2f, 0.85f);
            level.sendParticles(ParticleTypes.END_ROD, x, y + 1.0, z, 22, 0.6, 0.9, 0.6, 0.28);
        }

        if (player.tickCount % 5 != 0) return;

        level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS,
            0.95f + holdRatio * 0.7f, 0.52f + holdRatio * 0.58f);

        float pulseRadius = Math.min(9.0f, 2.5f + tier.rank() * 0.6f + holdRatio * 4.4f);
        broadcastVisual(level, player, new ShockwaveVisualPayload(
            x, y + 0.12, z, tier.itemName, pulseRadius,
            resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(), resolved.sparkColor(),
            false
        ), 44.0);

        DustParticleOptions coreDust = new DustParticleOptions(resolved.coreColor(), 1.35f);
        DustParticleOptions sparkDust = new DustParticleOptions(resolved.sparkColor(), 1.15f);
        int points = 14 + Math.round(holdRatio * 14.0f);
        double ringR = 1.25 + holdRatio * 1.45;
        for (int i = 0; i < points; i++) {
            double angle = (2.0 * Math.PI * i) / points + player.tickCount * 0.16;
            double px = x + Math.cos(angle) * ringR;
            double pz = z + Math.sin(angle) * ringR;
            level.sendParticles(i % 2 == 0 ? coreDust : sparkDust, px, y + 0.35 + holdRatio * 0.85, pz, 1, 0.06, 0.12, 0.06, 0.02);
        }
    }

    private static void tickLightSphereCharge(ServerLevel level, ServerPlayer player, AuraTier tier, AuraData data) {
        int ticks = data.lightSphereTicks();
        double seconds = ticks / 20.0;
        float ratio = data.lightSphereRatio(tier);
        AuraColors resolved = data.resolvedColors(tier);
        double x = player.getX(), y = player.getY(), z = player.getZ();

        Vec3 vel = player.getDeltaMovement();
        if (vel.y < -0.18) {
            player.setDeltaMovement(vel.x * 0.72, -0.04, vel.z * 0.72);
            player.hurtMarked = true;
        }

        if (ticks % 24 == 0) {
            level.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f + ratio * 0.6f, Math.min(1.85f, 0.68f + (float) seconds * 0.09f));
        }
        if (ticks % 40 == 0) {
            level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.6f + ratio * 0.7f, Math.max(0.45f, 0.72f - (float) seconds * 0.03f));
            level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.4f + ratio * 0.7f, 0.56f);
        }

        if (ticks % 6 == 0) {
            level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f + ratio * 0.8f, 0.50f + Math.min(0.65f, (float) seconds * 0.05f));
            level.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8f + ratio * 0.65f, 0.55f + Math.min(0.55f, (float) seconds * 0.04f));

            float pulseRadius = Math.min(14.0f, 3.2f + (float) seconds * 1.45f);
            broadcastVisual(level, player, new ShockwaveVisualPayload(
                x, y + 0.12, z, tier.itemName, pulseRadius,
                resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(), resolved.sparkColor(),
                false
            ), 64.0);

            double pushR = Math.min(16.0, 4.0 + seconds * 1.4);
            float pulseDmg = tier.chargePulseDamage();
            DamageSource src = level.damageSources().playerAttack(player);
            AABB box = player.getBoundingBox().inflate(pushR, 3.0, pushR);
            for (LivingEntity e : level.getEntitiesOfClass(
                LivingEntity.class, box,
                en -> en != player && en.isAlive() && !isFriendlyPet(player, en)
                    && (isHostileTarget(player, en) || (en instanceof ServerPlayer other && !player.isAlliedTo(other)))
            )) {
                Vec3 delta = e.position().subtract(player.position());
                double dist = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
                if (dist < 0.001 || dist > pushR) continue;
                e.hurtServer(level, src, pulseDmg);
                double str = 0.85 + Math.min(1.2, seconds * 0.14);
                e.push((delta.x / dist) * str, 0.25, (delta.z / dist) * str);
                e.hurtMarked = true;
            }
        }

        if (ticks % 5 == 0) {
            double tierScale = 1.0 + tier.rank() * 0.55;
            double estDmg = (45.0 + seconds * 60.0 + seconds * seconds * 22.0) * tierScale;
            double estCraterR = tier.computeLightSphereRadius(seconds);
            int manaPct = Math.round(data.chargeRatio(tier) * 100.0f);
            String maxTag = estCraterR >= tier.maxLightSphereRadius ? " (MAX)" : "";
            player.sendOverlayMessage(Component.literal(String.format(
                "Hoi tu [I]: %.1fs | Mana %d%% | Ho: %.0fm (d=%.0f)%s | DMG: %.0f",
                seconds, manaPct, estCraterR, estCraterR * 2.0, maxTag, estDmg
            )));
        }

        double sphereR = Math.min(14.0, 0.45 + seconds * 0.85 + Math.pow(seconds, 1.38) * 0.16);
        double handY = y + 2.45;
        double sphereBottomY = y + 3.15 + sphereR * 0.08;
        DustParticleOptions bodyDust = new DustParticleOptions(resolved.bodyColor(), 1.25f);
        DustParticleOptions coreDust = new DustParticleOptions(resolved.coreColor(), 1.15f);
        DustParticleOptions sparkDust = new DustParticleOptions(resolved.sparkColor(), 1.05f);
        var rng = level.getRandom();
        int moteCount = Math.min(26, 6 + (int) (seconds * 2.8));
        for (int i = 0; i < moteCount; i++) {
            double theta = rng.nextDouble() * Math.PI * 2.0;
            double phi = (rng.nextDouble() - 0.15) * Math.PI * 0.75;
            double dist = 4.5 + sphereR * 1.15 + rng.nextDouble() * 6.0;
            double sx = x + Math.cos(theta) * Math.cos(phi) * dist;
            double sy = sphereBottomY + Math.sin(phi) * dist * 0.7 + rng.nextDouble() * 3.5;
            double sz = z + Math.sin(theta) * Math.cos(phi) * dist;
            double vx = (x - sx) * 0.08;
            double vy = (handY + sphereR * 0.35 - sy) * 0.08;
            double vz = (z - sz) * 0.08;
            DustParticleOptions chosen = (i % 3 == 0) ? coreDust : (i % 3 == 1 ? bodyDust : sparkDust);
            level.sendParticles(chosen, sx, sy, sz, 0, vx, vy, vz, 1.0);
        }
    }

    private static void detonateLightSphere(ServerLevel level, ServerPlayer player, AuraTier tier, AuraData data, int ticks) {
        double seconds = ticks / 20.0;
        float tierScale = 1.0f + tier.rank() * 0.55f;
        double rawDmg = (45.0 + seconds * 60.0 + seconds * seconds * 22.0) * tierScale;
        float totalDmg = rawDmg >= Float.MAX_VALUE / 4.0 ? Float.MAX_VALUE / 4.0f : (float) rawDmg;
        double craterRadius = tier.computeLightSphereRadius(seconds);
        double dmgRadius = Math.min(240.0, Math.max(craterRadius * 1.25, 14.0 + seconds * 6.0 + tier.rank() * 4.0));

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double aimDist = Math.min(160.0, 35.0 + craterRadius * 0.65);
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(aimDist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 impact;
        if (hit.getType() == HitResult.Type.BLOCK) {
            impact = hit.getLocation();
        } else {
            Vec3 horiz = new Vec3(look.x, 0.0, look.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(1.0, 0.0, 0.0);
            impact = player.position().add(horiz.scale(Math.min(110.0, 12.0 + craterRadius * 0.5)));
        }

        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4.0f, 0.42f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4.0f, 0.72f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 4.0f, 0.45f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3.8f, 0.68f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 4.0f, 0.48f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 3.8f, 0.40f);

        DamageSource source = level.damageSources().playerAttack(player);
        AABB box = new AABB(
            impact.x - dmgRadius, impact.y - dmgRadius, impact.z - dmgRadius,
            impact.x + dmgRadius, impact.y + dmgRadius, impact.z + dmgRadius
        );
        for (LivingEntity target : level.getEntitiesOfClass(
            LivingEntity.class, box,
            e -> e != player && e.isAlive() && !isFriendlyPet(player, e) && e.position().distanceTo(impact) <= dmgRadius
        )) {
            double dist = target.position().distanceTo(impact);
            target.hurtServer(level, source, totalDmg);

            Vec3 dir = target.position().subtract(impact);
            Vec3 horiz = new Vec3(dir.x, 0, dir.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(0, 0, 1);
            double impulse = (3.0 + Math.min(4.2, seconds * 0.48)) * Math.max(0.45, 1.0 - (dist / dmgRadius) * 0.45);
            target.push(horiz.x * impulse, 1.25 + Math.min(1.6, seconds * 0.22), horiz.z * impulse);
            target.hurtMarked = true;

            if (tier.slowsEnemies) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 3));
            if (tier.ignitesEnemies || seconds >= 3.0) target.igniteForSeconds(6.0f);
        }

        AuraColors resolved = data.resolvedColors(tier);
        float visualR = (float) Math.min(220.0, Math.max(16.0, craterRadius * 1.15));
        broadcastVisualAt(level, impact, new ShockwaveVisualPayload(
            impact.x, impact.y + 0.3, impact.z, tier.itemName, visualR,
            resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(), resolved.sparkColor(),
            true
        ), visualR + 128.0);
        broadcastVisualAt(level, impact, new ShockwaveVisualPayload(
            impact.x, impact.y + 2.0, impact.z, tier.itemName, visualR * 0.65f,
            resolved.sparkColor(), resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(),
            true
        ), visualR + 128.0);

        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, impact.x, impact.y + 1.5, impact.z, 10, 5.5, 3.0, 5.5, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, impact.x, impact.y + 2.5, impact.z, 84, 5.0, 6.0, 5.0, 0.78);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, impact.x, impact.y + 2.0, impact.z, 64, 5.8, 3.2, 5.8, 0.26);

        DustParticleOptions coreDust = new DustParticleOptions(resolved.coreColor(), 3.2f);
        DustParticleOptions bodyDust = new DustParticleOptions(resolved.bodyColor(), 3.6f);
        int pts = 80;
        for (int i = 0; i < pts; i++) {
            double ang = (2.0 * Math.PI * i) / pts;
            double spd = 1.45 + Math.min(1.8, seconds * 0.16);
            level.sendParticles(i % 2 == 0 ? coreDust : bodyDust, impact.x, impact.y + 1.2, impact.z, 0, Math.cos(ang) * spd, 0.14, Math.sin(ang) * spd, 1.0);
        }

        int cx = (int) Math.floor(impact.x);
        int cy = (int) Math.floor(impact.y);
        int cz = (int) Math.floor(impact.z);
        double instantR = Math.min(10.0, craterRadius * 0.30);
        double instantRSq = instantR * instantR;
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
                    if (dx * dx + dy * dy + dz * dz > instantRSq) continue;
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

        if (PENDING_CRATERS.size() >= MAX_PENDING_CRATERS) {
            PENDING_CRATERS.remove(0);
        }
        PENDING_CRATERS.add(new PendingCrater(
            level.dimension(), player.getUUID(),
            cx, cy, cz,
            level.getMinY(), level.getMaxY() - 1,
            craterRadius, instantR,
            tier.itemName, resolved
        ));

        player.sendOverlayMessage(Component.literal(String.format(
            "MAT TROI [I] NO! DMG: %.0f | Ho: %.0fm (d=%.0f)", totalDmg, craterRadius, craterRadius * 2.0
        )));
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
                double dx = c.curDx;
                double dy = c.curDy;
                double dz = c.curDz;
                double distSq = dx * dx + dy * dy + dz * dz;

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
                    if (!lastChunkLoaded) {
                        // Bo qua ca doan chunk chua tai theo truc Z de giam lag khi no r=200
                        int maxDzInChunk = ((chZ + 1) << 4) - 1 - c.cz;
                        if (maxDzInChunk > c.curDz) {
                            c.curDz = Math.min(c.zLim, maxDzInChunk);
                        }
                    } else {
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

            if (c.ticksAlive % 8 == 0 && c.ticksAlive <= 120) {
                Vec3 center = new Vec3(c.cx + 0.5, c.cy + 0.5, c.cz + 0.5);
                float waveR = (float) Math.min(220.0, c.maxRi * (0.95 + c.ticksAlive * 0.025));
                broadcastVisualAt(level, center, new ShockwaveVisualPayload(
                    center.x, center.y, center.z, c.tierId, waveR,
                    c.colors.coreColor(), c.colors.bodyColor(), c.colors.edgeColor(), c.colors.sparkColor(),
                    true
                ), waveR + 128.0);
                level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.6f, 0.46f);
                if (c.ticksAlive % 16 == 0) {
                    level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3.2f, 0.52f);
                }
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1.5, center.z, 3, c.maxRi * 0.20, c.maxRi * 0.10, c.maxRi * 0.20, 0.0);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + 2.5, center.z, 24, c.maxRi * 0.25, 3.5, c.maxRi * 0.25, 0.18);
            }

            if (!c.hasMore) {
                it.remove();
            }
        }
    }

    private static void broadcastVisual(ServerLevel level, ServerPlayer origin, ShockwaveVisualPayload payload, double range) {
        ServerPlayNetworking.send(origin, payload);
        for (ServerPlayer nearby : PlayerLookup.around(level, origin.position(), range)) {
            if (nearby != origin) {
                ServerPlayNetworking.send(nearby, payload);
            }
        }
    }

    private static void broadcastVisualAt(ServerLevel level, Vec3 pos, ShockwaveVisualPayload payload, double range) {
        for (ServerPlayer nearby : PlayerLookup.around(level, pos, range)) {
            ServerPlayNetworking.send(nearby, payload);
        }
    }

    private static void applyModifiers(ServerPlayer player, AuraTier tier, double attackDamage) {
        setModifier(player.getAttribute(Attributes.MAX_HEALTH), HEALTH_MOD, tier.bonusHealth, AttributeModifier.Operation.ADD_VALUE);
        setModifier(player.getAttribute(Attributes.ARMOR), ARMOR_MOD, tier.bonusArmor, AttributeModifier.Operation.ADD_VALUE);
        setModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE_MOD, attackDamage, AttributeModifier.Operation.ADD_VALUE);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_MOD);
        setModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KB_RES_MOD, tier.knockbackResistance, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void removeModifiers(ServerPlayer player) {
        removeModifier(player.getAttribute(Attributes.MAX_HEALTH), HEALTH_MOD);
        removeModifier(player.getAttribute(Attributes.ARMOR), ARMOR_MOD);
        removeModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE_MOD);
        removeModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_MOD);
        removeModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KB_RES_MOD);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void setModifier(AttributeInstance attr, Identifier id, double value, AttributeModifier.Operation op) {
        if (attr == null) return;
        AttributeModifier existing = attr.getModifier(id);
        if (existing == null || Math.abs(existing.amount() - value) > 0.001) {
            attr.removeModifier(id);
            attr.addTransientModifier(new AttributeModifier(id, value, op));
        }
    }

    private static void removeModifier(AttributeInstance attr, Identifier id) {
        if (attr != null) attr.removeModifier(id);
    }

    private static void grantFlight(ServerPlayer player, float targetFlySpeed) {
        if (player.isCreative() || player.isSpectator()) return;
        boolean changed = false;
        if (!player.getAbilities().mayfly) {
            player.getAbilities().mayfly = true;
            changed = true;
        }
        if (Math.abs(player.getAbilities().getFlyingSpeed() - targetFlySpeed) > 0.001f) {
            player.getAbilities().setFlyingSpeed(targetFlySpeed);
            changed = true;
        }
        if (changed) player.onUpdateAbilities();
    }

    private static void restoreFlight(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        boolean changed = false;
        if (player.getAbilities().mayfly || player.getAbilities().flying) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            changed = true;
        }
        if (Math.abs(player.getAbilities().getFlyingSpeed() - DEFAULT_FLY_SPEED) > 0.0005f) {
            player.getAbilities().setFlyingSpeed(DEFAULT_FLY_SPEED);
            changed = true;
        }
        if (changed) player.onUpdateAbilities();
    }

    private static void applyTierPassives(ServerPlayer player, AuraTier tier) {
        if (player.tickCount % 20 != 0) return;

        // Tu Aura Dat tro di: Hoi mau (tang dan, Netherite cao nhat)
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, tier.regenAmplifier, true, false, true));

        // Tu Aura Sat tro di: Dao nhanh, De khang, Chay nhanh
        if (tier.hasteAmplifier >= 0) {
            player.addEffect(new MobEffectInstance(MobEffects.HASTE, 80, tier.hasteAmplifier, true, false, true));
        }
        if (tier.resistanceAmplifier >= 0) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, tier.resistanceAmplifier, true, false, true));
        }
        if (tier.speedAmplifier >= 0) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, tier.speedAmplifier, true, false, true));
        }
        if (tier.fireResistant) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, true, false, true));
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

    private static void smashTerrain(ServerLevel level, ServerPlayer player, AuraTier tier, float chargeRatio) {
        Vec3 look = player.getLookAngle();
        double len = Math.sqrt(look.x * look.x + look.y * look.y + look.z * look.z);
        if (len > 0.0001) look = look.scale(1.0 / len);

        Vec3 center = player.position().add(0.0, 0.9, 0.0).add(look.scale(1.2));
        double r = Math.min(2.3, 0.85 + tier.rank() * 0.22 + chargeRatio * 0.85);
        double rY = Math.max(1.15, r * 0.95);

        int minX = (int) Math.floor(center.x - r), maxX = (int) Math.floor(center.x + r);
        int minY = (int) Math.floor(center.y - rY), maxY = (int) Math.floor(center.y + rY);
        int minZ = (int) Math.floor(center.z - r), maxZ = (int) Math.floor(center.z + r);

        int broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (broken >= MAX_BREAK_PER_TICK) break;
            double dx = pos.getX() + 0.5 - center.x;
            double dy = (pos.getY() + 0.5 - center.y) / rY * r;
            double dz = pos.getZ() + 0.5 - center.z;
            if (dx * dx + dy * dy + dz * dz > r * r) continue;

            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) continue;
            if (state.getDestroySpeed(level, pos) < 0.0f) continue;

            if (level.destroyBlock(pos, false, player)) {
                broken++;
            }
        }

        if (broken > 0 && player.tickCount % 5 == 0) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.9f, 0.72f + chargeRatio * 0.3f);
            level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0.35, 0.35, 0.35, 0.04);
        }
    }

    public static void triggerShockwave(ServerPlayer player) {
        triggerShockwave(player, AuraAttachments.get(player).shockwaveHoldTicks());
    }

    public static void triggerShockwave(ServerPlayer player, int holdTicks) {
        AuraData data = AuraAttachments.get(player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) {
            if (data.shockwaveCharging() || data.shockwaveHoldTicks() > 0) {
                AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
            }
            player.sendOverlayMessage(Component.translatable("message.kiaura.no_aura"));
            return;
        }
        AuraTier tier = tierOpt.get();
        if (!data.manaFlightActive()) {
            AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
            player.sendOverlayMessage(Component.literal("§cGong [F] len 100% Mana de mo khoa Bay & Ky nang!"));
            return;
        }
        if (data.chargeTicks() < tier.minShockwaveMana()) {
            AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
            player.sendOverlayMessage(Component.literal("§cKhong du Mana! Can >= 25% Mana de dung [G]."));
            return;
        }
        if (data.cooldownTicks() > 0) {
            if (data.shockwaveCharging() || data.shockwaveHoldTicks() > 0) {
                AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
            }
            player.sendOverlayMessage(Component.translatable("message.kiaura.cooldown", data.cooldownTicks() / 20.0f));
            return;
        }

        int clampedHold = Math.max(0, Math.min(AuraTier.MAX_SHOCKWAVE_HOLD_TICKS, holdTicks));
        float holdRatio = (float) clampedHold / (float) AuraTier.MAX_SHOCKWAVE_HOLD_TICKS;
        int steps = data.chargeSteps();

        int manaCost = Math.min(data.chargeTicks(), tier.shockwaveManaCost(holdRatio));
        int remainMana = Math.max(0, data.chargeTicks() - manaCost);
        boolean stillActive = remainMana > 0;

        float baseDamage = tier.shockwaveDamage + (tier.chargeBurstDamage - tier.shockwaveDamage) * holdRatio;
        float totalDamage = baseDamage + steps * tier.chargeDamageStep;
        double radius = tier.shockwaveRadius * (1.0 + holdRatio * 0.35);

        AuraAttachments.set(player, data.startCooldown(tier).withManaState(remainMana, 0, stillActive));

        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 center = player.position().add(0.0, 0.9, 0.0);

        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
            1.9f + tier.rank() * 0.35f + holdRatio * 0.5f, 0.56f - holdRatio * 0.08f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS,
            1.7f + holdRatio * 0.6f, 0.55f + tier.rank() * 0.08f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS,
            1.6f + tier.rank() * 0.25f + holdRatio * 0.65f, 0.62f);

        AABB area = player.getBoundingBox().inflate(radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(
            LivingEntity.class, area,
            e -> e != player && e.isAlive() && !isFriendlyPet(player, e) && e.position().distanceTo(center) <= radius
        );

        DamageSource source = level.damageSources().playerAttack(player);
        for (LivingEntity target : targets) {
            double dist = target.position().distanceTo(center);
            target.hurtServer(level, source, totalDamage);

            Vec3 dir = target.position().subtract(center);
            if (dir.lengthSqr() < 0.0001) dir = new Vec3(0, 1, 0);
            Vec3 horizontal = new Vec3(dir.x, 0, dir.z);
            if (horizontal.lengthSqr() > 0.0001) horizontal = horizontal.normalize();
            double impulse = (2.1 + tier.rank() * 0.85 + holdRatio * 0.85)
                * Math.max(0.45, 1.0 - (dist / radius) * 0.42);
            target.push(horizontal.x * impulse, 0.85 + tier.rank() * 0.22 + holdRatio * 0.3, horizontal.z * impulse);
            target.hurtMarked = true;

            if (tier.slowsEnemies) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2));
            }
            if (tier.ignitesEnemies) {
                target.igniteForSeconds(5.0f);
            }
        }

        AuraColors resolved = data.resolvedColors(tier);
        DustParticleOptions coreDust = new DustParticleOptions(resolved.coreColor(), 2.0f);
        DustParticleOptions bodyDust = new DustParticleOptions(resolved.bodyColor(), 2.6f);
        DustParticleOptions sparkDust = new DustParticleOptions(resolved.sparkColor(), 1.6f);
        int ringPoints = 56 + tier.rank() * 22 + Math.round(holdRatio * 28.0f);
        for (int i = 0; i < ringPoints; i++) {
            double angle = (2.0 * Math.PI * i) / ringPoints;
            double speed = 0.82 + tier.rank() * 0.28 + holdRatio * 0.38;
            level.sendParticles(bodyDust, center.x, center.y, center.z, 0, Math.cos(angle) * speed, 0.05, Math.sin(angle) * speed, 1.0);
            if (i % 2 == 0) {
                level.sendParticles(coreDust, center.x + Math.cos(angle) * 1.4, center.y, center.z + Math.sin(angle) * 1.4, 1, 0.15, 0.35, 0.15, 0.08);
            }
            if (holdRatio > 0.25f && i % 3 == 0) {
                level.sendParticles(sparkDust, center.x + Math.cos(angle) * 1.8, center.y + 0.5, center.z + Math.sin(angle) * 1.8, 1, 0.2, 0.5, 0.2, 0.12);
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 36 + Math.round(holdRatio * 28.0f), 0.8, 1.2, 0.8, 0.42);

        broadcastVisual(level, player, new ShockwaveVisualPayload(
            center.x, player.getY() + 0.15, center.z, tier.itemName, (float) radius,
            resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(), resolved.sparkColor(),
            true
        ), radius + 56.0);

        int remainPct = Math.round(((float) remainMana / Math.max(1, tier.maxChargeTicks)) * 100.0f);
        player.sendOverlayMessage(Component.literal(String.format(
            "§eXung Kich [G]! %.0fm | §bCon %d%% Mana", radius, remainPct
        )));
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
}
