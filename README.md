# KiAura Fabric Mod — V5 (Minecraft 26.1.2 / Java 25)

Author: **biznpp** (`com.biznpp.kiaura`)

## Tính năng chính
- **8 cấp Aura**: Đất (`dirt_aura`), Đá (`stone_aura`), Đồng (`copper_aura`), Sắt (`iron_aura`), Vàng (`gold_aura`), Kim Cương (`diamond_aura`), Ngọc Lục Bảo (`emerald_aura`), Netherite (`netherite_aura`).
- **Công thức chữ T ngược (`⊥`) 91 nguyên liệu (30 / 1 / 30 / 30)**:
  - `StackedRecipeHelper` + `CraftingMenuMixin` + `ResultSlotMixin` kiểm tra đúng số lượng 30 ở 3 ô ngoài và 1 lõi ở ô giữa, trừ đủ 91 nguyên liệu mỗi lần chế tạo.
- **3 kỹ năng + Menu Aura**:
  - `[O]`: Mở `AuraSlotScreen` — trang bị Aura, xem chỉ số, **6 preset màu** (`UI Xanh`, `Silver UI`, `Vàng Ki`, `Đỏ Hủy Diệt`, `Lục Bảo`, `Hư Không`), chỉnh **RGB / HEX cho 4 lớp màu** (`Lõi`, `Thân`, `Viền`, `Sét`).
  - `[F]`: **Vận Ki** (giữ để tăng tốc độ bay, sát thương cận chiến & mở cửa sổ Combo).
  - `[G]`: **Sóng Xung Kích (Shockwave)** (giữ dồn lực, thả nổ AoE + rung chấn màn hình + Combo Shockwave khi đang vận `[F]`).
  - `[I]`: **Hội tụ ánh sáng (Light Sphere)** (giữ tụ quả cầu ánh sáng trên đầu, thả tạo hố nổ lớn).
- **HUD & Hiệu ứng V4/V5**:
  - `AuraHudOverlay` hiển thị thanh `[F]`, `[G]`, `[I]`, trạng thái Combo & gợi ý `[O]`.
  - 2 texture hiệu ứng sạch alpha (`aura_swirl_ribbon.png`, `aura_vortex_ring.png`), RGB trắng tinh ở vùng viền trong suốt nên **không bị viền đen**.
  - 8 item icon pixel-art 32×32 RGBA và mod `icon.png` 128×128 RGBA.

## Lưu ý build trên GitHub Actions (MC 26.1.2)
- Nếu bước `Build with Gradle` báo khác chữ ký plugin/API giữa Loom 1.20 / Fabric API `0.155.5+26.1.2` (ví dụ `net.fabricmc.fabric-loom-remap` vs `fabric-loom`, hoặc `RenderTypes` / `CameraRenderState` / `HudElementRegistry`), mở log step `Inspect MC 26.1.2 signatures` để kiểm tra bằng `javap` và chỉnh đúng tên hàm theo jar thật.
- Để đổi lõi chế tạo của từng cấp, chỉnh `materialId` / `coreId` trong `AuraTier.java` và file tương ứng trong `src/main/resources/data/kiaura/recipe/`.
