package com.biznpp.kiaura.client.screen;

import com.biznpp.kiaura.KiAuraMod;
import com.biznpp.kiaura.aura.AuraAttachments;
import com.biznpp.kiaura.aura.AuraColors;
import com.biznpp.kiaura.aura.AuraTier;
import com.biznpp.kiaura.item.AuraItem;
import com.biznpp.kiaura.menu.AuraSlotMenu;
import com.biznpp.kiaura.network.UpdateAuraColorPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class AuraSlotScreen extends AbstractContainerScreen<AuraSlotMenu> {
    private static final Identifier BG_TEX = KiAuraMod.id("textures/gui/aura_slot_bg.png");
    private static final Identifier SLOT_ICON = KiAuraMod.id("textures/gui/aura_slot_icon.png");

    private static final int PANEL_W = 136;
    private static final int PANEL_H = 166;
    private static final int RGB_STEP = 15;
    private static final int PANEL_BG = 0xE610131C;
    private static final String[] LAYER_NAMES = {"Loi", "Than", "Vien", "Set"};

    private final Button[] presetButtons = new Button[AuraColors.PRESET_COUNT];
    private final Button[] layerButtons = new Button[4];

    private int selectedLayer = 0;
    private AuraColors pendingColors = null;
    private int panelX;
    private int panelY;

    public AuraSlotScreen(AuraSlotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
        this.titleLabelX = 10;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        this.pendingColors = null;
        this.panelX = this.leftPos + this.imageWidth + 6;
        if (this.panelX + PANEL_W > this.width - 2) {
            this.panelX = Math.max(2, this.width - PANEL_W - 2);
        }
        this.panelY = this.topPos;

        // 6 Preset buttons (2 columns x 3 rows)
        for (int i = 0; i < AuraColors.PRESET_COUNT; i++) {
            final int presetId = i;
            int col = i % 2;
            int row = i / 2;
            int bx = this.panelX + 6 + col * 64;
            int by = this.panelY + 34 + row * 16;
            presetButtons[i] = this.addRenderableWidget(
                Button.builder(Component.literal(AuraColors.presetName(presetId)), btn -> selectPreset(presetId))
                    .bounds(bx, by, 60, 14)
                    .build()
            );
        }

        // 4 Layer selector buttons
        for (int i = 0; i < 4; i++) {
            final int layer = i;
            int bx = this.panelX + 5 + i * 32;
            int by = this.panelY + 86;
            layerButtons[i] = this.addRenderableWidget(
                Button.builder(Component.literal(LAYER_NAMES[layer]), btn -> {
                    this.selectedLayer = layer;
                    refreshButtonStates();
                })
                    .bounds(bx, by, 30, 14)
                    .build()
            );
        }

        // RGB - / + buttons (3 rows, step +/-15)
        for (int c = 0; c < 3; c++) {
            final int channel = c;
            int ry = this.panelY + 118 + c * 15;
            this.addRenderableWidget(
                Button.builder(Component.literal("-"), btn -> nudgeChannel(channel, -RGB_STEP))
                    .bounds(this.panelX + 16, ry, 16, 13)
                    .build()
            );
            this.addRenderableWidget(
                Button.builder(Component.literal("+"), btn -> nudgeChannel(channel, RGB_STEP))
                    .bounds(this.panelX + 114, ry, 16, 13)
                    .build()
            );
        }

        refreshButtonStates();
    }

    private void selectPreset(int presetId) {
        applyColors(AuraColors.preset(presetId, activeTier()));
    }

    private void nudgeChannel(int channel, int delta) {
        AuraColors base = resolvedColors(rawColors());
        int rgb = base.layerColor(this.selectedLayer);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        if (channel == 0) r = clampChannel(r + delta);
        else if (channel == 1) g = clampChannel(g + delta);
        else b = clampChannel(b + delta);

        int nextRgb = (r << 16) | (g << 8) | b;
        applyColors(base.withLayer(this.selectedLayer, nextRgb));
    }

    private void applyColors(AuraColors next) {
        AuraColors sanitized = next.sanitized();
        this.pendingColors = sanitized;
        ClientPlayNetworking.send(new UpdateAuraColorPayload(sanitized));
        refreshButtonStates();
    }

    private void refreshButtonStates() {
        int activePreset = rawColors().presetId();
        for (int i = 0; i < presetButtons.length; i++) {
            if (presetButtons[i] != null) {
                presetButtons[i].active = (i != activePreset);
            }
        }
        for (int i = 0; i < layerButtons.length; i++) {
            if (layerButtons[i] != null) {
                layerButtons[i].active = (i != this.selectedLayer);
            }
        }
    }

    private AuraTier activeTier() {
        ItemStack equipped = this.menu.getEquippedAuraStack();
        if (equipped.getItem() instanceof AuraItem auraItem) {
            return auraItem.getTier();
        }
        if (this.minecraft != null && this.minecraft.player != null) {
            return AuraAttachments.get(this.minecraft.player).tier().orElse(null);
        }
        return null;
    }

    private AuraColors rawColors() {
        if (this.pendingColors != null) {
            return this.pendingColors;
        }
        if (this.minecraft != null && this.minecraft.player != null) {
            return AuraAttachments.get(this.minecraft.player).colors();
        }
        return AuraColors.DEFAULT;
    }

    private AuraColors resolvedColors(AuraColors raw) {
        return raw.resolve(activeTier());
    }

    private static int clampChannel(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static String formatDmg(float v) {
        if (Math.abs(v - Math.round(v)) < 0.05f) {
            return String.valueOf(Math.round(v));
        }
        return String.format("%.1f", v);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BG_TEX, this.leftPos, this.topPos, 0.0f, 0.0f, this.imageWidth, this.imageHeight, 176, 166);

        AuraColors raw = rawColors();
        AuraTier tier = activeTier();
        AuraColors resolved = raw.resolve(tier);

        if (this.menu.getEquippedAuraStack().isEmpty()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, SLOT_ICON, this.leftPos + 27, this.topPos + 41, 0.0f, 0.0f, 16, 16, 16, 16);
        }

        int sx = this.leftPos + 64;
        int sy = this.topPos + 25;
        ItemStack equipped = this.menu.getEquippedAuraStack();
        if (equipped.getItem() instanceof AuraItem auraItem) {
            AuraTier t = auraItem.getTier();
            int accent = 0xFF000000 | resolved.bodyColor();
            graphics.text(this.font, equipped.getHoverName(), sx, sy, accent, false);
            graphics.text(this.font, String.format("HP +%d | ATK +%s", (int) t.bonusHealth, formatDmg((float) t.bonusAttackDamage)), sx, sy + 12, 0xFFE2E8F5, false);
            graphics.text(this.font, String.format("SPD +%d%% | Fly %.2fx", (int) (t.bonusSpeedMultiplier * 100), t.flySpeed / 0.05f), sx, sy + 23, 0xFFB8C4DC, false);
            graphics.text(this.font, String.format("[G] %s-%s / %dm", formatDmg(t.shockwaveDamage), formatDmg(t.chargeBurstDamage), (int) t.shockwaveRadius), sx, sy + 34, 0xFFFFD86B, false);
        } else {
            graphics.text(this.font, "Chua lap Aura", sx, sy + 10, 0xFF9AA5BE, false);
            graphics.text(this.font, "Keo Aura vao o trai", sx, sy + 23, 0xFF6D7891, false);
        }

        drawColorPanel(graphics, raw, resolved);
    }

    private void drawColorPanel(GuiGraphicsExtractor graphics, AuraColors raw, AuraColors resolved) {
        int px = this.panelX;
        int py = this.panelY;

        // Fill only non-button areas so widgets are never covered regardless of draw order
        graphics.fill(px, py, px + PANEL_W, py + 34, PANEL_BG);
        graphics.fill(px, py, px + PANEL_W, py + 2, 0xFF000000 | resolved.bodyColor());

        // Preset grid margins and gaps (py + 34..80)
        graphics.fill(px, py + 34, px + 6, py + 80, PANEL_BG);
        graphics.fill(px + 66, py + 34, px + 70, py + 80, PANEL_BG);
        graphics.fill(px + 130, py + 34, px + PANEL_W, py + 80, PANEL_BG);
        graphics.fill(px + 6, py + 48, px + 130, py + 50, PANEL_BG);
        graphics.fill(px + 6, py + 64, px + 130, py + 66, PANEL_BG);

        // Layer row gap + side borders (py + 80..100)
        graphics.fill(px, py + 80, px + PANEL_W, py + 86, PANEL_BG);
        graphics.fill(px, py + 86, px + 5, py + 100, PANEL_BG);
        graphics.fill(px + 35, py + 86, px + 37, py + 100, PANEL_BG);
        graphics.fill(px + 67, py + 86, px + 69, py + 100, PANEL_BG);
        graphics.fill(px + 99, py + 86, px + 101, py + 100, PANEL_BG);
        graphics.fill(px + 131, py + 86, px + PANEL_W, py + 100, PANEL_BG);

        // Selected layer preview & hex strip (py + 100..118)
        graphics.fill(px, py + 100, px + PANEL_W, py + 118, PANEL_BG);

        // RGB row non-button areas (py + 118..163) & bottom strip (py + 163..166)
        for (int c = 0; c < 3; c++) {
            int ry = py + 118 + c * 15;
            graphics.fill(px, ry, px + 16, ry + 15, PANEL_BG);
            graphics.fill(px + 32, ry, px + 114, ry + 15, PANEL_BG);
            graphics.fill(px + 130, ry, px + PANEL_W, ry + 15, PANEL_BG);
            graphics.fill(px + 16, ry + 13, px + 32, ry + 15, PANEL_BG);
            graphics.fill(px + 114, ry + 13, px + 130, ry + 15, PANEL_BG);
        }
        graphics.fill(px, py + 163, px + PANEL_W, py + PANEL_H, PANEL_BG);
        graphics.fill(px, py + PANEL_H - 1, px + PANEL_W, py + PANEL_H, 0xFF000000 | resolved.edgeColor());

        // Header title & active preset name
        graphics.text(this.font, "Mau Aura", px + 6, py + 5, 0xFFEAF0FF, false);
        String presetLabel = AuraColors.presetName(raw.presetId());
        graphics.text(this.font, presetLabel, px + PANEL_W - 6 - this.font.width(presetLabel), py + 5,
            0xFF000000 | resolved.sparkColor(), false);
        graphics.text(this.font, "4 lop mau:", px + 6, py + 15, 0xFF9AA5BE, false);

        // 4-color preview bar
        for (int i = 0; i < 4; i++) {
            int x0 = px + 6 + i * 31;
            graphics.fill(x0, py + 25, x0 + 31, py + 31, 0xFF000000 | resolved.layerColor(i));
        }

        // Layer color underlines right below each layer button
        for (int i = 0; i < 4; i++) {
            int bx = px + 5 + i * 32;
            int color = 0xFF000000 | resolved.layerColor(i);
            if (i == this.selectedLayer) {
                graphics.fill(bx, py + 100, bx + 30, py + 103, color);
                graphics.fill(bx + 1, py + 103, bx + 29, py + 104, 0xFFFFFFFF);
            } else {
                graphics.fill(bx, py + 100, bx + 30, py + 102, color);
            }
        }

        // Selected layer swatch & hex readout
        int selRgb = resolved.layerColor(this.selectedLayer);
        graphics.fill(px + 6, py + 106, px + 28, py + 115, 0xFFFFFFFF);
        graphics.fill(px + 7, py + 107, px + 27, py + 114, 0xFF000000 | selRgb);
        String selLabel = LAYER_NAMES[this.selectedLayer] + " " + AuraColors.formatHex(selRgb);
        graphics.text(this.font, selLabel, px + 32, py + 107, 0xFFEAF0FF, false);

        // RGB bars & values
        int[] chVals = {(selRgb >> 16) & 0xFF, (selRgb >> 8) & 0xFF, selRgb & 0xFF};
        String[] chLabels = {"R", "G", "B"};
        int[] chLabelColors = {0xFFFF6666, 0xFF66FF88, 0xFF66AAFF};
        int[] chBarColors = {0xFFE63946, 0xFF38B000, 0xFF2B8AFF};

        for (int c = 0; c < 3; c++) {
            int ry = py + 118 + c * 15;
            graphics.text(this.font, chLabels[c], px + 6, ry + 3, chLabelColors[c], false);
            graphics.fill(px + 34, ry + 1, px + 112, ry + 12, 0xFF1E2230);
            int fillW = (int) Math.round((chVals[c] / 255.0) * 78.0);
            if (fillW > 0) {
                graphics.fill(px + 34, ry + 1, px + 34 + fillW, ry + 12, chBarColors[c]);
            }
            String valStr = String.valueOf(chVals[c]);
            graphics.text(this.font, valStr, px + 73 - this.font.width(valStr) / 2, ry + 2, 0xFFFFFFFF, false);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFEAF0FF, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
    }
}
