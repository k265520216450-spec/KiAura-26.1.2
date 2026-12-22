package com.biznpp.kiaura;

import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.item.ModItems;
import com.biznpp.kiaura.menu.ModMenus;
import com.biznpp.kiaura.network.ModPackets;
import com.biznpp.kiaura.server.AuraServerHandler;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KiAuraMod implements ModInitializer {
    public static final String MOD_ID = "kiaura";
    public static final Logger LOGGER = LoggerFactory.getLogger("KiAura");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        AuraAttachments.register();
        ModItems.register();
        ModMenus.register();
        ModPackets.registerCommon();
        AuraServerHandler.register();
        LOGGER.info("Ki Aura da khoi dong cho Minecraft Java 26.1.2! (author: biznpp)");
    }
}
