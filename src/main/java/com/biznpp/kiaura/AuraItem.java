package com.biznpp.kiaura;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public class AuraItem extends Item {
    private final AuraTier tier;

    public AuraItem(AuraTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public AuraTier getTier() {
        return tier;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            AuraServerHandler.equipFromItem(sp, tier);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.tier", tier.displayNameVi)
                .withStyle(style -> style.withColor(tier.defaultColors.bodyRgb)));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.hp", fmt(tier.bonusHealth))
                .withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.atk", fmt(tier.bonusAttack))
                .withStyle(ChatFormatting.RED));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.speed", fmt(tier.bonusSpeed * 100.0))
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.fly", fmt(tier.bonusFlightSpeed))
                .withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.shockwave",
                        fmt(tier.shockwaveDamage), fmt(tier.shockwaveRadius))
                .withStyle(ChatFormatting.GOLD));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.light_sphere",
                        fmt(tier.lightSphereDamage), fmt(tier.lightSphereRadius))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.recipe_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltipAdder.accept(Component.translatable("tooltip.kiaura.equip_hint")
                .withStyle(ChatFormatting.GRAY));
    }

    private static String fmt(double v) {
        return (v == Math.floor(v)) ? String.valueOf((int) v) : String.format("%.1f", v);
    }
}
