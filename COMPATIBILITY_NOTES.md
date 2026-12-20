# Lưu ý tương thích API khi compile trên Minecraft Java 26.1.2

Source code này được viết theo chuẩn unobfuscated (official Mojang names, Java 25, Fabric Loader 0.20.1).
Nếu lúc build trên bản patch `fabric-api` / `fabric-loom` mới nhất của **26.1.2** có báo lỗi tên class/method, kiểm tra nhanh 4 điểm sau:

1. **`gradle.properties`:** Bắt buộc thay `loom_version` và `fabric_api_version` bằng số phiên bản thực tế cho `26.1.2`.
2. **`AuraRenderLayer.java`:** Từ 1.21.9+ / 26.1, Mojang chuyển dần render layer sang `SubmitNodeCollector` (`submit(...)`) và `RenderTypes` (thay cho `RenderType.entityTranslucentEmissive(...)`). Nếu Gradle báo không override `render(...)`, đổi sang `submit(...)` theo signature của `RenderLayer` trong bản 26.1.2.
3. **`KiAuraClient.java`:** Kiểm tra tên `WorldRenderEvents.AFTER_TRANSLUCENT` và `KeyBindingHelper` / `KeyMappingHelper` theo phiên bản `fabric-api` 26.1.2.
4. **`AuraSlotScreen.java` & `AuraHudOverlay.java`:** Kiểm tra tham số `graphics.blit(...)` / `HudElementRegistry` (nếu `HudRenderCallback` đã bị thay bằng `HudElementRegistry`).

Chỉ cần copy nguyên thông báo lỗi Gradle gửi lại cho Gemini là sửa dứt điểm từng dòng ngay!
