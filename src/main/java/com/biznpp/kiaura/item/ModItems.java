package com.biznpp.kiaura.item;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraTier;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    public static final Map<AuraTier, AuraItem> AURA_ITEMS = new EnumMap<>(AuraTier.class);

    public static final AuraItem DIRT_AURA = registerAura(AuraTier.DIRT);
    public static final AuraItem STONE_AURA = registerAura(AuraTier.STONE);
    public static final AuraItem COPPER_AURA = registerAura(AuraTier.COPPER);
    public static final AuraItem IRON_AURA = registerAura(AuraTier.IRON);
    public static final AuraItem GOLD_AURA = registerAura(AuraTier.GOLD);
    public static final AuraItem DIAMOND_AURA = registerAura(AuraTier.DIAMOND);
    public static final AuraItem EMERALD_AURA = registerAura(AuraTier.EMERALD);
    public static final AuraItem NETHERITE_AURA = registerAura(AuraTier.NETHERITE);

    public static final CreativeModeTab KIAURA_TAB = Registry.register(
        BuiltInRegistries.CREATIVE_MODE_TAB,
        KiAuraMod.id("tab"),
        FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.kiaura.tab"))
            .icon(() -> new ItemStack(NETHERITE_AURA))
            .displayItems((params, output) -> {
                output.accept(DIRT_AURA);
                output.accept(STONE_AURA);
                output.accept(COPPER_AURA);
                output.accept(IRON_AURA);
                output.accept(GOLD_AURA);
                output.accept(DIAMOND_AURA);
                output.accept(EMERALD_AURA);
                output.accept(NETHERITE_AURA);
            })
            .build()
    );

    private ModItems() {}

    private static AuraItem registerAura(AuraTier tier) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, KiAuraMod.id(tier.itemName));
        AuraItem item = new AuraItem(tier, new Item.Properties().setId(key));
        Registry.register(BuiltInRegistries.ITEM, key, item);
        AURA_ITEMS.put(tier, item);
        return item;
    }

    public static ItemStack stackForTier(AuraTier tier) {
        AuraItem item = AURA_ITEMS.get(tier);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    public static void register() {
        // Trigger static field initialization.
    }
}
