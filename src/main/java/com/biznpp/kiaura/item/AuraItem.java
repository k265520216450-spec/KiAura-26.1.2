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
                0.85f + this.tier.rank() * 0.18f
            );

            serverPlayer.sendOverlayMessage(
                Component.translatable("message.kiaura.equipped", this.getName(held))
            );
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return tier.rank() >= AuraTier.GOLD.rank();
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
        tooltip.accept(Component.literal(String.format(
            "§aMáu +%d §7| §eGiáp +%d §7| §cCông +%.1f (tay không %.1f)",
            (int) tier.bonusHealth,
            (int) tier.bonusArmor,
            tier.bonusAttackDamage,
            1.0 + tier.bonusAttackDamage
        )));
        String passiveLine = "§dHồi máu " + (tier.regenAmplifier + 1);
        if (tier.hasteAmplifier >= 0) {
            passiveLine += " §7| §bĐào nhanh " + (tier.hasteAmplifier + 1)
                + " • Đề kháng " + (tier.resistanceAmplifier + 1)
                + " • Chạy nhanh " + (tier.speedAmplifier + 1);
        }
        tooltip.accept(Component.literal(passiveLine));
        tooltip.accept(Component.literal(String.format(
            "§6[F] Mana %d (100%% mở Bay & Kỹ năng) §7• §bBay x%.2f",
            tier.maxChargeTicks, tier.flySpeed / 0.05f
        )));
        tooltip.accept(Component.literal(String.format(
            "§e[G] Xung: %d DMG • %dm §7| §c[I] Nổ Max: %dm (%ds)",
            (int) tier.shockwaveDamage,
            (int) tier.shockwaveRadius,
            (int) tier.maxLightSphereRadius,
            tier.lightSphereMaxSeconds
        )));
        tooltip.accept(Component.translatable("tooltip.kiaura.knockback", tier.barrierRadius));
    }
}
