package com.biznpp.kiaura;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KiAuraMod implements ModInitializer {
    public static final String MOD_ID = "kiaura";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModItems.registerAll();
        ModPackets.registerPayloadTypes();
        ModPackets.registerServerReceivers();

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                AuraServerHandler.tickPlayer(player);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.getPlayer();
            AuraServerHandler.applyAttributes(sp, AuraServerHandler.getData(sp));
            AuraServerHandler.syncToTracking(sp);
        });

        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            AuraData oldData = AuraServerHandler.getData(oldPlayer);
            AuraData newData = AuraServerHandler.getData(newPlayer);
            newData.copyFrom(oldData);
            AuraServerHandler.applyAttributes(newPlayer, newData);
        });

        LOGGER.info("KiAura V5 initialized for Minecraft 26.1.2 (8 Aura tiers, 91-item inverted-T recipes).");
    }
}
