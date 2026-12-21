package com.biznpp.kiaura.client;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraColors;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.client.render.AuraHudOverlay;
import com.biznpp.kiaura.client.render.AuraRenderLayer;
import com.biznpp.kiaura.client.render.ShockwaveRenderer;
import com.biznpp.kiaura.client.screen.AuraSlotScreen;
import com.biznpp.kiaura.menu.ModMenus;
import com.biznpp.kiaura.network.ChargeStatePayload;
import com.biznpp.kiaura.network.LightSpherePayload;
import com.biznpp.kiaura.network.OpenAuraMenuPayload;
import com.biznpp.kiaura.network.ShockwavePayload;
import com.biznpp.kiaura.network.ShockwaveVisualPayload;
import com.biznpp.kiaura.network.ToggleBarrierPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class KiAuraClient implements ClientModInitializer {
    public static KeyMapping SHOCKWAVE_KEY;
    public static KeyMapping OPEN_SLOT_KEY;
    public static KeyMapping CHARGE_KEY;
    public static KeyMapping BARRIER_KEY;
    public static KeyMapping LIGHT_SPHERE_KEY;

    private static boolean wasCharging = false;
    private static boolean crouchedByCharge = false;
    private static boolean wasShockwaveHolding = false;
    private static boolean wasLightSphereHolding = false;
    private static CameraType savedCameraType = null;

    @Override
    public void onInitializeClient() {
        MenuScreens.register(ModMenus.AURA_SLOT_MENU, AuraSlotScreen::new);

        KeyMapping.Category keyCategory = KeyMapping.Category.register(KiAuraMod.id("keys"));

        SHOCKWAVE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.kiaura.shockwave", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, keyCategory
        ));
        OPEN_SLOT_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.kiaura.open_slot", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, keyCategory
        ));
        CHARGE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.kiaura.charge", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, keyCategory
        ));
        BARRIER_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.kiaura.barrier", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, keyCategory
        ));
        LIGHT_SPHERE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.kiaura.light_sphere", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, keyCategory
        ));

        ClientPlayNetworking.registerGlobalReceiver(ShockwaveVisualPayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                AuraTier tier = AuraTier.fromId(payload.tierId()).orElse(AuraTier.IRON);
                AuraClientState.addShockwave(
                    payload.x(), payload.y(), payload.z(),
                    tier, payload.maxRadius(),
                    payload.coreColor(), payload.bodyColor(), payload.edgeColor(), payload.sparkColor(),
                    payload.bigBlast()
                );
            })
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AuraClientState.tickShake();
            if (client.player == null) {
                wasCharging = false;
                crouchedByCharge = false;
                wasShockwaveHolding = false;
                wasLightSphereHolding = false;
                savedCameraType = null;
                AuraClientState.updateLightSphereCamera(false, 0.0f, 0);
                return;
            }

            while (OPEN_SLOT_KEY.consumeClick()) {
                ClientPlayNetworking.send(new OpenAuraMenuPayload());
            }
            while (BARRIER_KEY.consumeClick()) {
                ClientPlayNetworking.send(new ToggleBarrierPayload());
            }

            AuraData selfData = AuraAttachments.get(client.player);
            boolean hasAura = selfData.tier().isPresent();

            boolean wantLightSphereHold = hasAura && client.screen == null && LIGHT_SPHERE_KEY.isDown();
            if (wantLightSphereHold != wasLightSphereHolding) {
                wasLightSphereHolding = wantLightSphereHold;
                ClientPlayNetworking.send(new LightSpherePayload(wantLightSphereHold));
                if (wantLightSphereHold) {
                    if (client.options.getCameraType() == CameraType.FIRST_PERSON) {
                        savedCameraType = CameraType.FIRST_PERSON;
                        client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    }
                } else if (savedCameraType != null) {
                    client.options.setCameraType(savedCameraType);
                    savedCameraType = null;
                }
            }

            boolean clickedShockwave = false;
            while (SHOCKWAVE_KEY.consumeClick()) {
                clickedShockwave = true;
            }
            boolean wantShockwaveHold = hasAura && !wantLightSphereHold && client.screen == null && SHOCKWAVE_KEY.isDown();
            if (wantShockwaveHold != wasShockwaveHolding) {
                wasShockwaveHolding = wantShockwaveHold;
                ClientPlayNetworking.send(new ShockwavePayload(wantShockwaveHold));
            } else if (clickedShockwave && !wasShockwaveHolding && !wantLightSphereHold && client.screen == null) {
                ClientPlayNetworking.send(new ShockwavePayload(true));
                ClientPlayNetworking.send(new ShockwavePayload(false));
            }

            boolean wantCharge = hasAura && !wantLightSphereHold && client.screen == null && CHARGE_KEY.isDown();
            if (wantCharge != wasCharging) {
                wasCharging = wantCharge;
                ClientPlayNetworking.send(new ChargeStatePayload(wantCharge));
            }
            if (wantCharge && !client.player.getAbilities().flying) {
                client.options.keyShift.setDown(true);
                crouchedByCharge = true;
            } else if (crouchedByCharge) {
                client.options.keyShift.setDown(false);
                crouchedByCharge = false;
            }

            boolean lsActive = hasAura && (selfData.lightSphereCharging() || wantLightSphereHold);
            AuraClientState.updateLightSphereCamera(lsActive, selfData.lightSphereRatio(), selfData.lightSphereTicks());
            if (lsActive) {
                AuraClientState.bumpShake(0.08f + selfData.lightSphereRatio() * 0.24f);
            }

            if (client.level != null) {
                for (Player p : client.level.players()) {
                    AuraData pData = AuraAttachments.get(p);
                    pData.tier().ifPresent(tier -> spawnClientAuraParticles(client, p, tier, pData));
                }
            }
        });

        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
            if (entityType == EntityType.PLAYER && renderer instanceof AvatarRenderer<?> avatarRenderer) {
                helper.register(new AuraRenderLayer<>(avatarRenderer));
            }
        });

        LevelRenderEvents.COLLECT_SUBMITS.register(ShockwaveRenderer::render);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, KiAuraMod.id("aura_hud"), AuraHudOverlay::render);
    }

    private static void spawnClientAuraParticles(net.minecraft.client.Minecraft client, Player p, AuraTier tier, AuraData pData) {
        boolean isFirstPersonSelf = (p == client.player && client.options.getCameraType().isFirstPerson());
        float chargeRatio = pData.chargeRatio(tier);
        float swHoldRatio = pData.shockwaveHoldRatio();
        float lsRatio = pData.lightSphereRatio();
        boolean charging = pData.charging();
        boolean swCharging = pData.shockwaveCharging();
        boolean lsCharging = pData.lightSphereCharging();
        boolean anyCharging = charging || swCharging || lsCharging;
        AuraColors resolved = pData.resolvedColors(tier);
        boolean isDefaultPalette = (resolved.presetId() == AuraColors.PRESET_DEFAULT);
        var rng = client.level.getRandom();

        if (isFirstPersonSelf) {
            if (!anyCharging) return;
            float intensity = Math.max(charging ? chargeRatio : 0.0f, Math.max(swCharging ? swHoldRatio : 0.0f, lsCharging ? lsRatio : 0.0f));
            AuraClientState.bumpShake(0.14f + intensity * 0.26f);
            int count = 2 + (int) (intensity * 4);
            for (int i = 0; i < count; i++) {
                double angle = rng.nextDouble() * Math.PI * 2.0;
                double rad = 2.0 + rng.nextDouble() * (1.2 + intensity * 2.2);
                int ringColor = (i % 2 == 0) ? resolved.bodyColor() : resolved.sparkColor();
                client.level.addParticle(
                    new DustParticleOptions(ringColor, 0.55f + intensity * 0.25f),
                    p.getX() + Math.cos(angle) * rad, p.getY() + 0.1, p.getZ() + Math.sin(angle) * rad,
                    Math.cos(angle) * 0.12, 0.04, Math.sin(angle) * 0.12
                );
            }
            return;
        }

        // Converging cosmic light motes streaming into Steve's raised right palm when holding [I]
        if (lsCharging) {
            double seconds = pData.lightSphereTicks() / 20.0;
            double yawRad = Math.toRadians(p.getYRot());
            double rightX = -Math.cos(yawRad);
            double rightZ = -Math.sin(yawRad);
            double handX = p.getX() + rightX * 0.42;
            double handY = p.getY() + 2.30;
            double handZ = p.getZ() + rightZ * 0.42;

            int moteCount = Math.min(18, 6 + (int) (seconds * 2.2));
            for (int i = 0; i < moteCount; i++) {
                double theta = rng.nextDouble() * Math.PI * 2.0;
                double phi = (rng.nextDouble() - 0.10) * Math.PI * 0.72;
                double dist = 3.2 + rng.nextDouble() * (4.5 + Math.min(6.0, seconds * 0.85));
                double sx = handX + Math.cos(theta) * Math.cos(phi) * dist;
                double sy = handY + 0.8 + Math.sin(phi) * dist * 0.75 + rng.nextDouble() * 2.5;
                double sz = handZ + Math.sin(theta) * Math.cos(phi) * dist;
                double vx = (handX - sx) * 0.095;
                double vy = (handY - sy) * 0.095;
                double vz = (handZ - sz) * 0.095;

                float pick = rng.nextFloat();
                int col = pick < 0.35f ? resolved.coreColor()
                    : (pick < 0.72f ? resolved.bodyColor() : resolved.sparkColor());
                client.level.addParticle(
                    new DustParticleOptions(col, 0.72f + rng.nextFloat() * 0.42f),
                    sx, sy, sz, vx, vy, vz
                );
            }
        }

        // Sleek, body-hugging low-glare embers while idle; expand cleanly when charging
        float activeRatio = Math.max(chargeRatio, Math.max(swCharging ? swHoldRatio : 0.0f, lsCharging ? lsRatio : 0.0f));
        float spawnChance = anyCharging
            ? Math.min(1.0f, 0.72f + activeRatio * 0.35f)
            : (0.28f + tier.ordinal() * 0.08f + chargeRatio * 0.25f);
        if (rng.nextFloat() < spawnChance) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double rad = anyCharging
                ? (0.38 + rng.nextDouble() * (0.45 + tier.ordinal() * 0.12 + activeRatio * 0.55))
                : (0.28 + rng.nextDouble() * 0.24);
            int color;
            if (isDefaultPalette) {
                color = rng.nextFloat() < 0.5f
                    ? tier.midColor
                    : AuraTier.lerpColor(tier.outerColor, tier.deepColor, 0.30f + activeRatio * 0.55f);
            } else {
                float pick = rng.nextFloat();
                color = pick < 0.45f
                    ? resolved.bodyColor()
                    : (pick < 0.80f ? resolved.edgeColor() : resolved.sparkColor());
            }
            float size = anyCharging
                ? (0.85f + tier.ordinal() * 0.14f + activeRatio * 0.42f)
                : (0.55f + tier.ordinal() * 0.06f);
            client.level.addParticle(
                new DustParticleOptions(color, size),
                p.getX() + Math.cos(angle) * rad, p.getY() + 0.1 + rng.nextDouble() * 1.45, p.getZ() + Math.sin(angle) * rad,
                0.0, anyCharging ? (0.12 + activeRatio * 0.12) : 0.055, 0.0
            );
        }

        // Dramatic surging flare & smoke only when charging [F], holding [G]/[I], or high Ki buffer
        if (anyCharging || chargeRatio > 0.25f) {
            int bursts = (anyCharging ? 3 : 1) + (int) (activeRatio * (anyCharging ? 4 : 2));
            for (int i = 0; i < bursts; i++) {
                double angle = rng.nextDouble() * Math.PI * 2.0;
                double rad = 0.48 + rng.nextDouble() * (1.0 + tier.ordinal() * 0.3 + activeRatio * 1.8);
                double vx = Math.cos(angle) * (0.08 + activeRatio * 0.18);
                double vz = Math.sin(angle) * (0.08 + activeRatio * 0.18);

                if (isDefaultPalette && tier == AuraTier.GOLD) {
                    client.level.addParticle(
                        ParticleTypes.FLAME,
                        p.getX() + Math.cos(angle) * rad, p.getY() + 0.15 + rng.nextDouble() * 0.7, p.getZ() + Math.sin(angle) * rad,
                        vx, 0.12 + activeRatio * 0.16, vz
                    );
                } else {
                    int burstColor = (i % 2 == 0) ? resolved.bodyColor() : resolved.sparkColor();
                    client.level.addParticle(
                        new DustParticleOptions(burstColor, 0.95f + activeRatio * 0.45f),
                        p.getX() + Math.cos(angle) * rad, p.getY() + 0.15 + rng.nextDouble() * 0.7, p.getZ() + Math.sin(angle) * rad,
                        vx, 0.12 + activeRatio * 0.16, vz
                    );
                }

                if (anyCharging && activeRatio > 0.30f && i % 2 == 0) {
                    client.level.addParticle(
                        ParticleTypes.LARGE_SMOKE,
                        p.getX() + Math.cos(angle) * (rad * 0.8), p.getY() + 0.2, p.getZ() + Math.sin(angle) * (rad * 0.8),
                        vx * 0.6, 0.08 + activeRatio * 0.1, vz * 0.6
                    );
                }
            }
        }

        // Fast-flight jet wake
        Vec3 vel = p.getDeltaMovement();
        if (p.getAbilities().flying && (vel.x * vel.x + vel.z * vel.z > 0.04 || p.isSprinting())) {
            client.level.addParticle(
                ParticleTypes.END_ROD,
                p.getX() + (rng.nextDouble() - 0.5) * 0.55, p.getY() + 0.6 + (rng.nextDouble() - 0.5) * 0.55, p.getZ() + (rng.nextDouble() - 0.5) * 0.55,
                -vel.x * 0.2, 0.02, -vel.z * 0.2
            );
        }
    }
}
