package com.biznpp.kiaura.server;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.network.ShockwaveVisualPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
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

    private AuraServerHandler() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                tickPlayer(player);
            }
        });
    }

    public static void tickPlayer(ServerPlayer player) {
        AuraData data = AuraAttachments.get(player);
        if (data.cooldownTicks() > 0) {
            data = data.tickCooldown();
            AuraAttachments.set(player, data);
        }

        Optional<AuraTier> tierOpt = data.tier();
        if (tierOpt.isEmpty()) {
            removeModifiers(player);
            restoreFlight(player);
            return;
        }

        AuraTier tier = tierOpt.get();
        applyModifiers(player, tier);
        grantFlight(player, tier);
        applyTierPassives(player, tier);

        // Chong sat thuong roi khi dang deo Aura
        player.fallDistance = 0.0f;

        // Day lui ke dich xung quanh moi 4 tick
        if (player.tickCount % 4 == 0 && !player.isSpectator()) {
            applyAmbientKnockback(player, tier);
        }

        // Hat khi cong nhe phia server de nguoi khac thay duoc
        if (player.tickCount % 3 == 0 && player.level() instanceof ServerLevel serverLevel) {
            spawnAuraTrailParticles(serverLevel, player, tier);
        }
    }

    private static void applyModifiers(ServerPlayer player, AuraTier tier) {
        setModifier(player.getAttribute(Attributes.MAX_HEALTH), HEALTH_MOD, tier.bonusHealth, AttributeModifier.Operation.ADD_VALUE);
        setModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE_MOD, tier.bonusAttackDamage, AttributeModifier.Operation.ADD_VALUE);
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_MOD, tier.bonusSpeedMultiplier, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
        if (existing == null || existing.amount() != value) {
            attr.removeModifier(id);
            attr.addTransientModifier(new AttributeModifier(id, value, op));
        }
    }

    private static void removeModifier(AttributeInstance attr, Identifier id) {
        if (attr != null) {
            attr.removeModifier(id);
        }
    }

    private static void grantFlight(ServerPlayer player, AuraTier tier) {
        if (player.isCreative() || player.isSpectator()) return;
        boolean changed = false;
        if (!player.getAbilities().mayfly) {
            player.getAbilities().mayfly = true;
            changed = true;
        }
        if (Math.abs(player.getAbilities().getFlyingSpeed() - tier.flySpeed) > 0.0005f) {
            player.getAbilities().setFlyingSpeed(tier.flySpeed);
            changed = true;
        }
        if (changed) {
            player.onUpdateAbilities();
        }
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
        if (changed) {
            player.onUpdateAbilities();
        }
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

    private static void applyAmbientKnockback(ServerPlayer player, AuraTier tier) {
        double r = tier.knockbackRadius;
        AABB box = player.getBoundingBox().inflate(r, r * 0.75, r);
        List<LivingEntity> enemies = player.level().getEntitiesOfClass(
            LivingEntity.class, box,
            e -> e != player && e.isAlive() && isHostileTarget(player, e)
        );
        Vec3 origin = player.position();
        for (LivingEntity enemy : enemies) {
            Vec3 delta = enemy.position().subtract(origin);
            double dist = delta.length();
            if (dist > r || dist < 0.001) continue;

            double falloff = 1.0 - (dist / r) * 0.5;
            Vec3 push = new Vec3(delta.x, 0, delta.z).normalize().scale(tier.knockbackStrength * falloff);
            enemy.push(push.x, 0.22 + tier.ordinal() * 0.07, push.z);
            enemy.hurtMarked = true;

            if (tier.slowsEnemies) {
                enemy.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 1, true, false));
            }
            if (tier.ignitesEnemies) {
                enemy.igniteForSeconds(2.5f);
            }
        }
    }

    private static void spawnAuraTrailParticles(ServerLevel level, ServerPlayer player, AuraTier tier) {
        DustParticleOptions dust = new DustParticleOptions(tier.midColor, 1.0f + tier.ordinal() * 0.25f);
        int count = 2 + tier.ordinal() * 2;
        level.sendParticles(
            dust,
            player.getX(), player.getY() + 0.9, player.getZ(),
            count, 0.45, 0.75, 0.45, 0.02
        );
        if (player.getAbilities().flying || player.isSprinting()) {
            level.sendParticles(
                ParticleTypes.END_ROD,
                player.getX(), player.getY() + 0.3, player.getZ(),
                1 + tier.ordinal() / 2, 0.25, 0.2, 0.25, 0.01
            );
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
            player.sendOverlayMessage(
                Component.translatable("message.kiaura.cooldown", data.cooldownTicks() / 20.0f)
            );
            return;
        }

        AuraTier tier = tierOpt.get();
        AuraAttachments.set(player, data.startCooldown(tier));

        if (!(player.level() instanceof ServerLevel level)) return;
        Vec3 center = player.position().add(0.0, 0.9, 0.0);
        double radius = tier.shockwaveRadius;

        // 1. Am thanh gom + no tram uy luc
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4f + tier.ordinal() * 0.3f, 0.72f);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 1.2f, 0.65f + tier.ordinal() * 0.1f);
        if (tier == AuraTier.NETHERITE) {
            level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.8f, 0.78f);
        }

        // 2. Gay sat thuong 50/100/150/200 & day vang manh trong ban kinh 12/22/35/50 block
        AABB area = player.getBoundingBox().inflate(radius);
        List<LivingEntity> targets = level.getEntitiesOfClass(
            LivingEntity.class, area,
            e -> e != player && e.isAlive() && !isFriendlyPet(player, e) && e.position().distanceTo(center) <= radius
        );

        DamageSource source = level.damageSources().playerAttack(player);
        for (LivingEntity target : targets) {
            double dist = target.position().distanceTo(center);
            target.hurtServer(level, source, tier.shockwaveDamage);

            Vec3 dir = target.position().subtract(center);
            if (dir.lengthSqr() < 0.0001) dir = new Vec3(0, 1, 0);
            Vec3 horizontal = new Vec3(dir.x, 0, dir.z);
            if (horizontal.lengthSqr() > 0.0001) horizontal = horizontal.normalize();
            double impulse = (1.6 + tier.ordinal() * 0.75) * Math.max(0.45, 1.0 - (dist / radius) * 0.45);
            target.push(horizontal.x * impulse, 0.75 + tier.ordinal() * 0.2, horizontal.z * impulse);
            target.hurtMarked = true;

            if (tier.slowsEnemies) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2));
            }
            if (tier.ignitesEnemies) {
                target.igniteForSeconds(5.0f);
            }
        }

        // 3. Hat song xung kich server-side + gui goi hieu ung 3D cho moi client gan do
        DustParticleOptions coreDust = new DustParticleOptions(tier.coreColor, 2.2f);
        DustParticleOptions midDust = new DustParticleOptions(tier.midColor, 2.8f);
        int ringPoints = 48 + tier.ordinal() * 20;
        for (int i = 0; i < ringPoints; i++) {
            double angle = (2.0 * Math.PI * i) / ringPoints;
            double speed = 0.65 + tier.ordinal() * 0.25;
            level.sendParticles(
                midDust,
                center.x, center.y, center.z,
                0,
                Math.cos(angle) * speed, 0.04, Math.sin(angle) * speed,
                1.0
            );
            if (i % 2 == 0) {
                level.sendParticles(
                    coreDust,
                    center.x + Math.cos(angle) * 1.4, center.y, center.z + Math.sin(angle) * 1.4,
                    1, 0.15, 0.35, 0.15, 0.08
                );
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
