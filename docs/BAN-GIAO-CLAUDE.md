# Bàn giao Claude — 16/12/2026

## Trạng thái
- Nhánh: `claude/ui-chatgpt-20261216` (từ A04 31bcffa). APK A05 `com.example.aioffline.a05ui` — TESTED (JVM 31/31, ảnh render), chưa LIVE-VERIFIED trên điện thoại. Chi tiết: `docs/PROGRESS.md` mục A05.
- Tín đã tải APK (dạng .7z, cần giải nén rồi cài). Tính năng giống A03 Live; dữ liệu riêng (phải nhập lại mã ghép nối, bộ nhớ).
- GitHub Actions bị khóa do vấn đề thanh toán tài khoản → Tín cần mở khóa tại GitHub Settings → Billing.
- Gemini: Tín hủy ("Bỏ lệnh đó"). Bản nháp chỉ còn trong `git stash` của phiên cũ, KHÔNG có trên GitHub.
- Khóa ký: APK ký bằng debug key của phiên cloud; phiên mới sẽ có key khác → không cài đè A05 được. Đã đề xuất lưu khóa ký cố định vào Google Drive của Tín, chưa được trả lời.

## Việc tiếp theo (Tín chọn 2 và 3)
1. **Kết nối Qwen qua Termux** (đã có sẵn trong app, không cần Internet): viết hướng dẫn ngắn cho Tín
   - `python a03_gateway.py --probe` để tìm llama-server và file GGUF Qwen.
   - `python a03_gateway.py --llama-server <đường dẫn> --model <file .gguf>`; nhập mã ghép nối vào A05 → Cài đặt → Kết nối.
   - Kho công khai: tải gateway từ `raw.githubusercontent.com/tranxuantin123/AI-Offline-Android/claude/ui-chatgpt-20261216/gateway/a03_gateway.py`.
   - Không can thiệp Qwen đang tải.
2. **AI tra cứu web** (không cần key, không phí): nút "Tra cứu web" ở khung nhập; app lấy kết quả Wikipedia tiếng Việt/Anh (REST/API công khai), ghép ngắn (≤ ~1500 ký tự) vào câu hỏi gửi Qwen; nếu Qwen chưa chạy thì hiện tóm tắt + nguồn.
   - Giới hạn cổng: mỗi tin ≤ 2000 ký tự, tổng ≤ 10000, role chỉ user/assistant, LOCAL_MAX_TOKENS=256.
   - Cần thêm host `vi.wikipedia.org`, `en.wikipedia.org` vào môi trường cloud để kiểm thử thật.
3. Sau đó: Kho mã (GitHub), Drive làm kho kiến thức, trí nhớ dài hạn, khóa ký cố định.

## Môi trường build (cloud)
- Môi trường "ai-offline-android" cho phép dl.google.com (Android SDK). SDK tại /opt/android-sdk (cài lại nếu phiên mới):
  `sdkmanager "platforms;android-34" "build-tools;34.0.0"`; `echo sdk.dir=/opt/android-sdk > local.properties`.
- Build/test: `gradle --no-daemon :app:testUiTestUnitTest :app:assembleUiTest`. Ảnh: thêm `-Pscreenshots --tests '*ScreenshotTest*'` (cần jar android-all-instrumented 14 trong ~/.m2, Maven Central hay trả 429).
