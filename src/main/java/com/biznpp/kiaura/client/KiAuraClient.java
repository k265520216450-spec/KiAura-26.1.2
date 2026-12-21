package com.biznpp.kiaura.client;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.client.render.AuraHudOverlay;
import com.biznpp.kiaura.client.render.AuraRenderLayer;
import com.biznpp.kiaura.client.render.ShockwaveRenderer;
import com.biznpp.kiaura.client.screen.AuraSlotScreen;
import com.biznpp.kiaura.menu.ModMenus;
import com.biznpp.kiaura.network.ChargeStatePayload;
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

    private static boolean wasCharging = false;
    private static boolean crouchedByCharge = false;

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

        ClientPlayNetworking.registerGlobalReceiver(ShockwaveVisualPayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                AuraTier tier = AuraTier.fromId(payload.tierId()).orElse(AuraTier.IRON);
                AuraClientState.addShockwave(payload.x(), payload.y(), payload.z(), tier, payload.maxRadius());
            })
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AuraClientState.tickShake();
            if (client.player == null) {
                wasCharging = false;
                crouchedByCharge = false;
                return;
            }

            while (SHOCKWAVE_KEY.consumeClick()) {
                ClientPlayNetworking.send(new ShockwavePayload());
            }
            while (OPEN_SLOT_KEY.consumeClick()) {
                ClientPlayNetworking.send(new OpenAuraMenuPayload());
            }
            while (BARRIER_KEY.consumeClick()) {
                ClientPlayNetworking.send(new ToggleBarrierPayload());
            }

            boolean hasAura = AuraAttachments.get(client.player).tier().isPresent();
            boolean wantCharge = hasAura && client.screen == null && CHARGE_KEY.isDown();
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
        boolean charging = pData.charging();
        var rng = client.level.getRandom();

        if (isFirstPersonSelf) {
            if (!charging) return;
            AuraClientState.bumpShake(0.14f + chargeRatio * 0.28f);
            // Spawn wide low outward ring only so center first-person view stays completely clear
            int count = 2 + (int) (chargeRatio * 4);
            for (int i = 0; i < count; i++) {
                double angle = rng.nextDouble() * Math.PI * 2.0;
                double rad = 2.0 + rng.nextDouble() * (1.2 + chargeRatio * 2.2);
                client.level.addParticle(
                    new DustParticleOptions(tier.midColor, 0.55f + chargeRatio * 0.25f),
                    p.getX() + Math.cos(angle) * rad, p.getY() + 0.1, p.getZ() + Math.sin(angle) * rad,
                    Math.cos(angle) * 0.12, 0.04, Math.sin(angle) * 0.12
                );
            }
            return;
        }

        // Standard deeper Ki embers in 3rd-person or on other players
        if (rng.nextFloat() < 0.55f + tier.ordinal() * 0.18f + chargeRatio * 0.4f) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double rad = 0.35 + rng.nextDouble() * (0.48 + tier.ordinal() * 0.14 + chargeRatio * 0.65);
            int color = rng.nextFloat() < 0.5f
                ? tier.midColor
                : AuraTier.lerpColor(tier.outerColor, tier.deepColor, chargeRatio * 0.75f);
            client.level.addParticle(
                new DustParticleOptions(color, 0.95f + tier.ordinal() * 0.22f + chargeRatio * 0.65f),
                p.getX() + Math.cos(angle) * rad, p.getY() + rng.nextDouble() * 1.25, p.getZ() + Math.sin(angle) * rad,
                0.0, 0.12 + tier.ordinal() * 0.03 + chargeRatio * 0.12, 0.0
            );
        }

        // Booming flames & eerie smoke while charging [F] or at high charge
        if (charging || chargeRatio > 0.25f) {
            int bursts = (charging ? 3 : 1) + (int) (chargeRatio * (charging ? 5 : 2));
            for (int i = 0; i < bursts; i++) {
                double angle = rng.nextDouble() * Math.PI * 2.0;
                double rad = 0.5 + rng.nextDouble() * (1.2 + tier.ordinal() * 0.35 + chargeRatio * 2.0);
                double vx = Math.cos(angle) * (0.08 + chargeRatio * 0.2);
                double vz = Math.sin(angle) * (0.08 + chargeRatio * 0.2);
                client.level.addParticle(
                    tier == AuraTier.DIAMOND ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                    p.getX() + Math.cos(angle) * rad, p.getY() + 0.15 + rng.nextDouble() * 0.7, p.getZ() + Math.sin(angle) * rad,
                    vx, 0.12 + chargeRatio * 0.18, vz
                );
                if (charging && chargeRatio > 0.35f && i % 2 == 0) {
                    client.level.addParticle(
                        ParticleTypes.LARGE_SMOKE,
                        p.getX() + Math.cos(angle) * (rad * 0.8), p.getY() + 0.2, p.getZ() + Math.sin(angle) * (rad * 0.8),
                        vx * 0.6, 0.08 + chargeRatio * 0.1, vz * 0.6
                    );
                }
            }
        }

        // Superman jet wake while flying fast
        Vec3 vel = p.getDeltaMovement();
        if (p.getAbilities().flying && (vel.x * vel.x + vel.z * vel.z > 0.04 || p.isSprinting())) {
            client.level.addParticle(
                ParticleTypes.END_ROD,
                p.getX() + (rng.nextDouble() - 0.5) * 0.6, p.getY() + 0.6 + (rng.nextDouble() - 0.5) * 0.6, p.getZ() + (rng.nextDouble() - 0.5) * 0.6,
                -vel.x * 0.2, 0.02, -vel.z * 0.2
            );
        }
    }
}
