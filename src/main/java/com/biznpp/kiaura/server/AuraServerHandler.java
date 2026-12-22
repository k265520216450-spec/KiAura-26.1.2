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
import net.minecraft.core.Holder;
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
import net.minecraft.world.effect.MobEffect;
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
    private static final int MAX_BREAK_PER_TICK = 32;

    // Ngan sach khoet ho theo tick de ho toi da ban kinh 200 (duong kinh 400) khong treo server
    private static final int CRATER_BLOCKS_PER_TICK = 6000;
    private static final int CRATER_SCANS_PER_TICK = 48000;
    private static final int MAX_PENDING_CRATERS = 3;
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
        if (data.charging() == charging) return;

        AuraTier tier = tierOpt.get();
        AuraData updated = data.withCharging(charging);
        AuraAttachments.set(player, updated);

        if (charging) {
            if (player.level() instanceof ServerLevel level) {
                double x = player.getX(), y = player.getY(), z = player.getZ();
                level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.15f, 0.58f + tier.rank() * 0.08f);
                level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.65f + tier.rank() * 0.14f, 0.72f);
            }
        } else {
            // Nha [F] giu nguyen thanh Mana, khong tu no lam hao Mana
            int pct = updated.manaPercent(tier);
            String state = updated.manaUnlocked() ? "SAN SANG BAY & KY NANG" : "Can 100% de mo khoa";
            player.sendOverlayMessage(Component.literal(String.format("Mana: %d%% (%d/%d) - %s",
                pct, updated.chargeTicks(), tier.maxChargeTicks, state)));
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
            if (data.cooldownTicks() > 0) {
                if (data.shockwaveCharging() || data.shockwaveHoldTicks() > 0) {
                    AuraAttachments.set(player, data.withShockwaveCharge(false, 0));
                }
                player.sendOverlayMessage(Component.translatable("message.kiaura.cooldown", data.cooldownTicks() / 20.0f));
                return;
            }
            int minCost = tier.shockwaveManaCost(0.0f);
            if (!data.manaUnlocked()) {
                player.sendOverlayMessage(Component.literal(String.format(
                    "Chua mo khoa Mana! Giu [F] len 100%% (hien %d%%)", data.manaPercent(tier))));
                return;
            }
            if (data.chargeTicks() < minCost) {
                player.sendOverlayMessage(Component.literal(String.format(
                    "Khong du Mana [G]! Can >=20%% (hien %d%%)", data.manaPercent(tier))));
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
            if (!data.manaUnlocked()) {
                player.sendOverlayMessage(Component.literal(String.format(
                    "Chua mo khoa Mana! Giu [F] len 100%% (hien %d%%)", data.manaPercent(tier))));
                return;
            }
            int startCost = tier.lightSphereStartManaCost();
            if (data.chargeTicks() < startCost) {
                player.sendOverlayMessage(Component.literal(String.format(
                    "Khong du Mana [I]! Can >=25%% (hien %d%%)", data.manaPercent(tier))));
                return;
            }
            if (!data.lightSphereCharging()) {
                int remainMana = Math.max(0, data.chargeTicks() - tier.lightSphereUpfrontManaCost());
                AuraData next = data
                    .withManaState(remainMana, remainMana > 0 && data.manaUnlocked())
                    .withShockwaveCharge(false, 0)
                    .withLightSphere(true, 0);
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
                player.sendOverlayMessage(Component.literal("Giu [I] lau hon (>=0.5s) de hoi tu!"));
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

        // 1. Nap thanh Mana [F] — dat 100% moi mo khoa Bay & Ky nang (ap dung cho moi Aura)
        if (next.charging()) {
            int prevTicks = next.chargeTicks();
            boolean prevUnlocked = next.manaUnlocked();
            int newTicks = Math.min(tier.maxChargeTicks, prevTicks + tier.manaChargePerTick);
            boolean unlocked = prevUnlocked || newTicks >= tier.maxChargeTicks;
            next = next.withManaState(newTicks, unlocked);

            if (!prevUnlocked && unlocked) {
                if (player.level() instanceof ServerLevel level) {
                    double x = player.getX(), y = player.getY(), z = player.getZ();
                    level.playSound(null, x, y, z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.15f);
                    level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.9f, 1.05f);
                    level.sendParticles(ParticleTypes.END_ROD, x, y + 1.2, z, 28, 0.7, 0.9, 0.7, 0.25);
                }
                player.sendOverlayMessage(Component.literal("Mana 100%! Mo khoa BAY & Ky nang [G]/[I]!"));
            } else if (player.tickCount % 6 == 0) {
                player.sendOverlayMessage(Component.literal(String.format(
                    "Nap Mana [F]: %d%% (%d/%d)%s",
                    next.manaPercent(tier), newTicks, tier.maxChargeTicks,
                    unlocked ? " [BAY OK]" : ""
                )));
            }

            if (player.level() instanceof ServerLevel level) {
                tickChargingBurst(level, player, tier, next);
            }
        }

        // 2. Bay tieu hao Mana (Survival / Adventure)
        if (!player.isCreative() && !player.isSpectator() && player.getAbilities().flying && next.chargeTicks() > 0) {
            int drain = player.isSprinting() ? 2 : 1;
            int afterFlight = Math.max(0, next.chargeTicks() - drain);
            boolean stillUnlocked = afterFlight > 0 && next.manaUnlocked();
            next = next.withManaState(afterFlight, stillUnlocked);
            if (!stillUnlocked) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, true, false, true));
                player.fallDistance = 0.0f;
                player.sendOverlayMessage(Component.literal("Het Mana! Giu [F] nap 100% de bay lai!"));
            }
        }

        // 3. Giu song xung kich [G]
        if (next.shockwaveCharging()) {
            if (next.cooldownTicks() > 0 || !next.manaUnlocked()) {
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

        // 4. Giu qua cau Mat Troi [I] — hut Mana lien tuc khi qua cau lon dan den ban kinh max cua bac
        if (next.lightSphereCharging()) {
            int newTicks = next.lightSphereTicks() + 1;
            int drainBudget = tier.lightSphereHoldDrainBudget();
            int prevSpent = (int) (((long) Math.min(newTicks - 1, AuraTier.LIGHT_SPHERE_MAX_HOLD_TICKS) * drainBudget)
                / AuraTier.LIGHT_SPHERE_MAX_HOLD_TICKS);
            int curSpent = (int) (((long) Math.min(newTicks, AuraTier.LIGHT_SPHERE_MAX_HOLD_TICKS) * drainBudget)
                / AuraTier.LIGHT_SPHERE_MAX_HOLD_TICKS);
            int deltaDrain = Math.max(0, curSpent - prevSpent);
            int afterDrain = Math.max(0, next.chargeTicks() - deltaDrain);

            if (afterDrain <= 0 && deltaDrain > 0) {
                AuraData emptied = next.withManaState(0, false).withLightSphere(false, 0);
                AuraAttachments.set(player, emptied);
                if (newTicks >= 10 && player.level() instanceof ServerLevel level) {
                    detonateLightSphere(level, player, tier, emptied, newTicks);
                } else {
                    player.sendOverlayMessage(Component.literal("Het Mana! Khong the tiep tuc hoi tu [I]!"));
                }
                next = emptied;
            } else {
                next = next.withManaState(afterDrain, afterDrain > 0 && next.manaUnlocked())
                    .withLightSphere(true, newTicks);
                if (player.level() instanceof ServerLevel level) {
                    tickLightSphereCharge(level, player, tier, next);
                }
            }
        }

        if (!next.equals(data)) {
            AuraAttachments.set(player, next);
        }

        // 5. Chi so thuoc tinh (Giap, Mau, Sat thuong cong thang <= 10 danh thuong, Toc do, Khang day lui)
        applyModifiers(player, tier);

        // 6. Cap quyen bay CHI KHI Mana da mo khoa 100% va con > 0
        float chargeRatio = next.chargeRatio(tier);
        if (next.manaUnlocked() && next.chargeTicks() > 0) {
            float targetFly = Math.min(MAX_FLY_SPEED, tier.flySpeed + chargeRatio * tier.chargeFlySpeedStep * 20.0f);
            grantFlight(player, targetFly);
        } else {
            restoreFlight(player);
        }

        // 7. Hieu ung buff theo thu hang: Dat+ (Hoi mau), Sat+ (Dao nhanh, De khang, Chay nhanh), Netherite (Khang lua)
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
        float ratio = data.chargeRatio(tier);
        int pulseEvery = Math.max(6, 12 - Math.round(ratio * 5.0f));
        if (player.tickCount % pulseEvery != 0) return;

        double x = player.getX(), y = player.getY(), z = player.getZ();
        level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f + ratio * 0.7f, 0.56f + ratio * 0.42f);
        level.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.85f + ratio * 0.6f, 0.54f + ratio * 0.4f);

        if (ratio > 0.25f && player.tickCount % (pulseEvery * 2) == 0) {
            level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.75f + ratio * 0.75f, 0.56f + ratio * 0.34f);
            level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.65f + ratio * 0.65f, 0.64f + ratio * 0.26f);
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
        float ratio = data.lightSphereRatio();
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
            double estCraterR = tier.computeLightSphereCraterRadius(seconds);
            String maxTag = estCraterR >= tier.lightSphereMaxRadius ? " (MAX)" : "";
            player.sendOverlayMessage(Component.literal(String.format(
                "Hoi tu [I]: %.1fs | Mana %d%% | DMG: %.0f | BK: %.0fm%s",
                seconds, data.manaPercent(tier), estDmg, estCraterR, maxTag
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
        double seconds = Math.min(AuraTier.LIGHT_SPHERE_MAX_SECONDS, ticks / 20.0);
        float tierScale = 1.0f + tier.rank() * 0.55f;
        double rawDmg = (45.0 + seconds * 60.0 + seconds * seconds * 22.0) * tierScale;
        float totalDmg = rawDmg >= Float.MAX_VALUE / 4.0 ? Float.MAX_VALUE / 4.0f : (float) rawDmg;
        double craterRadius = tier.computeLightSphereCraterRadius(seconds);
        double dmgRadius = Math.min(220.0, Math.max(craterRadius * 1.15, 10.0 + seconds * 6.0 + tier.ordinal() * 2.5));

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double aimDist = Math.min(180.0, 32.0 + craterRadius * 0.75);
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(aimDist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 impact;
        if (hit.getType() == HitResult.Type.BLOCK) {
            impact = hit.getLocation();
        } else {
            Vec3 horiz = new Vec3(look.x, 0.0, look.z);
            if (horiz.lengthSqr() > 0.0001) horiz = horiz.normalize();
            else horiz = new Vec3(1.0, 0.0, 0.0);
            impact = player.position().add(horiz.scale(Math.min(120.0, 12.0 + craterRadius * 0.55)));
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
        float visualR = (float) Math.min(220.0, Math.max(12.0, craterRadius * 1.15));
        broadcastVisualAt(level, impact, new ShockwaveVisualPayload(
            impact.x, impact.y + 0.3, impact.z, tier.itemName, visualR,
            resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(), resolved.sparkColor(),
            true
        ), visualR + 160.0);
        broadcastVisualAt(level, impact, new ShockwaveVisualPayload(
            impact.x, impact.y + 2.0, impact.z, tier.itemName, visualR * 0.65f,
            resolved.sparkColor(), resolved.coreColor(), resolved.bodyColor(), resolved.edgeColor(),
            true
        ), visualR + 160.0);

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
            "MAT TROI [I] NO! DMG: %.0f | BK: %.0fm (d=%.0f)", totalDmg, craterRadius, craterRadius * 2.0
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

            if (c.ticksAlive % 12 == 0 && c.ticksAlive <= 144) {
                Vec3 center = new Vec3(c.cx + 0.5, c.cy + 0.5, c.cz + 0.5);
                float waveR = (float) Math.min(220.0, c.maxRi * (0.95 + c.ticksAlive * 0.025));
                broadcastVisualAt(level, center, new ShockwaveVisualPayload(
                    center.x, center.y, center.z, c.tierId, waveR,
                    c.colors.coreColor(), c.colors.bodyColor(), c.colors.edgeColor(), c.colors.sparkColor(),
                    true
                ), waveR + 160.0);
                level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.6f, 0.4
