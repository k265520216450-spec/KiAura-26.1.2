package com.biznpp.kiaura.menu;

import com.biznpp.kiaura.KiAuraMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
    public static final MenuType<AuraSlotMenu> AURA_SLOT_MENU = Registry.register(
        BuiltInRegistries.MENU,
        KiAuraMod.id("aura_slot"),
        new MenuType<>(AuraSlotMenu::new, FeatureFlags.VANILLA_SET)
    );

    private ModMenus() {}

    public static void register() {
        // Trigger static registration.
    }
}
