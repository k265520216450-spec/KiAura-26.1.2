package com.biznpp.kiaura.network;

import com.biznpp.kiaura.menu.AuraSlotMenu;
import com.biznpp.kiaura.server.AuraServerHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;

public final class ModPackets {
    private ModPackets() {}

    public static void registerCommon() {
        PayloadTypeRegistry.serverboundPlay().register(ShockwavePayload.TYPE, ShockwavePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(OpenAuraMenuPayload.TYPE, OpenAuraMenuPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChargeStatePayload.TYPE, ChargeStatePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleBarrierPayload.TYPE, ToggleBarrierPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UpdateAuraColorPayload.TYPE, UpdateAuraColorPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(LightSpherePayload.TYPE, LightSpherePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShockwaveVisualPayload.TYPE, ShockwaveVisualPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ShockwavePayload.TYPE, (payload, context) ->
            context.server().execute(() -> AuraServerHandler.setShockwaveCharging(context.player(), payload.holding()))
        );

        ServerPlayNetworking.registerGlobalReceiver(OpenAuraMenuPayload.TYPE, (payload, context) ->
            context.server().execute(() -> context.player().openMenu(new SimpleMenuProvider(
                (containerId, playerInv, player) -> new AuraSlotMenu(containerId, playerInv),
                Component.translatable("container.kiaura.aura_slot")
            )))
        );

        ServerPlayNetworking.registerGlobalReceiver(ChargeStatePayload.TYPE, (payload, context) ->
            context.server().execute(() -> AuraServerHandler.setCharging(context.player(), payload.charging()))
        );

        ServerPlayNetworking.registerGlobalReceiver(ToggleBarrierPayload.TYPE, (payload, context) ->
            context.server().execute(() -> AuraServerHandler.toggleBarrier(context.player()))
        );

        ServerPlayNetworking.registerGlobalReceiver(UpdateAuraColorPayload.TYPE, (payload, context) ->
            context.server().execute(() -> AuraServerHandler.setColors(context.player(), payload.colors()))
        );

        ServerPlayNetworking.registerGlobalReceiver(LightSpherePayload.TYPE, (payload, context) ->
            context.server().execute(() -> AuraServerHandler.setLightSphereCharging(context.player(), payload.holding()))
        );
    }
}
