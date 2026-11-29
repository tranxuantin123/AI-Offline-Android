# Nhật ký phát triển AI Ngoại Tuyến

## 2026-11-29 — A01: khôi phục mã nguồn và thiết lập CI

- Mốc gốc: main, commit c9edec15b22aa96f4dd8722b45d4baa8856f22fe.
- Hiện trạng ban đầu: đã có cấu hình Gradle, wrapper và workflow, thiếu toàn bộ app/src. Root build.gradle.kts bị trùng cấu hình settings.
- Nhánh phát triển: dev/android-build-baseline-20261129. Main không thay đổi trong giai đoạn này.
- Giao diện: màn hình hỏi đáp tiếng Việt, chế độ sáng/tối, nút Dạy AI và thông báo kết quả lưu.
- Engine: chuẩn hóa chữ hoa/thường và khoảng trắng, câu trả lời mẫu, bộ nhớ câu hỏi/câu trả lời; không bịa câu trả lời cho câu hỏi chưa biết.
- Lưu cục bộ trong SharedPreferences, không backup Android, không cấp quyền mới. Ghi bộ nhớ trên IO dispatcher.
- Gradle: AGP 8.5.2, Kotlin 1.9.20, Compose compiler 1.5.4, JDK 17, Gradle 8.7, SDK 34.
- 5 kiểm thử đơn vị: chuẩn hóa, câu hỏi chưa biết, học và đọc lại, đầu vào không hợp lệ, lỗi ghi bộ nhớ.
- CI: kiểm thử rồi tạo APK debug và upload artifact, quyền GitHub Actions chỉ đọc nội dung, không lấy quyền thiết bị.
- Trạng thái nghiệm thu: chờ GitHub Actions thực thi; không tuyên bố build thành công khi chưa có kết quả.
- Ngoài phạm vi: mô hình ngôn ngữ thực, RAG, nhận dạng giọng nói, phát hành production, truy cập Android/Termux từ xa.

### A01 — Kết quả kiểm tra / điểm dừng
- Kiểm tra cú pháp XML và YAML: PASS.
- Tạo nhánh GitHub: BLOCKED, HTTP 403 `Resource not accessible by integration`. Chưa tạo commit, chưa push, chưa chạy GitHub Actions.
- Trình duyệt GitHub không có phiên đăng nhập. Chưa sử dụng thông tin đăng nhập/token mới.
- Máy làm việc không có Android SDK hoặc Gradle, nên chưa chạy được 5 test JVM hoặc tạo APK. Mã nguồn được lưu dự phòng, không gọi đó là APK.
- Tiếp tục từ đúng commit gốc khi quyền ghi kho AI-Offline-Android được cấp; push nhánh phát triển, theo dõi CI, sửa lỗi nếu có, ghi kết quả test và artifact.

### A01 — Nghiệm thu build cục bộ (29/11/2026)
- Mã nguồn nghiệm thu: commit cục bộ de60088a3826307ca1b0ca1fbbca4d96840b6f45 từ main c9edec15b22aa96f4dd8722b45d4baa8856f22fe (13 tệp candidate, không sửa mã Kotlin).
- Gradle 8.7, Android SDK 34/build-tools 34.0.0, JDK 21 runtime; target Java/Kotlin 17.
- Lệnh `gradle --no-daemon --max-workers=4 :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL in 3m 16s, 41 actionable tasks: 41 executed.
- JUnit: 5/5 PASS, 0 failures/errors/skipped.
- APK debug: 7,888,329 bytes, SHA256 637d463b754793565c8664c11f0b76992a8eee648981fa518e85688ba836c0be.
- APK signature v2, zipalign, ZIP integrity PASS; package com.example.aioffline, version 1.0, min SDK 26, target SDK 34. AndroidX merged manifest có permission nội bộ DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION; không có INTERNET, camera, mic hay quyền truy cập dữ liệu.
- Chưa chạy trên thiết bị thật, chưa kiểm thử giao diện instrumented; đây là bản debug. Chưa chạy GitHub Actions vì connector tạo nhánh còn HTTP 403. Không merge main, không đổi bridge.
- Gradle báo deprecated features không tương thích Gradle 9.0; giữ Gradle 8.7 đã kiểm chứng trong CI.

### A01 — Ứng dụng hiện có xung đột gói; tạo bản pilot cài song song (29/11/2026)
- Chủ dự án tải APK gốc nhưng Android báo gói xung đột với gói hiện có. Chưa xác định chữ ký/package của ứng dụng hiện có; không gỡ, không xóa dữ liệu hoặc ghi đè ứng dụng cũ.
- Nhánh riêng `test/a01-side-by-side-20261129` từ baseline a08d6e256405c8600f8e1c1a54a45bcbf19b6d85: thêm build type `pilot` kế thừa debug, applicationIdSuffix `.a01test`, nhãn `AI Ngoại Tuyến A01 Test`. Debug/release giữ nguyên. Không đổi nguồn engine/UI, không thêm quyền, không di chuyển dữ liệu cũ.
- `gradle --offline --no-daemon --max-workers=4 :app:testPilotUnitTest :app:assemblePilot`: BUILD SUCCESSFUL in 25s, 41/41 tasks executed; 5/5 JVM tests passed.
- APK `AI-Offline-Android-A01-Test.apk`, 7,888,353 bytes, SHA256 b1c8e0e3379b939e57e7d900047482912a26447ad6652ef5a4d5b83646b4af01. Signature v2, zipalign, ZIP integrity PASS; package `com.example.aioffline.a01test`, SDK 26/34, chỉ có permission nội bộ AndroidX của package mới. APK gốc giữ nguyên SHA256. Chờ xác nhận cài và thử trên điện thoại thật; chưa xác nhận cài thành công.
