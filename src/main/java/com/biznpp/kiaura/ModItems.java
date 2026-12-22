package com.biznpp.kiaura;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    private static final Map<AuraTier, AuraItem> BY_TIER = new EnumMap<>(AuraTier.class);

    public static AuraItem DIRT_AURA;
    public static AuraItem STONE_AURA;
    public static AuraItem COPPER_AURA;
    public static AuraItem IRON_AURA;
    public static AuraItem GOLD_AURA;
    public static AuraItem DIAMOND_AURA;
    public static AuraItem EMERALD_AURA;
    public static AuraItem NETHERITE_AURA;

    public static CreativeModeTab KIAURA_TAB;

    private ModItems() {}

    public static void registerAll() {
        DIRT_AURA = register(AuraTier.DIRT, Rarity.COMMON);
        STONE_AURA = register(AuraTier.STONE, Rarity.COMMON);
        COPPER_AURA = register(AuraTier.COPPER, Rarity.UNCOMMON);
        IRON_AURA = register(AuraTier.IRON, Rarity.UNCOMMON);
        GOLD_AURA = register(AuraTier.GOLD, Rarity.RARE);
        DIAMOND_AURA = register(AuraTier.DIAMOND, Rarity.RARE);
        EMERALD_AURA = register(AuraTier.EMERALD, Rarity.EPIC);
        NETHERITE_AURA = register(AuraTier.NETHERITE, Rarity.EPIC);

        Identifier tabId = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, "kiaura_tab");
        KIAURA_TAB = Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                tabId,
                FabricCreativeModeTab.builder()
                        .icon(() -> new ItemStack(DIAMOND_AURA))
                        .title(Component.translatable("itemGroup.kiaura.kiaura_tab"))
                        .displayItems((params, output) -> {
                            for (AuraTier tier : AuraTier.values()) {
                                output.accept(BY_TIER.get(tier));
                            }
                        })
                        .build()
        );
    }

    private static AuraItem register(AuraTier tier, Rarity rarity) {
        Identifier id = Identifier.fromNamespaceAndPath(KiAuraMod.MOD_ID, tier.id);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item.Properties props = new Item.Properties()
                .setId(key)
                .stacksTo(1)
                .rarity(rarity);
        if (tier == AuraTier.NETHERITE) {
            props.fireResistant();
        }
        AuraItem item = Registry.register(BuiltInRegistries.ITEM, key, new AuraItem(tier, props));
        BY_TIER.put(tier, item);
        return item;
    }

    public static AuraItem byTier(AuraTier tier) {
        return BY_TIER.get(tier);
    }
}
