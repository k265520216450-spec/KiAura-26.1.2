package com.biznpp.kiaura;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class ModPackets {
    private ModPackets() {}

    public static void registerPayloadTypes() {
        // C2S
        PayloadTypeRegistry.playC2S().register(AuraActionPayload.TYPE, AuraActionPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ShockwavePayload.TYPE, ShockwavePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(LightSpherePayload.TYPE, LightSpherePayload.CODEC);
        // S2C
        PayloadTypeRegistry.playS2C().register(AuraSyncPayload.TYPE, AuraSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ShockwaveVisualPayload.TYPE, ShockwaveVisualPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ComboShockwavePayload.TYPE, ComboShockwavePayload.CODEC);
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(AuraActionPayload.TYPE, (payload, context) ->
                context.server().execute(() -> AuraServerHandler.handleAction(context.player(), payload)));

        ServerPlayNetworking.registerGlobalReceiver(ShockwavePayload.TYPE, (payload, context) ->
                context.server().execute(() -> AuraServerHandler.handleShockwave(context.player(), payload)));

        ServerPlayNetworking.registerGlobalReceiver(LightSpherePayload.TYPE, (payload, context) ->
                context.server().execute(() -> AuraServerHandler.handleLightSphere(context.player(), payload)));
    }
}
