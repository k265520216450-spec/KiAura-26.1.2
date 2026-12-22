package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraActionPayload;
import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraSyncPayload;
import com.biznpp.kiaura.ComboShockwavePayload;
import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.LightSpherePayload;
import com.biznpp.kiaura.ShockwavePayload;
import com.biznpp.kiaura.ShockwaveVisualPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class KiAuraClient implements ClientModInitializer {
    private static KeyMapping keyOpenMenu;
    private static KeyMapping keyChargeKi;
    private static KeyMapping keyShockwave;
    private static KeyMapping keyLightSphere;
    private static KeyMapping keyToggleBarrier;

    private static boolean prevKi = false;
    private static boolean prevShock = false;
    private static boolean prevSphere = false;
    private static float clientShockCharge = 0.0f;
    private static float clientSphereCharge = 0.0f;
    private static float clientSphereHoldTicks = 0.0f;
    private static float lastReleasedOrbRadius = 0.0f;
    private static int cameraFollowTicks = 0;
    private static CameraType savedCameraType = null;
    private static boolean wasInWorld = false;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category keyCategory = KeyMapping.Category.register(KiAuraMod.id("keys"));

        keyOpenMenu = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.kiaura.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, keyCategory));
        keyChargeKi = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.kiaura.charge_ki", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, keyCategory));
        keyShockwave = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.kiaura.shockwave", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, keyCategory));
        keyLightSphere = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.kiaura.light_sphere", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, keyCategory));
        keyToggleBarrier = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.kiaura.toggle_barrier", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, keyCategory));

        // S2C receivers
        ClientPlayNetworking.registerGlobalReceiver(AuraSyncPayload.TYPE, (pkt, ctx) ->
                ctx.client().execute(() -> ClientAuraState.applySync(pkt)));
        ClientPlayNetworking.registerGlobalReceiver(ShockwaveVisualPayload.TYPE, (pkt, ctx) ->
                ctx.client().execute(() -> ClientAuraState.addShockwave(pkt)));
        ClientPlayNetworking.registerGlobalReceiver(ComboShockwavePayload.TYPE, (pkt, ctx) ->
                ctx.client().execute(() -> ClientAuraState.addComboBurst(pkt)));

        // HUD overlay
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, KiAuraMod.id("aura_hud"), AuraHudOverlay::render);

        // 3D world rendering
        LevelRenderEvents.COLLECT_SUBMITS.register(AuraRenderLayer::renderWorldAuras);
        LevelRenderEvents.COLLECT_SUBMITS.register(ShockwaveRenderer::render);

        // Tick polling
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) {
                if (wasInWorld) {
                    ClientAuraState.clear();
                    resetHeldState();
                    wasInWorld = false;
                }
                return;
            }
            wasInWorld = true;
            ClientAuraState.tick();

            AuraData local = ClientAuraState.get(mc.player.getUUID());
            boolean hasAura = local != null && local.equippedTier != null;

            // Cập nhật camera zoom lùi khi tụ [I] hoặc theo dõi quả cầu vừa ném
            if (prevSphere && hasAura) {
                float orbR = local.equippedTier.computeLightSphereOrbRadius(
                        Math.max(clientSphereHoldTicks, local.lightSphereHoldTicks));
                ClientAuraState.updateLightSphereCamera(true, orbR);
            } else if (cameraFollowTicks > 0) {
                cameraFollowTicks--;
                ClientAuraState.updateLightSphereCamera(true, Math.min(8.5f, lastReleasedOrbRadius * 0.75f));
                if (cameraFollowTicks == 0 && savedCameraType != null) {
                    mc.options.setCameraType(savedCameraType);
                    savedCameraType = null;
                }
            } else {
                ClientAuraState.updateLightSphereCamera(false, 0.0f);
                if (savedCameraType != null) {
                    mc.options.setCameraType(savedCameraType);
                    savedCameraType = null;
                }
            }

            while (keyOpenMenu.consumeClick()) {
                if (mc.screen instanceof AuraSlotScreen) {
                    mc.setScreen(null);
                } else if (mc.screen == null) {
                    mc.setScreen(new AuraSlotScreen());
                }
            }

            if (mc.screen != null) {
                releaseAllIfHeld(mc);
                return;
            }

            // [B] Bật/tắt rào chắn (từ bậc Sắt trở lên)
            while (keyToggleBarrier.consumeClick()) {
                ClientPlayNetworking.send(new AuraActionPayload(
                        AuraActionPayload.ACTION_TOGGLE_BARRIER, -1, AuraColors.defaultColors()));
            }

            // [F] Vận Ki giữ/thả
            boolean kiDown = keyChargeKi.isDown();
            if (kiDown != prevKi) {
                prevKi = kiDown;
                ClientPlayNetworking.send(new AuraActionPayload(
                        kiDown ? AuraActionPayload.ACTION_KI_START : AuraActionPayload.ACTION_KI_STOP,
                        -1, AuraColors.defaultColors()));
            }

            // [G] Sóng xung kích giữ/thả
            boolean shockDown = keyShockwave.isDown();
            if (shockDown && !prevShock) {
                clientShockCharge = 0.0f;
                ClientPlayNetworking.send(new ShockwavePayload(false, 0.0f));
            } else if (shockDown) {
                clientShockCharge = Math.min(1.0f, clientShockCharge + 1.0f / 60.0f);
            } else if (prevShock) {
                ClientPlayNetworking.send(new ShockwavePayload(true, clientShockCharge));
                clientShockCharge = 0.0f;
            }
            prevShock = shockDown;

            // [I] Quả cầu Mặt Trời mini: tự sang góc nhìn thứ 3 & phóng quả cầu bay khi thả
            boolean sphereDown = keyLightSphere.isDown();
            if (sphereDown && !prevSphere) {
                clientSphereCharge = 0.0f;
                clientSphereHoldTicks = 0.0f;
                if (hasAura && local.lightSphereCooldown <= 0) {
                    cameraFollowTicks = 0;
                    if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                        savedCameraType = CameraType.FIRST_PERSON;
                        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    }
                    local.chargingLightSphere = true;
                    local.lightSphereHoldTicks = 0;
                }
                ClientPlayNetworking.send(new LightSpherePayload(false, 0.0f));
            } else if (sphereDown) {
                clientSphereHoldTicks++;
                clientSphereCharge = Math.min(1.0f, clientSphereCharge + 1.0f / 360.0f);
            } else if (prevSphere) {
                if (hasAura && local.lightSphereCooldown <= 0) {
                    float held = Math.max(clientSphereHoldTicks, local.lightSphereHoldTicks);
                    lastReleasedOrbRadius = local.equippedTier.computeLightSphereOrbRadius(held);
                    ClientAuraState.launchLocalSphere(mc.player, local.equippedTier, held);
                    cameraFollowTicks = 28; // Giữ góc nhìn ~1,4s để nhìn rõ đường bay quả cầu
                }
                ClientPlayNetworking.send(new LightSpherePayload(true, clientSphereCharge));
                clientSphereCharge = 0.0f;
                clientSphereHoldTicks = 0.0f;
            }
            prevSphere = sphereDown;
        });
    }

    private static void releaseAllIfHeld(net.minecraft.client.Minecraft mc) {
        if (prevKi) {
            prevKi = false;
            ClientPlayNetworking.send(new AuraActionPayload(
                    AuraActionPayload.ACTION_KI_STOP, -1, AuraColors.defaultColors()));
        }
        if (prevShock) {
            prevShock = false;
            ClientPlayNetworking.send(new ShockwavePayload(true, clientShockCharge));
            clientShockCharge = 0.0f;
        }
        if (prevSphere) {
            prevSphere = false;
            AuraData local = mc.player != null ? ClientAuraState.get(mc.player.getUUID()) : null;
            if (local != null && local.equippedTier != null && local.lightSphereCooldown <= 0) {
                float held = Math.max(clientSphereHoldTicks, local.lightSphereHoldTicks);
                ClientAuraState.launchLocalSphere(mc.player, local.equippedTier, held);
            }
            ClientPlayNetworking.send(new LightSpherePayload(true, clientSphereCharge));
            clientSphereCharge = 0.0f;
            clientSphereHoldTicks = 0.0f;
        }
    }

    private static void resetHeldState() {
        prevKi = false;
        prevShock = false;
        prevSphere = false;
        clientShockCharge = 0.0f;
        clientSphereCharge = 0.0f;
        clientSphereHoldTicks = 0.0f;
        lastReleasedOrbRadius = 0.0f;
        cameraFollowTicks = 0;
        savedCameraType = null;
    }
}
