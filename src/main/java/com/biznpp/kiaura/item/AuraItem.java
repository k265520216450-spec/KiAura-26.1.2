package com.biznpp.kiaura.item;

import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraData;
import com.biznpp.kiaura.aura.AuraTier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
        super(properties.stacksTo(1).rarity(tier.rarity).fireResistant());
        this.tier = tier;
    }

    public AuraTier getTier() {
        return tier;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            AuraData current = AuraAttachments.get(serverPlayer);
            ItemStack previous = current.tier().map(ModItems::stackForTier).orElse(ItemStack.EMPTY);

            AuraAttachments.set(serverPlayer, current.withTier(this.tier));
            held.shrink(1);

            if (!previous.isEmpty()) {
                if (held.isEmpty()) {
                    serverPlayer.setItemInHand(hand, previous);
                } else if (!serverPlayer.getInventory().add(previous)) {
                    serverPlayer.drop(previous, false);
                }
            }

            level.playSound(
                null,
                serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS,
                0.85f,
                0.85f + this.tier.ordinal() * 0.18f
            );

            serverPlayer.displayClientMessage(
                Component.translatable("message.kiaura.equipped", this.getName(held)),
                true
            );
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return tier.ordinal() >= AuraTier.GOLD.ordinal();
    }

    @Override
    public void appendHoverText(
        ItemStack stack,
        TooltipContext context,
        TooltipDisplay display,
        Consumer<Component> tooltip,
        TooltipFlag flag
    ) {
        tooltip.accept(Component.translatable("tooltip.kiaura.equip_hint"));
        tooltip.accept(Component.translatable(
            "tooltip.kiaura.stats",
            (int) tier.bonusHealth,
            (int) tier.bonusAttackDamage,
            (int) Math.round(tier.bonusSpeedMultiplier * 100.0)
        ));
        tooltip.accept(Component.translatable(
            "tooltip.kiaura.flight",
            tier.flySpeed / 0.05f
        ));
        tooltip.accept(Component.translatable(
            "tooltip.kiaura.knockback",
            tier.knockbackRadius
        ));
        tooltip.accept(Component.translatable(
            "tooltip.kiaura.shockwave",
            (int) tier.shockwaveDamage,
            (int) tier.shockwaveRadius
        ));
    }
}
