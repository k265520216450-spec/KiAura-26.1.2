package com.biznpp.kiaura;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class ModPackets {
    private ModPackets() {}

    public static void registerPayloadTypes() {
        // C2S
        PayloadTypeRegistry.serverboundPlay().register(AuraActionPayload.TYPE, AuraActionPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ShockwavePayload.TYPE, ShockwavePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(LightSpherePayload.TYPE, LightSpherePayload.CODEC);
        // S2C
        PayloadTypeRegistry.clientboundPlay().register(AuraSyncPayload.TYPE, AuraSyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShockwaveVisualPayload.TYPE, ShockwaveVisualPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ComboShockwavePayload.TYPE, ComboShockwavePayload.CODEC);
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
