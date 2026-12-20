package com.biznpp.kiaura.client;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.client.render.AuraHudOverlay;
import com.biznpp.kiaura.client.render.AuraRenderLayer;
import com.biznpp.kiaura.client.render.ShockwaveRenderer;
import com.biznpp.kiaura.client.screen.AuraSlotScreen;
import com.biznpp.kiaura.menu.ModMenus;
import com.biznpp.kiaura.network.OpenAuraMenuPayload;
import com.biznpp.kiaura.network.ShockwavePayload;
import com.biznpp.kiaura.network.ShockwaveVisualPayload;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

public class KiAuraClient implements ClientModInitializer {
    public static KeyMapping SHOCKWAVE_KEY;
    public static KeyMapping OPEN_SLOT_KEY;

    @Override
    public void onInitializeClient() {
        MenuScreens.register(ModMenus.AURA_SLOT_MENU, AuraSlotScreen::new);

        KeyMapping.Category keyCategory = KeyMapping.Category.register(KiAuraMod.id("keys"));

        SHOCKWAVE_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.kiaura.shockwave",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            keyCategory
        ));

        OPEN_SLOT_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.kiaura.open_slot",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O,
            keyCategory
        ));

        ClientPlayNetworking.registerGlobalReceiver(ShockwaveVisualPayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                AuraTier tier = AuraTier.fromId(payload.tierId()).orElse(AuraTier.IRON);
                AuraClientState.addShockwave(payload.x(), payload.y(), payload.z(), tier, payload.maxRadius());
            })
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AuraClientState.tickShake();
            if (client.player == null) return;

            while (SHOCKWAVE_KEY.consumeClick()) {
                ClientPlayNetworking.send(new ShockwavePayload());
            }
            while (OPEN_SLOT_KEY.consumeClick()) {
                ClientPlayNetworking.send(new OpenAuraMenuPayload());
            }

            // Spawn smooth client-side rising ki sparks around nearby aura users
            if (client.level != null) {
                for (Player p : client.level.players()) {
                    AuraAttachments.get(p).tier().ifPresent(tier -> {
                        if (p == client.player && client.options.getCameraType().isFirstPerson()) return;
                        if (client.level.getRandom().nextFloat() < 0.35f + tier.ordinal() * 0.2f) {
                            double angle = client.level.getRandom().nextDouble() * Math.PI * 2.0;
                            double rad = 0.35 + client.level.getRandom().nextDouble() * (0.45 + tier.ordinal() * 0.12);
                            double px = p.getX() + Math.cos(angle) * rad;
                            double pz = p.getZ() + Math.sin(angle) * rad;
                            double py = p.getY() + client.level.getRandom().nextDouble() * 1.1;
                            client.level.addParticle(
                                new DustParticleOptions(tier.accentColor, 0.85f + tier.ordinal() * 0.2f),
                                px, py, pz,
                                0.0, 0.09 + tier.ordinal() * 0.03, 0.0
                            );
                        }
                    });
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
}
