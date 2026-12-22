package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraActionPayload;
import com.biznpp.kiaura.AuraColors;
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
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class KiAuraClient implements ClientModInitializer {
    private static KeyMapping keyOpenMenu;
    private static KeyMapping keyChargeKi;
    private static KeyMapping keyShockwave;
    private static KeyMapping keyLightSphere;

    private static boolean prevKi = false;
    private static boolean prevShock = false;
    private static boolean prevSphere = false;
    private static float clientShockCharge = 0.0f;
    private static float clientSphereCharge = 0.0f;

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

        // S2C receivers
        ClientPlayNetworking.registerGlobalReceiver(AuraSyncPayload.TYPE, (pkt, ctx) ->
                ctx.client().execute(() -> ClientAuraState.applySync(pkt)));
        ClientPlayNetworking.registerGlobalReceiver(ShockwaveVisualPayload.TYPE, (pkt, ctx) ->
                ctx.client().execute(() -> ClientAuraState.addShockwave(pkt)));
        ClientPlayNetworking.registerGlobalReceiver(ComboShockwavePayload.TYPE, (pkt, ctx) ->
                ctx.client().execute(() -> ClientAuraState.addComboBurst(pkt)));

        // HUD overlay (Fabric 26.1.2)
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, KiAuraMod.id("aura_hud"), AuraHudOverlay::render);

        // 3D world rendering (Fabric 26.1.2 - các bước sau sẽ chỉnh chữ ký hàm render của 2 class này cho khớp)
        LevelRenderEvents.COLLECT_SUBMITS.register(AuraRenderLayer::renderWorldAuras);
        LevelRenderEvents.COLLECT_SUBMITS.register(ShockwaveRenderer::render);

        // Tick polling
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ClientAuraState.tick();
            if (mc.player == null) return;

            while (keyOpenMenu.consumeClick()) {
                if (mc.screen instanceof AuraSlotScreen) {
                    mc.setScreen(null);
                } else if (mc.screen == null) {
                    mc.setScreen(new AuraSlotScreen());
                }
            }

            if (mc.screen != null) return;

            // [F] Van Ki hold/release
            boolean kiDown = keyChargeKi.isDown();
            if (kiDown != prevKi) {
                prevKi = kiDown;
                ClientPlayNetworking.send(new AuraActionPayload(
                        kiDown ? AuraActionPayload.ACTION_KI_START : AuraActionPayload.ACTION_KI_STOP,
                        -1, AuraColors.defaultColors()));
            }

            // [G] Shockwave hold/release
            boolean shockDown = keyShockwave.isDown();
            if (shockDown && !prevShock) {
                clientShockCharge = 0.0f;
                ClientPlayNetworking.send(new ShockwavePayload(false, 0.0f));
            } else if (shockDown) {
                clientShockCharge = Math.min(1.0f, clientShockCharge + 0.035f);
            } else if (prevShock) {
                ClientPlayNetworking.send(new ShockwavePayload(true, clientShockCharge));
                clientShockCharge = 0.0f;
            }
            prevShock = shockDown;

            // [I] Light Convergence Sphere hold/release
            boolean sphereDown = keyLightSphere.isDown();
            if (sphereDown && !prevSphere) {
                clientSphereCharge = 0.0f;
                ClientPlayNetworking.send(new LightSpherePayload(false, 0.0f));
            } else if (sphereDown) {
                clientSphereCharge = Math.min(1.0f, clientSphereCharge + 0.025f);
            } else if (prevSphere) {
                ClientPlayNetworking.send(new LightSpherePayload(true, clientSphereCharge));
                clientSphereCharge = 0.0f;
            }
            prevSphere = sphereDown;
        });
    }
}
