package com.biznpp.kiaura.client;

import com.biznpp.kiaura.AuraActionPayload;
import com.biznpp.kiaura.AuraColors;
import com.biznpp.kiaura.AuraData;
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
 * Menu [O] xem & trang bị 8 bậc Hào Quang (màu khóa cứng theo bậc) + bật/tắt rào chắn [B].
 */
public class AuraSlotScreen extends Screen {
    private static final int PANEL_W = 360;
    private static final int PANEL_H = 224;
    private boolean hasAvailableTiers;

    public AuraSlotScreen() {
        super(Component.literal("Hào Quang Ki Aura (8 bậc)"));
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    @Override
    protected void rebuildWidgets() {
        clearWidgets();
        int left = this.width / 2 - PANEL_W / 2;
        int top = this.height / 2 - PANEL_H / 2;

        // Cột trái: Tháo, bật/tắt rào chắn [B], Đóng
        addRenderableWidget(Button.builder(Component.literal("Tháo Hào Quang"), b ->
                ClientPlayNetworking.send(new AuraActionPayload(
                        AuraActionPayload.ACTION_UNEQUIP, -1, currentColors())))
                .bounds(left + 12, top + 128, 134, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Đổi rào chắn [B]"), b ->
                ClientPlayNetworking.send(new AuraActionPayload(
                        AuraActionPayload.ACTION_TOGGLE_BARRIER, -1, currentColors())))
                .bounds(left + 12, top + 150, 134, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Đóng"), b -> onClose())
                .bounds(left + 12, top + 194, 134, 18).build());

        // Cột phải: danh sách Aura đang có (hoặc đủ 8 bậc khi Creative)
        List<AuraTier> available = collectAvailableTiers();
        this.hasAvailableTiers = !available.isEmpty();
        int rx = left + 165;
        int ry = top + 38;
        for (int i = 0; i < available.size() && i < 8; i++) {
            AuraTier tier = available.get(i);
            int bx = rx + (i % 2) * 92;
            int by = ry + (i / 2) * 24;
            addRenderableWidget(Button.builder(Component.literal(tier.displayNameVi), b ->
                    ClientPlayNetworking.send(new AuraActionPayload(
                            AuraActionPayload.ACTION_EQUIP, tier.ordinal(), AuraColors.forTier(tier.ordinal()))))
                    .bounds(bx, by, 88, 20).build());
        }
    }

    private AuraColors currentColors() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            AuraData data = ClientAuraState.get(mc.player.getUUID());
            if (data != null && data.equippedTier != null) {
                return AuraColors.forTier(data.equippedTier.ordinal());
            }
        }
        return AuraColors.forTier(0);
    }

    private List<AuraTier> collectAvailableTiers() {
        List<AuraTier> list = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return list;

        if (mc.player.isCreative()) {
            for (AuraTier tier : AuraTier.values()) {
                list.add(tier);
            }
            return list;
        }

        for (AuraTier tier : AuraTier.values()) {
            if (hasTierInInventory(mc, tier)) {
                list.add(tier);
            }
        }
        return list;
    }

    private boolean hasTierInInventory(Minecraft mc, AuraTier tier) {
        if (mc.player == null) return false;
        var item = tier.getAuraItem();
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            if (mc.player.getInventory().getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int left = this.width / 2 - PANEL_W / 2;
        int top = this.height / 2 - PANEL_H / 2;

        Minecraft mc = Minecraft.getInstance();
        AuraData data = mc.player != null ? ClientAuraState.get(mc.player.getUUID()) : null;
        AuraTier equipped = data != null ? data.equippedTier : null;
        AuraColors colors = AuraColors.forTier(equipped != null ? equipped.ordinal() : 0);

        // Nền & viền theo màu khóa của bậc đang đeo
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xE60B111E);
        int border = AuraColors.argb(colors.rimRgb, 235);
        g.fill(left, top, left + PANEL_W, top + 2, border);
        g.fill(left, top + PANEL_H - 2, left + PANEL_W, top + PANEL_H, border);
        g.fill(left, top, left + 2, top + PANEL_H, border);
        g.fill(left + PANEL_W - 2, top, left + PANEL_W, top + PANEL_H, border);

        // Vách ngăn giữa 2 cột
        g.fill(left + 156, top + 26, left + 157, top + PANEL_H - 12, 0x66475569);

        // Tiêu đề
        g.centeredText(this.font, this.title, this.width / 2, top + 9, AuraColors.argb(colors.coreRgb, 255));

        // Cột trái: thông tin Hào Quang đang trang bị
        g.text(this.font, "Đang trang bị:", left + 12, top + 26, 0xFFCBD5E1, false);
        if (equipped != null) {
            g.item(new ItemStack(equipped.getAuraItem()), left + 12, top + 38);
            g.text(this.font, equipped.displayNameVi, left + 32, top + 39, AuraColors.argb(colors.bodyRgb, 255), true);
            g.text(this.font, "Bậc " + (equipped.ordinal() + 1) + "/8", left + 32, top + 49, 0xFF94A3B8, false);

            // Xem trước 4 lớp màu khóa cứng của bậc
            int swX = left + 112;
            int swY = top + 36;
            g.fill(swX - 2, swY - 2, swX + 34, swY + 34, AuraColors.argb(colors.rimRgb, 255));
            g.fill(swX + 2, swY + 2, swX + 30, swY + 30, AuraColors.argb(colors.bodyRgb, 255));
            g.fill(swX + 7, swY + 7, swX + 25, swY + 25, AuraColors.argb(colors.coreRgb, 255));
            g.fill(swX + 14, swY + 2, swX + 18, swY + 30, AuraColors.argb(colors.lightningRgb, 220));

            g.text(this.font, String.format("Máu +%.0f | Công +%.1f", equipped.bonusHealth, equipped.bonusAttack),
                    left + 12, top + 74, 0xFF94E2D5, false);
            g.text(this.font, String.format("Tốc chạy +%.0f%%", equipped.bonusSpeed * 100.0),
                    left + 12, top + 86, 0xFF94E2D5, false);
            g.text(this.font, String.format("Cầu [I]: ST %.0f | BK %.0fm",
                    equipped.lightSphereMaxDamage, equipped.lightSphereMaxRadius),
                    left + 12, top + 98, 0xFFFFD580, false);

            String bStatus;
            int bCol;
            if (!equipped.hasInherited(AuraTier.IRON)) {
                bStatus = "[B] Mở từ bậc Sắt+";
                bCol = 0xFF8896AA;
            } else if (data.barrierEnabled) {
                bStatus = String.format("[B] BẬT (%.1fm)", equipped.barrierRadius);
                bCol = AuraColors.argb(colors.coreRgb, 255);
            } else {
                bStatus = "[B] Đang TẮT";
                bCol = 0xFFB0B8C8;
            }
            g.text(this.font, bStatus, left + 12, top + 112, bCol, true);
        } else {
            g.text(this.font, "Chưa trang bị", left + 12, top + 44, 0xFF94A3B8, false);
            g.text(this.font, "Chọn 1 bậc bên phải", left + 12, top + 58, 0xFF64748B, false);
        }

        // Hướng dẫn phím tắt gọn dưới nút rào chắn
        g.text(this.font, "[F] Ki | [G] Xung | [I] Cầu", left + 12, top + 176, 0xFF94A3B8, false);

        // Cột phải: danh sách chọn bậc & ghi chú
        int rx = left + 165;
        g.text(this.font, mc.player != null && mc.player.isCreative()
                ? "Chọn bậc (Creative):" : "Hào Quang trong túi:", rx, top + 26, 0xFFCBD5E1, false);

        if (!this.hasAvailableTiers) {
            g.text(this.font, "Chưa có vật phẩm Aura", rx, top + 46, 0xFF94A3B8, false);
            g.text(this.font, "trong túi đồ.", rx, top + 58, 0xFF64748B, false);
        }

        g.text(this.font, "Màu sắc khóa mặc định", rx, top + 148, 0xFF94A3B8, false);
        g.text(this.font, "theo từng bậc Hào Quang.", rx, top + 160, 0xFF64748B, false);
        g.text(this.font, "[B] Bật/tắt rào chắn nhanh", rx, top + 182, 0xFF94E2D5, false);
        g.text(this.font, "Giữ [F] rồi [G]/[I]: COMBO", rx, top + 195, 0xFFFFD580, false);

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
