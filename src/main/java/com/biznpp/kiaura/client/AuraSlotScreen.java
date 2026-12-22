package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraActionPayload;
import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraItem;
import com.biznpp.kiaura.AuraTier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * [O] Aura Slot & RGB Customization Menu:
 * - Equipped slot + quick-equip from inventory
 * - 6 color presets (including UI Xanh, Silver UI)
 * - 4 independent color layers (Core/Loi, Body/Than, Rim/Vien, Lightning/Set)
 * - Direct R/G/B controls + live #RRGGBB HEX preview
 */
public class AuraSlotScreen extends Screen {
    private static final String[] LAYER_KEYS = {
            "gui.kiaura.layer.core",
            "gui.kiaura.layer.body",
            "gui.kiaura.layer.rim",
            "gui.kiaura.layer.lightning"
    };

    private AuraColors workingColors = AuraColors.defaultColors();
    private int selectedLayer = AuraColors.LAYER_BODY;

    public AuraSlotScreen() {
        super(Component.translatable("gui.kiaura.title"));
    }

    @Override
    protected void init() {
        super.init();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            AuraData data = ClientAuraState.get(mc.player.getUUID());
            if (data != null) {
                workingColors = data.colors.copy();
            }
        }
        rebuildWidgets();
    }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        int left = this.width / 2 - 175;
        int top = this.height / 2 - 110;

        // Unequip button
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.unequip"), b -> {
            ClientPlayNetworking.send(new AuraActionPayload(AuraActionPayload.ACTION_UNEQUIP, -1, workingColors));
        }).bounds(left + 12, top + 58, 92, 18).build());

        // Quick-equip buttons for Auras in player inventory
        List<AuraTier> owned = collectOwnedTiers();
        int eqX = left + 12;
        int eqY = top + 98;
        for (int i = 0; i < owned.size() && i < 8; i++) {
            AuraTier tier = owned.get(i);
            int bx = eqX + (i % 2) * 68;
            int by = eqY + (i / 2) * 20;
            addRenderableWidget(Button.builder(Component.literal(tier.displayNameVi), b -> {
                workingColors.copyFrom(tier.defaultColors);
                ClientPlayNetworking.send(new AuraActionPayload(AuraActionPayload.ACTION_EQUIP, tier.ordinal(), workingColors));
            }).bounds(bx, by, 65, 18).build());
        }

        // Right column: 6 presets
        int rx = left + 165;
        for (int i = 0; i < AuraColors.PRESETS.length; i++) {
            final int idx = i;
            AuraColors.Preset p = AuraColors.PRESETS[i];
            int px = rx + (i % 3) * 58;
            int py = top + 34 + (i / 3) * 20;
            addRenderableWidget(Button.builder(Component.translatable(p.translationKey()), b -> {
                workingColors.applyPreset(idx);
                pushColors();
            }).bounds(px, py, 56, 18).build());
        }

        // 4 layer selector tabs
        for (int i = 0; i < 4; i++) {
            final int layer = i;
            addRenderableWidget(Button.builder(
                    Component.translatable(LAYER_KEYS[i]),
                    b -> { selectedLayer = layer; }
            ).bounds(rx + i * 44, top + 88, 42, 18).build());
        }

        // R / G / B controls (-16, -1, +1, +16)
        addChannelButtons(rx, top + 124, 0); // R
        addChannelButtons(rx, top + 144, 1); // G
        addChannelButtons(rx, top + 164, 2); // B

        // Apply / Reset / Close
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.apply"), b -> pushColors())
                .bounds(rx, top + 190, 62, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.reset"), b -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                AuraData d = ClientAuraState.get(mc.player.getUUID());
                if (d != null && d.equippedTier != null) {
                    workingColors.copyFrom(d.equippedTier.defaultColors);
                } else {
                    workingColors.applyPreset(0);
                }
                pushColors();
            }
        }).bounds(rx + 64, top + 190, 60, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.close"), b -> onClose())
                .bounds(rx + 126, top + 190, 48, 18).build());
    }

    private void addChannelButtons(int rx, int y, int channel) {
        int[] deltas = {-16, -1, 1, 16};
        String[] labels = {"-16", "-", "+", "+16"};
        int[] xs = {rx + 18, rx + 46, rx + 126, rx + 148};
        int[] ws = {26, 18, 18, 26};
        for (int i = 0; i < 4; i++) {
            final int d = deltas[i];
            addRenderableWidget(Button.builder(Component.literal(labels[i]), b -> adjustChannel(channel, d))
                    .bounds(xs[i], y, ws[i], 16).build());
        }
    }

    private void adjustChannel(int channel, int delta) {
        int rgb = workingColors.getLayer(selectedLayer);
        int r = AuraColors.red(rgb);
        int g = AuraColors.green(rgb);
        int b = AuraColors.blue(rgb);
        if (channel == 0) r += delta;
        if (channel == 1) g += delta;
        if (channel == 2) b += delta;
        workingColors.setLayer(selectedLayer, AuraColors.pack(r, g, b));
        pushColors();
    }

    private void pushColors() {
        ClientPlayNetworking.send(new AuraActionPayload(AuraActionPayload.ACTION_SET_COLORS, -1, workingColors.copy()));
    }

    private List<AuraTier> collectOwnedTiers() {
        List<AuraTier> list = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return list;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack st = mc.player.getInventory().getItem(i);
            if (st.getItem() instanceof AuraItem ai && !list.contains(ai.getTier())) {
                list.add(ai.getTier());
            }
        }
        return list;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = this.width / 2 - 175;
        int top = this.height / 2 - 110;
        int panelW = 350;
        int panelH = 220;

        // Clean dark UI panel with live rim border
        g.fill(left, top, left + panelW, top + panelH, 0xE60B111E);
        int border = AuraColors.argb(workingColors.rimRgb, 235);
        g.fill(left, top, left + panelW, top + 2, border);
        g.fill(left, top + panelH - 2, left + panelW, top + panelH, border);
        g.fill(left, top, left + 2, top + panelH, border);
        g.fill(left + panelW - 2, top, left + panelW, top + panelH, border);

        // Title
        g.drawCenteredString(this.font, this.title, this.width / 2, top + 8, AuraColors.argb(workingColors.coreRgb, 255));

        // Left column: Equipped info & stats
        Minecraft mc = Minecraft.getInstance();
        AuraData data = mc.player != null ? ClientAuraState.get(mc.player.getUUID()) : null;
        g.drawString(this.font, Component.translatable("gui.kiaura.equipped"), left + 12, top + 24, 0xFFCBD5E1, false);
        if (data != null && data.equippedTier != null) {
            AuraTier t = data.equippedTier;
            g.renderItem(new ItemStack(t.getAuraItem()), left + 12, top + 36);
            g.drawString(this.font, t.displayNameVi, left + 32, top + 37, AuraColors.argb(workingColors.bodyRgb, 255), true);
            g.drawString(this.font, String.format("HP+%.0f ATK+%.1f SPD+%.0f%%", t.bonusHealth, t.bonusAttack, t.bonusSpeed * 100),
                    left + 12, top + 80, 0xFF94E2D5, false);
        } else {
            g.drawString(this.font, Component.translatable("gui.kiaura.none"), left + 12, top + 38, 0xFF94A3B8, false);
        }

        // Swatch preview of all 4 layers (Core -> Body -> Rim -> Lightning)
        int swX = left + 114;
        int swY = top + 32;
        g.fill(swX - 2, swY - 2, swX + 38, swY + 38, AuraColors.argb(workingColors.rimRgb, 255));
        g.fill(swX + 2, swY + 2, swX + 34, swY + 34, AuraColors.argb(workingColors.bodyRgb, 255));
        g.fill(swX + 8, swY + 8, swX + 28, swY + 28, AuraColors.argb(workingColors.coreRgb, 255));
        g.fill(swX + 14, swY + 2, swX + 18, swY + 34, AuraColors.argb(workingColors.lightningRgb, 210));

        // Right labels + HEX readout
        int rx = left + 165;
        g.drawString(this.font, Component.translatable("gui.kiaura.presets"), rx, top + 24, 0xFFCBD5E1, false);
        g.drawString(this.font, Component.translatable("gui.kiaura.layers"), rx, top + 77, 0xFFCBD5E1, false);

        int selRgb = workingColors.getLayer(selectedLayer);
        String hex = AuraColors.toHex(selRgb);
        g.drawString(this.font, Component.translatable(LAYER_KEYS[selectedLayer]).getString() + ": " + hex,
                rx, top + 110, AuraColors.argb(selRgb, 255), true);
        g.fill(rx + 122, top + 108, rx + 172, top + 118, AuraColors.argb(selRgb, 255));

        drawChannelValue(g, rx, top + 124, "R", AuraColors.red(selRgb), 0xFFFF5555);
        drawChannelValue(g, rx, top + 144, "G", AuraColors.green(selRgb), 0xFF55FF55);
        drawChannelValue(g, rx, top + 164, "B", AuraColors.blue(selRgb), 0xFF5599FF);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawChannelValue(GuiGraphics g, int rx, int y, String label, int value, int barCol) {
        g.drawString(this.font, label, rx + 4, y + 4, barCol, true);
        int bx = rx + 66;
        int bw = 58;
        g.fill(bx, y + 2, bx + bw, y + 14, 0xAA1E293B);
        int fw = (int) (bw * (value / 255.0f));
        g.fill(bx, y + 2, bx + fw, y + 14, barCol);
        g.drawCenteredString(this.font, String.valueOf(value), bx + bw / 2, y + 4, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
