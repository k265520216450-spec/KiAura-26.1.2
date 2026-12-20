# Ki Aura Mod — Minecraft Java 26.1.2 (Fabric)

Tác giả: **biznpp**

Mod trang bị **Aura khí công kiểu Songoku (Dragon Ball)** cho Minecraft Java **26.1.2** (Fabric Loader >= 0.20.1, Java 25).

## Tính năng chính
- **1 khe trang bị Aura riêng biệt** cho Steve: Nhấn **`O`** để mở GUI khe Aura (hoặc cầm Aura trên tay **chuột phải** để tự lắp ngay). Dữ liệu tự lưu khi thoát game, giữ nguyên khi chết, và đồng bộ cho mọi người chơi khác nhìn thấy!
- **4 cấp Aura màu theo đúng quặng**, càng hiếm càng mạnh & càng lồng lộn:

| Aura | Sóng xung kích `[G]` | Bán kính | Hồi chiêu | Máu | Đánh | Tốc chạy | Bay | Hiệu ứng riêng |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **Iron Aura** | `50 DMG` | `12 block` | `8s` | `+8` | `+4` | `+20%` | `0.055` | 2 lớp lửa bạc + vòng gió dưới chân |
| **Gold Aura** | `100 DMG` | `22 block` | `10s` | `+16` | `+8` | `+35%` | `0.075` | 3 lớp lửa vàng + vòng đôi + 1 vòng Rune |
| **Diamond Aura** | `150 DMG` | `35 block` | `12s` | `+30` | `+15` | `+55%` | `0.10` | 4 lớp lửa cyan + **3 tia sét** + Slowness + cột sáng trời |
| **Netherite Aura** | `200 DMG` | `50 block` | `15s` | `+50` | `+25` | `+80%` | `0.13` | 5 lớp lửa tím-đỏ dung nham + **6 tia sét** + **2 vòng Rune** + Kháng lửa + Đốt kẻ địch + Vòm nổ 50 block |

- **Bay tự do** với MỌI cấp Aura (nhấn đúp `Space`, không nhận sát thương rơi!).
- **Đẩy lùi kẻ địch xung quanh** liên tục khi mob lại gần.
- **Kỹ năng Sóng Xung Kích `[G]`:** Nổ vòng xung kích 3D + vòm năng lượng + rung màn hình nhẹ + âm thanh uy lực.
- **Chống chói mắt góc nhìn thứ nhất:** Tự giảm độ đậm hào quang quanh camera khi chơi First Person, bung 100% hoành tráng khi nhấn `F5` hoặc người khác nhìn vào.

## Công thức chế tạo (3×3 hình cái bát)
- Hàng 1: `[ ] [ ] [ ]`
- Hàng 2: `[Block quặng] [1 Thỏi/Viên] [Block quặng]`
- Hàng 3: `[ ] [Block quặng] [ ]`

(File JSON dùng pattern `["BGB", " B "]` nên đặt ở hàng 2–3 hay hàng 1–2 trên bàn chế tạo đều ra!)

## Cách build ra file `.jar` (GitHub Actions — gọn nhất)
1. Mở file `gradle.properties`, thay 2 dòng:
   - `loom_version` → lấy bản mới nhất cho `26.1.2` tại `https://fabricmc.net/develop/`
   - `fabric_api_version` → lấy bản mới nhất cho `26.1.2` tại `https://modrinth.com/mod/fabric-api/versions`
2. Tạo repo GitHub mới, đẩy toàn bộ thư mục này lên nhánh `main`.
3. Vào tab **Actions** → chọn workflow **Build Ki Aura Mod (.jar)** → tải file `.jar` ở mục **Artifacts** về bỏ vào thư mục `mods` của Legacy Launcher / CurseForge!

## Build trực tiếp trên laptop (Windows 11)
Cài **JDK 25** và **Gradle 9+**, mở terminal tại thư mục mod rồi chạy:
```powershell
gradle build
```
File thành phẩm nằm ở `build/libs/kiaura-1.0.0.jar`.

Xem thêm `COMPATIBILITY_NOTES.md` nếu gặp lỗi đổi tên API khi compile lần đầu trên bản 26.1.2.
