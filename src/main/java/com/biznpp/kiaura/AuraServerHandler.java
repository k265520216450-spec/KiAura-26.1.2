package com.biznpp.kiaura;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class AuraServerHandler {
    private static final Identifier HP_MOD_ID = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_hp");
    private static final Identifier ATK_MOD_ID = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_atk");
    private static final Identifier SPD_MOD_ID = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "aura_spd");

    private AuraServerHandler() {}

    public static AuraData getData(ServerPlayer player) {
        return ((AuraSlotHolder) player).kiaura$getAuraData();
    }

    public static void equipFromItem(ServerPlayer player, AuraTier tier) {
        AuraData data = getData(player);
        data.equip(tier);
        applyAttributes(player, data);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.25f);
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
                }
            }
            case AuraActionPayload.ACTION_UNEQUIP -> {
                data.equip(null);
                applyAttributes(player, data);
            }
            case AuraActionPayload.ACTION_SET_COLORS -> {
                if (payload.colors() != null) {
                    data.colors.copyFrom(payload.colors());
                }
            }
            case AuraActionPayload.ACTION_KI_START -> {
                if (data.equippedTier != null) {
                    data.chargingKi = true;
                    data.comboWindowTicks = 60;
                }
            }
            case AuraActionPayload.ACTION_KI_STOP -> {
                data.chargingKi = false;
                data.kiCharge = Math.max(0.0f, data.kiCharge - 0.1f);
            }
            default -> {}
        }
        syncToTracking(player);
    }

    public static void handleShockwave(ServerPlayer player, ShockwavePayload payload) {
        AuraData data = getData(player);
        AuraTier tier = data.equippedTier;
        if (tier == null) return;

        if (!payload.releasing()) {
            if (data.shockwaveCooldown <= 0) {
                data.chargingShockwave = true;
            }
            syncToTracking(player);
            return;
        }

        if (data.shockwaveCooldown > 0) return;
        float ratio = Math.max(0.25f, Math.min(1.0f, Math.max(data.shockwaveCharge, payload.chargeRatio())));
        boolean isCombo = data.chargingKi || data.comboWindowTicks > 0;

        data.chargingShockwave = false;
        data.shockwaveCharge = 0.0f;
        data.shockwaveCooldown = tier.shockwaveCooldownTicks;

        double radius = tier.shockwaveRadius * (0.75 + 0.65 * ratio) * (isCombo ? 1.35 : 1.0);
        double damage = tier.shockwaveDamage * (0.70 + 0.90 * ratio) * (isCombo ? 1.55 : 1.0);
        double knockback = 1.15 + ratio * 1.45 + (isCombo ? 0.8 : 0.0);

        ServerLevel level = player.level();
        AABB box = player.getBoundingBox().inflate(radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive());
        Vec3 origin = player.position();
        for (LivingEntity target : targets) {
            double dist = target.position().distanceTo(origin);
            if (dist <= radius) {
                double falloff = Math.max(0.35, 1.0 - dist / (radius + 1.0));
                target.hurtServer(level, level.damageSources().playerAttack(player), (float) (damage * falloff));
                Vec3 dir = target.position().subtract(origin).normalize();
                target.push(dir.x * knockback * falloff, 0.45 + 0.35 * ratio, dir.z * knockback * falloff);
                target.hurtMarked = true;
            }
        }

        level.playSound(null, player.blockPosition(),
                isCombo ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.PLAYERS, 1.15f, isCombo ? 0.85f : 1.1f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, origin.x, origin.y + 0.8, origin.z, 1, 0, 0, 0, 0);

        float shake = (float) ((0.45 + 0.75 * ratio) * (isCombo ? 1.45 : 1.0));
        ShockwaveVisualPayload visual = new ShockwaveVisualPayload(
                origin.x, origin.y + 0.15, origin.z,
                (float) radius, shake, isCombo ? 24 : 18,
                data.colors.bodyRgb, data.colors.rimRgb, false
        );
        broadcastToNearby(level, origin, Math.max(64.0, radius * 4.0), visual);

        if (isCombo) {
            data.comboWindowTicks = 0;
            ComboShockwavePayload comboPayload = new ComboShockwavePayload(
                    origin.x, origin.y + 0.6, origin.z,
                    (float) (radius * 1.2), shake * 1.2f,
                    data.colors.coreRgb, data.colors.lightningRgb
            );
            broadcastComboToNearby(level, origin, 80.0, comboPayload);
        }
        syncToTracking(player);
    }

    public static void handleLightSphere(ServerPlayer player, LightSpherePayload payload) {
        AuraData data = getData(player);
        AuraTier tier = data.equippedTier;
        if (tier == null) return;

        if (!payload.releasing()) {
            if (data.lightSphereCooldown <= 0) {
                data.chargingLightSphere = true;
            }
            syncToTracking(player);
            return;
        }

        if (data.lightSphereCooldown > 0) return;
        float ratio = Math.max(0.30f, Math.min(1.0f, Math.max(data.lightSphereCharge, payload.chargeRatio())));
        boolean isCombo = data.chargingKi || data.comboWindowTicks > 0;

        data.chargingLightSphere = false;
        data.lightSphereCharge = 0.0f;
        data.lightSphereCooldown = tier.lightSphereCooldownTicks;

        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 impact = player.getEyePosition().add(look.scale(6.0 + 10.0 * ratio));
        double radius = tier.lightSphereRadius * (0.7 + 0.7 * ratio) * (isCombo ? 1.25 : 1.0);
        double damage = tier.lightSphereDamage * (0.75 + 1.0 * ratio) * (isCombo ? 1.45 : 1.0);

        // Crater blast (physically destroys terrain gently scaled by tier & charge)
        float blastPower = (float) Math.min(8.5, 2.2 + radius * 0.35 * ratio);
        level.explode(player, impact.x, impact.y, impact.z, blastPower, Level.ExplosionInteraction.TNT);

        AABB box = new AABB(impact, impact).inflate(radius);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive())) {
            double dist = target.position().distanceTo(impact);
            if (dist <= radius) {
                double falloff = Math.max(0.4, 1.0 - dist / (radius + 1.0));
                target.hurtServer(level, level.damageSources().magic(), (float) (damage * falloff));
                Vec3 dir = target.position().subtract(impact).normalize();
                target.push(dir.x * 1.8 * falloff, 0.75, dir.z * 1.8 * falloff);
                target.hurtMarked = true;
            }
        }

        float shake = (float) ((0.75 + 0.95 * ratio) * (isCombo ? 1.35 : 1.0));
        ShockwaveVisualPayload visual = new ShockwaveVisualPayload(
                impact.x, impact.y, impact.z,
                (float) radius, shake, 32,
                data.colors.coreRgb, data.colors.lightningRgb, true
        );
        broadcastToNearby(level, impact, 96.0, visual);
        syncToTracking(player);
    }

    public static void tickPlayer(ServerPlayer player) {
        AuraData data = getData(player);
        boolean dirty = false;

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

        if (data.equippedTier != null) {
            if (data.chargingKi) {
                data.kiCharge = Math.min(1.0f, data.kiCharge + 0.04f);
                data.comboWindowTicks = 40;
                dirty = true;
            } else if (data.kiCharge > 0.0f) {
                data.kiCharge = Math.max(0.0f, data.kiCharge - 0.02f);
                dirty = true;
            }

            if (data.chargingShockwave) {
                data.shockwaveCharge = Math.min(1.0f, data.shockwaveCharge + 0.035f);
                dirty = true;
            }
            if (data.chargingLightSphere) {
                data.lightSphereCharge = Math.min(1.0f, data.lightSphereCharge + 0.025f);
                dirty = true;
            }
            updateFlightAndBoost(player, data);
        } else if (!player.isCreative() && !player.isSpectator() && player.getAbilities().mayfly) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }

        if (dirty && player.tickCount % 2 == 0) {
            syncToTracking(player);
        }
    }

    public static void applyAttributes(ServerPlayer player, AuraData data) {
        AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance atk = player.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance spd = player.getAttribute(Attributes.MOVEMENT_SPEED);

        if (maxHp != null) maxHp.removeModifier(HP_MOD_ID);
        if (atk != null) atk.removeModifier(ATK_MOD_ID);
        if (spd != null) spd.removeModifier(SPD_MOD_ID);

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
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void updateFlightAndBoost(ServerPlayer player, AuraData data) {
        AuraTier tier = data.equippedTier;
        if (tier == null) return;
        if (!player.isCreative() && !player.isSpectator()) {
            boolean allowFlight = data.chargingKi || data.kiCharge > 0.15f;
            float flySpeed = (float) (0.05 + tier.bonusFlightSpeed * (0.45 + 0.55 * data.kiCharge));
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

    public static void syncToTracking(ServerPlayer player) {
        AuraData d = getData(player);
        AuraSyncPayload pkt = new AuraSyncPayload(
                player.getUUID(),
                d.equippedTier == null ? -1 : d.equippedTier.ordinal(),
                d.colors.copy(),
                d.chargingKi, d.kiCharge,
                d.chargingShockwave, d.shockwaveCharge, d.shockwaveCooldown,
                d.chargingLightSphere, d.lightSphereCharge, d.lightSphereCooldown,
                d.comboWindowTicks
        );
        ServerPlayNetworking.send(player, pkt);
        for (ServerPlayer other : player.level().players()) {
            if (other != player && other.distanceToSqr(player) <= 96.0 * 96.0) {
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
