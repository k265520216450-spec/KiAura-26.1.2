package com.biznpp.kiaura.server;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

public final class AuraServerHandler {
    private static final Identifier HEALTH_MOD = KiAuraMod.id("aura_health");
    private static final Identifier DAMAGE_MOD = KiAuraMod.id("aura_damage");
    private static final Identifier SPEED_MOD = KiAuraMod.id("aura_speed");
    private static final Identifier KB_RES_MOD = KiAuraMod.id("aura_kb_res");
    private static final float DEFAULT_FLY_SPEED = 0.05f;
    private static final float MAX_FLY_SPEED = 0.45f;
    private static final int CHARGE_DECAY_DELAY = 240; // 12 seconds after releasing [F]
    private static final int MAX_BREAK_PER_TICK = 32;

    private AuraServerHandler() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                tickPlayer(player);
            }
        });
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
        if (charging) {
            updated = updated.withChargeState(data.chargeTicks(), CHARGE_DECAY_DELAY);
            if (player.level() instanceof ServerLevel level) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 0.72f + tier.ordinal() * 0.1f);
            }
        } else if (data.chargeSteps() > 0) {
            int steps = data.chargeSteps();
            float bonusDmg = steps * tier.chargeDamageStep;
            float flyMult = Math.min(MAX_FLY_SPEED, tier.flySpeed + steps * tier.chargeFlySpeedStep) / DEFAULT_FLY_SPEED;
            player.sendOverlayMessage(Component.translatable("message.kiaura.charge_released", steps, (int) bonusDmg, flyMult));
        }
        AuraAttachments.set(player, updated);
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
            if (!data.equals(AuraData.EMPTY)) {
                AuraAttachments.set(player, AuraData.EMPTY);
            }
            removeModifiers(player);
            restoreFlight(player);
            return;
        }

        AuraTier tier = tierOpt.get();
        if (next.charging()) {
            int newTicks = Math.min(tier.maxChargeTicks, next.chargeTicks() + 1);
            next = next.withChargeState(newTicks, CHARGE_DECAY_DELAY);
            if (player.level() instanceof ServerLevel level) {
                tickChargingBurst(level, player, tier, next);
            }
        } else if (next.chargeTicks() > 0) {
            if (next.chargeDecayTicks() > 0) {
                next = next.withChargeState(next.chargeTicks(), next.chargeDecayTicks() - 1);
            } else {
                next = next.withChargeState(Math.max(0, next.chargeTicks() - 2), 0);
            }
        }

        if (!next.equals(data)) {
            AuraAttachments.set(player, next);
        }

        int steps = next.chargeSteps();
        float chargeRatio = next.chargeRatio(tier);
        double totalAtk = tier.bonusAttackDamage + steps * tier.chargeAttackStep;
        double totalSpd = tier.bonusSpeedMultiplier + chargeRatio * 0.25;
        applyModifiers(player, tier, totalAtk, totalSpd);

        float targetFly = Math.min(MAX_FLY_SPEED, tier.flySpeed + steps * tier.chargeFlySpeedStep);
        grantFlight(player, targetFly);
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
        int pulseEvery = Math.max(6, 14 - steps / 4);
        if (player.tickCount % pulseEvery != 0) return;

        double x = player.getX(), y = player.getY(), z = player.getZ();
        level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.85f + ratio * 0.65f, 0.72f + ratio * 0.5f);
        level.playSound(null, x, y, z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.7f + ratio * 0.6f, 0.65f + ratio * 0.5f);

        if (steps > 0 && player.tickCount % (pulseEvery * 2) == 0) {
            level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.55f + ratio * 0.6f, 0.68f + ratio * 0.38f);
            if (tier.ordinal() >= AuraTier.DIAMOND.ordinal() && ratio > 0.45f) {
                level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.5f + ratio * 0.45f, 0.75f + ratio * 0.35f);
            }
        }

        // Keep visual pulse under 10 blocks so ShockwaveRenderer skips the skyward pillar
        float pulseRadius = Math.min(9.5f, 2.5f + tier.ordinal() * 0.7f + ratio * 4.5f);
        ShockwaveVisualPayload pulse = new ShockwaveVisualPayload(x, y + 0.12, z, tier.itemName, pulseRadius);
        ServerPlayNetworking.send(player, pulse);
        for (ServerPlayer nearby : PlayerLookup.around(level, player.position(), 40.0)) {
            if (nearby != player) {
                ServerPlayNetworking.send(nearby, pulse);
            }
        }

        double pushR = 2.0 + tier.ordinal() * 0.5 + ratio * 2.5;
        AABB box = player.getBoundingBox().inflate(pushR, 2.0, pushR);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive() && isHostileTarget(player, en))) {
            Vec3 delta = e.position().subtract(player.position());
            double dist = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            if (dist < 0.001 || dist > pushR) continue;
            double strength = 0.35 + ratio * 0.4;
            e.push((delta.x / dist) * strength, 0.12, (delta.z / dist) * strength);
            e.hurtMarked = true;
        }
    }

    private static void applyModifiers(ServerPlayer player, AuraTier tier, double attackDamage, double speedMult) {
        setModifier(player.getAttribute(Attributes.MAX_HEALTH), HEALTH_MOD, tier.bonusHealth, AttributeModifier.Operation.ADD_VALUE);
        setModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE_MOD, attackDamage, AttributeModifier.Operation.ADD_VALUE);
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_MOD, speedMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setModifier(player.getAttribute(Attributes.KNOCKBACK_RESISTANCE), KB_RES_MOD, tier.knockbackResistance, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void removeModifiers(ServerPlayer player) {
        removeModifier(player.getAttribute(Attributes.MAX_HEALTH), HEALTH_MOD);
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
        if (tier.fireResistant) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, true, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 0, true, false, false));
        } else if (tier == AuraTier.DIAMOND) {
            player.addEffect(new MobEffectInstance(MobEffects.HASTE, 80, 0, true, false, false));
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
        double r = Math.min(2.3, 0.85 + tier.ordinal() * 0.22 + chargeRatio * 0.85);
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
            level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7f, 0.85f + chargeRatio * 0.3f);
            level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0.35, 0.35, 0.35, 0.04);
        }
    }

    public static void triggerShockwave(ServerPlayer player) {
        AuraData data = AuraAttachments.get(player);
        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.kiaura.no_aura"));
            return;
        }
        if (data.cooldownTicks() > 0) {
            player.sendOverlayMessage(Component.translatable("message.kiaura.cooldown", data.cooldownTicks() / 20.0f));
            return;
        }

        AuraTier tier = tierOpt.get();
        int steps = data.chargeSteps();
        float chargeRatio = data.chargeRatio(tier);
        float totalDamage = tier.shockwaveDamage + steps * tier.chargeDamageStep;
        double radius = tier.shockwaveRadius * (1.0 + chargeRatio * 0.45);

        AuraAttachments.set(player, data.startCooldown(tier));

        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 center = player.position().add(0.0, 0.9, 0.0);

        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4f + tier.ordinal() * 0.3f, 0.72f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.2f, 0.65f + tier.ordinal() * 0.1f);
        if (tier == AuraTier.NETHERITE) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.8f, 0.78f);
        }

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
            double impulse = (1.6 + tier.ordinal() * 0.75 + chargeRatio * 0.9) * Math.max(0.45, 1.0 - (dist / radius) * 0.45);
            target.push(horizontal.x * impulse, 0.75 + tier.ordinal() * 0.2, horizontal.z * impulse);
            target.hurtMarked = true;

            if (tier.slowsEnemies) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2));
            }
            if (tier.ignitesEnemies) {
                target.igniteForSeconds(5.0f);
            }
        }

        DustParticleOptions coreDust = new DustParticleOptions(tier.coreColor, 2.0f);
        DustParticleOptions midDust = new DustParticleOptions(tier.midColor, 2.6f);
        int ringPoints = 48 + tier.ordinal() * 20;
        for (int i = 0; i < ringPoints; i++) {
            double angle = (2.0 * Math.PI * i) / ringPoints;
            double speed = 0.65 + tier.ordinal() * 0.25 + chargeRatio * 0.35;
            level.sendParticles(midDust, center.x, center.y, center.z, 0, Math.cos(angle) * speed, 0.04, Math.sin(angle) * speed, 1.0);
            if (i % 2 == 0) {
                level.sendParticles(coreDust, center.x + Math.cos(angle) * 1.4, center.y, center.z + Math.sin(angle) * 1.4, 1, 0.15, 0.35, 0.15, 0.08);
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 32, 0.8, 1.2, 0.8, 0.35);

        ShockwaveVisualPayload visual = new ShockwaveVisualPayload(
            center.x, player.getY() + 0.15, center.z, tier.itemName, (float) radius
        );
        ServerPlayNetworking.send(player, visual);
        for (ServerPlayer nearby : PlayerLookup.around(level, center, radius + 48.0)) {
            if (nearby != player) {
                ServerPlayNetworking.send(nearby, visual);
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
}
