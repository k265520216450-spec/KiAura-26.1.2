package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraActionPayload;
import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
import com.biznpp.kiaura.AuraItem;
import com.biznpp.kiaura.AuraTier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu [O] quản lý khe Hào Quang, thông số & nội tại kế thừa,
 * nút bật/tắt rào chắn [B] và tùy chỉnh 4 lớp màu RGB.
 */
public class AuraSlotScreen extends Screen {
    private static final int PANEL_W = 396;
    private static final int PANEL_H = 248;

    private static final String[] LAYER_KEYS = {
            "gui.kiaura.layer.core",
            "gui.kiaura.layer.body",
            "gui.kiaura.layer.rim",
            "gui.kiaura.layer.lightning"
    };

    private AuraColors workingColors = AuraColors.defaultColors();
    private int selectedLayer = AuraColors.LAYER_BODY;

    private Button barrierButton;
    private String lastBarrierLabel = "";
    private boolean lastBarrierActive = false;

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
        int left = this.width / 2 - PANEL_W / 2;
        int top = this.height / 2 - PANEL_H / 2;

        // Nút tháo Hào Quang + nút bật/tắt rào chắn [B]
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.unequip"), b ->
                ClientPlayNetworking.send(new AuraActionPayload(
                        AuraActionPayload.ACTION_UNEQUIP, -1, workingColors.copy())))
                .bounds(left + 10, top + 60, 62, 16).build());

        lastBarrierLabel = "";
        lastBarrierActive = false;
        barrierButton = addRenderableWidget(Button.builder(Component.literal("Rào [B]"), b ->
                ClientPlayNetworking.send(new AuraActionPayload(
                        AuraActionPayload.ACTION_TOGGLE_BARRIER, -1, workingColors.copy())))
                .bounds(left + 75, top + 60, 111, 16).build());
        syncBarrierButton(getLocalAuraData());

        // Chọn nhanh các Hào Quang đang có trong túi đồ (2 cột x 4 hàng)
        List<AuraTier> owned = collectOwnedTiers();
        int eqX = left + 10;
        int eqY = top + 168;
        for (int i = 0; i < owned.size() && i < 8; i++) {
            AuraTier tier = owned.get(i);
            int bx = eqX + (i % 2) * 90;
            int by = eqY + (i / 2) * 18;
            addRenderableWidget(Button.builder(Component.literal(tier.displayNameVi), b -> {
                workingColors.copyFrom(tier.defaultColors);
                ClientPlayNetworking.send(new AuraActionPayload(
                        AuraActionPayload.ACTION_EQUIP, tier.ordinal(), workingColors.copy()));
            }).bounds(bx, by, 86, 16).build());
        }

        // Cột phải: 6 bộ màu có sẵn (3 cột x 2 hàng)
        int rx = left + 200;
        for (int i = 0; i < AuraColors.PRESETS.length; i++) {
            final int idx = i;
            AuraColors.Preset p = AuraColors.PRESETS[i];
            int px = rx + (i % 3) * 63;
            int py = top + 36 + (i / 3) * 20;
            addRenderableWidget(Button.builder(Component.translatable(p.translationKey()), b -> {
                workingColors.applyPreset(idx);
                pushColors();
            }).bounds(px, py, 60, 18).build());
        }

        // 4 tab chọn lớp màu
        for (int i = 0; i < 4; i++) {
            final int layer = i;
            addRenderableWidget(Button.builder(
                    Component.translatable(LAYER_KEYS[i]),
                    b -> selectedLayer = layer)
                    .bounds(rx + i * 47, top + 94, 45, 18).build());
        }

        // Nút chỉnh kênh R / G / B (-16, -, +, +16)
        addChannelButtons(rx, top + 138, 0);
        addChannelButtons(rx, top + 160, 1);
        addChannelButtons(rx, top + 182, 2);

        // Nút Áp dụng / Mặc định / Đóng
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.apply"), b -> pushColors())
                .bounds(rx, top + 212, 66, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.reset"), b -> {
            AuraData d = getLocalAuraData();
            if (d != null && d.equippedTier != null) {
                workingColors.copyFrom(d.equippedTier.defaultColors);
            } else {
                workingColors.applyPreset(0);
            }
            pushColors();
        }).bounds(rx + 69, top + 212, 62, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.kiaura.close"), b -> onClose())
                .bounds(rx + 134, top + 212, 52, 20).build());
    }

    private void addChannelButtons(int rx, int y, int channel) {
        int[] deltas = {-16, -1, 1, 16};
        String[] labels = {"-16", "-", "+", "+16"};
        int[] xs = {rx + 14, rx + 42, rx + 140, rx + 160};
        int[] ws = {26, 18, 18, 26};
        for (int i = 0; i < 4; i++) {
            final int d = deltas[i];
            addRenderableWidget(Button.builder(Component.literal(labels[i]), b -> adjustChannel(channel, d))
                    .bounds(xs[i], y, ws[i], 18).build());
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
        ClientPlayNetworking.send(new AuraActionPayload(
                AuraActionPayload.ACTION_SET_COLORS, -1, workingColors.copy()));
    }

    private AuraData getLocalAuraData() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null ? ClientAuraState.get(mc.player.getUUID()) : null;
    }

    private void syncBarrierButton(AuraData data) {
        if (barrierButton == null) return;
        String label;
        boolean active;
        if (data == null || data.equippedTier == null) {
            label = "Rào [B]: Trống";
            active = false;
        } else if (!data.equippedTier.hasInherited(AuraTier.IRON)) {
            label = "Rào [B]: Bậc Sắt+";
            active = false;
        } else {
            label = data.barrierEnabled ? "Rào [B]: BẬT" : "Rào [B]: TẮT";
            active = true;
        }
        if (!label.equals(lastBarrierLabel)) {
            barrierButton.setMessage(Component.literal(label));
            lastBarrierLabel = label;
        }
        if (active != lastBarrierActive) {
            barrierButton.active = active;
            lastBarrierActive = active;
        }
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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int left = this.width / 2 - PANEL_W / 2;
        int top = this.height / 2 - PANEL_H / 2;
        int rx = left + 200;

        AuraData data = getLocalAuraData();
        syncBarrierButton(data);

        // Khung nền tối trong mờ + viền theo màu rimRgb
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xE60B111E);
        int border = AuraColors.argb(workingColors.rimRgb, 235);
        g.fill(left, top, left + PANEL_W, top + 2, border);
        g.fill(left, top + PANEL_H - 2, left + PANEL_W, top + PANEL_H, border);
        g.fill(left, top, left + 2, top + PANEL_H, border);
        g.fill(left + PANEL_W - 2, top, left + PANEL_W, top + PANEL_H, border);

        // Đường chia tiêu đề & 2 cột
        g.fill(left + 6, top + 19, left + PANEL_W - 6, top + 20, 0x55475569);
        g.fill(left + 192, top + 22, left + 193, top + PANEL_H - 8, 0x55475569);

        // Tiêu đề
        g.centeredText(this.font, this.title, this.width / 2, top + 7,
                AuraColors.argb(workingColors.coreRgb, 255));

        // Cột trái: Thông tin Hào Quang đang trang bị
        g.text(this.font, Component.translatable("gui.kiaura.equipped"), left + 10, top + 24, 0xFFCBD5E1, false);
        if (data != null && data.equippedTier != null) {
            AuraTier t = data.equippedTier;
            g.item(new ItemStack(t.getAuraItem()), left + 10, top + 36);
            g.text(this.font, t.displayNameVi, left + 30, top + 36,
                    AuraColors.argb(workingColors.bodyRgb, 255), true);
            g.text(this.font, "Bậc " + (t.ordinal() + 1) + "/8", left + 30, top + 46, 0xFFD0DCEB, false);
        } else {
            g.text(this.font, Component.translatable("gui.kiaura.none"), left + 10, top + 40, 0xFF94A3B8, false);
        }

        // Ô xem trước 4 lớp màu (Viền -> Thân -> Lõi -> Sét)
        int swX = left + 150;
        int swY = top + 26;
        g.fill(swX - 2, swY - 2, swX + 30, swY + 30, AuraColors.argb(workingColors.rimRgb, 255));
        g.fill(swX + 2, swY + 2, swX + 26, swY + 26, AuraColors.argb(workingColors.bodyRgb, 255));
        g.fill(swX + 7, swY + 7, swX + 21, swY + 21, AuraColors.argb(workingColors.coreRgb, 255));
        g.fill(swX + 12, swY + 2, swX + 16, swY + 26, AuraColors.argb(workingColors.lightningRgb, 215));

        // Hộp chỉ số chi tiết & nội tại kế thừa
        int bx = left + 10;
        int by = top + 80;
        g.fill(bx, by, bx + 176, by + 73, 0x80101828);
        if (data != null && data.equippedTier != null) {
            AuraTier t = data.equippedTier;
            g.text(this.font, String.format("HP+%.0f ATK+%.1f SPD+%.0f%%",
                    t.bonusHealth, t.bonusAttack, t.bonusSpeed * 100.0), bx + 4, by + 3, 0xFF94E2D5, false);

            String kbText = t.hasInherited(AuraTier.STONE)
                    ? String.format("Bay +%.3f | Kháng lùi %.0f%%", t.bonusFlightSpeed, t.knockbackResistance * 100.0)
                    : String.format("Bay +%.3f | Đẩy lùi: thường", t.bonusFlightSpeed);
            g.text(this.font, kbText, bx + 4, by + 13, 0xFFC7D7EA, false);

            g.text(this.font, String.format("[G] ST %.0f | BK %.0f→%.0fm",
                    t.shockwaveDamage, t.shockwaveRadius, t.shockwaveMaxRadius), bx + 4, by + 23, 0xFFB8E1FF, false);
            g.text(this.font, String.format("[I] ST %.0f→%.0f | BK %.0f→%.0fm",
                    t.lightSphereDamage, t.lightSphereMaxDamage,
                    t.lightSphereRadius, t.lightSphereMaxRadius), bx + 4, by + 33, 0xFFFFD080, false);

            g.text(this.font, "Mới: " + t.getNewPassiveVi(), bx + 4, by + 43,
                    AuraColors.argb(workingColors.coreRgb, 255), false);

            String[] passiveLines = passiveSummaryLines(t);
            g.text(this.font, passiveLines[0], bx + 4, by + 53, 0xFFE2E8F0, false);
            if (!passiveLines[1].isEmpty()) {
                g.text(this.font, passiveLines[1], bx + 4, by + 63, 0xFFA5F3FC, false);
            }
        } else {
            g.text(this.font, "Chưa trang bị Hào Quang.", bx + 6, by + 8, 0xFFCBD5E1, false);
            g.text(this.font, "Chuột phải vật phẩm hoặc", bx + 6, by + 21, 0xFF94A3B8, false);
            g.text(this.font, "bấm chọn nhanh bên dưới.", bx + 6, by + 31, 0xFF94A3B8, false);
            g.text(this.font, "[F] Ki  [G] Xung  [I] Mặt Trời", bx + 6, by + 47, 0xFFB8E1FF, false);
            g.text(this.font, "[B] Bật/tắt rào chắn (Sắt+)", bx + 6, by + 58, 0xFFFFD080, false);
        }

        // Nhãn danh sách chọn nhanh
        g.text(this.font, "Chọn nhanh trong túi:", left + 10, top + 157, 0xFFCBD5E1, false);
        if (collectOwnedTiers().isEmpty()) {
            g.text(this.font, "Không có Hào Quang trong túi", left + 14, top + 174, 0xFF64748B, false);
        }

        // Cột phải: Tiêu đề & HEX + thanh R/G/B
        g.text(this.font, Component.translatable("gui.kiaura.presets"), rx, top + 24, 0xFFCBD5E1, false);
        g.text(this.font, Component.translatable("gui.kiaura.layers"), rx, top + 82, 0xFFCBD5E1, false);

        int selRgb = workingColors.getLayer(selectedLayer);
        String hex = AuraColors.toHex(selRgb);
        g.text(this.font, Component.translatable(LAYER_KEYS[selectedLayer]).getString() + ": " + hex,
                rx, top + 121, AuraColors.argb(selRgb, 255), true);
        g.fill(rx + 125, top + 118, rx + 187, top + 131, 0xFFFFFFFF);
        g.fill(rx + 126, top + 119, rx + 186, top + 130, AuraColors.argb(selRgb, 255));

        drawChannelValue(g, rx, top + 138, "R", AuraColors.red(selRgb), 0xFFFF5555);
        drawChannelValue(g, rx, top + 160, "G", AuraColors.green(selRgb), 0xFF55FF55);
        drawChannelValue(g, rx, top + 182, "B", AuraColors.blue(selRgb), 0xFF5599FF);

        super.extractRenderState(g, mouseX, mouseY, partialTick);

        // Vạch sáng đánh dấu tab lớp màu đang chọn
        int tabX = rx + selectedLayer * 47;
        g.fill(tabX, top + 112, tabX + 45, top + 114, AuraColors.argb(workingColors.coreRgb, 255));
    }

    private String[] passiveSummaryLines(AuraTier t) {
        return switch (t) {
            case DIRT -> new String[]{"Cơ bản: Bay, Hào quang, Combo", ""};
            case STONE -> new String[]{"Kế thừa: Kháng lùi", ""};
            case COPPER -> new String[]{"Kế thừa: Kháng lùi • Sét Ki", ""};
            case IRON -> new String[]{"Kế thừa: Kháng lùi • Sét Ki", "Rào chắn • Xung lực [F]"};
            case GOLD -> new String[]{"Kháng lùi • Sét • Rào • Xung", "Thiêu đốt kẻ địch"};
            case DIAMOND -> new String[]{"Lùi • Sét • Rào • Xung [F]", "Đốt • Làm chậm • Đào nhanh"};
            case EMERALD -> new String[]{"Lùi • Sét • Rào • Xung [F]", "Đốt • Chậm • Hồi HP • Đào nhanh"};
            case NETHERITE -> new String[]{"Lùi • Sét • Rào • Xung [F]", "Đốt • Chậm • Hồi • Kháng lửa"};
        };
    }

    private void drawChannelValue(GuiGraphicsExtractor g, int rx, int y, String label, int value, int barCol) {
        g.text(this.font, label, rx + 2, y + 5, barCol, true);
        int bx = rx + 63;
        int bw = 74;
        g.fill(bx, y + 2, bx + bw, y + 16, 0xAA1E293B);
        int fw = (int) (bw * (value / 255.0f));
        g.fill(bx, y + 2, bx + fw, y + 16, barCol);
        g.centeredText(this.font, String.valueOf(value), bx + bw / 2, y + 5, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
