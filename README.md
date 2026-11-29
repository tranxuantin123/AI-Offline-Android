# AI Ngoại Tuyến — Android

Bản nền tảng thử nghiệm trên nhánh phát triển. Ứng dụng Android bằng Kotlin/Jetpack Compose, trả lời tiếng Việt hoàn toàn cục bộ, cho phép dạy câu hỏi/câu trả lời và lưu trên thiết bị bằng SharedPreferences.

- Package: `com.example.aioffline`; Android 8.0 (API 26) trở lên.
- Không yêu cầu quyền Internet, micro, danh bạ hoặc bộ nhớ chung.
- Bộ nhớ lưu câu trả lời ngay trong ứng dụng; lịch sử chat chỉ trong phiên UI. Chưa tích hợp LLM, nhận dạng giọng nói, hoặc đồng bộ đám mây.
- Bản debug dành cho thử nghiệm, chưa phải bản phát hành production.

## Tạo APK

GitHub Actions chạy kiểm thử JVM và build debug khi push nhánh phát triển hoặc tạo pull request vào main. Mở workflow **Android APK baseline**, chọn lần chạy thành công, tải artifact `ai-offline-debug-apk` và giải nén lấy `app-debug.apk`.

Dùng Gradle 8.7, JDK 17, SDK 34; CI cài Gradle trực tiếp thay vì thực thi wrapper cũ.

```sh
gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

## Tiến độ

Xem [nhật ký triển khai](docs/PROGRESS.md). Không chạm vào Termux Bridge, Agent, Vault hoặc quyền điện thoại.

## A01: bản kiểm thử cài song song

Nếu thiết bị đã có ứng dụng dùng gói `com.example.aioffline`, không gỡ ứng dụng cũ để thử A01. Build type `pilot` dùng package `com.example.aioffline.a01test` và nhãn **AI Ngoại Tuyến A01 Test**, có vùng dữ liệu riêng. Bản `debug` và `release` giữ nguyên package gốc. Bản pilot không di chuyển hoặc đọc dữ liệu của ứng dụng cũ và không thêm quyền Android.

```sh
gradle --no-daemon :app:testPilotUnitTest :app:assemblePilot
```

APK: `app/build/outputs/apk/pilot/app-pilot.apk`. Không coi đây là bản cập nhật của ứng dụng cũ.
