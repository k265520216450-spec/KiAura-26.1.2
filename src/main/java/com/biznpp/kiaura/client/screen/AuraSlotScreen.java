package com.biznpp.kiaura.client.screen;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.item.AuraItem;
import com.biznpp.kiaura.menu.AuraSlotMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class AuraSlotScreen extends AbstractContainerScreen<AuraSlotMenu> {
    private static final Identifier BG_TEX = KiAuraMod.id("textures/gui/aura_slot_bg.png");
    private static final Identifier SLOT_ICON = KiAuraMod.id("textures/gui/aura_slot_icon.png");

    public AuraSlotScreen(AuraSlotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 10;
        this.titleLabelY = 6;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, BG_TEX, this.leftPos, this.topPos, 0.0f, 0.0f, this.imageWidth, this.imageHeight, 176, 166);

        // Draw subtle empty-slot silhouette when no aura is equipped
        if (this.menu.getEquippedAuraStack().isEmpty()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, SLOT_ICON, this.leftPos + 27, this.topPos + 41, 0.0f, 0.0f, 16, 16, 16, 16);
        }

        // Live stats panel on the right side of the top box
        int sx = this.leftPos + 64;
        int sy = this.topPos + 25;
        ItemStack equipped = this.menu.getEquippedAuraStack();
        if (equipped.getItem() instanceof AuraItem auraItem) {
            AuraTier t = auraItem.getTier();
            int accent = 0xFF000000 | t.midColor;
            graphics.drawString(this.font, equipped.getHoverName(), sx, sy, accent, false);
            graphics.drawString(this.font, String.format("HP +%d | ATK +%d", (int) t.bonusHealth, (int) t.bonusAttackDamage), sx, sy + 12, 0xFFE2E8F5, false);
            graphics.drawString(this.font, String.format("SPD +%d%% | Fly %.2fx", (int) (t.bonusSpeedMultiplier * 100), t.flySpeed / 0.05f), sx, sy + 23, 0xFFB8C4DC, false);
            graphics.drawString(this.font, String.format("[G] %d DMG / %dm", (int) t.shockwaveDamage, (int) t.shockwaveRadius), sx, sy + 34, 0xFFFFD86B, false);
        } else {
            graphics.drawString(this.font, "Chua lap Aura", sx, sy + 10, 0xFF9AA5BE, false);
            graphics.drawString(this.font, "Keo Aura vao o trai", sx, sy + 23, 0xFF6D7891, false);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFEAF0FF, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
