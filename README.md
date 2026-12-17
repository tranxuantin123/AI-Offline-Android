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

## A02: tự ghi nhớ ngay khi trò chuyện

Bản A02 tự nhận diện câu giới thiệu rõ ràng về tên, quê quán, nơi ở, nghề nghiệp và sở thích gần nhất. Ví dụ: gửi `Tôi tên An` rồi gửi `Tôi tên gì?`; không cần bấm Dạy thêm. Thông tin được lưu cục bộ, có thể cập nhật bằng câu giới thiệu mới. Gõ `Bạn nhớ gì về tôi?` để xem hoặc `Quên thông tin đã ghi nhớ` để xóa các thông tin tự ghi nhớ. Câu hỏi, câu mơ hồ và dữ liệu giống mật khẩu không được tự lưu. Dạy thêm vẫn tùy chọn cho hỏi đáp ngoài các mẫu nhận diện.

Đây là bộ nhận diện theo quy tắc tiếng Việt (có hỗ trợ không dấu), chưa phải LLM hoặc AI tự suy luận mọi kiến thức. Bản test độc lập dùng package `com.example.aioffline.a02test`, tên **AI Ngoại Tuyến A02**, không đè ứng dụng A01 hoặc đọc dữ liệu của ứng dụng cũ.

```sh
gradle --no-daemon :app:testMemoryTestUnitTest :app:assembleMemoryTest
```

APK: `app/build/outputs/apk/memoryTest/app-memoryTest.apk` (debug ký thử nghiệm, không phải release).

## A03: trợ lý kết hợp GGUF / GPT / trạng thái Bridge

Bản `smartTest` mang nhãn **AI Ngoại Tuyến A03**, package `com.example.aioffline.a03test`, version 1.2. Cài song song, không di chuyển dữ liệu A01/A02. `INTERNET` chỉ được thêm trong manifest variant này để gọi các endpoint loopback; cleartext chỉ cho 127.0.0.1. Offline là mặc định (không tự dùng GPT). Bộ nhớ có quy tắc trả lời trước; câu hỏi khác gọi model nếu có và hiển thị thật nguồn trả lời. Khi chọn GPT hoặc Tự động + GPT, có xác nhận riêng và chỉ gửi tin nhắn hiện tại, không tự gửi hồ sơ/lịch sử offline. GPT limit mặc định 20 lần gọi/phiên gateway, không tự retry. API GPT tính phí riêng theo tài khoản; không dùng phiên ChatGPT hoặc token GitHub/Bridge.

Gateway `gateway/a03_gateway.py` chạy độc lập trong phiên Termux mới; không sửa, đọc token hay điều khiển Bridge. App chỉ đọc HTTP status từ `http://127.0.0.1:8765/health` đã tài liệu hóa; HTTP 200 không chứng minh quyền thực thi hay tất cả thành phần Bridge sẵn sàng. Gateway bind 127.0.0.1:18787, llama-server con bind 127.0.0.1:18788, chỉ `/status` và `/chat` có xác thực ghép nối; không shell, file action, tool call hay endpoint tùy ý. API key OpenAI chỉ nhập ẩn tại gateway và giữ trong RAM, không đặt vào APK/URL/log/GitHub. Mã ghép nối ngắn hạn lưu bằng Android Keystore, không phải API key; không chia sẻ mã.

### Bước thử thực tế
1. Tải APK và `a03_gateway.py` về Download. Cài APK A03. Giữ A01/A02 và Bridge nguyên trạng.
2. Mở một phiên Termux mới (không dừng phiên Bridge), kiểm tra chỉ đọc runtime và file GGUF trong Download:
   ```sh
   python /storage/emulated/0/Download/a03_gateway.py --probe
   ```
3. Khi đã có runtime/model, chạy gateway với đường dẫn thực tế lấy từ bước 2. Ví dụ (thay đường dẫn mẫu):
   ```sh
   python /storage/emulated/0/Download/a03_gateway.py --llama-server /duong/dan/llama-server --model /duong/dan/model.gguf
   ```
   Không có model/runtime: chưa thể inference offline; không tự cài, tải hoặc sửa package Termux. Có thể chỉ chạy gateway không `--model` để ghép nối và kiểm tra Bridge. Tham khảo hướng dẫn [llama.cpp trên Android](https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md) và [server](https://github.com/ggml-org/llama.cpp/blob/master/tools/server/README.md).
4. Nếu chủ dự án đã có API key và chấp nhận chi phí, thêm `--gpt` vào lệnh gateway, nhập key trực tiếp khi terminal hỏi (không thấy ký tự). Model mặc định gpt-6.1-terra, tùy chọn `--gpt-model`; giới hạn `--gpt-limit`. [OpenAI Responses API](https://developers.openai.com/api/reference/resources/responses/methods/create), [an toàn API key](https://help.openai.com/en/articles/5112595-best-practices-for-api-key-safety), [billing riêng](https://help.openai.com/en/articles/9039756-managing-billing-for-chatgpt-and-the-api-platform).
5. Nhập mã ghép nối hiển thị trong Termux ở nút Kết nối A03, Lưu & kiểm tra. Chọn Offline trước và gửi câu hỏi mới để nghiệm thu model thật. Chọn GPT/Tự động + GPT chỉ khi đồng ý gửi tin nhắn hiện tại và chi phí. Ctrl+C chỉ phiên gateway riêng khi cần dừng A03; không ép dừng Termux.

Build/test:
```sh
gradle --offline --no-daemon :app:testSmartTestUnitTest :app:assembleSmartTest
(cd gateway && python3 -B -m unittest -v test_a03_gateway.py)
```
APK thử nghiệm: `app/build/outputs/apk/smartTest/app-smartTest.apk`. Chưa đóng gói weights/runtime GGUF, chưa có chứng cứ gọi GPT thật hoặc kết nối thiết bị Android thật. Không tuyên bố model inference đã PASS khi mới dùng fixture. Tạm dừng VPS.

## A04: Claude Code trên điện thoại (Termux + Ubuntu)

Cài Claude Code chính thức trong Ubuntu (proot-distro) bên trong Termux để Claude chạy lệnh, cài công cụ lập trình và dùng adb trên chính điện thoại. Không phải bản sao Termux, không sửa app Android hay Termux Bridge. Hướng dẫn, phạm vi và tiêu chí nghiệm thu: [docs/A04-CLAUDE-CODE-TERMUX.md](docs/A04-CLAUDE-CODE-TERMUX.md). Chưa nghiệm thu trên thiết bị thật.Thử gửi từ app A XT AI.
