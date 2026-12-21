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

### A02 — Tự ghi nhớ lời tự giới thiệu (29/11/2026)
- Ảnh thiết bị của chủ dự án xác nhận giao diện A01 hỏi đáp đã chạy và cơ chế Dạy AI lưu/trả lời thủ công hoạt động trong phiên. Chủ dự án yêu cầu tự nhận diện và lưu ngay qua hội thoại, không phải nhập cặp hỏi đáp. Chưa xác định package chính xác trên máy, chưa xác minh lưu sau khởi động lại hoặc airplane mode.
- A02: tự nhận diện theo quy tắc rõ ràng về tên, quê quán, nơi ở, nghề nghiệp, sở thích gần nhất; hỏi lại bằng nhiều cách (cả không dấu), cập nhật theo câu mới, xem/xóa thông tin tự nhớ bằng lệnh hội thoại; giữ Dạy thêm tùy chọn, không tự ghi câu hỏi, câu phủ định/mơ hồ hoặc nội dung giống bí mật theo các bộ lọc đã thiết kế. Ghi/xóa SharedPreferences trên IO dispatcher; không gửi mạng, không thêm quyền. Đây chưa phải LLM, không nhận diện mọi cách diễn đạt hoặc tự học mọi kiến thức.
- Nhánh `dev/a02-automatic-memory-20261129` từ pilot 22047b76; variant `memoryTest` package `com.example.aioffline.a02test`, nhãn `AI Ngoại Tuyến A02`, versionName 1.1/versionCode 2, vùng dữ liệu riêng biệt, giữ APK A01 nguyên vẹn; không di chuyển dữ liệu cũ.
- `gradle --offline --no-daemon --max-workers=4 :app:testMemoryTestUnitTest :app:assembleMemoryTest`: BUILD SUCCESSFUL in 26s, 41/41 tasks executed; 14/14 JVM PASS (5 hồi quy + 9 tự nhớ), 0 failures/errors/skipped. APK `AI-Offline-Android-A02-AutoMemory.apk`, 7,899,409 bytes, SHA256 7d74dcfe4eab5c20eac74e8f1ef7cdc73d7f4adcf25ad0b79d87e6cf1a5d13c8; v2 signature/zipalign/ZIP integrity PASS, SDK min26/target34, chỉ permission nội bộ AndroidX của package mới. Chưa nghiệm thu trên thiết bị thật; không sửa Termux Bridge, VPS, main hay các nhánh A01 đã đồng bộ.

### A03 — Trợ lý kết hợp model offline, GPT API và health Bridge (29/11/2026)
- Chủ dự án yêu cầu trợ lý thực sự thông minh thay vì chỉ bộ quy tắc. Nhánh riêng `dev/a03-hybrid-assistant-20261129` từ A02 dd0021a; variant smartTest, package com.example.aioffline.a03test, v1.2/code3. Giữ bộ nhớ A02, thêm chọn nguồn, local model context tối đa 6 lượt trước + câu hiện tại, chế độ mặc định offline, cloud opt-in trong phiên, chỉ gửi câu hiện tại qua GPT; không upload tự động hồ sơ/lịch sử. SDK 26/34, manifest smartTest thêm INTERNET dùng loopback và permission nội bộ AndroidX, không thêm quyền thiết bị khác.
- Gateway Python standalone 127.0.0.1:18787 có pairing, giới hạn input/output, không proxy/redirect, no tool/shell/file actions, chỉ chat/status; riêng llama-server do gateway khởi chạy ở 18788 với API key local và model GGUF đã có. GPT Responses API HTTPS cố định, `store=false`, không tools, khóa nhập ẩn trên Termux giữ RAM, không API key trong APK, giới hạn 20 lượt mặc định; chưa có key/model/runtime xác minh trên điện thoại. Android Keystore mã hóa mã ghép nối. App chỉ GET /health HTTP status Bridge đã ghi tài liệu, không tạo issue/task/đổi permission/restart. Không đồng nghĩa GPT↔Bridge điều khiển thiết bị đã triển khai.
- Build offline `:app:testSmartTestUnitTest :app:assembleSmartTest` SUCCESS 30s, 41/41 tasks executed; 20/20 JVM PASS (14 prior + 6 routing), gateway 7/7 Python PASS gồm loopback HTTP auth/routes và upstream mock. 27/27 tổng; chưa chạy model/LLM/GPT thật hoặc APK trên Android thật. APK `AI-Offline-Android-A03-Smart.apk` 7,925,265 bytes SHA256 346f9adb0bf8969bc3296af1da72c3e3b177a35ae53f16b36679abc33b673301; signature v2, zipalign, ZIP integrity PASS. Gateway `a03_gateway.py` SHA256 f0634b595f755e3883831b8a14cd1f3d8392f9fbf8188400ed9005a019905d7d, probe read-only. Chưa cài runtime/model hay chi phí. Hai artifact đã lưu/đưa link cho chủ dự án. Giữ nguồn/nhánh cũ và Bridge/VPS.

### A03 Live — ghi chú (30/11/2026)
- Commit ec5342e thêm build type `liveTest` (package `com.example.aioffline.a03live`, v1.3/code 4) và trả lời từng phần. Nhật ký chưa có kết quả build/test cho mốc này; cần chạy lại `:app:testLiveTestUnitTest :app:assembleLiveTest` và test gateway rồi ghi kết quả.

### A04 — Claude Code trên điện thoại qua Termux + Ubuntu (30/11/2026)
- Chủ dự án muốn môi trường "như Termux" để Claude tự chạy lệnh, cài công cụ lập trình, dùng adb. Chọn hướng cài Claude Code chính thức trong Ubuntu (proot-distro) thay vì viết lại Termux. Giao việc chi tiết: `docs/A04-CLAUDE-CODE-TERMUX.md`.
- Nhánh `dev/a04-claude-code-termux-20261130` từ A03 ec5342e. Thêm `scripts/a04/install_claude_code.sh` và `scripts/a04/setup_adb.sh`. Không sửa mã app Android, Bridge, VPS hay main.
- Đã kiểm tra: `bash -n` và shellcheck PASS cho cả hai script và phần chạy trong Ubuntu; chạy thử installer với lệnh giả lập (stub `proot-distro`, `uname`): đúng thứ tự gọi, tạo lệnh `claude-phone` đúng nội dung.
- Chưa kiểm chứng: chưa chạy trên Termux/điện thoại thật, chưa cài Ubuntu, chưa đăng nhập Claude Code, chưa thử adb. Trạng thái: chờ nghiệm thu trên thiết bị.

### A05 — Giao diện phong cách ChatGPT (16/12/2026, Claude)
- Nhánh `claude/ui-chatgpt-20261216` từ A04 31bcffa. Build type mới `uiTest`: package `com.example.aioffline.a05ui`, nhãn **AI Ngoại Tuyến A05**, v1.3-a05, cài song song, dữ liệu riêng. Không sửa gateway, model, Qwen, Bridge, main hay các nhánh A01–A04; logic HybridAssistant/GatewayClient giữ nguyên.
- Giao diện: trắng/đen đơn sắc (tối: nền đen, chữ trắng, khung nhập xám đậm; sáng: nền trắng, chữ đen), không màu tím; tin AI không khung, tin người dùng bo tròn xám; icon nét mảnh tự vẽ; font sans hệ thống.
- Thanh bên: cuộc trò chuyện mới, Kho mã (màn hình chờ, chưa có chức năng), lịch sử (nhấn giữ để xóa), Cài đặt. Lịch sử lưu `files/conversations.json` (ghi nguyên tử, tối đa 200 cuộc).
- Markdown: tiêu đề, danh sách, trích dẫn, bảng, khối mã có nút Sao chép, mã nội dòng, đậm/nghiêng, link; nút sao chép cả câu trả lời. Hiệu ứng hiện từng chữ (≤ ~1,5 s), luồng trả lời trực tiếp vẫn hiển thị dần.
- Chế độ AI chọn ở tiêu đề (Offline / Tự động + GPT / GPT, vẫn hỏi đồng ý GPT). Đèn trạng thái chỉ xanh/vàng/đỏ. Cài đặt: giao diện Hệ thống/Sáng/Tối (lưu lại), chế độ AI, kết nối cổng + mã ghép nối, trạng thái Cổng/Model/GPT/Bridge, dạy AI, xem/quên bộ nhớ, xóa lịch sử, phiên bản.
- Kiểm thử (local, Gradle 8.14/AGP 8.5.2/SDK 34): `:app:testDebugUnitTest :app:assembleDebug :app:testUiTestUnitTest :app:assembleUiTest` SUCCESS; JVM 31/31 PASS (20 cũ + 11 mới: Markdown, lịch sử, đèn trạng thái). Ảnh chụp màn hình thật bằng Robolectric (sáng/tối, 4 màn hình): `docs/screenshots/a05-ui-preview.png`; chạy lại bằng `gradle -Pscreenshots :app:testUiTestUnitTest --tests '*ScreenshotTest*'`.
- APK `app-uiTest.apk` 8,056,599 bytes, SHA256 b63fa929fbd12ce57ef1320c11b8ea9feca912ae58d5d941974cf8cb8218bc3c; apksigner PASS (debug key); quyền: INTERNET (chỉ loopback, như A03) + quyền nội bộ AndroidX.
- CI: workflow chạy thêm cho `dev/**`, `claude/**`, build và upload artifact `ai-offline-a05-ui-apk`.
- Trạng thái: TESTED (JVM + ảnh render). Chưa nghiệm thu trên điện thoại thật. Chưa làm: AI online trực tiếp, Kho mã, GitHub/Drive, trí nhớ dài hạn nâng cao.

### A05.1 — Trang Quyền truy cập (16/12/2026, Claude)
- Cài đặt → Quyền truy cập: 6 quyền AI (mặc định tắt, ghi "Chưa khả dụng" vì chưa có tính năng thật), "Chế độ lập trình" bật nhanh đọc/sửa mã/Internet/GitHub (có xác nhận), "Luôn hỏi trước khi" (mặc định bật hết), "Tạm dừng mọi quyền". Bỏ chọn "Dùng API tính phí" thì không hỏi lại khi chọn GPT. Đơn sắc, không tím.
- LIVE (ảnh của Tín): A05 ghép nối cổng AI + Qwen3 1.7B xanh; Termux Bridge/Agent 8765 HTTP 200 xanh. Sau đó cổng AI báo chưa kết nối (chờ Tín kiểm tra phiên gateway/mã ghép nối).
- Test JVM 35/35 PASS; ảnh `docs/screenshots/a05-permissions-preview.png`. APK uiTest SHA256 c11ed7f101712cf7… (cùng khóa debug phiên này → cài đè A05 được).
- LIVE (Tín xác nhận 16/12): cổng AI + Qwen kết nối lại thành công trên A05.
- Quy tắc mới (Tín, 16/12): lưu tiến trình lên GitHub sau mỗi thay đổi — ghi trong `CLAUDE.md`.
- 16/12: Tín yêu cầu kết nối GPT (qua cổng A03 `--gpt`, API key OpenAI nhập ẩn trong Termux, có tính phí). Đã gửi hướng dẫn; chờ kết quả.
- LIVE 16/12 21:11: cổng chạy lại với `--gpt` → "GPT: đã cấu hình, giới hạn 20 lượt". Qwen trước đó: chữ đầu 0,2–4,4 s, xong 0,7–5,6 s/câu. Chờ Tín thử GPT trong A05.
- LIVE 16/12 21:13: A05 chế độ Tự động + GPT, Qwen trả lời trong chat (nguồn "AI ngoại tuyến"), đèn xanh. GPT chưa được gọi vì Qwen trả lời trước (đúng thiết kế). Chờ thử chế độ GPT.

### A05.2 — Tự kết nối, không dán mã (16/12/2026, Claude) — TESTED
- Cổng `gateway/a03_gateway.py`: mã ghép nối lưu cố định `~/.a03/pairing_token` (quyền 600, `--new-token` để đổi); `POST /pair` trả mã cho app 1 lần trong `--pair-window` giây đầu (mặc định 120, 0 = tắt), sau đó 403. Rủi ro chấp nhận: trong cửa sổ đó app khác trên máy cũng có thể xin mã trước.
- Lệnh `ai-on` (`scripts/a05/ai-on`): tự tìm llama-server + GGUF lớn nhất trong Download, `--threads 6`; `ai-on --gpt`, `ai-on --update`.
- App: khi kiểm tra trạng thái mà chưa kết nối → tự gọi /pair, lưu mã (Keystore); tự kiểm tra lại mỗi lần quay lại app.
- Test: gateway Python 14/14 PASS (+3 tự ghép nối/mã cố định); chạy thử cổng thật trong container: pair 200 → lần 2 403 → /status 200 bằng mã đã lưu, file 600. JVM 35/35 PASS. Chưa LIVE trên điện thoại.
- LIVE 16/12 21:17: A05.2 đã cài trên máy Tín; Cổng AI, Qwen, GPT (đã cấu hình), Bridge đều xanh. Chưa xác nhận tự ghép nối qua ai-on và câu trả lời GPT thật.
- 16/12 21:19: ai-on lần đầu báo cổng 18788 bận (llama-server cũ còn sót). Sửa ai-on: tự dọn llama-server cũ của cổng A03, báo nếu cổng đã chạy.
- LIVE 16/12 21:21: `ai-on --update --gpt` chạy được trên máy Tín: cổng mới READY, mã cố định tạo lần đầu, cửa sổ tự ghép nối 120 s, GPT đã cấu hình. Chờ xác nhận app tự ghép nối (dòng A05_AUTO_PAIRED).
- LIVE-VERIFIED 16/12 21:22: sau `ai-on` (mã mới), A05 tự ghép nối không cần dán mã — 4 đèn xanh (mã cũ trong app không thể hợp lệ với cổng mới). A05.2 tự kết nối: PASS.

### A05.3 — Tra cứu web (16/12/2026, Claude) — TESTED
- Quyền "Truy cập Internet" giờ có tác dụng: nút quả địa cầu ở khung nhập bật/tắt tra cứu (lần đầu hỏi cấp quyền). Câu hỏi được gửi tới Wikipedia (vi, dự phòng en; không key, không phí), ghép tối đa 1900 ký tự kèm câu hỏi gửi Qwen/GPT (chỉ giữ 2 lượt lịch sử để vừa ngữ cảnh 2048 token); câu trả lời kèm "Nguồn:" dạng link; không có model thì hiện đoạn tóm tắt Wikipedia. Bộ nhớ cá nhân vẫn xử lý trước, không gửi lên mạng.
- Phiên bản hiển thị: v1.3-a05.3.
- Test: JVM 39/39 PASS. Live từ cloud: en.wikipedia trả kết quả thật; vi.wikipedia trả 429 (giới hạn IP cloud dùng chung) → dự phòng en hoạt động đúng. Chưa LIVE trên điện thoại.

### A05.4 — Nút công cụ "+" bên trái khung chat (16/12/2026, Claude) — TESTED
- Theo yêu cầu Tín: nút "+" bên trái ô nhập mở menu công cụ (hiện có "Tìm trên web"; tính năng sau sẽ thêm vào đây). Khi bật, hiện nhãn "Tìm trên web ✕" phía trên ô nhập để tắt nhanh. Phiên bản v1.3-a05.4.
- "Tìm nguồn tự do" (toàn web): DuckDuckGo chặn truy cập tự động (HTTP 202 trang chống bot từ IP cloud) → không dùng, không lách chống bot. Phương án hợp lệ cần Tín chọn: API tìm kiếm có gói miễn phí + key (Brave Search / Tavily / Google Programmable Search). Hiện vẫn dùng Wikipedia.
- Test JVM 39/39 PASS, ảnh render khung nhập sáng/tối OK. Chưa LIVE.

### A05.5 — Kết nối GitHub trong Kho mã, chỉ đọc (16/12/2026, Claude) — TESTED
- Kho mã: cấp quyền GitHub (1 chạm) → nhập "chủ/kho" (mặc định kho dự án) hoặc chọn từ "Kho của bạn" khi có token → duyệt thư mục (Back lùi cấp) → đọc tệp (khối mã có nút Sao chép; .md hiển thị Markdown; giới hạn 200 KB, tệp nhị phân không hiển thị).
- Token GitHub (tùy chọn): fine-grained, Contents = Read-only. Kiểm tra với GitHub rồi mới lưu, mã hóa Android Keystore (SecretBox "github_secret"). Không gửi cho AI, không ghi log. Không token: chỉ kho công khai, 60 lượt/giờ.
- "Hỏi AI về tệp này": quay về chat, hiện nhãn tệp trên ô nhập; tin kế tiếp gửi kèm ≤1500 ký tự đầu của tệp + câu hỏi (vừa giới hạn cổng 2000 ký tự/tin). Dùng 1 lần rồi tự bỏ. Khi có tệp đính kèm thì bỏ qua tra cứu web.
- Giới hạn hiện tại: chỉ nhánh mặc định của kho; câu hỏi tiếp theo không còn nội dung tệp; chưa ghi/sửa mã (bước sau, cần quyền WRITE_CODE + xác nhận).
- Kiểm thử: JVM 45/45 PASS (2 bỏ qua có chủ đích). Live (LIVE_WEB=1, không token): liệt kê gốc kho dự án OK, đọc AGENTS.md OK, kho không tồn tại → báo lỗi đúng. Sửa lỗi: đường dẫn gốc "/contents/" bị GitHub trả 400 → bỏ dấu "/" cuối. Ảnh: docs/screenshots/a05.5-kho-ma.png.
- APK v1.3-a05.5, 8.137.447 byte, SHA-256 d14115bbf952e922…, apksigner OK. Chưa LIVE.
- LIVE 21:42 (điện thoại Tín, ảnh chụp): token GitHub lưu & kiểm tra OK → "tranxuantin123 • Đã kết nối • 8 kho", đèn xanh, danh sách kho (riêng tư + công khai) hiển thị đúng. Chưa xác nhận: duyệt thư mục, đọc tệp, "Hỏi AI về tệp này".

### A05.6 — Terminal trong app, chạy lệnh Termux (16/12/2026, Claude) — TESTED
- Yêu cầu Tín: "Nâng cấp có tính năng như temux". Thanh bên → Terminal: gõ lệnh, kết quả hiện ngay; giữ thư mục sau `cd`; nút ↑/↓ lịch sử lệnh; phím nhanh (ls -la, pwd, cd ~, cd .., df -h, pkg list-installed, clear); đèn trạng thái; nút "Hỏi AI" gửi lệnh + phần cuối kết quả (≤1300 ký tự) vào chat để AI đọc lỗi.
- Khối mã bash/sh trong câu trả lời AI có nút "Chạy": chỉ điền lệnh vào Terminal, Tín tự bấm chạy (AI không tự chạy lệnh).
- Cổng (gateway/a03_gateway.py): POST /run, TẮT mặc định, bật bằng `ai-on --allow-run`; cần mã ghép nối; 1 lệnh/lúc (409 khi bận); ≤2000 ký tự/lệnh; thời gian 1–300 giây (app dùng 120), quá giờ dừng cả nhóm tiến trình; giữ 6000 ký tự cuối kết quả; bỏ mã màu ANSI; stdin rỗng; mỗi lệnh in ra Termux với nhãn A05_RUN. /status thêm run_enabled.
- Giới hạn: không phải terminal tương tác thật (không nano/vim/top, không nhập liệu giữa chừng, chưa có Ctrl+C), mỗi lệnh chạy bash riêng (biến môi trường không giữ giữa các lệnh, chỉ giữ thư mục).
- Quyền: RUN_TERMUX khả dụng; không nằm trong "Chế độ lập trình".
- Kiểm thử: app JVM 49/49 PASS (3 bỏ qua có chủ đích); cổng Python 21/21 PASS (mới: tắt mặc định 403, sai mã 401, đầu vào sai 400, bận 409, mã thoát/timeout/cắt kết quả/giữ thư mục/bỏ ANSI). Đầu-cuối trong container: cổng thật `--allow-run` + GatewayClient.run: echo/cd/mã thoát 4/timeout PASS. Ảnh: docs/screenshots/a05.6-terminal.png.
- APK v1.3-a05.6, 8.172.835 byte, SHA-256 74a2b57c6f036546…, apksigner OK. Chưa LIVE. Trên điện thoại cần tải cổng mới: `ai-on --update --allow-run`.
- LIVE 21:52 (ảnh Cài đặt): đã cài v1.3-a05.6; Cổng AI đã ghép nối, mô hình ngoại tuyến sẵn sàng, Bridge 200 (xanh); GPT đỏ vì cổng không bật --gpt (đúng thiết kế). Chưa xác nhận màn Terminal chạy lệnh. Việc nhỏ cho bản sau: thêm dòng "Chạy lệnh (Terminal): Bật/Tắt" vào Cài đặt → Kết nối.
- LIVE 21:55 (ảnh Termux): `ai-on --update --allow-run` tải cổng mới OK, "Chạy lệnh từ app: BẬT"; app gửi `ls -la` → cổng ghi `A05_RUN: ls -la` (app → cổng → Termux chạy lệnh: LIVE-VERIFIED). Thời gian Qwen: lần đầu 23,2 s (nạp mô hình), sau đó chữ đầu 0,7–3,9 s. Tín đang bật lại với `--gpt`.
- Ghi chú bảo mật: ảnh chụp Termux có lộ mã ghép nối; Tín quyết định giữ nguyên ("Kệ cái mã đi"), không đổi mã, không ẩn mã. Rủi ro thấp: cổng chỉ nghe 127.0.0.1 (chỉ ứng dụng trên chính điện thoại dùng được).
- LIVE 21:58 (ảnh Termux): sau khi nhập API key, cổng in nhiều "BrokenPipeError". Nguyên nhân: cổng giữ cổng 18787 trong lúc chờ nhập key, yêu cầu của app (status, pair) xếp hàng rồi app hết thời gian chờ; khi cổng chạy thì trả lời vào kết nối đã đóng. Vô hại nhưng gây rối, và /pair bị "tiêu" bởi kết nối đã chết.
- Sửa (gateway, TESTED 22/22): giữ cổng bằng bind nhưng chỉ listen khi bắt đầu phục vụ → trong lúc nhập key app bị từ chối ngay, không xếp hàng (kiểm chứng: trước listen → ConnectionRefused); bỏ qua BrokenPipe/ConnectionReset khi trả lời; /pair trả về mã cho kết nối đã đóng thì mở lại quyền ghép nối. Trên điện thoại cần `ai-on --update ...` để nhận bản sửa.
- LIVE 22:00 (ảnh màn Terminal trong app): đèn xanh, `~ $ ls -la` hiện đầy đủ kết quả thư mục home Termux → Terminal A05.6 LIVE-VERIFIED. Ghi nhận giao diện: dòng dài (tên tệp) bị xuống dòng; có thể thêm chế độ không ngắt dòng + cuộn ngang nếu Tín muốn.

### A05.7 — AI dùng Terminal, nâng cấp Terminal, thanh dưới, dịch & giải thích lệnh (16/12/2026, Claude) — TESTED
- Yêu cầu Tín: "Nâng cấp tiếp nhưng AI có thể tự dùng nó không", thanh dưới như ảnh (Chat · Terminal · Kho mã · Bộ nhớ · Cài đặt), "ô giải thích các lệnh vd ls là gì", "có cái menu luôn", "khi Terminal trả lời tự biên dịch ra tiếng Việt".
- AI dùng Terminal: nút + → "AI dùng Terminal". AI trả lời bằng 1 khối ```bash → app chạy (hỏi trước mặc định) → gửi kết quả lại cho AI → lặp tối đa 5 lệnh/yêu cầu, rồi AI trả lời. Lệnh và kết quả hiện cả trong chat và Terminal (đánh dấu "(AI)"). Quyền mới trong "Luôn hỏi trước khi": "AI tự chạy lệnh Terminal" (bật mặc định, cả với cài đặt đã lưu từ trước). Dù tắt, lệnh xóa/ghi đè và cài/gỡ gói vẫn hỏi nếu 2 ô tương ứng còn bật. Bỏ qua lệnh → AI dừng.
- Terminal: nút ■ dừng lệnh (như Ctrl+C, sau 3 s buộc dừng); giữ biến export giữa các lệnh; thời gian tối đa chọn 1/5/15/30 phút (mặc định 5); "↔ Cuộn ngang" (mặc định, không ngắt dòng) / "↵ Ngắt dòng"; ☰ menu lệnh hay dùng theo nhóm (chạm để điền); khung giải thích lệnh đang gõ (offline, ~70 lệnh + tùy chọn, chuỗi && | ;), lệnh lạ → "Hỏi AI"; "Dịch: tắt/nhanh/AI": nhanh = dịch offline thông báo lỗi, tiêu đề cột, tóm tắt danh sách ls; AI = Qwen trên máy dịch/tóm tắt tự động; nút "Dịch AI" mỗi kết quả.
- Thanh điều hướng dưới (đen trắng, ẩn khi mở bàn phím); thanh bên chỉ còn trò chuyện mới + lịch sử. Màn Bộ nhớ mới (xem điều AI nhớ, dạy AI, quên) — chuyển từ Cài đặt sang.
- Cổng: /run-stop; ShellSession giữ biến export (bỏ biến PWD/SHLVL/A05_*); tối đa 1800 s. Cần `ai-on --update --allow-run` trên điện thoại.
- Kiểm thử: app 55/55 PASS (3 bỏ qua có chủ đích; mới: TerminalAgent, CommandHelp, OutputTranslator, chuyển đổi quyền cũ bằng Robolectric); cổng 25/25 PASS; đầu-cuối với cổng thật: export giữ được, dừng lệnh OK (stopped=true, không chạy phần sau). Ảnh: docs/screenshots/a05.7-terminal-bo-nho.png (menu lệnh/menu + là cửa sổ nổi, ảnh chụp tự động không chụp được).
- APK v1.3-a05.7, 8.235.211 byte, SHA-256 aff9ffb4ea274466…, apksigner OK. Chưa LIVE. Rủi ro: Qwen 1.7B có thể đề xuất lệnh chưa đúng → giữ "hỏi trước mỗi lệnh"; GPT làm tác vụ nhiều bước tốt hơn.

### A05.8 — Đọc dự án và sửa mã trên máy (16/12/2026, Claude) — TESTED
- Yêu cầu Tín: "Tiếp tục với đọc dự án và chỉnh sửa mã". Quyền "Đọc tệp dự án" và "Ghi và sửa mã" nay khả dụng.
- Kho mã có 2 thẻ: **Trên máy** (mặc định) | GitHub. Trên máy: duyệt thư mục Termux (~) và bộ nhớ máy (/storage/emulated/0), ẩn/hiện tệp ẩn; xem tệp có số dòng; "Hỏi AI" (tệp, ≤1500 ký tự) và "Hỏi AI về thư mục" (danh sách + đầu README) gửi vào chat.
- **Sửa tay**: trình sửa đơn giản (≤100 KB), Lưu/Hủy, hỏi trước khi bỏ thay đổi.
- **Sửa bằng AI**: nhập yêu cầu + chọn dòng (mặc định đoạn ~1100 ký tự, tối đa 1400) → AI (Qwen hoặc GPT theo chế độ đang chọn) viết lại đoạn đó → app hiện khác biệt (− dòng bỏ gạch ngang, + dòng mới nền xám) → "Ghi vào tệp" / "Sửa thêm" / "Bỏ". Cảnh báo khi đoạn AI trả về ngắn bất thường (có thể bị cắt).
- Ghi tệp: cần quyền "Ghi và sửa mã" (hỏi khi dùng lần đầu); nếu ô "Xóa hoặc ghi đè tệp" bật thì hỏi lại trước khi ghi. Cổng kiểm tra mã băm: tệp bị sửa nơi khác sau khi mở → từ chối (409). Bản cũ luôn sao lưu vào ~/.a03/backups/<thời gian>/…; hai lần lưu cùng giây không đè nhau.
- Cổng: /fs/list, /fs/read (≤200 KB, phát hiện tệp nhị phân), /fs/write (ghi nguyên tử, giữ quyền tệp); chỉ trong ~ và /storage/emulated/0 (chặn ../ và liên kết ra ngoài); dùng chung công tắc --allow-run. Mỗi lần ghi in "A05_WRITE: … (sao lưu: …)" trong Termux.
- Kiểm thử: app 61/61 PASS (2 bỏ qua có chủ đích; mới: CodeEditTest — dải dòng, áp dụng, khác biệt, giới hạn 2000 ký tự); cổng 28/28 PASS; đầu-cuối với cổng thật: tạo tệp mới, sửa có sao lưu, chặn ghi đè khi tệp đổi (409), chặn /etc/passwd, ghi 150 KB OK. Ảnh: docs/screenshots/a05.8-kho-ma-tren-may.png.
- APK v1.3-a05.8, 8.302.419 byte, SHA-256 6826c03c29716fa8…, apksigner OK. Chưa LIVE. Cần `ai-on --update --allow-run` để có /fs.
- Giới hạn: AI sửa từng đoạn ≤1400 ký tự (giới hạn mô hình trên máy); chưa ghi lên GitHub (commit/push) từ app — làm sau (cần token quyền ghi hoặc git trong Terminal).

### A05.9 — Tệp lớn + báo cổng cũ (16/12/2026, Claude) — TESTED
- LIVE 22:26 (ảnh Tín): A05.8 đã cài; GitHub → PROJECT_TASKS.md 350,5 KB báo "Tệp quá lớn (giới hạn 200 KB)".
- LIVE 22:29 (ảnh Tín): Trên máy → "~ Termux" / "Bộ nhớ máy" báo "Không tìm thấy tệp/thư mục", nhấp nháy. Nguyên nhân: cổng trên máy còn bản A05.7 (chưa `ai-on --update`), cổng cũ trả 404 cho đường dẫn lạ nên app hiểu nhầm.
- Sửa: cổng trả lỗi riêng `no_such_path` khi tệp không có; app gặp 404 khác/không kết nối/chưa --allow-run → hiện thẻ "Cổng Termux trên máy là bản cũ" + lệnh `ai-on --update --allow-run` (nút Sao chép) + "Kiểm tra lại".
- Tệp lớn: GitHub mở tới 1 MB (giới hạn của GitHub API), cổng /fs/read tới 1 MB. Tệp dài chia trang (300 dòng/20 KB, không cắt giữa khối ```), nút ‹ › và "Trang sau", ô "Tìm trong tệp" (bỏ dấu, không phân biệt hoa thường; "Tiếp" tìm lần sau). Trên máy: ô tìm nhảy tới dòng.
- Hỏi AI về tệp dài: AI đọc ~1500 ký tự **khớp câu hỏi nhất** (tìm theo từ khóa, bỏ dấu, cặp từ tiếng Việt); không khớp thì đọc từ trang/dòng đang xem. Tạo đoạn trích chạy ngoài luồng giao diện.
- Kiểm thử: app 67/67 PASS (2 bỏ qua có chủ đích; mới FileContextTest 6 ca), chạy cùng cổng thật (đọc/ghi/sao lưu/409/ngoài thư mục/thư mục không có → "Không tìm thấy" không bật thẻ cập nhật); cổng 29/29 PASS (đọc 350 KB OK, 1,1 MB báo quá lớn).
- APK v1.3-a05.9, 8.325.711 byte, SHA-256 df6727f141b98ece…, apksigner OK. Chưa LIVE.
- Quyết định Tín 22:2x: Google Drive làm theo **Cách 1 (rclone qua Termux)** — đang làm tiếp.

### Cổng: khởi động lại không bị kẹt cổng 18788 (16/12/2026, Claude) — TESTED
- LIVE 22:35 (ảnh Tín): app a05.9 đã cài; Ctrl+C cổng cũ (bản A05.6, còn lỗi BrokenPipe) rồi `ai-on --update --allow-run` → "Cổng 18788 đang được dùng". Nguyên nhân: kiểm tra cổng cũ coi socket TIME_WAIT (còn ~60 giây sau khi model dừng) là "đang dùng"; ngoài ra đóng phiên Termux/kill không dừng model → model sót chạy ngầm.
- Sửa cổng: kiểm tra cổng bằng SO_REUSEADDR (bỏ qua TIME_WAIT); nếu có llama-server **do cổng A03 tạo** còn sót (cùng người dùng, --port 18788, khóa trong thư mục a03-llama-) thì dừng nó (in `A05_CLEANUP`), chờ tối đa 10 giây; chương trình khác giữ cổng → không đụng, báo cách xử lý. SIGTERM/SIGHUP (đóng phiên Termux) giờ dừng cổng như Ctrl+C và tắt model.
- `ai-on --update` giờ cập nhật cả lệnh ai-on rồi chạy tiếp bằng bản mới (đã mô phỏng: thay tệp + chạy lại đúng tham số).
- Kiểm thử: cổng 31/31 PASS (mới: TIME_WAIT không chặn, chỉ dừng model của mình, để yên chương trình lạ); đầu-cuối với llama-server giả: dọn model sót → READY; dừng bằng TERM/HUP/INT → không sót model, khởi động lại ngay sau 3 giây OK cả 3 lần. App không đổi (vẫn a05.9).

### A05.10 — AI tự đọc & sửa dự án (16/12/2026, Claude) — TESTED
- Yêu cầu Tín: "Làm AI tự đọc dự án và kể cả chỉnh".
- Chat → "+" → **AI tự đọc & sửa dự án** (cần quyền "Đọc tệp dự án"; tắt Terminal/Web khi bật). Làm trong thư mục đang mở ở Kho mã → Trên máy (chưa mở thì ~). Chip "AI đọc & sửa: <thư mục>".
- AI dùng 5 hành động: LIST (xem thư mục), READ tệp từ-đến (có số dòng, ~900 ký tự/lượt), FIND (tìm tên tệp + nội dung, bỏ dấu), EDIT tệp từ-đến + khối mã, CREATE tệp + khối mã. Tối đa 10 bước, 3 lần ghi mỗi câu hỏi. Mỗi bước hiện 1 dòng trong chat; mỗi lần ghi hiện khác biệt (```diff) + nơi sao lưu.
- An toàn: chỉ trong thư mục dự án (chặn ../, ~/khác, đường dẫn tuyệt đối ngoài); phải READ trước khi EDIT, tệp đổi sau khi đọc → bắt đọc lại; mỗi lần ghi hiện hộp thoại khác biệt "Ghi / Bỏ qua" (tắt được: Quyền → "AI tự sửa tệp dự án", mặc định BẬT); bấm Ghi khi chưa có quyền "Ghi và sửa mã" sẽ bật quyền đó; Bỏ qua → AI dừng. Bản cũ luôn sao lưu ~/.a03/backups.
- Cổng: thêm /fs/search (bỏ qua thư mục ẩn/build/node_modules, liên kết, tệp nhị phân, >1 MB; tối đa 3000 tệp, 40 kết quả, 8 giây). Cần `ai-on --update --allow-run`.
- Mã: `ProjectAgent.kt` (ProjectAction, ProjectAgent, ProjectRunner), MainActivity.runProject, ChatScreen (+ menu/chip), LocalFilesView (DiffRow, EditConfirmDialog), Permissions (AI_EDIT_FILE), LocalFiles.search.
- Kiểm thử: app 72/72 PASS (2 bỏ qua có chủ đích; mới ProjectAgentTest 5 ca gồm 1 ca chạy thật với cổng: AI giả LIST→READ→FIND→EDIT→CREATE→EDIT chưa đọc→LIST ra ngoài→trả lời; kiểm nội dung tệp, sao lưu, mọi lượt ≤2000 ký tự; ca từ chối ghi → dừng, tệp không đổi); cổng 32/32 PASS.
- APK v1.3-a05.10, 8.367.599 byte, SHA-256 486a0c340cca0095…, apksigner OK. Chưa LIVE.
- Giới hạn: mỗi lượt AI chỉ thấy ~900 ký tự tệp (giới hạn 2000 ký tự/tin của cổng); Qwen 1.7B dễ sai cú pháp hành động, nên dùng GPT; mỗi bước là 1 lượt GPT (giới hạn --gpt-limit mặc định 20 lượt/phiên cổng).
- LIVE 22:46 (ảnh Tín): một phiên Claude khác ("Xây dựng dự án AI", môi trường Default) không thấy A05 vì A05 nằm ở nhánh `claude/ui-chatgpt-20261216` của AI-Offline-Android, không phải nhánh mặc định (tìm mã GitHub chỉ quét nhánh mặc định).
- Tín muốn đưa APK lên GitHub Releases: phiên Claude không được phép tạo Release (HTTP 403 "not permitted for this session type"). Tín tự tạo Release `a05.10` trên web GitHub (nhánh `claude/ui-chatgpt-20261216`, đính kèm APK, SHA-256 486a0c340cca0095b027b1d55c9991d3fc3f64bf89be71cef0445e6aa4270f14). Mã A05.10 đã ở commit b37e6bd.
- GIT-VERIFIED 23:05: Tín đã tạo Release `a05.10` (Pre-release) — https://github.com/tranxuantin123/AI-Offline-Android/releases/tag/a05.10 ; tag trỏ b0cab98 (= b37e6bd + 1 commit tài liệu, mã giống hệt); tệp AI-Offline-Android-A05-UI.10.apk 8.367.599 byte, sha256 khớp 486a0c34…0f14 (kiểm qua GitHub API).

### A05.11 — Đổi tên "A XT AI" (GPT) + build lại bằng khóa cũ (16/12/2026, Claude) — TESTED
- GPT đổi tên app thành **A XT AI** + biểu tượng nhiều màu (nhánh gpt/rename-a-xt-ai, gpt/a05-multicolor-icon-20261216, dev/gpt/fix-a05-sdk-20261216; Tín gộp vào nhánh này qua PR #3, #4 → 73e36e0).
- LIVE 23:51 (ảnh Tín): APK A XT AI do GPT build báo "gói xung đột với một gói hiện có" = khác khóa ký (cùng package com.example.aioffline.a05ui).
- Claude build lại từ 73e36e0 bằng khóa cũ (chứng chỉ SHA-256 a420f913…3b1a, giống A05.5→A05.10) → cài đè được, giữ dữ liệu. Thêm: câu "bạn là ai" ngoại tuyến đổi sang tên mới.
- Kiểm thử: app 72/72 PASS (2 bỏ qua), chạy cùng cổng thật. APK v1.3-a05.11, nhãn "A XT AI", 8.383.054 byte, SHA-256 9894d61bf083e8c4ac63d8e759d2a8f7af1128c1d6390baf7dfdf88bf124cb43. Chưa LIVE.
- RỦI RO KHÓA KÝ: khóa chỉ nằm trong máy chủ phiên Claude này (debug.keystore). Máy chủ bị thu hồi → mất khóa → mọi bản sau phải gỡ app (mất dữ liệu). Claude đã gửi tệp khóa cho Tín cất riêng (KHÔNG đưa lên GitHub công khai). GPT/CI không tự build APK để cài đè cho tới khi có khóa chung (bí mật GitHub Actions khi Tín sửa thanh toán).

### LIVE 06:36 17/12 (ảnh Termux của Tín): thử Qwen3.5-122B-A10B BF16 (5 tệp, ~244 GB) trên điện thoại
- Vulkan (`--device Vulkan0 -ngl 8 --cpu-moe`): sập sau 5 phút 24 giây — `vk::Device::createComputePipeline: ErrorUnknown` (driver GPU không dựng được pipeline).
- CPU (`--device none -ngl 0 -t 6 -c 256 --mmap`): cần 233.172 MiB, máy có 15.151 MiB RAM → chạy bằng đọc thẳng từ bộ nhớ trong; ra "1+1=2" nhưng nạp 75 giây, đọc lệnh 18,9 giây/token, sinh 38,9 giây/token (0,03 token/giây) → ~1 giờ cho câu trả lời 100 token. Không dùng được cho app (cổng giới hạn 256 token, app sẽ hết thời gian chờ).
- Đánh giá Claude: nghẽn ở tốc độ đọc bộ nhớ trong (mỗi token phải đọc ~20 GB trọng số đang dùng), thêm luồng (-t 8) không giúp. Giữ Qwen3 1.7B cho chế độ ngoại tuyến; muốn mạnh hơn thì chọn mô hình lượng tử Q4 có tệp GGUF ≤ ~8 GB (vừa RAM) và chọn bằng `A05_MODEL=<đường dẫn> ai-on --allow-run`; câu hỏi khó dùng chế độ GPT.

### A05.12 — Hợp nhất PR #5 của GPT (tạo dự án, kiểm thử, tiếp tục) + ký khóa cũ (17/12/2026, Claude) — TESTED
- PR #5 (GPT, nhánh gpt/a05-project-builder-20261217, 281dccf + 92ad43b): PLAN/NEW/MKDIR/TEST (python/node cố định, luôn hỏi xác nhận, cần quyền chạy Termux, 120 giây), 24 bước/10 thay đổi/3 kiểm thử; checkpoint theo cuộc trò chuyện, nhắn "Tiếp tục" để làm tiếp; cổng thêm /fs/mkdir, llama-server chạy CPU (--device none -ngl 0).
- Claude review: an toàn (không chạy shell tùy ý, mkdir chặn ../tuyệt đối/symlink, không ghi đè thư mục có sẵn). Sửa 1 lỗi: TEST python dùng lại bản biên dịch cũ (__pycache__) khi tệp sửa cùng giây và cùng kích thước → báo FAIL sai sau khi đã sửa. Đổi thành `python -B -m unittest discover -v` (không ghi/không dựa .pyc mới). Thêm kiểm thử thật qua cổng: AI viết hàm sai → TEST FAIL (thấy AssertionError) → READ/EDIT → TEST PASS.
- Ghi chú: lượt sau mỗi bước còn ~540–900 ký tự cho kết quả (quy tắc dài hơn); mỗi bước = 1 lượt GPT (mặc định 20 lượt/phiên cổng) nên 24 bước có thể vượt giới hạn GPT.
- Kiểm thử: app 77/77 PASS (2 bỏ qua có chủ đích) chạy cùng cổng thật; cổng 33/33 PASS. APK v1.3-a05.12 "A XT AI", 8.625.008 byte, SHA-256 7155b51b7311fdff50904049a93baa56836735b674cbe83f65fc5033ae0f7837, chứng chỉ a420f913…3b1a (cài đè được). Chưa LIVE. Cần `ai-on --update --allow-run`.

### A05.13 — Hiểu lệnh lập trình gõ sai chính tả ("sữa mã") (17/12/2026, Claude) — TESTED
- Lỗi (ảnh Tín, chế độ Ngoại tuyến): gõ "sữa mã" (ý "sửa mã") → Qwen hiểu là sữa uống, trả lời bịa.
- Sửa: `ChatIntent.kt` mới. Lệnh ngắn chỉ gồm từ quen (≤8 từ, không xuống dòng/```/dấu `:`) như "sữa mã", "sua ma", "xửa lỗi", "fix bug", "đọc dự án", "tạo app" → app tự trả lời hướng dẫn (nguồn "A XT AI • hướng dẫn") kèm nút **Bật AI đọc & sửa dự án** và **Mở Kho mã** (mở Bộ nhớ máy), không gọi mô hình. Chỉ khi chưa bật AI đọc & sửa/Terminal và không đính kèm tệp.
- Câu dài hơn: tự sửa "sữa/sua/xửa" + mã/lỗi/code/tệp/dự án… thành "sửa …" ("sua ma" → "sửa mã"; "mà" không bị đổi) trước khi gửi mô hình/web; nhãn nguồn thêm "• hiểu là “…”".
- Cổng: lời dặn hệ thống thêm "ứng dụng A XT AI giúp lập trình; "mã" thường là mã nguồn; hiểu câu sai chính tả/không dấu theo ngữ cảnh lập trình". Áp dụng cho cả Qwen và GPT.
- Kiểm thử: app 83/83 PASS (bỏ qua có chủ đích: kiểm thử cần internet) chạy cùng cổng thật; ChatIntentTest 6 (gồm câu thường không bị bắt: "sữa mẹ có tốt không", "sửa lỗi chính tả", "sửa mà không được"; chữ tổ hợp NFD); cổng 34/34 PASS. APK v1.3-a05.13 "A XT AI", 8.413.030 byte, SHA-256 dd3171e3a6cd364454d3029790e0ec3f92b8c85700937d7f9ac25b38866e5476, chứng chỉ a420f913…3b1a (cài đè được). Chưa LIVE. Cần `ai-on --update --allow-run` để cổng có lời dặn mới.

### LIVE 10:15 17/12 (ảnh Termux của Tín)
- Tín tự vá `~/a03_gateway.py` chạy CPU (`--device none -ngl 0`, giống bản cổng mới) rồi chạy `A05_MODEL=…qwen3-1.7b-q4_k_m.gguf A05_THREADS=6 ai-on --allow-run`: cổng sẵn sàng, 3 lượt chat cục bộ, chữ đầu 0,4–2,8 giây, xong 3,1–4,7 giây → LIVE-VERIFIED cổng + Qwen 1.7B chạy CPU.
- Tín gõ `ai-on --update --allow-run` ngay trong phiên đang chạy cổng → lệnh không chạy (chỉ là chữ nhập vào cổng). Cần Ctrl+C trước. Lưu ý: không đặt `A05_MODEL` thì ai-on chọn tệp .gguf lớn nhất trong Download (có thể là Qwen3.5-122B) → luôn giữ `A05_MODEL=…qwen3-1.7b…`.
- 10:47: Tín Ctrl+C rồi chạy `A05_MODEL=…qwen3-1.7b… A05_THREADS=6 ai-on --update --allow-run` → cổng READY lại. Tín kiểm tra `grep -c "A XT AI" ~/a03_gateway.py` = 1 → LIVE-VERIFIED: điện thoại đã chạy cổng mới (lời dặn A05.13). Chờ Tín thử "sữa mã" trên app A05.13.

### LIVE 10:51 17/12 (ảnh app của Tín) — A05.13
- Gõ "sữa mã" → app tự hướng dẫn + nút "Bật AI đọc & sửa dự án"/"Mở Kho mã"; bấm nút → "Đã bật AI đọc & sửa" → LIVE-VERIFIED.
- Gõ "sữa" kèm đính kèm "Thư mục: ~/A03_BF16" khi đang bật AI đọc & sửa → Qwen hiểu là "sửa" (nhờ lời dặn cổng mới) nhưng hỏi lại "Anh muốn sửa gì?"; tin nhắn đi đường chat thường vì có đính kèm (lỗi A05.13: đính kèm được ưu tiên hơn chế độ dự án).
- Tín: "Sao ko đc như bạn tự đọc tự hiểu nó là mã gì" → muốn AI tự đọc dự án, không hỏi lại.

### A05.14 — AI tự đọc dự án, tự nhận ra mã gì (17/12/2026, Claude) — TESTED
- Đang bật "AI đọc & sửa": đính kèm thư mục/tệp từ Bộ nhớ máy giờ đi vào AI dự án (tệp đang mở được ghi vào nhiệm vụ). Đính kèm GitHub/Terminal vẫn đi chat thường.
- `ProjectScan.kt` mới: app tự quét thư mục (không cần mô hình) → loại dự án (Python, Node.js, Android/Gradle, Kotlin, Web…), số tệp mã, tệp chính (README, requirements/package.json, main/app/index…), có kiểm thử không và lệnh TEST nên dùng. Mỗi lượt dự án mới: app báo "Đã đọc thư mục: …" trong chat và đưa dòng "Nhận diện: …" vào đầu lời nhắc cho AI.
- Lệnh mơ hồ ("sữa", "sửa mã", "sửa dự án này", "fix code"): không hỏi lại nữa, AI tự tìm hiểu: READ README/tệp chính → TEST nếu có → sửa lỗi rõ ràng, nếu không chắc thì chỉ báo dự án làm gì + lỗi + đề xuất. Thư mục không có mã (vd ~/A03_BF16 chỉ chứa .gguf) → báo ngay, không gọi mô hình.
- Kiểm thử: app 87/87 PASS (bỏ qua có chủ đích: cần internet) chạy cùng cổng thật; ProjectScanTest 3, ChatIntentTest 7. APK v1.3-a05.14, 8.651.720 byte, SHA-256 c688c9f4d8499c4574f65b0343107037e3a4de012a3bc45611e0d5456f186e53, chứng chỉ a420f913…3b1a (cài đè được). Không đổi cổng. Chưa LIVE.
- Giới hạn: Qwen 1.7B ngoại tuyến nhỏ, lời nhắc ≤2000 ký tự, trả lời ≤256 token → hiểu dự án ở mức cơ bản; dự án lớn/khó nên chọn chế độ GPT.

### LIVE 11:34 17/12 (ảnh app của Tín) — Terminal trong app chạy llama trực tiếp
- Tại /storage/emulated/0/Download, Tín chạy llama (mô hình chưa rõ tên, n_ctx 1024, n_predict 48, temp 0) với lệnh "Write a Python function that adds two numbers." → viết đúng hàm `add_numbers`. Mã thoát 0, 15,7 giây; nạp 2,25 giây; đọc lệnh 7,55 token/giây; sinh 5,46 token/giây.
- LIVE-VERIFIED: Terminal trong app chạy lệnh dài (>15 giây) qua cổng, hiện kết quả + nút "Dịch AI"/"Hỏi AI".
- Đánh giá: sinh chậm hơn Qwen3 1.7B trong cổng (3–5 giây/lượt chat) → 256 token ≈ 50 giây/bước; AI đọc & sửa (nhiều bước) sẽ rất chậm nếu dùng mô hình này. Mô hình: `Qwen2.5-Coder-7B-Instruct-Q4_K_M.gguf` (lệnh `llama-completion … --device none -ngl 0 -t 6 -c 1024 -n 48 --temp 0`).

### A05.15 — Hợp nhất PR #6 của GPT: Qwen GGUF chạy trực tiếp trong app (JNI, CPU ARM64) + ký khóa cũ (17/12/2026, Claude) — TESTED
- PR #6 (GPT, nhánh dev/gpt/a06-native-qwen-20261217, c6bc960 + 72c8713, dựa trên A05.14): llama.cpp b9590 (d2462f8, ghim SHA) biên dịch vào `libaxt_qwen.so` arm64; nhập GGUF qua bộ chọn tệp (sao chép vào bộ nhớ riêng app, ≤8 GiB, kiểm tra chữ GGUF, đủ dung lượng); 2 ô mô hình: trò chuyện + lập trình (câu hỏi lập trình/dự án/Terminal dùng ô lập trình); chỉ nạp 1 mô hình, kiểm tra RAM; n_ctx 4096, ≤6 luồng, 512/768 token, hạn 180 giây; Cài đặt → "Qwen trong ứng dụng" (Trực tiếp/Termux, Giải phóng RAM). Chỉ Qwen2/Qwen3. Dự án/Terminal vẫn cần cổng Termux để đọc/sửa tệp, chạy lệnh.
- Claude review: an toàn (không mạng, không nhúng mô hình, khóa luồng, chuỗi UTF-8 qua byte, chặn token điều khiển trong lời người dùng). Sửa 2 chỗ: (1) hết 180 giây khi đang viết → trả phần đã viết thay vì báo lỗi và bỏ hết (mô hình 7B ~5,5 token/giây, 768 token có thể quá hạn); (2) lời dặn hệ thống của Qwen trong app thêm "“mã” là mã nguồn, hiểu câu sai chính tả theo ngữ cảnh lập trình" như cổng.
- Build trên máy Claude: cài NDK 28.2.13676358 + CMake 3.22.1, `bash scripts/a06/prepare-llama.sh`, `gradle -Pa05Native=true :app:testUiTestUnitTest :app:assembleUiTest`. Kiểm tra: .so có 4 hàm JNI, chỉ phụ thuộc thư viện hệ thống (liblog, libandroid, libm, libdl, libc); có giấy phép llama.cpp.
- Kiểm thử: app 92/92 PASS (bỏ qua có chủ đích: cần internet) chạy cùng cổng thật. APK v1.3-a05.15 "A XT AI", native arm64-v8a, 13.711.517 byte, SHA-256 2657bd92d9035639fb6880a587a2607da8842122444db07e34f65467c8fbe597, chứng chỉ a420f913…3b1a (cài đè được). Không đổi cổng. Chưa LIVE (cần thử trên RedMagic: nhập GGUF, Trực tiếp, chat, RAM/nhiệt).
- LIVE 11:48 17/12: Tín gõ "1+1 bằng mấy" → "1+1 bằng 2.", nguồn "AI ngoại tuyến" = vẫn đi qua cổng Termux (Qwen trong app sẽ ghi "AI trong ứng dụng"). Chưa nhập GGUF/chưa chọn Trực tiếp, hoặc chưa cài A05.15. Chờ ảnh Cài đặt (phiên bản + mục "Qwen trong ứng dụng"; mục này ẩn nếu thư viện native không nạp được).
- LIVE 11:49 17/12: Cài đặt hiện mục "Qwen trong ứng dụng" (mục này chỉ hiện khi `libaxt_qwen.so` nạp được) → LIVE-VERIFIED: thư viện native A05.15 nạp được trên RedMagic. Trạng thái "Hiện dùng Termux", chưa nhập GGUF nên nút "Trực tiếp" còn mờ (đúng thiết kế). Cổng Termux xanh, mô hình Termux sẵn sàng. Bước tiếp: Tín nhập GGUF trò chuyện.
- LIVE 11:52 17/12: bộ chọn tệp Android không tìm thấy .gguf bằng ô tìm kiếm (Android không lập danh mục loại tệp này) → phải duyệt ≡ → bộ nhớ trong → Download. Nhập `qwen3-1.7b-q4_k_m.gguf` thành công: "Qwen trò chuyện: 1.19 GiB", "Đã nhập GGUF", nút Trực tiếp sáng → LIVE-VERIFIED nhập GGUF qua SAF. Chờ: bấm Trực tiếp + chat.
- LIVE 11:53 17/12: bấm Trực tiếp, chat "1+1 bằng mấy" → "1+1 bằng 2.", nguồn "AI trong ứng dụng" → LIVE-VERIFIED: Qwen3 1.7B chạy trực tiếp trong app A05.15 (JNI, CPU) trên RedMagic. Còn chờ: thử khi tắt Termux, câu tiếng Việt dài/nhiều lượt, ô lập trình Coder 7B, RAM/nhiệt.
- LIVE 11:54 17/12: nhập Qwen2.5-Coder-7B vào ô lập trình thành công: "Qwen lập trình: 4.36 GiB"; "Qwen trò chuyện: 1.19 GiB • đã nạp"; chế độ Trực tiếp. Cổng Termux, mô hình Termux, Termux Bridge (HTTP 200) vẫn xanh. Chờ: câu hỏi lập trình (chuyển sang 7B), thời gian trả lời.
- LIVE 11:56 17/12: "viết hàm python kiểm tra số nguyên tố" → hàm `kiem_tra_so_nguyen_to` đúng (n<=1 False, thử chia tới √n) + giải thích tiếng Việt, khối mã có nút Sao chép, nguồn "AI trong ứng dụng" (câu lập trình → ô Coder 7B). Từ ảnh Cài đặt 11:54:56 đến ảnh trả lời 11:56:08 ≈ 70 giây gồm cả lúc gõ → LIVE-VERIFIED Coder 7B trong app. Hạn chế thấy rõ: chưa hiện từng chữ khi chờ.

### A05.16 — Hiện từng chữ + Dừng, thời gian xử lý, Bộ nhớ vào menu, nhớ cài đặt, giọng nói (17/12/2026, Claude) — TESTED
- Yêu cầu Tín: "Làm mục một (hiện từng chữ Qwen trong app) và thêm hiện thời gian xử lý, thanh menu bỏ phần Bộ nhớ ra, các thay đổi như tìm kiếm trên web thoát ra vô lại vẫn giữ nguyên, phần chat cũng vậy, vẫn chưa có xử lý ảnh và giọng nói".
- Qwen trong app hiện từng chữ: JNI gọi `QwenListener.onText(byte[])` sau mỗi token (Kotlin bỏ ký tự UTF-8 chưa đủ byte: `Utf8.complete`); `QwenNative.cancel()` (biến atomic, kiểm tra cả khi đọc lệnh) → trả phần đã viết.
- Nút Gửi thành nút **Dừng** khi AI đang trả lời (mọi nguồn: Qwen trong app, cổng Termux, Dự án, Terminal): giữ phần đã viết, nhãn "Đã dừng • x giây"; lời trả lời muộn của lượt cũ bị bỏ qua (số lượt); Dự án/Terminal gọi /run-stop.
- Thời gian xử lý: lúc chờ hiện "Đang xử lý · 12 giây"; dưới câu trả lời thêm "• 12 giây" (lưu cùng nhãn nguồn).
- Thanh dưới còn Chat, Terminal, Kho mã, Cài đặt; "Bộ nhớ" chuyển vào menu ≡ (thanh bên).
- Nhớ sau khi thoát app: chế độ (Offline/GPT/Tự động), Tìm trên web, AI dùng Terminal, AI đọc & sửa, cuộc chat đang mở (`UiPrefs`).
- Giọng nói: nút mic ở ô nhập (màn hình nói của Android, tiếng Việt, ưu tiên ngoại tuyến; chữ vào ô nhập để xem trước khi gửi); nút loa dưới câu trả lời đọc to bằng Text-to-speech tiếng Việt (bỏ khối mã, liên kết; chia đoạn), bấm lại để dừng; báo nếu máy chưa có giọng Tiếng Việt.
- Ảnh: chưa làm — chờ Tín chọn cách (đọc chữ trong ảnh ngoại tuyến / mô hình nhìn ảnh Qwen-VL trong app / gửi GPT).
- Kiểm thử: app 96/96 PASS (bỏ qua có chủ đích: cần internet) chạy cùng cổng thật; VoiceAndTimingTest 4 (UTF-8 cắt giữa ký tự ở mọi vị trí, nhãn thời gian, văn bản đọc, chia đoạn). Ảnh render Robolectric: menu có Bộ nhớ, ô nhập có mic, câu trả lời có loa, thanh dưới 4 mục. APK v1.3-a05.16 native arm64, 13.475.546 byte, SHA-256 8cc500df020b5aa162f4471a12d247732eff42f95e9d22be1914cb0b8f963d3d, chứng chỉ a420f913…3b1a (cài đè được); .so có 5 hàm JNI. Chưa LIVE.

### Quyết định 17/12 (Tín: "Cách nào ok" → Claude chọn)
- AI tự build APK: qua GitHub Actions (AI đẩy mã → Actions build APK đầy đủ có Qwen native, ký khóa cũ từ GitHub Secrets → app tải về cài). Chưa làm; cần Tín đồng ý lưu khóa ký vào GitHub Secrets (mã hóa, không công khai).
- Ảnh: đọc chữ trong ảnh ngoại tuyến (ML Kit, có tiếng Việt) trước; Qwen-VL/GPT để sau.

### A05.17 — Đọc chữ trong ảnh (17/12/2026, Claude) — TESTED
- "+" → "Ảnh: đọc chữ trong ảnh": bộ chọn ảnh Android (không cần quyền) → ML Kit Text Recognition v2 (mô hình nằm trong APK, chạy trên máy, chữ Latin gồm tiếng Việt) → đính kèm "Ảnh: N ký tự chữ" cho câu hỏi kế tiếp; lời nhắc gửi AI ≤2000 ký tự (chữ ≤1500, báo "đã cắt bớt"). AI không thấy hình, chỉ thấy chữ. Báo "Không thấy chữ trong ảnh." / "Không đọc được ảnh này.".
- `ChatAttachment.needs` cho phép null (nội dung người dùng tự chọn, không cần quyền AI).
- Riêng tư: ML Kit mặc định gửi thống kê sử dụng ẩn danh về Google (Google Data Transport); manifest gỡ `TransportBackendDiscovery` (tools:node="remove") → không có nơi gửi, sự kiện bị bỏ trước khi lưu. Đã kiểm tra manifest gộp không còn backend.
- APK tăng từ ~13,5 MB lên 27,9 MB (thư viện đọc chữ ML Kit ~11 MB + mô hình), lớn hơn ước tính 4 MB ban đầu.
- Kiểm thử: app 98/98 PASS (bỏ qua có chủ đích: cần internet) chạy cùng cổng thật; ImageTextTest 2. APK v1.3-a05.17 native arm64, 27.882.895 byte, SHA-256 a769c24be5fdf05e97d3340d45ffb660aa2cb4641634600b530b2f59beb02dd6, chứng chỉ a420f913…3b1a (cài đè được). Chưa LIVE.

### 17/12: Tín đồng ý lưu khóa ký A05 vào GitHub Secrets → workflow `a05-apk.yml` (DEVELOPMENT)
- Máy chủ Claude không ghi được Secrets (proxy chặn đường dẫn GitHub Actions, HTTP 403) → Tín tự thêm secret `A05_KEYSTORE_B64` (base64 của tệp khóa, Claude gửi tệp .txt riêng cho Tín, KHÔNG đưa vào kho).
- `.github/workflows/a05-apk.yml`: chạy khi đẩy lên `claude/ui-chatgpt-20261216` hoặc `ai/**` (bỏ qua thay đổi chỉ docs/md) hoặc bấm Run workflow; không chạy cho pull request. Giải mã khóa vào ~/.android/debug.keystore, kiểm tra chứng chỉ = a420f913…3b1a (sai thì dừng), build `-Pa05Native=true` + kiểm thử, xóa khóa, kiểm tra chữ ký + thư viện Qwen, đăng APK lên bản phát hành thử nghiệm `apk-<nhánh>` (tệp `A-XT-AI-<nhánh>.apk`, tải công khai không cần đăng nhập).
- Đã thử bước kiểm tra khóa trên máy Claude: OK. Chưa chạy trên GitHub (chờ secret). Bước sau: app tải APK từ bản phát hành này để cài; AI dự án đẩy mã lên nhánh `ai/*` để build.

### 17/12 15:49: Tín đã thêm secret `A05_KEYSTORE_B64` (GIT-VERIFIED một phần)
- Lần chạy đầu của `a05-apk.yml` (commit a7cb5d2, 05:42 UTC) lỗi đúng chỗ dự kiến: "Chưa có secret A05_KEYSTORE_B64" → bước kiểm tra khóa hoạt động. GitHub Actions chạy được (không còn bị khóa thanh toán).
- Claude đọc kết quả qua API check-runs công khai (không qua đường dẫn Actions bị proxy chặn).
- Nâng `actions/checkout` và `actions/setup-java` lên v5 (Node 24, hết cảnh báo) → đẩy lên để workflow tự chạy lại với secret.
- Chờ: bản phát hành `apk-claude-ui-chatgpt-20261216` xuất hiện; Claude kiểm tra chứng chỉ APK tải về = a420f913…3b1a.

### 17/12 09:00: CI lần 2 lỗi + A05.18 "Cập nhật ứng dụng" (TESTED trên máy Claude)
- CI commit 0f4afb8: job `apk` lỗi sau 4 phút, log chỉ có "exit code 1" (proxy chặn xem log Actions). Job `a05-native` của GPT (android.yml) cũng lỗi ở bước dài (dòng 19766), trong khi cùng mã ở a7cb5d2 thì đạt → chưa rõ nguyên nhân, cần annotation.
- Sửa workflow `a05-apk.yml`: giải mã khóa vào $RUNNER_TEMP và đưa đường dẫn cho Gradle qua A05_KEYSTORE (signingConfig `a05` rõ ràng, không phụ thuộc vị trí debug.keystore); báo lỗi rõ khi secret dán thiếu; bước "Explain failure" ghi kiểm thử lỗi + dòng lỗi Gradle thành annotation; ghi dòng ẩn `axt:commit=…;time=…;run=…` vào ghi chú bản phát hành cho app đọc.
- Mô phỏng bước khóa trên máy Claude: secret đúng → qua; secret cắt cụt → báo "không phải khóa A05". PASS.
- App A05.18: Cài đặt → Cập nhật ứng dụng (tự kiểm tra khi mở Cài đặt; Tải bản mới / Dừng tải / Cài đặt). Tệp: AppUpdate.kt, ui/UpdateSettings.kt, uiTest/AndroidManifest.xml (+REQUEST_INSTALL_PACKAGES, FileProvider), uiTest/res/xml/update_paths.xml, build.gradle.kts (BuildConfig GIT_COMMIT/GIT_TIME/UPDATE_TAG, signingConfig a05), AppUpdateTest (4), ScreenshotTest (ảnh 4b).
- Kiểm thử: 102/102 JVM PASS (2 bỏ qua có chủ đích); APK native 27.899.689 byte, SHA-256 432950df801771dd…, chứng chỉ a420f913…, có FileProvider `com.example.aioffline.a05ui.updates`. Ảnh 4b-cap-nhat hiển thị đúng.
- Chưa LIVE: tải + cài từ GitHub trên điện thoại.

### 17/12 09:15: Nguyên nhân CI lỗi = Maven Central báo 429 (không phải mã, không phải secret)
- Annotation mới (commit 89160d9) cho thấy: Gradle không tải được thư viện vì repo.maven.apache.org trả "429 Too Many Requests" cho máy GitHub. Job `a05-native` (GPT) lỗi cùng lý do. Bước khóa ký đã QUA → secret A05_KEYSTORE_B64 đúng.
- Sửa: `.github/ci/maven-central-mirror.gradle` (chỉ dùng trong CI qua `gradle -I`): ưu tiên bản sao Maven Central chính thức của Google (maven-central.storage-download.googleapis.com), giữ kho cũ làm dự phòng. Áp dụng cho `a05-apk.yml` và 3 lệnh gradle trong `android.yml`.
- `a05-apk.yml`: `cache-read-only: false` (nhánh claude cũng ghi cache thư viện); tự thử lại tối đa 3 lần chỉ khi log có "status code 429".
- Kiểm chứng trên máy Claude với Gradle home trống: phân giải đủ thư viện; `--info` cho thấy chỉ gọi bản sao Google (319 lượt) + dl.google.com (99), không gọi Maven Central.

### 17/12 09:14: CI build APK ký khóa A05 ĐẠT (GIT-VERIFIED)
- Commit 407a879, job `apk` thành công (09:07→09:14, lần chạy 4). Bản sao Maven của Google giải quyết lỗi 429.
- Bản phát hành thử nghiệm "APK tự build: claude/ui-chatgpt-20261216" (tag `apk-claude-ui-chatgpt-20261216`), tệp `A-XT-AI-claude-ui-chatgpt-20261216.apk` 27.916.073 byte, SHA-256 7693f6c2…6e64 (khớp digest GitHub).
- Claude tải về kiểm tra: chứng chỉ a420f913…3b1a (= khóa A05, cài đè được), package com.example.aioffline.a05ui, v1.3-a05.18, có libaxt_qwen.so, BuildConfig GIT_COMMIT=407a879…, UPDATE_TAG=apk-claude-ui-chatgpt-20261216. Ghi chú bản phát hành có dòng ẩn axt:commit…;time…;run=4 đúng định dạng app đọc.
- Link tải công khai: https://github.com/tranxuantin123/AI-Offline-Android/releases/download/apk-claude-ui-chatgpt-20261216/A-XT-AI-claude-ui-chatgpt-20261216.apk
- Job `a05-native` (android.yml, của GPT) vẫn lỗi ở dòng 288 (chưa rõ bước; trùng việc với job `apk`). Việc cho GPT: xem lại hoặc bỏ job trùng.
- Chờ Tín: cài bản này bằng tay 1 lần, mở Cài đặt → Cập nhật ứng dụng (phải báo "Đang dùng bản mới nhất", commit 407a879).

### 17/12 16:21 (giờ máy Tín): A05.18 bản CI cài trên điện thoại — LIVE-VERIFIED
- Tín tải APK từ link bản phát hành, cài đè thành công: giữ nguyên dữ liệu (12 cuộc trò chuyện), Giới thiệu = com.example.aioffline.a05ui • v1.3-a05.18.
- Cài đặt → Cập nhật ứng dụng: chấm xanh "Đang dùng bản mới nhất", Đang dùng commit 407a879, Trên GitHub commit 407a879 · lần build 4 · 26,6 MB → app đọc được bản phát hành công khai từ điện thoại.
- Kết nối: Cổng AI (Termux) đã ghép nối, Mô hình Termux sẵn sàng, Termux Bridge HTTP 200 (xanh); GPT chưa cấu hình.
- Chưa LIVE: nút Tải bản mới + Cài đặt (cần một bản build mới hơn; lần đẩy mã tới sẽ tạo).

### 17/12: A05.19 — AI gửi mã lên GitHub nhánh ai/… (TESTED trên máy Claude, chưa LIVE)
- Tín chọn "Tiếp" (phương án đề xuất: AI tự đẩy mã).
- Kho mã → GitHub: mở kho → chọn **Nhánh** (kho của app mở sẵn nhánh APK được build); mở tệp → **Sửa bằng AI** (chọn dòng, AI viết lại, xem khác biệt) hoặc **Sửa tay** → **Gửi lên GitHub**: nhập nhánh `ai/…` (mặc định ai/sua-NNTT-GGPP) + ghi chú commit → app tạo nhánh từ nhánh đang xem nếu chưa có, ghi tệp bằng Contents API, rồi chuyển sang theo dõi bản build của nhánh đó (Cài đặt → Cập nhật ứng dụng: "Nhánh theo dõi", nút "Về nhánh chính", "Tải bản này" khi bản GitHub cũ hơn).
- An toàn: chỉ ghi nhánh khớp `ai/[a-z0-9][a-z0-9._-]*` (không main, không claude/…); không ghi `.github/` (quy trình build + ký); nếu tệp trên nhánh đích khác bản đang sửa thì dừng, không ghi đè; token vẫn chỉ gửi tới api.github.com, không đưa cho AI; mỗi lần gửi do người bấm.
- Tệp: GitHubClient.kt (request/ghi, sendEdit, branches, defaultBranch, ref), ui/CodeRepoScreen.kt (chọn nhánh, sửa, SendDialog, BranchDialog), ui/LocalFilesView.kt (EditorView/ProposalView/AiEditDialog dùng chung), MainActivity.kt (askEditAi dùng chung, theo dõi nhánh), UiState.kt (updateBranch), AppUpdate.kt (MAIN_BRANCH), ui/UpdateSettings.kt, build.gradle.kts (GIT_BRANCH, a05.19), GitHubWriteTest (6, máy chủ GitHub giả trên 127.0.0.1).
- Kiểm thử: 108/108 JVM PASS (2 bỏ qua có chủ đích); APK native build đạt; ảnh 4b hiển thị "Nhánh theo dõi".
- Cần Tín: token GitHub Fine-grained chỉ cho kho AI-Offline-Android, Contents = Read and write, dán ở Kho mã → GitHub.
- 17/12 10:20 UTC: CI build A05.19 ĐẠT (commit 92bfca1, lần chạy 5). APK 27.932.457 byte, SHA-256 3bfdfd5e…f92d (khớp digest), chứng chỉ a420f913…, v1.3-a05.19, có libaxt_qwen.so (Claude tải về kiểm tra). GIT-VERIFIED.
- Tín đang tạo token Fine-grained: chỉ kho AI-Offline-Android, Contents = Read and write, Metadata = Read-only (ảnh chụp đúng).
- 17:21 (giờ máy Tín): token mới đã lưu trong app (Kho mã → GitHub: chấm xanh, "Đã kết nối • 7 kho", trước đó 8 kho → kho riêng tư không còn trong phạm vi token mới, đúng như chỉ chọn AI-Offline-Android + kho công khai chỉ đọc). Chưa thử ghi.
- 17:22 (giờ máy Tín): cập nhật trong app A05.18 → A05.19 THÀNH CÔNG (LIVE-VERIFIED): Cập nhật ứng dụng báo "Đang dùng bản mới nhất", v1.3-a05.19 · commit 92bfca1, Nhánh theo dõi claude/ui-chatgpt-20261216, giữ nguyên 12 cuộc trò chuyện. Luồng GitHub build → app tải + kiểm tra chữ ký → Android cài đè chạy trọn vẹn.
- Tiếp: thử gửi sửa đổi nhỏ (README.md, không kích hoạt build vì *.md bị bỏ qua) lên nhánh ai/… để kiểm tra quyền ghi token.
- 17:27 (giờ máy Tín): GỬI MÃ TỪ APP LÊN GITHUB THÀNH CÔNG (LIVE-VERIFIED). App tạo nhánh `ai/sua-1712-1727` từ claude/ui-chatgpt-20261216 (8fb11ff), commit 874ad7e "Sửa README.md" (tác giả tranxuantin123), chỉ đổi đúng 1 dòng cuối README (thêm "Thử gửi từ app A XT AI."), giữ nguyên tiếng Việt và xuống dòng cuối tệp. Không chạy build (README.md thuộc paths-ignore) — đúng dự kiến. Lần bấm đầu chưa gửi vì Tín chưa bấm Gửi trong hộp thoại (bàn phím che); lần 2 đạt.
- Nhánh thử `ai/sua-1712-1727` để lại trên GitHub (vô hại, không gộp). Xóa khi Tín đồng ý.

### 17/12: A05.20 — AI trong Chat tự đọc & sửa kho GitHub, duyệt 1 lần, gửi 1 commit (TESTED trên máy Claude, chưa LIVE)
- Tín chọn phương án 2.
- Cách dùng: Kho mã → GitHub → mở kho (chọn nhánh) → Chat → bật "AI đọc & sửa dự án" (nhãn dự án hiện `kho (nhánh)`) → giao việc. Khi Kho mã đang ở "Trên máy" thì vẫn chạy với Termux như cũ.
- AI dùng cùng giao thức PLAN/LIST/READ/FIND/EDIT/CREATE (GITHUB_RULES; NEW/MKDIR/TEST báo không dùng được). Đọc cây tệp 1 lần (git/trees recursive), đọc tệp khi READ, FIND theo tên toàn kho + nội dung tệp đã đọc. Sửa/tạo GIỮ TRONG APP (không ghi GitHub), mỗi bước hiện diff "Đã sửa (chưa gửi)". Hết lượt: tin nhắn "Thay đổi chờ gửi (N tệp)" + diff từng tệp + nút **Gửi lên GitHub** / **Bỏ**.
- Gửi: hộp thoại nhánh mới `ai/chat-NNTT-GGPP` (bắt buộc nhánh mới, khác nhánh gốc) + ghi chú → 1 commit (git/trees với base_tree, giữ mode tệp, ví dụ gradlew 100755 → git/commits → git/refs tạo nhánh). Kiểm tra trước khi ghi: tệp trên nhánh gốc không đổi sau khi AI đọc (so blob sha), tệp "mới" chưa tồn tại, không .github/, nhánh đích chưa có. Gửi xong app theo dõi nhánh đó để cập nhật.
- Tệp: GitHubAgent.kt (mới: GitHubWorkspace, GitHubProjectRunner, PendingChanges, review), GitHubClient.kt (tree, commitChanges, treeBody, parseTree), ProjectAgent.kt (GITHUB_RULES, githubFirstPrompt, nextPrompt base), ChatScreen.kt (changeActions + nút), CodeRepoScreen.kt (SendDialog dùng chung, newBranchOnly), MainActivity.kt (onGitHub, runGitHubProject, sendChanges), test FakeHttp.kt (máy chủ HTTP giả dùng chung), GitHubAgentTest (3), GitHubWriteTest dùng FakeHttp.
- Kiểm thử: 111/111 JVM PASS (2 bỏ qua có chủ đích); APK native build đạt. v1.3-a05.20.
- Giới hạn thật: chất lượng phụ thuộc mô hình (Qwen trên máy nhỏ có thể làm sai/thiếu bước); thay đổi chờ gửi chỉ giữ trong bộ nhớ (đóng app là mất).

- 17/12 10:44 UTC: CI build A05.20 ĐẠT (commit dbf365d, lần chạy 6). APK 27.965.225 byte, SHA-256 176e2a7a…dfea (khớp digest), chứng chỉ a420f913…, v1.3-a05.20, có libaxt_qwen.so (Claude tải về kiểm tra). GIT-VERIFIED. Job `a05-native` của GPT (android.yml) cũng ĐẠT ở commit này.
- 17:44 (giờ máy Tín): Cập nhật ứng dụng báo đỏ "GitHub chưa có bản tự build cho nhánh này", Nhánh theo dõi `ai/sua-1712-1727`, vẫn v1.3-a05.19. Nguyên nhân: sau lần gửi README app tự chuyển theo dõi nhánh ai đó, nhưng README.md không kích hoạt build. Cách xử lý trên máy: bấm **Về nhánh chính** → Kiểm tra lại → tải A05.20/21. Sửa trong A05.21.

### 17/12: A05.21 — chỉ theo dõi nhánh ai khi lần gửi có bản build (TESTED trên máy Claude, chưa LIVE)
- App chỉ chuyển "Nhánh theo dõi" sang nhánh vừa gửi khi: kho là kho của app (tranxuantin123/AI-Offline-Android) VÀ có ít nhất 1 tệp ngoài `docs/` và không phải `*.md` (giống paths-ignore của CI). Gửi chỉ tài liệu hoặc gửi kho khác → giữ nhánh cũ, thông báo "không tạo bản APK mới".
- Nhánh theo dõi chưa có bản phát hành → chấm VÀNG (không còn đỏ) + hướng dẫn: đợi ~7 phút nếu vừa gửi mã, hoặc bấm **Về nhánh chính** (nút này nổi bật ở trạng thái đó).
- Tệp: AppUpdate.kt (NO_BUILD, triggersBuild, shouldFollow, UpdateState.NoBuild), MainActivity.kt (checkUpdate, sendChanges, onSent), ui/CodeRepoScreen.kt (onSent gửi kho + đường dẫn, thông báo), ui/UpdateSettings.kt, build.gradle.kts (a05.21), AppUpdateTest (+1).
- Kiểm thử: 112/112 JVM PASS (2 bỏ qua có chủ đích); APK native build đạt, v1.3-a05.21.
- CI build A05.21 ĐẠT (commit 8ccad1f, lần chạy 7). APK 27.965.225 byte, SHA-256 df6d61b6…d33b (khớp digest), chứng chỉ a420f913…, v1.3-a05.21, có libaxt_qwen.so (Claude tải về kiểm tra). GIT-VERIFIED. Job a05-native + build của android.yml cũng ĐẠT. Chờ Tín: Về nhánh chính → cập nhật → thử AI sửa README trong Chat.
- 17:55 (giờ máy Tín): sau khi bấm Về nhánh chính, Cập nhật ứng dụng báo vàng "Có bản mới", Nhánh theo dõi claude/ui-chatgpt-20261216, Trên GitHub commit 8ccad1f · lần build 7 · 26,7 MB, nút Tải bản mới (LIVE-VERIFIED: Về nhánh chính + kiểm tra thấy A05.21). Máy vẫn v1.3-a05.19 (chưa bấm tải/cài) nên chưa có tính năng A05.20. Tín nhắn "Vẫn ko có" → hướng dẫn bấm Tải bản mới → Cài đặt.
- 17:57 (giờ máy Tín, vẫn A05.19): Tín gõ "làm một game" → app chỉ hiện hướng dẫn 3 bước (Kho mã → bật AI đọc & sửa); gõ tiếp "tự tạo dự án đi" → không nhận ra ("tự" không có trong từ điển ý định) → chuyển Qwen chat thường, trả lời "Chào bạn" sau 3 phút 04 giây. Tín hỏi "Sao ko tự tạo".

### 17/12: A05.22 — AI tự tạo dự án ngay trong Chat (TESTED trên máy Claude, chưa LIVE)
- Câu kiểu "làm một game", "tạo app ghi chú", "làm trò chơi đơn giản", "tự tạo dự án đi" (không đính kèm) → app KHÔNG hiện hướng dẫn nữa mà tự chạy AI dự án ở thư mục Termux `~`: PLAN → NEW <tên> (thư mục mới) → CREATE main.py, test_main.py, README.md → TEST python → sửa đến khi đạt. Yêu cầu chung chung → bản nhỏ Python thuần (game: đoán số).
- "tự tạo dự án đi"/"tạo đi" (không nói tạo gì) → dùng lại yêu cầu cụ thể gần nhất của Tín trong cuộc trò chuyện (ví dụ "làm một game").
- Chưa có quyền "Đọc tệp dự án" → hiện hộp thoại Cho phép (lời giải thích riêng cho tạo dự án), bấm Cho phép là chạy luôn.
- Hộp thoại "AI muốn tạo tệp" có thêm nút **Ghi tất cả**: phần còn lại của lượt này ghi không hỏi lại (chỉ lượt đó; kiểm thử vẫn hỏi trước khi chạy).
- Xong: Kho mã → Bộ nhớ máy tự mở thư mục dự án mới, chế độ "AI đọc & sửa" bật, tin nhắn tiếp theo tiếp tục sửa trong dự án đó.
- Tệp: ChatIntent.kt (tu/thu/nho/dongian/ngay, "trò chơi", genericNew, newProjectRequest, newProjectTask ≤300 ký tự), MainActivity.kt (startNewProject, send, runProject startAt + mở dự án mới, acceptAllEdits, askProject chạy yêu cầu chờ), ui/LocalFilesView.kt (request mở thư mục, Ghi tất cả), build.gradle.kts (a05.22), ChatIntentTest (+1).
- Kiểm thử: 113/113 JVM PASS (2 bỏ qua có chủ đích; gồm kiểm thử thật NEW/CREATE/TEST qua cổng trên máy Claude); APK native build đạt, v1.3-a05.22.
- Rủi ro: Qwen 1.7B có thể không theo đúng giao thức (PLAN/NEW/CREATE) hoặc viết mã lỗi; cần cổng `ai-on --allow-run` đang chạy. Câu trả lời chat thường 3 phút là do mô hình trên máy chậm — chưa xử lý.
- CI build A05.22 ĐẠT (commit ba29d70, lần chạy 8). APK 27.981.609 byte, SHA-256 74558c49…d07d (khớp digest), chứng chỉ a420f913…, v1.3-a05.22, có libaxt_qwen.so (Claude tải về kiểm tra). GIT-VERIFIED. Chờ Tín cập nhật trong app rồi thử "làm một game".
- 18:17 (giờ máy Tín): máy đã lên v1.3-a05.21 · commit 8ccad1f bằng cập nhật trong app (LIVE-VERIFIED A05.19 → A05.21, giữ 12 cuộc trò chuyện). A05.22 (ba29d70, lần build 8) đã tải + kiểm tra chữ ký trên máy, chấm xanh, chờ bấm Cài đặt.

### 17/12/2026 — A05.23 · AI tự hành không cần VPS (TESTED, chưa LIVE)

- Bản thử của GPT trên nhánh riêng xuất phát từ a36c765. [Hướng dẫn và các bước nghiệm thu](A05-23-TU-HANH.md).
- Tùy chọn Chat → + → AI tự hành mặc định tắt. Chỉ cấp quyền Internet khi đồng ý, ép chế độ mô hình cục bộ. Tắt tự hành khi đổi sang GPT, web thủ công hay Terminal tự do.
- Tra cứu Wikipedia và chín trang tài liệu lập trình cố định. Luồng dự án chỉ nhận tên API đã đối chiếu. Không đưa văn bản web vào yêu cầu chạy công cụ. Chờ kết nối tối đa hai phút, khôi phục được tra cứu chat đang chờ khi mở lại. Lượt chủ động có dịch vụ nền trước và nút Dừng, tối đa mười phút. Không phát lại thao tác ghi.
- Tự nhận yêu cầu tạo dự án, yêu cầu thư mục mới trước khi ghi, phát hiện kiểm thử bị bỏ sót, yêu cầu sửa và xác minh lại. Có thể duyệt cùng lệnh kiểm thử trong cùng thư mục cho lượt này. Các thay đổi GitHub vẫn chờ người dùng duyệt. Giới hạn 24 bước, 10 thay đổi và 3 lần kiểm thử.
- Đã kiểm tra trên máy phát triển với JDK 17, Gradle 8.7, Android SDK 34. Đóng gói debug và uiTest lite thành công. 134/134 uiTest JVM đạt, không bỏ qua bài nào khi bật LIVE_GATEWAY, LIVE_WEB, LIVE_DOCS. Có kết nối thực đến Wikipedia, GitHub công khai và các trang tài liệu. 34/34 bài Python của cổng đạt.
- Robolectric API 34 kiểm tra đồng ý, hủy, quyền, chuyển chế độ và nút Dừng cũ. Cổng chạy trong thư mục thử riêng với phản hồi mô hình theo kịch bản, chạy unittest thật trên mã sai, nhận mã thoát 1, sửa rồi chạy lại đạt 0. Chưa đo chất lượng Qwen hay chạy nền khi khóa màn hình trên RedMagic. Chưa ký bằng khóa A05 trên máy phát triển.
- 19:06 (giờ máy Tín): Tín duyệt "Hợp nhất" PR #7 của GPT.

### 17/12: Claude duyệt + hợp nhất A05.23 (PR #7, GPT) vào nhánh Claude (TESTED trên máy Claude, chưa LIVE)
- Nguồn: `dev/gpt/a05-23-local-autonomy-20261217` @ 83614f4 (1 commit, từ a36c765, 21 tệp). CI của GPT trên nhánh đó (android.yml: build + a05-native) ĐẠT. Hợp nhất không xung đột (merge commit).
- Đã đọc toàn bộ thay đổi: AutoResearch.kt (chỉ mở 9 trang tài liệu cố định + Wikipedia với chủ đề ngắn, lọc từ riêng tư, không theo chuyển hướng, giới hạn 768 KB/15 giây; chỉ tên API khớp trang mới vào lời nhắc dự án), AutoTaskService (dịch vụ nền có thông báo + nút Dừng, tối đa 10 phút, chỉ khai báo ở build uiTest), NetworkWindow (chờ mạng ≤2 phút, chỉ thử lại thao tác ĐỌC), ProjectRunner (tự kiểm thử lại khi mô hình quên, ≤3 lần; tự hành bắt buộc NEW thư mục mới), "Cả lượt" cho cùng lệnh kiểm thử + cùng thư mục, GitHub chờ duyệt vẫn giữ. Tích hợp đúng với A05.22 (startNewProject dùng AutoPlan.projectTask khi bật tự hành).
- Claude sửa thêm 2 điểm khi duyệt:
  1. AutoTaskService: lượt kết thúc rất nhanh (trước khi dịch vụ kịp chạy) làm app gọi stopService trước startForeground → Android có thể đóng app ("did not then call startForeground"). Nay dịch vụ luôn startForeground trước, thấy lượt đã xong thì tự gỡ thông báo và dừng; app chỉ stopService khi dịch vụ đã ở foreground. Nút Dừng trên thông báo không cần startForeground. Thêm kiểm thử AutoUiTest.turnEndingBeforeServiceStartsStillKeepsForegroundPromise.
  2. User-Agent tra cứu: bỏ tên tài khoản/kho GitHub, dùng tên chung như WebLookup ("AI-Offline-Android/1.3 (personal assistant app)").
- Kiểm thử: 135/135 JVM PASS (3 bỏ qua: kiểm thử mạng thật Wikipedia/tài liệu/GitHub); APK native build đạt, v1.3-a05.23, manifest có AutoTaskService (dataSync) + quyền thông báo/giữ CPU, có libaxt_qwen.so.
- Chưa LIVE: cần cập nhật trên điện thoại rồi làm danh sách nghiệm thu trong docs/A05-23-TU-HANH.md.
- CI A05.23 (f8f149f) LẦN 1 THẤT BẠI ở job apk: AutoUiTest (Robolectric API 34) không tải được `android-all-instrumented:14-robolectric-10818077-i6` từ Maven Central (máy GitHub bị Maven Central chặn, như lỗi 429 trước). Job build + a05-native ĐẠT. Bản phát hành vẫn là A05.22 (không bị ghi đè).
- Sửa: app/build.gradle.kts cho Robolectric tải android-all từ bản sao Maven Central của Google (robolectric.dependency.repo.url), giống `.github/ci/maven-central-mirror.gradle`. Kiểm chứng: xóa jar khỏi ~/.m2 trên máy Claude → Robolectric tải lại 150 MB từ bản sao Google, AutoUiTest 3/3 đạt; toàn bộ 135/135 PASS (3 bỏ qua mạng thật).
- CI build A05.23 ĐẠT (commit bba4f82, lần chạy 10; cả 3 job apk/build/a05-native). APK 28.211.941 byte, SHA-256 c40279cb…bc28 (khớp digest), chứng chỉ a420f913…, v1.3-a05.23, có libaxt_qwen.so + AutoTaskService. GIT-VERIFIED. Chờ Tín cập nhật trong app và nghiệm thu theo docs/A05-23-TU-HANH.md.

### 17/12/2026 · A05.24 đến A05.29 gộp một lần (GPT, TESTED, chưa LIVE)

- Dựa trên nhánh Claude tại `6dba50b`. [Hướng dẫn và danh sách nghiệm thu](A05-29-NHIEM-VU.md). Chưa thay đổi quy trình CI, khóa hoặc kênh phát hành.
- A05.24 và A05.27 bổ sung mốc theo việc đã thực hiện và chỉ mục cục bộ theo thư mục, kho và nhánh. Việc tiếp tục đọc lại hiện trạng, không tự lặp lệnh đã duyệt. A05.25 thêm Wikidata và đọc hai liên kết trong danh sách tài liệu hỗ trợ.
- A05.26 đọc kết quả Actions trên đúng phiên bản, chỉ đưa loại lỗi, tệp và số dòng vào yêu cầu sửa bằng Qwen. Kiểm tra lại nhánh trước khi gửi. A05.28 kiểm tra RAM, trạng thái nhiệt và pin để chọn một mô hình hoặc dừng. A05.29 thêm lịch một lần qua Android JobScheduler, xem và hủy lịch trong Chat → + → Nhiệm vụ.
- Gradle 8.7, JDK 17 và Android SDK 34. 152/152 bài uiTest JVM đạt với cổng cục bộ trong thư mục thử riêng, Wikipedia và tài liệu trực tuyến. Bộ debug đạt 145 bài, 7 bài dành cho A05 được bỏ qua. 34/34 bài Python của cổng đạt. Đóng gói debug và uiTest lite thành công. Kiểm tra manifest trong APK cho thấy dịch vụ hẹn giờ chỉ đăng ký trong A05.
- Robolectric API 34 kiểm tra giao diện bốn mục, đặt và hủy lịch, giới hạn chờ, rút quyền, hết hạn và cô lập chỉ mục. Đã dùng mã Kotlin đã biên dịch để đọc lại lần dựng lỗi 50049809956 và kiểm tra nhánh Claude trên GitHub. Trường hợp chú thích hợp lệ có vị trí lỗi được thử bằng máy chủ giả lập. Quy trình tạo và sửa mã thử dùng phản hồi mô hình theo kịch bản cùng kiểm thử Python thật.
- Còn thử Qwen trực tiếp trên RedMagic, thời gian chạy khi khóa màn hình, cập nhật đè bằng bản ký A05 và quy trình sửa thực tế sau khi người dùng duyệt.
- 20:38 (giờ máy Tín): Tín duyệt "Hợp nhất" PR #8 của GPT (A05.29).

### 17/12: Claude duyệt + hợp nhất A05.29 (PR #8, GPT) (TESTED trên máy Claude, chưa LIVE)
- Nguồn: `dev/gpt/a05-29-on-device-20261217` @ fc59d96 (1 commit, từ 6dba50b, 24 tệp, +1302/−48). Hợp nhất không xung đột (merge commit).
- Đã đọc toàn bộ: Chat → + → **Nhiệm vụ** (TaskCenter: tiếp tục dự án từ mốc lưu, tình trạng Qwen/RAM/pin, hẹn giờ một lần, kiểm tra bản dựng, cấu trúc dự án); ProjectNotebook (chỉ lưu tên tệp/thư mục/ngôn ngữ, tối đa 24 dự án, lọc tên nhạy cảm); Milestone (tiến độ theo thao tác thật); DeviceBudget (dừng/giảm tải khi RAM trống < 1 GiB, pin ≥ 45 °C/nhiệt cao, pin ≤ 7 %; tự chọn GGUF nhỏ hơn); NightQueue/NightService (JobScheduler một lần, chỉ lập kế hoạch/đọc web/xem GitHub Actions — không chạy lệnh, không gửi mã; JobInfo chỉ chứa số); BuildInspector (đọc runs/jobs/annotations của GitHub Actions, chỉ lấy tệp + dòng + loại lỗi, không tải log); PublicPages ("Đọc web" + 1–2 liên kết HTTPS thuộc 9 trang tài liệu, cấm query/cổng/chuyển hướng) + Wikidata khi "Đối chiếu"; GitHub sửa theo lỗi build ghim đúng commit (expectedCommit) rồi người dùng duyệt gửi.
- Claude sửa thêm 1 điểm: A05.29 bắt hỏi lại mỗi lần SỬA tệp cũ (kể cả sau "Ghi tất cả") → vòng tự sửa sau kiểm thử lỗi của dự án mới bị hỏi liên tục. Nay tệp do chính AI tạo trong lượt đó không tính là "ghi đè"; tệp có sẵn của Tín vẫn hỏi như GPT đặt (MainActivity.createdThisRun).
- Kiểm thử: 152/152 JVM PASS (4 bỏ qua: kiểm thử mạng thật); APK native build đạt, v1.3-a05.29; manifest có NightService (BIND_JOB_SERVICE) + RECEIVE_BOOT_COMPLETED.
- Rủi ro cần thử trên máy: (1) "Kiểm tra bản dựng" đọc GitHub Actions — token Fine-grained của Tín chỉ có Contents + Metadata, nếu báo thiếu quyền thì thêm "Actions: Read-only"; (2) DeviceBudget dừng Qwen khi RAM trống < 1 GiB hoặc pin ≥ 45 °C — có thể dừng giữa chừng khi máy vừa sạc vừa chạy nặng; (3) lịch đêm phụ thuộc Android (có thể chạy trễ).
- CI build A05.29 ĐẠT (commit 82581fd, lần chạy 11; cả 3 job apk/build/a05-native). APK 28.293.921 byte, SHA-256 f7dd4e6f…f5ef (khớp digest), chứng chỉ a420f913…, v1.3-a05.29, có libaxt_qwen.so + NightService + AutoTaskService. GIT-VERIFIED. Chờ Tín cập nhật trong app và nghiệm thu theo docs/A05-29-NHIEM-VU.md.
- Tín muốn bật thêm ChatGPT. Claude hướng dẫn: dừng cổng, chạy `ai-on --update --allow-run --gpt` (nhập API key ẩn trong Termux, chỉ giữ trong RAM, tối đa 20 lượt GPT mỗi lần chạy cổng), rồi chọn chế độ "Tự động + GPT" hoặc "GPT" ở đầu Chat. Lưu ý: chọn GPT sẽ tắt AI tự hành (thiết kế A05.23: tự hành chỉ dùng Qwen, không phát sinh phí). Chưa đổi mã.
- 22:16 (giờ máy Tín, AI tự hành + AI đọc & sửa ở thư mục nhà Termux, Qwen trong ứng dụng): gõ "tiếp tục" → AI lặp "Kế hoạch: Đọc cấu trúc thư mục…" nhiều lần, 520 giây không làm gì. Tín: "chưa thấy lập trình đc gì hết". Nguyên nhân: (1) Qwen 1.7B không theo được giao thức PLAN/NEW/CREATE, lặp PLAN tới 24 bước; (2) độ dài trả lời quá ngắn để viết cả tệp: Qwen trong app tối đa 768 token (giới hạn cứng trong native), Qwen qua Termux chỉ 256 token.

### 17/12: A05.30 — Xưởng game trong app (không cần Termux) + chặn AI lặp bước (TESTED trên máy Claude, chưa LIVE)
- Xưởng game: "làm một game", "tạo trò chơi rắn săn mồi"… (không nói Python/Kotlin…) → app tự điều khiển các bước, mô hình chỉ việc viết: Qwen viết MỘT tệp HTML5 (canvas + JS, điều khiển chạm/bàn phím, điểm, Chơi lại) → app chạy thử ngầm trong WebView (bấm phím + chạm giả), gom lỗi JavaScript thật → gửi lỗi cho AI viết lại (tối đa 2 lần) → lưu trong bộ nhớ riêng của app (games/<tên>/index.html, giữ bản trước index.prev.html).
- Tin nhắn kết quả có nút **Chơi thử** (màn hình game toàn màn hình, Chơi lại, nếu lỗi có nút "AI sửa lỗi này"). Nhãn "Sửa game: <tên> ✕": các tin nhắn sau sửa game đó (ví dụ "cho rắn chạy chậm hơn"); chạm ✕ để quay lại trò chuyện.
- An toàn WebView: không mạng (blockNetworkLoads + chặn mọi yêu cầu), không tệp/nội dung, không mở trang khác, không cầu nối JavaScript với app.
- Mô hình: Qwen trong ứng dụng (khuyên nhập Qwen2.5-Coder ở ô Lập trình); nếu Tín chọn chế độ GPT thì dùng GPT qua cổng. Không lưu API key trong app (chưa có quyết định của Tín).
- Native: cho phép tới 2048 token mỗi lần viết (trước 768); chat vẫn 512/768. Lời nhắc game tự tính số token để vừa ngữ cảnh 4096.
- Chặn lặp: PLAN lần 2 → nhắc "ĐÃ CÓ KẾ HOẠCH, làm bước tiếp"; cùng một bước 3 lần liên tiếp (trừ kiểm thử, đã có giới hạn riêng) → dừng và nói rõ mô hình quá nhỏ.
- Tệp: GameStudio.kt (mới: lời nhắc, tách mã, kiểm tra tĩnh, tên game, GameStore), ui/GameView.kt (mới: GameSandbox, GameScreen), MainActivity.kt (writeGame/buildGame/startGame/improveGame, activeGame, Chơi thử), ui/ChatScreen.kt (nhãn Sửa game, nút Chơi thử), EmbeddedModels.kt (maxTokens), cpp/qwen_jni.cpp (2048), ProjectAgent.kt (MAX_REPEATS), build.gradle.kts (a05.30), GameStudioTest (5), AutoProjectTest (+1).
- Kiểm thử: 158/158 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.30. Phần WebView chạy thử và chất lượng game do Qwen viết CHƯA kiểm được trên máy Claude (cần điện thoại).
- GIT-VERIFIED A05.30: CI run 12 (commit 6130742) apk thành công; APK release 28.343.073 byte, SHA-256 a35be522b07f571893b840497bbcb4c09c814f554d66b2ee4c79fec36e0b245e (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.30, có libaxt_qwen.so. Chưa LIVE.

### 17/12: Tín hỏi mô hình tốt hơn (Qwen 7B, thay 2 Qwen cũ, công cụ khác) → A05.31 hỗ trợ Qwen3.5 (TESTED, chưa LIVE)
- Máy Tín (RedMagic, ~15 GB RAM) chạy được mô hình Q4 ≤ ~6 GB. llama.cpp ghim (b9590, 10/6/2026) đã có kiến trúc qwen35, nhưng app chỉ nhận qwen2/qwen3 → Qwen3.5 bị từ chối.
- A05.31: nhận thêm kiến trúc `qwen35` (Qwen3.5 0.8B/2B/4B/9B dạng GGUF; chưa nhận qwen35moe vì quá lớn). Qwen3.5 dùng ChatML như Qwen3; thêm khối think rỗng để trả lời thẳng (không suy luận dài). Hạn thời gian sinh chữ theo độ dài yêu cầu: 60 + token/4 giây, từ 3 đến 10 phút (trước cố định 180 giây, mô hình 9B viết game 2048 token sẽ bị cắt). Thông báo lỗi nạp rõ hơn. Gợi ý trong app đổi sang Qwen3.5 9B cho ô Lập trình.
- Khuyến nghị cho Tín: ô Trò chuyện Qwen3.5-4B Q4_K_M (~2,8 GB) thay Qwen3 1.7B; ô Lập trình Qwen3.5-9B Q4_K_M (~5,7 GB) thay Qwen2.5-Coder 7B. Gemma 4 (Google) chưa dùng được vì app dựng lời nhắc kiểu ChatML của Qwen. Việc code khó nhất vẫn nên dùng GPT qua cổng (chế độ "Tự động + GPT").
- Tệp: cpp/qwen_jni.cpp, EmbeddedModelGateway.kt (QwenArch), EmbeddedModels.kt, ui/EmbeddedSettings.kt, MainActivity.kt, ProjectAgent.kt (lời gợi ý), build.gradle.kts (a05.31), EmbeddedModelGatewayTest (+1).
- Kiểm thử: 159/159 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.31. Chưa chạy được Qwen3.5 thật trên máy Claude (không tải được từ Hugging Face) → cần thử trên điện thoại: nhập GGUF, chat, đo tốc độ, Xưởng game.
- Quyết định của Tín: "Bỏ 2 bản quen củ" → bỏ Qwen3 1.7B và Qwen 7B, dùng Qwen3.5-4B (Trò chuyện) + Qwen3.5-9B (Lập trình). Không cần sửa mã: nhập vào ô nào thì app ghi đè tệp cũ của ô đó (a06-gguf/chat.gguf, coder.gguf). Hướng dẫn Tín: xóa tệp .gguf cũ trong Download; sau khi nhập Qwen3.5 vào app cũng xóa bản trong Download, vì `ai-on` tự chọn tệp .gguf lớn nhất trong Download để chạy llama-server trên Termux (tốn RAM song song với app). Lệnh mới: `ai-on --update --allow-run` (bỏ A05_MODEL=…); không có .gguf thì cổng chạy không mô hình, Qwen chạy trong app.
- GIT-VERIFIED A05.31: CI run 13 (commit 1a6c972) apk thành công; APK release 28.343.073 byte, SHA-256 9d38a14717994a754e147f54e06b56ab623b7873e641b3f17e1782fac3152f20 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.31, có libaxt_qwen.so. Đã gửi Tín link tải Qwen3.5-4B/9B (unsloth, Q4_K_M; tên tệp chưa kiểm trực tiếp vì máy Claude không vào được Hugging Face). Chưa LIVE.

### 17/12: A05.32 — một Qwen cho mọi việc + nút Xóa mô hình (TESTED, chưa LIVE)
- Tín hỏi: "Qwen trò chuyện với lập trình thành một qwen ko đc hả". Đã hỗ trợ sẵn: ô còn lại trống thì app dùng mô hình có sẵn cho cả trò chuyện và lập trình (EmbeddedStatus.slot). Thiếu: không có cách xóa ô cũ (Qwen3 1.7B ở ô Trò chuyện sẽ còn mãi).
- A05.32: nút **Xóa** cạnh mỗi ô trong Cài đặt → Qwen trong ứng dụng, có hộp xác nhận (nói rõ chỉ xóa bản sao trong app, tệp gốc không bị xóa). Xóa ô đang nạp thì giải phóng trước. Xóa hết mô hình thì tắt "Trực tiếp" (chat quay về Termux). Thêm dòng gợi ý "Chỉ cần một mô hình…".
- Khuyến nghị: chỉ dùng Qwen3.5-9B (ô Lập trình), xóa ô Trò chuyện; trò chuyện sẽ chậm hơn 4B. Muốn nhanh thì dùng 4B cho cả hai.
- Tệp: EmbeddedModels.kt (removeModel), ui/EmbeddedSettings.kt (nút Xóa + hộp xác nhận), MainActivity.kt (onRemove), build.gradle.kts (a05.32), OnDeviceTest (+1 oneModelServesBothChatAndCoding), ModelSlotRemoveTest (mới, Robolectric).
- Kiểm thử: 161/161 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.32.
- GIT-VERIFIED A05.32: CI run 14 (commit 4cbce99) apk/build/a05-native thành công; APK release 28.343.073 byte, SHA-256 2f50f55c12bcbf45935798361c8571af8bf67baaaa323c8215aca2cf93166ac3 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.32, có libaxt_qwen.so. Chưa LIVE.
- Tín hỏi bản lớn hơn / "tầm 10g": 27B (~16,5 GB) và 35B-A3B (~21 GB) không vừa RAM trống (~9–10 GB của máy ~15 GB); 9B Q8_0 (~9,5 GB) vượt giới hạn nhập 8 GiB và chậm gần gấp đôi. Đã gợi ý Qwen3.5-9B Q6_K (~7,5 GB, vừa giới hạn) nếu muốn chính xác hơn, Q4_K_M nếu muốn nhanh. Không đổi mã.

### 17/12: A05.33 — bật nhiều công cụ cùng lúc, AI tự chọn (TESTED, chưa LIVE)
- 22:47 (ảnh Tín, chế độ GPT, AI đọc & sửa dự án snake.py): GPT hết 20 lượt/phiên sau 20 bước, 2 thay đổi, kiểm thử python "FAIL (mã thoát: 5)". Tín: "Hiện tại chỉ bật được từng cái các tính năng nên để luôn bật để ai có thể tự động hoá".
- Nguyên nhân FAIL: Python 3.12+ `unittest discover` trả mã 5 khi không có bài kiểm thử → không phải lỗi mã. A05.33: python mã 5 = "CHƯA CÓ KIỂM THỬ" và nhắc AI tạo test_<tên>.py (node: <tên>.test.js).
- Quyết định thiết kế (theo yêu cầu Tín): bỏ loại trừ lẫn nhau giữa AI tự hành, Tìm trên web, AI dùng Terminal, AI đọc & sửa dự án. Một công cụ bật: như cũ. Nhiều công cụ bật: ToolRouter chọn theo từng tin nhắn — lệnh (lệnh, termux, pip, git, dung lượng…) → Terminal; mã/lỗi/dự án/tệp .py…/tiếp tục → dự án; câu hỏi khác → tự hành (nếu bật) → web → chat. Nhãn "Sửa game" luôn ưu tiên (chạm ✕ để thoát). Tạo game/dự án không còn tắt công cụ khác.
- Giữ an toàn: tự hành vẫn chỉ chạy Offline (không tốn phí GPT); chạy lệnh và ghi tệp vẫn hỏi trước theo Quyền của AI.
- Menu +: mục mới "Bật tất cả công cụ" (hộp xác nhận cấp Internet + chạy lệnh Termux + đọc tệp; bật tự hành nếu đang Offline) / "Tắt tất cả công cụ". Nhiều công cụ bật → một nhãn "AI tự chọn: Tự hành · Dự án · Terminal · Web ✕" (chạm để tắt hết).
- Tệp: ToolRouter.kt (mới), ChatIntent.kt (words), ProjectAgent.kt (mã 5, gợi ý tạo test), MainActivity.kt (route trong send, bỏ loại trừ, askAll, autoPossible/allToolsOn), ui/ChatScreen.kt (mục Bật tất cả, nhãn gộp, gợi ý ô nhập), build.gradle.kts (a05.33), ToolRouterTest (mới, 4), AutoUiTest (sửa 1 theo thiết kế mới, +1 turnAllToolsOnTogetherThenOffWithOneTap).
- Kiểm thử: 166/166 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.33.
- Ghi chú cho Tín: giới hạn 20 lượt GPT mỗi lần chạy cổng vẫn giữ (chống phát sinh phí).
- GIT-VERIFIED A05.33: CI run 15 (commit a2b9e1b) apk/build/a05-native thành công; APK release 28.359.457 byte, SHA-256 a3c5061c15d0e4a7a5fb745fd9e1c12f52bb18903ffbb3cb491ea92719b04a0d (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.33, có libaxt_qwen.so. Chưa LIVE.
- LIVE 22:58 (ảnh Tín, Cài đặt): app đã lên bản ≥ A05.31 (có nút Xóa, chữ Qwen3.5) → nút Xóa hiển thị đúng. Hai ô vẫn là bản cũ: Trò chuyện 1,19 GiB (Qwen3 1.7B), Lập trình 4,36 GiB (Qwen2.5-Coder 7B); chế độ GPT; Trực tiếp bật. Tín đã tải Qwen3.5-9B Q6_K nhưng chưa nhập. Đã hướng dẫn: Xóa ô Lập trình → Nhập 9B → Xóa ô Trò chuyện → chọn Offline → xóa .gguf trong Download.

### 17/12: A05.34 — công cụ tự bật, mã có màu, mọi game web vào Xưởng game, Chơi thử cho khối HTML (TESTED, chưa LIVE)
- 23:02 (ảnh Tín, Offline): AI trả lời mã Python pygame rắn săn mồi bằng chữ trắng. Tín: "Code ko có dạng màu chữ. Và sao ko build cho tôi chơi thử". 23:05: menu chưa có "Bật tất cả" (máy còn A05.32) + "Các công cụ nên auto bật".
- Nguyên nhân không có Chơi thử: Xưởng game chỉ nhận câu toàn từ quen ("làm một game"); "làm game rắn săn mồi" có từ lạ nên đi vào chat thường → Qwen viết pygame (không chạy được trên điện thoại).
- A05.34:
  - Tô màu mã trong khối ``` (CodeHighlight: Python, Kotlin/Java/JS/C…, shell, HTML, CSS; tự đoán khi không ghi ngôn ngữ): từ khóa xanh dương, chuỗi xanh lá, số/hằng cam, chú thích xám nghiêng, hàm vàng, kiểu/thẻ xanh ngọc. Không dùng tím. Ngoại lệ cho quy tắc đen trắng theo yêu cầu Tín. Đã xem ảnh chụp Robolectric (chế độ tối) hiển thị đúng.
  - Khối ```html có <script>/<canvas> → nút **Chơi thử** (chạy trong hộp cát WebView không mạng; lưu thành game html-<mã> để "AI sửa lỗi này" dùng được).
  - GameStudio.wantsNewGame: "làm/tạo/viết… game/trò chơi …" (không Python/Kotlin…, không phải câu hỏi) → Xưởng game. Đang sửa game thì chỉ "game mới/khác" mới tạo game khác.
  - Công cụ tự bật (UiPrefs.toolsAuto, mặc định bật): mở app → nếu đã có quyền Internet + Termux + đọc tệp thì bật hết không hỏi; chưa có thì hỏi một lần "Luôn bật tất cả công cụ?". Bấm Hủy, tắt một công cụ, hoặc "Tắt tất cả" → ghi nhớ, không tự bật nữa. Chuyển lại Offline thì tự hành tự bật lại.
- Tệp: ui/CodeHighlight.kt (mới), ui/MarkdownView.kt (màu, Chơi thử, LocalPlayHtml), GameStudio.kt (wantsNewGame), MainActivity.kt (toolsAuto, toolsOnIfAllowed, allToolsOff, playHtml, định tuyến game), UiState.kt (toolsAuto), build.gradle.kts (a05.34), CodeHighlightTest (mới, 3), AutoUiTest (+2), TaskCenterTest/ScreenshotTest (toolsAuto=false để không hiện hộp thoại).
- Kiểm thử: 171/171 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.34.
- GIT-VERIFIED A05.34: CI run 16 (commit e785203) apk/build/a05-native thành công; APK release 28.359.457 byte, SHA-256 ab8f557a7b0114eab0ea4849f5c93729874d7b75cb8ba511d36f3d60d156e1fa (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.34, có libaxt_qwen.so. Chưa LIVE.

### 17/12 23:17: LIVE A05.34 trên điện thoại Tín + A05.35 "chạy thử"
- LIVE-VERIFIED (ảnh 23:17, Offline): mã Python trong chat có màu (từ khóa xanh, hàm vàng, chuỗi xanh lá, số cam); nhãn "AI tự chọn: Tự hành · Dự án · Terminal · Web ✕" hiện → công cụ tự bật/Bật tất cả chạy trên máy thật; AI trong ứng dụng trả lời (24 giây).
- Vấn đề: tin trước đó là mã pygame (có từ trước bản mới). Tín gõ "chạy thử" → đi vào dự án Termux → "Không kết nối được cổng Termux" (cổng đang tắt sau lệnh gõ thiếu dấu cách). Gõ "lại" → Qwen: "Termux không hỗ trợ Python và pygame, cần cài thư viện" (sai một nửa: Python có sẵn vì cổng chạy bằng Python; pygame cần cửa sổ đồ họa nên không chạy được trên điện thoại). Tín hỏi: "Cài tác vụ cho ai luôn đc ko".
- A05.35: "chạy thử / chơi thử / chạy game đi / play…" (câu ngắn) → mở game đang sửa; không có thì mở khối HTML chơi được trong 8 tin gần nhất; nếu tin gần nhất là pygame → giải thích ngắn và Xưởng game làm lại thành game web ("game <tiêu đề set_caption>"). Không thấy gì chơi được → đi tiếp như cũ (dự án chạy kiểm thử).
- Tệp: GameStudio.kt (wantsPlay, htmlIn, pygameRequest), MainActivity.kt (xử lý trước wantsNewGame), build.gradle.kts (a05.35), CodeHighlightTest (+1).
- Kiểm thử: 172/172 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.35.
- GIT-VERIFIED A05.35: CI run 17 (commit 8110319) apk/build/a05-native thành công; APK release 28.375.841 byte, SHA-256 ec8123ac53dbd13ec90b95efb3da020e89025b3e937077531f2ccb9b920046d3 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.35, có libaxt_qwen.so. Chưa LIVE.

### 17/12 23:27: "chạy thử" vẫn vào dự án → A05.36 (TESTED, chưa LIVE)
- Ảnh 23:27 (Offline, 4 công cụ bật, cổng Termux đã chạy): "chạy thử" → AI đọc ~/ran-san-moi (Python, 1 tệp, chưa có kiểm thử) → "Kế hoạch: Đọc cấu trúc" → Qwen trả lời "Kế hoạch đã ghi… Tiếp tục thực hiện." → hết lượt sau 1 bước, không làm gì.
- Lỗi 1 (A05.35): "chạy thử" chỉ xét tin AI có ``` mới nhất; tin đó là hướng dẫn `ai-on` (khối bash) nên không thấy mã pygame phía trên → rơi xuống dự án. A05.36: GameStudio.findGame duyệt 16 tin gần nhất (mới trước), bỏ qua tin không có game.
- Lỗi 2: mô hình nhỏ viết PLAN rồi trả lời bằng chữ → lượt kết thúc. A05.36: nếu mới chỉ có PLAN, chưa ghi gì, nhắc MỘT lần "trả lời bằng đúng một hành động (LIST . / READ …)".
- Tệp: GameStudio.kt (findGame), MainActivity.kt, ProjectAgent.kt (nudged), build.gradle.kts (a05.36), CodeHighlightTest (+1 đúng tình huống ảnh), AutoProjectTest (+1).
- Kiểm thử: 174/174 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.36. LIVE thêm từ ảnh: cổng Termux kết nối lại được, công cụ "Dự án" chạy với Qwen trong app.
- GIT-VERIFIED A05.36: CI run 18 (commit 0aaa823) apk/build/a05-native thành công; APK release 28.375.841 byte, SHA-256 2b48807738136f5b7878ec333c4ee15cb85d62d2434506a086c34046c174ae80 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.36, có libaxt_qwen.so. Chưa LIVE.

### 17/12 23:37: LIVE A05.36 — Xưởng game tạo được "ran-san-moi", màn Chơi thử mở nhưng trang trắng lỗi → A05.37
- LIVE-VERIFIED (ảnh 23:37): "chạy thử" → Xưởng game làm game ran-san-moi (bản web) → màn hình Chơi thử mở (tiêu đề, Chơi lại, Đóng). Lỗi: khung game hiện "Trang web hiện không khả dụng… data:text/html;charset=utf-8;base64, … net::ERR_HTTP_RESPONSE_CODE_FAILURE".
- Nguyên nhân: WebView trên máy Tín gọi shouldInterceptRequest cho chính trang game (URL data:), hộp cát trả 403 cho mọi yêu cầu → chặn luôn trang. Bước chạy thử ngầm cũng không thấy lỗi JavaScript nào (vì trang không chạy) nên báo nhầm "không thấy lỗi".
- A05.37: GameSandbox.allowed cho phép data:, blob:, about: (cục bộ); mọi http/https/file/content vẫn chặn, blockNetworkLoads giữ nguyên. Lỗi tải trang chính (onReceivedError/onReceivedHttpError) được báo "Không tải được trang game" để bước chạy thử không báo nhầm; lỗi này không gửi AI sửa (là lỗi hộp cát của app).
- Tệp: ui/GameView.kt, MainActivity.kt (bỏ vòng sửa khi chỉ có lỗi tải trang), build.gradle.kts (a05.37), CodeHighlightTest (+1).
- Kiểm thử: 175/175 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.37. WebView thật chưa kiểm được trên máy Claude (Robolectric), cần thử trên điện thoại.
- CI run 19 (commit 09693fa) THẤT BẠI ở job apk: AutoUiTest.toolsTurnOnByThemselvesAfterOneConsent NullPointerException trong Compose runtime (RecomposeScopeImpl, scope null) khi mở MainActivity lần 2 trong cùng bài kiểm thử; job build/a05-native đạt; bản phát hành vẫn là A05.36. Trên máy Claude bài này đạt (ba lần CI trước cũng đạt) → không ổn định. Sửa: mỗi bài kiểm thử chỉ mở app một lần (tách thành laterStartsTurnToolsBackOnWithoutAsking dùng quyền đã cấp sẵn; decliningTheAutoToolsDialogIsRemembered bỏ lần mở thứ 2). 176/176 JVM PASS, AutoUiTest chạy lại 3 lần đều đạt.
- GIT-VERIFIED A05.37: CI run 20 (commit 8d759f9) apk/build/a05-native thành công; APK release 28.375.841 byte, SHA-256 39d282b017602f47bf6437bc249bf27b01e5d9784f2dacb2723d772f6ca091fc (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.37, có libaxt_qwen.so. Chưa LIVE.

### 17/12 23:57: LIVE A05.37 — game hiện được, nhưng thiếu nút di chuyển và chat quên game → A05.38
- LIVE-VERIFIED A05.37 (ảnh 23:57, Offline, 4 công cụ bật): bấm Chơi thử ở tin "Xưởng game · ran-san-moi" → trang game tải được. Bằng chứng: Tín chơi và nhắn "thiếu nút di chuyển".
- Lỗi 1: game rắn chỉ điều khiển bằng phím mũi tên; điện thoại không có bàn phím nên không chơi được.
- Lỗi 2: "thiếu nút di chuyển" và "vẫn chưa có" đi vào chat thường. Qwen trả lời giả giọng "Xưởng game: AI sửa lỗi…" nhưng không sửa gì. Nguyên nhân: cập nhật app → mở lại chat → show() xóa activeGame; nút Chơi thử trên tin cũ không bật lại "Sửa game".
- Lỗi 3: "gũi lại code mowia" (gửi lại code mới) có chữ "code" nên ToolRouter đưa vào dự án Termux ~/ran-san-moi (bản pygame cũ) → "Kế hoạch: Đọc cấu trúc".
- A05.38:
  - Mở lại chat có game trong 2 tin cuối → nhãn "Sửa game" bật lại.
  - Bấm Chơi thử (tin Xưởng game hoặc khối HTML) → bật "Sửa game" cho game đó.
  - Khối mã của game đang sửa chơi đúng game đó, không tạo bản sao html-….
  - Luật viết game: game có di chuyển PHẢI có nút ◀ ▲ ▼ ▶ bằng <button> dưới canvas.
  - Kiểm tra tĩnh: có phím mũi tên mà không có <button> → lỗi NO_BUTTONS, AI tự sửa (≤2 lần).
  - GameStudio.wantsCode ("gửi lại code mới", "xem mã game", chịu gõ sai "gũi… mowia") → hiện mã HTML của game đang sửa hoặc game trong 8 tin gần nhất.
- Tệp: GameStudio.kt (RULES, NO_BUTTONS, wantsCode), MainActivity.kt (recentGame, show, playHtml, onPlayGame, nhánh wantsCode), build.gradle.kts (a05.38), GameStudioTest (+2), GameEditUiTest (mới, đúng tình huống ảnh).
- Kiểm thử: 179/179 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.38, có libaxt_qwen.so. Chưa GIT-VERIFIED, chưa LIVE.
- Game ran-san-moi đang lưu trên máy Tín vẫn là bản cũ: sau khi cập nhật, bấm Chơi thử → Đóng → nhắn "thêm nút di chuyển".
- Tín hỏi thêm cách huấn luyện như mục 2 (GPU miễn phí). Claude trả lời: Kaggle (ổn định nhất), Colab miễn phí, Lightning AI/Modal (tín dụng tháng). GPU miễn phí 15–16 GB chỉ vừa Qwen3.5 4B/2B (LoRA bf16); 9B cần ~22 GB; Unsloth không khuyên 4-bit cho Qwen3.5. Chưa có quyết định, không làm gì tốn phí.
- GIT-VERIFIED A05.38: CI run 21 (commit 33eb37a) apk/build/a05-native thành công; APK release 28.375.841 byte, SHA-256 d33ce4860180b40d940cc6e7ea8ade7a703adf447dc104032965339fa7504061 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.38, có libaxt_qwen.so. Chưa LIVE.

### 18/12 00:22: LIVE A05.38 — vẫn không có nút → A05.39 (AI tự viết nút, app kiểm tra nút)
- LIVE (ảnh 00:22):
  - "ko có nút duy chuyển" và "game rắn săn mồi ko có nút di chuyển" vẫn vào chat thường. Chip đang tắt, game ở xa hơn 2 tin cuối. Qwen trả lời vô nghĩa.
  - Sau khi bấm Chơi thử, chip "Sửa game: ran-san-moi" hiện (A05.38 đạt). "không có nút di chuyển" vào Xưởng game: "Đã sửa game ran-san-moi (164 dòng) · Chạy thử: không thấy lỗi".
  - Màn Chơi thử vẫn chỉ có canvas (Điểm: 0, mồi đỏ, rắn xanh), không thấy nút nào.
- Claude định cho màn Chơi thử tự hiện nút ◀ ▲ ▼ ▶. Tín bác: "Ko đc ai phải tự biết mà viết chứ". Đã bỏ cách đó, không đưa vào mã.
- A05.39:
  - Luật viết game: game có di chuyển PHẢI tự có 4 nút <button> ◀ ▲ ▼ ▶ to 64px ngay dưới canvas (canvas ≤60% màn hình), mỗi nút gắn touchstart và click.
  - Kiểm tra tĩnh: có phím (Arrow…/keyCode/which) mà không có <button> → lỗi.
  - Chạy thử ngầm đo như người kiểm thử:
    - trước mã game, ghi lại các addEventListener;
    - WebView kiểm tra có kích thước màn hình thật trừ thanh trên;
    - mỗi nút được đo: hiện trong khung không (kích thước, display, visibility, opacity, vị trí) và có xử lý chạm không.
  - Sai thì gửi lỗi cụ thể cho AI: không có nút / nút không hiện trên màn hình WxH / bấm không có tác dụng. Không đo được thì không báo.
  - Đã chạy mã đo trên Chromium thật (Playwright): nút hiện và có xử lý = 11; nút dưới canvas cao 1500px và nút display:none = 00; nút không có xử lý = 10.
  - Định tuyến: chip tắt nhưng có game trong 12 tin gần nhất, và tin nhắn nói về game (nút, di chuyển, điều khiển, game, tên game…, không phải câu hỏi) → Xưởng game sửa game đó, chip bật lại.
- Tệp: GameStudio.kt (RULES, NO_BUTTONS, controlProblems, aboutGame), ui/GameView.kt (RECORD, MEASURE, kích thước kiểm tra), MainActivity.kt (định tuyến), build.gradle.kts (a05.39), GameStudioTest (+2 và sửa 1), GameEditUiTest (thêm tình huống chip tắt).
- Kiểm thử: 181/181 JVM PASS (4 bỏ qua mạng thật); APK native build đạt, v1.3-a05.39, có libaxt_qwen.so. Chưa GIT-VERIFIED, chưa LIVE.
- GIT-VERIFIED A05.39: CI run 22 (commit 45b75f5) apk/build/a05-native thành công. APK release 28.375.841 byte, SHA-256 625cfb043f9fc0c210d9598b61a6a67ff9a78e7dc4d289f0b0ca53b52b5365a6 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.39, có libaxt_qwen.so. Chưa LIVE.
- Yêu cầu mới của Tín: "đang chạy ko chạy thêm cửa sổ khác được; bố cục tin nhắn chưa được tốt; phần mã viết xong phải gói vô, ấn xem mới mở ra xem". Claude làm A05.40.

### 18/12 ~00:40–03:00: A05.40 — mở chat khác khi AI đang chạy, mã gói gọn, game mới không lặp, sửa theo dòng, game đẹp hơn
- Yêu cầu Tín:
  - "đang chạy ko chạy thêm cửa sổ khác được; bố cục tin nhắn chưa được tốt; phần mã viết xong phải gói vô, ấn xem mới mở ra xem";
  - "chạy thêm một dự án khác thì vô vẫn giống rắn săn mồi";
  - "yêu cầu sửa thì AI viết lại toàn bộ, tốn thời gian";
  - "game làm ra còn quá xấu";
  - "làm studio như Godot để làm đồ họa cho game" (để A05.41);
  - "Đề xuất làm luôn để tôi đi ngủ còn bạn làm": Claude tự quyết và làm.
- A05.40:
  - Nhiều cửa sổ:
    - Khi AI đang trả lời vẫn mở được chat khác hoặc chat mới; lịch sử không còn bị khóa.
    - Chip "Đang chạy: <tên> ›" để quay lại chat đang chạy.
    - Tin gửi ở chat khác được xếp hàng, có dòng "Đang chờ · AI trả lời khi xong việc kia". Chỉ có một Qwen nên các tin chạy lần lượt, mỗi tin chạy trong đúng chat của nó.
    - Ngăn kéo có nhãn Đang chạy / Đang chờ.
    - Không xóa được chat đang chạy: app báo dừng trước.
  - Mã gói gọn:
    - Khối mã dài hơn 10 dòng hiện thẻ "ngôn ngữ · N dòng", dòng đầu và nút "Xem mã".
    - "Xem mã" mở toàn màn hình, có số dòng, Sao chép, Chơi thử (HTML).
    - Khi AI đang viết chỉ hiện 12 dòng cuối.
  - Game mới không lặp:
    - "làm game khác/mới", hoặc nêu tên game mới khi đang sửa game, sẽ tạo game mới.
    - Không nêu tên thì app chọn ý tưởng chưa làm trong danh sách: rắn săn mồi, bắn gạch, hứng trái cây, chim bay, bắn thiên thạch, đập chuột, lật thẻ, cờ caro.
  - Sửa theo dòng:
    - AI nhận tệp có số dòng và trả "EDIT a-b" kèm khối mã thay thế; app áp từng chỗ.
    - Số dòng không khớp thì AI viết lại cả tệp (dự phòng).
    - Hạn token khi sửa là 300–1200, thay vì 2048.
  - Game đẹp hơn:
    - Thêm hướng dẫn giao diện: nền tối chuyển màu, canvas rộng 92%, bo góc, màu sáng, nút tròn mờ, lớp phủ Bắt đầu/Thua, hiệu ứng khi ghi điểm.
    - Bước chạy thử đo giao diện: nền trắng trơn, canvas hẹp hơn 60% màn hình, nút kiểu mặc định của trình duyệt. Có lỗi thì báo "Giao diện: …" để AI sửa.
    - Mã đo đã chạy trên Chromium thật: trang xấu cho bg=0, cw=51, d=2; trang đẹp cho bg=1, cw=92, d=0.
- Tệp:
  - ChatWindows.kt (mới): ChatView, WaitingMessage, ChatQueue.
  - MainActivity.kt: openChat, waitFor, afterTurn, submit, saveChat, định tuyến game khác.
  - ui/ChatScreen.kt: chip Đang chạy, FlowRow, UserBubble chờ, nhãn ngăn kéo.
  - ui/MarkdownView.kt: CodeBlock gói gọn, CodeViewer.
  - GameStudio.kt: IDEAS/plan, wantsNewGame, LOOK, EDITS, numbered, LineEdit/applyEdits/revise, pageProblems.
  - ui/GameView.kt: đo bg/cw/d.
  - ChatIntent.kt: wantsAnother.
  - build.gradle.kts: a05.40.
  - Kiểm thử: GameStudioTest (+5), GameEditUiTest (+1), ChatWindowsUiTest (mới, cổng giả 127.0.0.1:18787), FakeAndroidKeyStore (mới, cho PairingStore trong Robolectric).
- Kiểm thử:
  - 187/187 JVM PASS. 6 bài cần cổng Termux thật chạy riêng với cổng a03 cục bộ: đạt. 4 bài cần mạng thật bỏ qua.
  - Kiểm thử giao diện (AutoUiTest, ChatWindowsUiTest, GameEditUiTest, TaskCenterTest) chạy lặp 5 lần: đạt cả 5.
  - Một lần chạy toàn bộ có AutoUiTest lỗi NPE Compose chập chờn. Nghi do bộ kiểm thử Compose dùng UnconfinedTestDispatcher (đã xác nhận trong thư viện 1.6.5), nên mã sau withContext(IO) chạy trên luồng IO; trên điện thoại đoạn này chạy trên luồng chính. Chạy lại riêng và toàn bộ đều qua.
  - APK native v1.3-a05.40 có libaxt_qwen.so.
  - Chưa GIT-VERIFIED, chưa LIVE.
- GIT-VERIFIED A05.40: CI run 23 (commit 8dd68af) apk/build/a05-native thành công. APK release 28.408.609 byte, SHA-256 f078961e55e6c9cd9c6676c06a7835652341bb90327e2cf72fbc4e3f4bc149d6 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.40, có libaxt_qwen.so. Chưa LIVE.

### 18/12 ~03:00–05:00: A05.41 — Xưởng đồ họa (vẽ ảnh pixel cho game)
- Yêu cầu Tín: "Làm studio như Godot để có thể làm đồ họa cho game"; "game làm ra còn quá xấu". Tín đi ngủ, giao Claude tự quyết.
- A05.41: thêm tab **Xưởng** ở thanh dưới (Chat · Terminal · Kho mã · Xưởng · Cài đặt). Có 2 mục:
  - **Đồ họa** (thư viện ảnh pixel):
    - Ảnh pixel 16×16 hoặc 32×32, nhiều khung hình (hoạt hình, tối đa 8).
    - 12 ảnh mẫu Claude tự vẽ cho app: tim, dong_xu, sao, tao, bom, tau, thien_thach, chim, chuot, gio, gach, nhan_vat. Có thể sửa hoặc xóa.
    - **Vẽ mới** (chọn 16×16 hoặc 32×32).
    - Trình vẽ:
      - công cụ Bút, Tẩy, Đổ màu, Hút màu, Lật, Lưới, Hoàn tác, Làm lại, Xóa hết;
      - bảng 15 màu;
      - khung hình: + Khung, Xóa khung, Xem chạy;
      - đặt tên, Lưu, Xóa ảnh.
    - Tên ảnh là tên game dùng, ví dụ SPRITES.tau.
  - **AI vẽ**:
    - Gõ "con mèo cam"; Qwen trong app trả về lưới 16 dòng × 16 ký tự màu; app dựng thành ảnh, lưu và mở trình vẽ để chỉnh tiếp.
    - Ảnh hiện dần khi AI đang viết; có nút Dừng.
    - App đọc được cả khi AI viết lộn xộn: có dấu cách, đánh số dòng, chữ hoa, bị cắt giữa chừng, hoặc vẽ 8×8 (app phóng lên).
    - Chế độ GPT thì dùng GPT qua cổng Termux. Không có Qwen thì app báo cần nhập Qwen.
  - **Game**:
    - Danh sách game làm trong app, có Chơi thử và Sửa.
    - Sửa: về Chat với nhãn "Sửa game: …" bật sẵn.
- Game dùng ảnh:
  - Lời nhắc tạo game có danh sách ảnh và cách vẽ: ctx.imageSmoothingEnabled=false; ctx.drawImage(SPRITES.ten, x, y, rộng, cao); SPRITES.ten.frames[i].
  - Khi sửa game: chỉ đưa tên ảnh. Chỉ đưa khi yêu cầu nói về ảnh/đẹp, hoặc game đã dùng ảnh (tiết kiệm ngữ cảnh 4096).
  - Khi chơi thử và chạy thử, app chèn một dòng script dựng SPRITES bằng canvas, nên vẽ được ngay, không phải chờ tải. Tệp game lưu vẫn gọn, số dòng báo lỗi không lệch.
  - Kiểm tra tĩnh: game gọi SPRITES.x mà Xưởng không có ảnh x thì báo lỗi để AI sửa.
  - Câu nhận xét kiểu "dùng hình ảnh/đồ họa cho đẹp hơn" ngay sau game sẽ vào Xưởng game.
- Lưu trữ: thư mục sprites/<tên>.sprite trong bộ nhớ riêng của app, dạng chữ. Ảnh mẫu chỉ chép vào một lần; ảnh đã xóa không quay lại.
- Tệp:
  - Sprites.kt (mới): Sprite, Sprites (bảng màu, mã hóa, tô, lật, AI vẽ, chèn SPRITES), SpriteStore.
  - ui/SpriteStudio.kt (mới): StudioScreen, SpriteDraft, PixelCanvas, AiDrawPanel.
  - ui/BottomBar.kt: tab Xưởng. ui/AppIcons.kt: biểu tượng Studio.
  - GameStudio.kt: tham số art cho các lời nhắc; problems kiểm SPRITES.
  - MainActivity.kt: Screen.STUDIO, drawSprite, chèn ảnh khi chơi và chạy thử.
  - build.gradle.kts: a05.41.
  - Kiểm thử: SpritesTest (mới, 9), SpriteStudioUiTest (mới), ScreenshotTest (thêm 4 ảnh màn Xưởng).
- Kiểm thử:
  - 197/197 JVM PASS. 6 bài cần cổng Termux thật chạy riêng với cổng a03 cục bộ: đạt. 4 bài cần mạng thật bỏ qua.
  - Đoạn script SPRITES chạy trên Chromium thật: SPRITES.tim rộng 16, điểm (5,5) màu #ef4444, điểm (0,0) trong suốt, dong_xu có 2 khung, vẽ tau.frames[1] không lỗi. Ảnh chụp cho thấy ảnh sắc nét.
  - Ảnh chụp màn Xưởng (tối và sáng) đã xem: thư viện, trình vẽ, AI vẽ, danh sách game.
  - APK native v1.3-a05.41 có libaxt_qwen.so.
  - Chưa GIT-VERIFIED, chưa LIVE.
- Chưa làm: AI vẽ nhiều khung hình; bảng màu tự chọn; xuất game ra tệp HTML có kèm ảnh.
- GIT-VERIFIED A05.41: CI run 24 (commit 86c5117) apk/build/a05-native thành công. APK release 28.490.529 byte, SHA-256 cb9f9f1537c857d4c972b823d46c594715829f9f3e622359f37382fa215d9382 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.41, có libaxt_qwen.so. Chưa LIVE. Chưa thử AI vẽ và game dùng ảnh với Qwen thật (máy phát triển không có mô hình).
- Việc nhỏ để lần sau: SpriteStore.list() nên bỏ ảnh trùng tên (chỉ xảy ra nếu ai đó tự chép tệp vào thư mục sprites). → Đã làm ở A05.42.

### 18/12: A05.42 — Chat tự dùng Xưởng, bỏ giới hạn 10 phút
- Tín báo (sau A05.41): "Dùng tính năng vẽ bị bung them 100 tính năng / Ai làm việc bị giới hạn 10 phút khubg chat tự động sử dụng xưởng".
- Nguyên nhân (kiểm bằng bài thử định tuyến tạm):
  - Tin "dùng tính năng vẽ…" trong Chat không vào Xưởng. ToolRouter đưa nó sang AI dự án/tự hành, nên AI tự thêm tính năng vào dự án.
  - Lượt AI tự hành bị cắt ở mốc 10 phút (AutoTaskService.LIMIT_MS).
  - Qwen trong app còn một giới hạn riêng: mỗi lần viết tối đa 600 giây (qwen_jni.cpp).
  - Cách hiểu này là suy đoán từ câu chữ; đã hỏi Tín ảnh chụp nếu "bị bung" là lỗi khác.
- A05.42, Chat tự dùng Xưởng (DrawIntent.kt mới, chạy trước mọi nhánh khác trong send()):
  - "vẽ con mèo cam", "tạo sprite con rồng", "ve con meo":
    - AI vẽ ngay trong Chat, ảnh hiện dần theo từng dòng;
    - xong thì lưu vào Xưởng với tên dùng trong game (SPRITES.meo_cam);
    - tin nhắn có khung ảnh và nút **Sửa trong Xưởng** (mở trình vẽ đúng ảnh đó).
  - "vẽ nhân vật cho game rắn săn mồi", hoặc vẽ khi nhãn "Sửa game" đang bật: vẽ xong, AI sửa luôn game đó để dùng ảnh. Game được chọn theo thứ tự: đang sửa → tên trong tin → game vừa làm → game mới nhất.
  - "làm game bắn máy bay, vẽ máy bay": vẽ máy bay trước, rồi tạo game mới dùng ảnh đó.
  - "làm đồ họa cho game", "game rắn săn mồi xấu quá": sửa game hiện có để vẽ bằng ảnh trong Xưởng (trước đây tạo nhầm game mới).
  - "dùng tính năng vẽ", "mở xưởng" (không nói vẽ gì): mở tab Xưởng, Chat ghi cách dùng. Không gọi AI nào.
  - Không đụng: "vẽ biểu đồ/sơ đồ", "code python vẽ…", "cách vẽ…", "kể về con mèo" ("vẽ" và "về" giống nhau khi bỏ dấu, nên app đọc chữ có dấu). "táo" và "tạo" cũng giống nhau khi bỏ dấu, nên chỉ phần còn lại của tin mới được xét là yêu cầu làm game mới.
  - Game mới: app chọn ảnh hợp với game và ghi "Nên dùng: SPRITES.x" trong lời nhắc. Ví dụ rắn săn mồi → tao, bắn thiên thạch → thien_thach, flappy → chim.
  - Khối ảnh không được gửi lại cho AI trong lịch sử chat; thay bằng "[ảnh pixel]" cho đỡ tốn ngữ cảnh 4096.
  - SpriteStore.list() bỏ ảnh trùng tên.
- A05.42, bỏ giới hạn 10 phút:
  - Lượt AI tự hành không còn bị cắt ở 10 phút. AI làm đến khi xong.
  - App chỉ tự dừng khi 20 phút liền không có chữ hoặc bước mới (coi là treo), hoặc khi đã chạy 3 giờ (chốt an toàn). Wakelock cũng tối đa 3 giờ.
  - Qwen trong app (C++):
    - đọc lời nhắc tối đa 5–15 phút tùy độ dài;
    - khi đang viết, chỉ dừng nếu 180 giây không ra chữ mới;
    - không còn mốc tổng 10 phút; độ dài vẫn giới hạn 2048 token.
  - Hộp "Bật AI tự hành?" ghi lại luật mới.
- Tệp:
  - DrawIntent.kt (mới).
  - Sprites.kt: liveRows, blockPicture, stripBlocks, relevant, promptList(prefer, limit), list() không trùng.
  - ui/SpriteStudio.kt: SpriteBlock, LocalOpenSprite, StudioScreen mở ảnh được yêu cầu.
  - ui/MarkdownView.kt: khối ```sprite hiện thành ảnh.
  - MainActivity.kt: nhánh vẽ trong send(), drawInChat, drawFromChat, gameArt, openStudio, buildNewGame, artTarget, bộ canh giờ mới.
  - GameStudio.kt: GameStore.newest(). ConversationStore.kt: bỏ khối ảnh khỏi lịch sử.
  - AutoTaskService.kt: LIMIT_MS 3 giờ, IDLE_MS 20 phút, stopReason. cpp/qwen_jni.cpp: hạn theo từng token.
  - build.gradle.kts: a05.42.
- Kiểm thử mới:
  - DrawIntentTest (5): các câu vẽ/không vẽ, kể cả câu gốc của Tín, gõ không dấu và dấu rời.
  - SpritesTest +3: ảnh hiện dần, khối ảnh, bỏ khỏi lịch sử, chọn ảnh hợp game, danh sách không trùng.
  - DrawChatUiTest (2, cổng Termux giả trả lời thay GPT):
    - "dùng tính năng vẽ" mở Xưởng, không gọi AI;
    - "vẽ con mèo cam" ra ảnh trong chat và lưu meo_cam;
    - "Sửa trong Xưởng" mở trình vẽ;
    - "vẽ quả táo cho game rắn săn mồi" vẽ xong sửa đúng game ran-san-moi (không tạo game mới); tệp game có SPRITES.qua_tao.
  - TurnLimitTest: 15 phút vẫn chạy; 20 phút treo thì dừng; 3 giờ thì dừng.
  - ScreenshotTest thêm ảnh 17 (khung ảnh trong chat, nền tối và sáng): đã xem, đen trắng, không tím.
- Kết quả:
  - TESTED: 208/208 JVM PASS (10 bỏ qua). 6 bài cần cổng Termux thật chạy riêng với cổng a03 cục bộ: CodeEditTest 6/6, ProjectAgentTest 10/10, TerminalTest 4/4.
  - APK native v1.3-a05.42 có libaxt_qwen.so (biên dịch được mã C++ mới).
  - Chưa GIT-VERIFIED, chưa LIVE. Chưa thử với Qwen thật trên máy (máy phát triển không có mô hình).
- GIT-VERIFIED A05.42: CI run 25 (commit 2f7bd38) apk/build/a05-native thành công. APK release 28.506.913 byte, SHA-256 ac0419ddde3e8b888433ae9c7d4ff56279176c0ab73066c57b2d7da683d2cc82 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.42, có libaxt_qwen.so. Chưa LIVE.

### 18/12: A05.43 — Ảnh 100×100 (Tín: "Nân lên 100x100")
- Ảnh chụp của Tín (08:15): Xưởng → AI vẽ "vẽ con mèo cam" báo đỏ "Mô hình chưa sẵn sàng.".
  - Nguyên nhân: AI đã trả lời. Nhưng kết quả mô hình (ModelResult) luôn mang sẵn lỗi mặc định "Mô hình chưa sẵn sàng.", và app hiện lỗi đó mỗi khi không đọc được lưới 16×16.
  - Sửa: chỉ báo lỗi khi AI không trả lời gì. Có trả lời mà không ra ảnh thì ghi "AI chưa vẽ ra ảnh. … AI viết: «…»" (140 ký tự đầu).
- Ảnh 100×100:
  - AI vẽ bằng SVG (circle, ellipse, rect, polygon, path…; tối đa 1200 token) thay vì lưới ký tự. Lưới 100×100 là 10.000 ký tự, Qwen trên máy không viết nổi.
  - App tự đổi SVG thành điểm ảnh (SvgArt.kt, Kotlin thuần, không làm mịn cạnh) và lấy màu gần nhất trong bảng 32 màu.
  - Khi AI đang viết, ảnh hiện dần từng hình, cả trong Chat lẫn trong Xưởng. Bấm Dừng giữa chừng thì khối ảnh ghi "Vẽ dở, đã dừng".
  - Xưởng → AI vẽ: mặc định 100×100, vẫn chọn được 16×16 kiểu cũ. Chat "vẽ …" vẽ 100×100.
  - Bảng màu 32: 16 màu cũ giữ nguyên, thêm 16 màu sáng/tối. Ảnh cũ tự nhận bảng 32 màu, nhìn không đổi.
  - 12 ảnh mẫu vẽ lại ở 100×100 (17 khung), giữ tên cũ nên game cũ vẫn chạy.
    - Ảnh mẫu 16×16 chưa bị sửa: thay bằng bản mới.
    - Ảnh đã sửa hoặc đã xóa: giữ nguyên.
- Trình vẽ:
  - Cỡ ảnh: 100×100, 64×64, 32×32, 16×16.
  - Ảnh lớn có:
    - hai ngón để phóng to (tới 16 lần) và kéo ảnh;
    - công cụ Kéo; nút Phóng to và Vừa khung;
    - nét 1, 3, 6.
  - Kéo nhanh không đứt nét (app nối các điểm chạm). Đặt ngón thứ hai thì nét vừa vẽ được bỏ.
  - Ảnh vẽ bằng một bitmap, nhanh hơn vẽ 10.000 ô vuông. Lưới chỉ hiện khi ô đủ lớn.
- Game: danh sách ảnh trong lời nhắc ghi thêm cỡ ảnh.
- Tệp:
  - SvgArt.kt (mới).
  - Sprites.kt:
    - SIZES, PALETTE 32 màu;
    - svgPrompt, svgTokens, fromReply, replyHint, shapeCount, line;
    - ảnh mẫu 100×100; SpriteStore.seed bản "2".
  - ui/SpriteStudio.kt:
    - vẽ bằng bitmap; phóng to và kéo; cỡ nét;
    - hộp chọn cỡ ảnh; AI vẽ 100×100;
    - khối ảnh SVG trong chat.
  - MainActivity.kt: drawSprite(size), drawInChat 100×100, sửa lỗi báo sai.
  - build.gradle.kts: a05.43.
- Kiểm thử:
  - SvgArtTest (7, mới).
  - SpritesTest thêm 5 (tổng 17):
    - ảnh mẫu 100×100;
    - nâng cấp ảnh mẫu cũ; bảng màu cũ;
    - trình vẽ lớn; đọc trả lời của AI;
    - ghi starters.png để so bằng mắt.
  - DrawChatUiTest thêm 1 (tổng 3): AI không ra ảnh thì hiện "AI viết: …", không còn "Mô hình chưa sẵn sàng".
  - SpriteStudioUiTest: ảnh 100×100, Nét 3, Phóng to, chạm đúng điểm ảnh.
  - ScreenshotTest thêm ảnh 14b (phóng to).
- Kết quả:
  - TESTED: 221/221 JVM PASS (10 bỏ qua).
  - Cổng a03 cục bộ: CodeEditTest 6/6, ProjectAgentTest 10/10, TerminalTest 4/4.
  - Chromium đọc được SPRITES 100×100 (2 khung, đúng màu).
  - Bảng ảnh mẫu do app vẽ khớp bản xem trước trên Chromium.
  - Đã xem ảnh chụp 13, 14, 14b, 15, 17.
  - APK native dựng được, có libaxt_qwen.so.
  - Chưa GIT-VERIFIED, chưa LIVE. Chưa thử Qwen thật vẽ SVG.
- GIT-VERIFIED A05.43: CI run 27 (commit 4effc5e) apk/build/a05-native thành công. APK release 28.556.065 byte, SHA-256 9f8755b6646fe09ec6405a9c0d97df252ce15f5f78af34ec66a1243ac4bc1c89 (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.43, có libaxt_qwen.so. Chưa LIVE.

### 18/12: A05.44 — AI vẽ đúng vật, vẽ tiếp khi rời Xưởng
- Ảnh chụp của Tín (09:26) sau khi cài A05.43: AI vẽ "mèo" ra một hình tròn đỏ có viền và đốm sáng. Tín: "Này đâu phải con mèo", "Hiện tại thoát ra xưởng ai ko vẽ nữa sữa lại".
- Nguyên nhân 1: lời nhắc A05.43 có một hình mẫu (hình tròn đỏ có viền, đốm sáng). Qwen chép nguyên hình mẫu đó thay vì vẽ mèo.
  - Sửa: bỏ hình mẫu. Lời nhắc bảo AI:
    - nghĩ xem vật có bộ phận gì (con vật: đầu, tai, mắt, mũi, miệng, ria, thân, chân, đuôi);
    - vẽ đủ bộ phận với màu thật, mỗi bộ phận có ghi chú tên (<!-- tai trái -->);
    - vẽ phần sau trước, mắt mũi cuối;
    - y tính từ trên xuống; con vật đầu to, mắt to; 12–40 hình.
  - Tối đa 1500 token. App bỏ qua ghi chú khi đổi ra điểm ảnh.
- Nguyên nhân 2: Qwen trong app luôn chọn chữ chắc nhất, nên vẽ lại cùng một yêu cầu ra y hệt ảnh cũ.
  - Sửa: riêng khi vẽ, Qwen chọn chữ có ngẫu nhiên (temperature 0,7, top-k 40, min-p 0,05), nên Vẽ lại ra ảnh khác. Chat, lập trình, game vẫn chọn cố định như cũ.
  - Mã C++ ở axt_sampler.h.
- Nguyên nhân 3: phần AI vẽ nằm trong màn hình Xưởng, nên rời Xưởng là việc vẽ bị hủy.
  - Sửa: việc vẽ (StudioState) thuộc về app.
    - Sang tab khác hay bấm Back, AI vẫn vẽ tiếp. Quay lại Xưởng thấy tiến độ, hoặc ảnh đã vẽ xong và đã lưu.
    - Khi vẽ, app bật dịch vụ nền (thông báo "A XT AI đang làm việc", có nút Dừng), nên rời app hay tắt màn hình vẫn vẽ tiếp. Vẽ trong Chat cũng vậy.
  - Ảnh đang vẽ tay dở cũng không mất khi sang tab khác.
- Khung AI vẽ:
  - Vẽ xong, ảnh hiện ngay trong khung (không tự mở trình vẽ), kèm nút Vẽ lại và Sửa.
  - Vẽ lại cùng yêu cầu thì thay ảnh vừa vẽ, giữ tên (không sinh meo_cam_2, meo_cam_3).
  - Bấm Dừng thì ghi "Đã dừng.".
- Tệp:
  - cpp/axt_sampler.h (mới); cpp/qwen_jni.cpp nhận thêm tham số temperature.
  - EmbeddedModels.kt: QwenNative.generate(…, temperature, …), inferWhile(…, temperature = 0).
  - Sprites.kt: svgPrompt mới, svgTokens 1500.
  - SvgArt.kt: bỏ ghi chú.
  - ui/SpriteStudio.kt: StudioState, khung AI vẽ mới.
  - MainActivity.kt:
    - StudioState ở gốc app;
    - drawSprite bật dịch vụ nền và dùng temperature 0,7.
  - build.gradle.kts: a05.44.
- Kiểm thử:
  - SpritesTest: lời nhắc không còn hình nào để chép, có "bộ phận" và ghi chú tên.
  - SvgArtTest: ghi chú không bị vẽ, kể cả ghi chú có hình bên trong hoặc chưa đóng.
  - DrawChatUiTest thêm 1 (tổng 4):
    - đang vẽ thì sang tab Chat, AI trả lời lúc đang ở Chat;
    - quay lại Xưởng thấy "Đã vẽ xong, đã lưu: SPRITES.meo_cam";
    - Vẽ lại thay đúng ảnh đó (không có meo_cam_2);
    - Sửa mở trình vẽ.
  - SpriteStudioUiTest: đang vẽ tay, sang Chat rồi quay lại, ảnh vẫn mở, lưu được nét đã vẽ.
  - Bộ chọn chữ (axt_sampler.h) chạy thử với llama.cpp đúng bản của app, dựng trên máy phát triển:
    - temperature 0,7: 40 lần ra 6 chữ khác nhau, đều trong nhóm chữ có khả năng;
    - temperature 0: luôn cùng một chữ;
    - NaN: chọn cố định; 50: bị giới hạn, vẫn hợp lệ.
- Kết quả:
  - TESTED: 222/222 JVM PASS (10 bỏ qua).
  - Cổng a03 cục bộ: CodeEditTest 6/6, ProjectAgentTest 10/10, TerminalTest 4/4.
  - APK native dựng được; libaxt_qwen.so có bộ chọn chữ mới.
  - Chưa GIT-VERIFIED, chưa LIVE. Chưa thử Qwen thật vẽ (máy phát triển không có mô hình).
- GIT-VERIFIED A05.44: CI run 28 (commit 795374c) apk/build/a05-native thành công. APK release 28.556.065 byte, SHA-256 76d483fe552275af09c00f22bfdeef34cb8f290d19481b5120e3269299026e0c (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.44, có libaxt_qwen.so (có bộ chọn chữ mới). Chưa LIVE.

### 18/12: A05.45 — Thư viện mẫu vẽ (Tín: "Nó vẽ cái gì vậy")
- Ảnh chụp của Tín (09:55) sau khi cài A05.44: Xưởng → AI vẽ "vẽ con chó" ra một khối đỏ, một hình bầu dục vàng và vài nét đen, lưu tên SPRITES.anh. Tín: "Nó vẽ cái gì vậy".
- Nguyên nhân:
  - Qwen trên điện thoại có nghĩ ra bộ phận (đầu đỏ má hồng, thân vàng, đuôi…) nhưng đặt vị trí và cỡ hình kém, nên không ra con chó. Sửa lời nhắc thêm nữa không khắc phục được: mô hình nhỏ không giỏi tọa độ.
  - Tên "anh": app bỏ dấu trước khi bỏ từ đệm, nên "chó" thành "cho" và bị bỏ như chữ "cho". Không còn chữ nào nên app dùng tên mặc định "anh" (ảnh).
- Cách làm mới: **thư viện mẫu vẽ** trong app, không cần AI, không cần mạng.
  - 50 mẫu mới vẽ tay bằng SVG kiểu chibi (đầu to, mắt to, có viền và bóng), 142 kiểu; cộng 11 ảnh mẫu cũ của Xưởng = 61 mẫu.
    - Con vật (27): chó, mèo, thỏ, gấu, gấu trúc, heo, cáo, sói, hổ, sư tử, khỉ, chuột, bò, cừu, voi, gà, vịt, cá, ếch, rùa, rắn, khủng long, rồng, ong, bướm, chim cánh cụt, cú.
    - Đồ vật (19): cây, hoa, nấm, nhà, kiếm, khiên, rương, chìa khóa, bình thuốc, mây, mặt trời, mặt trăng, kim cương, vương miện, lửa, xe, bụi cây, cà rốt, dâu tây.
    - Nhân vật (4): slime, ma, robot, người tuyết.
  - Đổi màu theo lời: "con mèo màu đen", "con chó trắng"… (15 họ màu). Thú màu tối có viền mắt trắng để vẫn thấy mắt.
  - Mẫu được viết bằng tools/mau-ve/gen_mau.py, sinh ra MauVeData.kt. Thêm mẫu: sửa gen_mau.py, chạy `python3 tools/mau-ve/gen_mau.py`, rồi chạy MauVeTest. Không sửa tay MauVeData.kt.
- Xưởng → AI vẽ:
  - Có mẫu: vẽ ngay từ mẫu, không chờ AI, ghi rõ "Vẽ từ mẫu có sẵn: chú chó ngồi (kiểu 1/4)".
  - Vẽ lại: đổi sang kiểu khác của mẫu, thay đúng ảnh vừa vẽ (không sinh cho_2).
  - Nút **AI tự vẽ**: bỏ mẫu, để Qwen tự vẽ như A05.44.
  - Yêu cầu vượt quá mẫu ("con chó đội mũ đỏ"): Qwen sửa SVG của mẫu (thêm mũ). Nếu Qwen làm hỏng (mất hình hoặc mất nửa ảnh) thì giữ ảnh mẫu và báo "AI chưa thêm được «đội mũ đỏ»".
  - Không có mẫu ("con kỳ lân"): AI tự vẽ như cũ.
  - Lúc chưa nhập gì, khung gợi ý "Có sẵn 61 mẫu vẽ ngay: chó, mèo, thỏ…".
- Chat:
  - "vẽ con mèo cam": vẽ từ mẫu, lưu vào Xưởng, kèm lời "Muốn AI tự vẽ thì nhắn: *AI tự vẽ mèo cam*".
  - Nhắn lại cùng câu: dùng lại ảnh có sẵn ("Xưởng đã có **meo_cam**"), không vẽ trùng.
  - Câu có "tự vẽ / không dùng mẫu" thì AI tự vẽ.
  - "vẽ quả táo cho game rắn săn mồi": dùng ảnh mẫu SPRITES.tao rồi sửa game như A05.42.
- Ảnh 16×16 từ mẫu: thu nhỏ bằng cách lấy màu nhiều nhất trong từng ô (viền thắng khi bằng phiếu), nên vẫn nhận ra hình.
- Tên ảnh: giữ dấu khi lọc từ đệm, "vẽ con chó" → SPRITES.cho; "con chó màu đen" → SPRITES.cho_den.
- Lưu ý với quyết định cũ của Tín ("Ko đc ai phải tự biết mà viết chứ", A05.39, về nút game): dùng mẫu là lựa chọn của Claude để ảnh đẹp ngay trên điện thoại. App luôn ghi rõ ảnh nào "từ mẫu", ảnh nào "AI tự vẽ", và giữ nút/lệnh AI tự vẽ. Tín muốn AI luôn tự vẽ thì đảo lại được.
- Tệp:
  - tools/mau-ve/gen_mau.py (mới): bộ sinh mẫu, có trang xem thử preview.html.
  - MauVeData.kt (mới, sinh tự động), MauVe.kt (mới): tìm mẫu theo lời, màu, kiểu, lời nhắc AI sửa mẫu, kiểm tra kết quả AI.
  - SvgArt.kt: frameSmall (thu nhỏ 16×16).
  - Sprites.kt: nameFrom giữ dấu; starterSvg.
  - DrawIntent.kt: nhận "tự vẽ / không dùng mẫu".
  - ui/SpriteStudio.kt: khung AI vẽ dùng mẫu, nút AI tự vẽ, gợi ý mẫu.
  - MainActivity.kt: drawInChat dùng mẫu, dùng lại ảnh có sẵn, AI sửa mẫu.
  - build.gradle.kts: a05.45.
- Kiểm thử:
  - MauVeTest (mới, 6): cả 61 mẫu chỉ dùng màu trong bảng, có viền, góc trong suốt, đủ điểm ảnh; tìm đúng mẫu và màu; viền mắt trắng trên thú tối; 16×16 đọc được; AI thêm mũ đỏ thì ảnh có mũ đỏ, AI làm hỏng thì giữ mẫu; tên giữ dấu. Ghi bảng tổng hợp app/build/sprite-check/mau.png và mau16.png (đã xem: 61 mẫu đều đúng hình).
  - DrawChatUiTest (5): "vẽ con mèo cam" ra từ mẫu, không hỏi AI; gửi lại thì dùng lại ảnh; "AI tự vẽ con mèo cam" thì AI vẽ meo_cam_2; chó đội mũ thì AI sửa mẫu; mèo cầm kiếm mà AI hỏng thì giữ mẫu.
  - SpriteStudioUiTest: không có Qwen vẫn vẽ "con chó" từ mẫu (kiểu 1/4), Vẽ lại ra kiểu 2/4 khác ảnh cũ, AI tự vẽ và "con kỳ lân" báo cần Qwen.
  - ScreenshotTest: thêm 15b-xuong-mau (con chó màu đen từ mẫu).
- Kết quả:
  - TESTED: 229/229 JVM PASS (10 bỏ qua). APK uiTest dựng được.
  - Cổng a03 cục bộ: CodeEditTest 6/6, ProjectAgentTest 10/10, TerminalTest 4/4.
  - Ảnh chụp màn hình sáng/tối đã xem.
  - Chưa GIT-VERIFIED, chưa LIVE.
- GIT-VERIFIED A05.45: CI run 29 (commit 01bcc9f) apk/build/a05-native thành công. APK release 28.621.601 byte, SHA-256 6cab2b7102b0c4083060a81d3e0e204cd943724ff24387819b3b130519b1f2ae (khớp digest), chứng chỉ a420f913…3b1a, versionName 1.3-a05.45, có libaxt_qwen.so. Chưa LIVE.
- Tín hỏi "Có mô hình ai nào tốt hơn ko" (18/12, sau A05.45). Claude tra cứu (12/2026):
  - Qwen3.6 chỉ có 27B và 35B-A3B (cần ≥17 GB RAM), không vừa máy Tín (~15 GB, trống ~9–10 GB).
  - Gemma 4 E4B: ngang Qwen3.5-9B khi viết mã (bài thử nhỏ, chưa chắc chắn), trả lời gọn hơn nên nhanh hơn trên điện thoại. llama.cpp ghim trong app đã có kiến trúc gemma4; app còn thiếu kiểu lời nhắc của Gemma (đang dựng ChatML của Qwen). Máy phát triển không tải được mô hình nên chỉ thử thật được trên máy Tín.
  - Mô hình 2–3B mới (Nanbeige4.3-3B, MiniCPM5-2B) điểm cao so với cỡ nhưng khó hơn 9B khi viết game.
  - Không mô hình nhỏ nào đặt hình theo tọa độ tốt; thư viện mẫu A05.45 là cách xử lý chuyện vẽ.
  - Đề xuất: giữ Qwen3.5-9B. Chờ Tín quyết có làm A05.46 cho app nhận Gemma 4 E4B để thử so hay không. GPT qua cổng vẫn là lựa chọn tốt nhất cho việc khó (tốn tiền theo key của Tín).

### 18/12: A05.46 — AI tự học (Sổ kinh nghiệm + tự học trên mạng)
- Tín: "H nân cấp ai tự huấn luyện và tìm hiểu trên internet để huấn luyện".
- Nói thật: app **không** huấn luyện lại mô hình Qwen trên điện thoại. Việc đó cần máy có GPU, chạy hàng giờ và nhiều RAM. A05.46 cho AI tự ghi **bài học** vào **Sổ kinh nghiệm**; lần sau làm việc, AI đọc các bài hợp với việc đó trong lời nhắc.
  - Huấn luyện thật (fine-tune LoRA trên GPU miễn phí của Kaggle/Colab) để sau. Việc đó cần tài khoản của Tín; chưa làm.
- AI lấy bài học từ 4 nguồn:
  1. **Lỗi AI tự gặp khi chạy thử game**: lỗi từ lần kiểm tra đầu, tối đa 3 lỗi mỗi game, bỏ số dòng. Ví dụ: game chỉ điều khiển bằng phím, không có nút.
  2. **Điều Tín phải nhắc**:
     - Câu sửa game là lời chê ("ko có nút…", "thiếu…", "bị…", "sai…", "xấu…", "lỗi…").
     - Lời chê ảnh vừa vẽ ("Nó vẽ cái gì vậy", "Này đâu phải con mèo"): app trả lời ảnh đó là gì (mẫu nào hay AI tự vẽ) và ghi lại để lần sau rút kinh nghiệm. Việc này không hỏi AI.
  3. **Điều Tín dặn**: "nhớ là …", "ghi nhớ …", "lần sau …", "từ giờ …", "đừng bao giờ …". Lời dặn được ưu tiên nhất và không bị xóa khi sổ đầy. App không ghi lời dặn về bản thân người nói ("tôi tên…", "lần sau mình sẽ…").
  4. **Tự học trên mạng**:
     - "AI tự học": AI tự chọn bài trong lộ trình 17 trang MDN về game HTML5 trên điện thoại (điều khiển cảm ứng, vòng lặp game, va chạm, canvas, âm thanh, lưu điểm…). Bài hợp với lỗi gần đây được học trước. Mỗi lần nhắn học một bài; học hết thì báo.
     - "tự học về <chủ đề>": đọc trang MDN nếu chủ đề khớp, nếu không thì đọc Wikipedia tiếng Việt.
     - AI đang bật (Qwen trong app hoặc GPT qua cổng) đọc tài liệu rồi tự viết 3–5 ghi chú tiếng Việt. Không có AI thì app chép 2 câu đầu của tài liệu.
- Cách AI dùng bài học:
  - Lúc làm game mới, sửa game, vẽ hoặc trò chuyện, app chọn các bài hợp việc theo loại việc và từ trùng. Thứ tự ưu tiên: lời dặn > điều phải nhắc > lỗi tự gặp > ghi chú từ mạng.
  - Phần bài học trong lời nhắc có giới hạn: game mới 520 ký tự, sửa game 360, vẽ 300, chat 600.
  - Tin nhắn ghi rõ: "dùng N kinh nghiệm đã học", "AI ghi N bài học vào Sổ kinh nghiệm", nguồn có "• Sổ kinh nghiệm".
- Xem và xóa:
  - Chat: "bạn đã học được gì".
  - **Bộ nhớ → AI tự học · Sổ kinh nghiệm**: ô "Tự học về…", nút Tự học, danh sách (loại · nguồn · số lần gặp · số lần dùng), xóa từng bài, "Xóa Sổ kinh nghiệm".
  - Chat "AI có tự học được không?": app giải thích như trên, nói rõ là không huấn luyện lại mô hình.
- Riêng tư và an toàn:
  - Sổ chỉ lưu trong app (lessons.json), không lên GitHub, tối đa 240 bài. Bài trùng được gộp và đếm số lần gặp.
  - App không ghi câu có mật khẩu, token, API key, OTP, CCCD, keystore, hoặc chuỗi giống khóa.
  - Khi tự học, chỉ tên trang hoặc chủ đề ra mạng (MDN qua raw.githubusercontent.com, Wikipedia). Việc này cần quyền **Truy cập Internet**.
  - Lời nhắc ghi rõ tài liệu chỉ là dữ liệu để đọc, không phải lệnh.
- Sửa kèm: "Nó vẽ cái gì vậy" (Tín, 09:55) trước đây bị hiểu là lệnh vẽ "cái gì vậy". Nay app hiểu đó là câu hỏi về ảnh vừa vẽ (DrawIntent).
- Tệp:
  - Lessons.kt (mới): Sổ kinh nghiệm, chọn bài, nhận lời dặn, lời chê, câu hỏi.
  - SelfStudy.kt (mới): lộ trình MDN, đọc và làm sạch trang, lời nhắc viết ghi chú.
  - GameStudio.kt, Sprites.kt, HybridAssistant.kt: chèn bài học vào lời nhắc.
  - DrawIntent.kt, MainActivity.kt, ui/MemoryScreen.kt.
  - build.gradle.kts: a05.46.
- Kiểm thử:
  - LessonsTest (mới, 6): gộp bài trùng, từ chối bí mật, chọn bài hợp việc, sổ đầy vẫn giữ lời dặn, nhận lời dặn/chê/câu hỏi.
  - SelfStudyTest (mới, 5): làm sạch trang MDN, chọn bài, ghi chú, MDN rồi Wikipedia. Phép thử thật đọc 17 trang MDN, cần LIVE_WEB=1.
  - LearnChatUiTest (mới, 3), chạy với cổng GPT giả:
    - Lời dặn và lỗi tự gặp vào lời nhắc game sau; lời chê thành bài học; Bộ nhớ xóa được bài.
    - Tự học MDN và Wikipedia; ghi chú đi cùng câu hỏi liên quan; ghi chú về game không lẫn vào chuyện khác.
    - Chê ảnh vừa vẽ thì ghi bài học mà không hỏi AI.
  - DrawIntentTest: thêm các câu hỏi về ảnh vừa vẽ.
  - ScreenshotTest: thêm 11b-so-kinh-nghiem.
- Kết quả:
  - TESTED: 243/243 JVM PASS (11 bỏ qua). APK uiTest dựng được.
  - Cổng a03 cục bộ: CodeEditTest 6/6, ProjectAgentTest 10/10, TerminalTest 4/4.
  - Thử thật (LIVE_WEB=1): đọc được cả 17 trang MDN qua raw.githubusercontent.com.
  - Wikipedia trả HTTP 429 (quá nhiều yêu cầu) cho IP đám mây dùng chung của máy phát triển. Claude không thử lại. Điện thoại Tín dùng IP riêng nên dự kiến đọc được, nhưng chưa kiểm chứng.
  - Đã xem ảnh chụp màn hình 11b.
  - Chưa GIT-VERIFIED, chưa LIVE.
- Đề xuất nhận Gemma 4 E4B (trước gọi là A05.46) nay đổi tên thành **A05.47**, vẫn chờ Tín quyết.
- GIT-VERIFIED A05.46:
  - CI run 30 (commit f31307c): apk, build và a05-native đều thành công.
  - APK release 28.687.137 byte, SHA-256 690234fe343c98f5a9e0985c705af54a7833240b494f44aabde277a8d480b3df (khớp digest).
  - Chứng chỉ a420f913…3b1a, versionName 1.3-a05.46, có libaxt_qwen.so.
  - Sau lần chạy đủ bộ kiểm thử, fetch của SelfStudy được sửa để đọc tối đa 300 KB thay vì đọc hết trang rồi mới cắt. SelfStudyTest và LearnChatUiTest chạy lại đều qua (8/8), có đọc thật 17 trang MDN.
  - Chưa LIVE.

### 18/12: A05.47 — AI trong app chạy được Gemma 4 (E4B)
- Tín trả lời "Oke" khi Claude hỏi có làm bản nhận Gemma 4 E4B hay không. Claude hiểu là đồng ý.
- Bộ máy trong app (libaxt_qwen.so, llama.cpp b9590) nay nạp được GGUF kiến trúc gemma4, ngoài Qwen2.5/Qwen3/Qwen3.5.
  - Lời nhắc theo đúng mẫu chat của Gemma 4 trong llama.cpp (models/templates/google-gemma-4-31B-it.jinja):
    - các lượt dùng <|turn>system / user / model … <turn|>;
    - lượt trả lời có kênh suy nghĩ rỗng <|channel>thought\n<channel|>, để Gemma trả lời thẳng, giống khối think rỗng của Qwen3.
  - Claude dựng mẫu chính thức bằng jinja2 và so với lời nhắc của app: khớp từng ký tự. Chuỗi đó nằm trong GemmaTest.
  - Token BOS của Gemma do phần native thêm, đúng như mẫu (bos_token). Qwen không đổi gì.
  - Tin nhắn có chữ giống token đặc biệt (<|turn>, <turn|>, <bos>, <|channel>…) bị tách ra, nên không mở hay đóng được lượt.
  - llama.cpp b9590 đã coi <turn|> là token kết thúc của Gemma 4 và có lớp nhúng theo tầng của E2B/E4B.
- Nhập mô hình: app đọc đầu tệp GGUF (general.architecture).
  - Tệp app không chạy được (ví dụ tệp mmproj thị giác "clip", Llama…) bị từ chối ngay, trước khi chép mấy GB, kèm lời báo rõ.
  - Cài đặt ghi tên mô hình trong từng ô: "Mô hình trò chuyện: Gemma 4 · 4.97 GiB".
  - Dòng trạng thái ghi "Gemma 4 trong ứng dụng đã nạp".
- Tải Gemma 4 E4B (Tín làm trên điện thoại):
  - Kho chính thức ggml-org/gemma-4-E4B-it-GGUF (kho llama.cpp chỉ tới, docs/multimodal.md). Tệp Q4_K_M khoảng 5,3 GB; chỉ cần tệp chính, không cần tệp mmproj.
  - Máy phát triển không vào được huggingface.co, nên tên tệp gemma-4-E4B-it-Q4_K_M.gguf lấy theo kết quả tìm kiếm, chưa tự kiểm.
- Tệp:
  - GgufInfo.kt (mới): đọc kiến trúc từ đầu tệp GGUF.
  - EmbeddedModelGateway.kt: QwenArch nhận gemma4, có tên họ mô hình và lời nhắc theo kiến trúc; QwenPrompt.SYSTEM dùng chung; GemmaPrompt (mới).
  - EmbeddedModels.kt: chặn tệp sai kiến trúc khi nhập, báo tên mô hình, dùng lời nhắc theo kiến trúc.
  - cpp/qwen_jni.cpp: nhận gemma4, thêm BOS cho Gemma.
  - ui/EmbeddedSettings.kt, UiState.kt: hiện tên mô hình.
  - build.gradle.kts: a05.47.
- Kiểm thử:
  - GemmaTest (mới, 5): lời nhắc khớp mẫu chính thức; tin nhắn không mở/đóng được lượt; mã game giữ nguyên; kiến trúc được nhận; đọc kiến trúc từ GGUF (bỏ qua số, mảng, chuỗi; tệp cắt dở, tệp lạ, bản GGUF cũ); dòng trạng thái ghi tên mô hình.
- Kết quả:
  - TESTED: 248/248 JVM PASS (11 bỏ qua).
  - APK uiTest dựng được với bộ máy native: libaxt_qwen.so build lại, có "gemma4".
  - Chưa chạy được Gemma thật trên máy phát triển (không tải được mô hình). Chạy thật chỉ thử được trên điện thoại Tín.
  - Chưa GIT-VERIFIED, chưa LIVE.
- CI run 31 (commit fd59d5d): apk và a05-native thành công, APK release đúng (versionName 1.3-a05.47, chứng chỉ a420f913…, có libaxt_qwen.so). Job "build" thất bại ở bước "A05 UI build" (testUiTestUnitTest không native): GameEditUiTest.reopenedChatKeepsEditingTheGameAndSendsItsCode, dòng 56 (sau khi bấm ✕, nhãn "Sửa game" vẫn còn).
  - Cùng test đó qua ở job a05-native của run 31 và ở run 30.
  - Trên máy phát triển, test này qua 4 lần riêng lẻ, 1 lần chạy cả bộ đúng lệnh CI, 1 lần ép chạy trên 1 CPU. Không tái hiện được. Không thấy chỗ nào trong app đặt lại nhãn sau khi bấm ✕.
  - Claude coi đây là test chập chờn trên máy CI, không liên quan Gemma.
  - Đã sửa test: chờ nhãn bật được rồi mới bấm, chờ tối đa 10 giây cho nhãn biến mất; nếu vẫn lỗi thì in vị trí và trạng thái nhãn.
  - build.gradle.kts: CI in đầy đủ thông báo lỗi của test, vì từ máy phát triển không tải được báo cáo test của CI (host blob bị chặn).
- GIT-VERIFIED A05.47:
  - CI run 32 (commit 2fff5eb): build, apk và a05-native đều thành công.
  - APK release 28.687.137 byte, SHA-256 dc271ef2759e6a14d15bed0ca61b92cb6ba4dfaea731b66a9bbcfad922aa5b93 (khớp digest).
  - Chứng chỉ a420f913…3b1a, versionName 1.3-a05.47.
  - Có lớp GemmaPrompt và GgufInfo trong dex; libaxt_qwen.so có "gemma4".
  - Chưa LIVE: chưa chạy Gemma thật.

### 20/12: Tín: "Hợp nhất phần gpt"
- Claude kiểm GitHub: không có PR đang mở (mọi PR của GPT, #4–#8, đã hợp nhất ngày 16–17/12).
- Mọi nhánh `gpt/*`, `dev/gpt/*` không còn commit nào ngoài `claude/ui-chatgpt-20261216`.
- Nhánh duy nhất có commit riêng là `ai/sua-1712-1727` (app sửa README ngày 17/12, không phải của GPT); vẫn chờ Tín quyết xóa hay giữ.
- GitHub không có hoạt động mới sau lần đẩy A05.47 (18/12). Drive cũng không có tệp mới của dự án.
- Kết quả: chưa có gì mới để hợp nhất. Cách GPT gửi việc ghi ở đầu BAN-GIAO-CLAUDE.md.

### 20/12: Tải Gemma 4 E4B trên điện thoại Tín
- Ảnh chụp Termux 22:37: lệnh `curl` tải `ggml-org/gemma-4-E4B-it-GGUF/resolve/main/gemma-4-E4B-it-Q4_K_M.gguf` báo lỗi 404 hai lần. Tên tệp Claude đoán theo kết quả tìm kiếm là sai: máy phát triển không vào được huggingface.co để kiểm.
- Lệnh mới không đoán tên tệp:
  - hỏi danh sách tệp qua API của Hugging Face, lần lượt ở ggml-org, unsloth, bartowski;
  - lấy tệp `…Q4_K_M.gguf` đầu tiên (bỏ tệp mmproj) rồi tải về Download, có tải tiếp nếu đứt.
  - Claude chạy thử phần lọc tên tệp với dữ liệu giả (có Q4_K_M, không có Q4_K_M): đúng.
- Kết quả trên điện thoại (ảnh Termux 22:44, Tín gửi sau):
  - ggml-org không có tệp Q4_K_M. Lệnh tìm thấy `unsloth/gemma-4-E4B-it-GGUF/gemma-4-E4B-it-Q4_K_M.gguf`.
  - Tệp nặng 4,63 GiB (khoảng 4,97 GB), không phải ~5,3 GB như Claude ước.
  - Lần đầu đứng ở 64% (2,98 GiB, tốc độ 0). Tín bấm Ctrl+C rồi chạy lại lệnh: curl tải tiếp từ byte 3.207.225.344 và đến 100%. Tổng kích thước khớp với máy chủ.
  - Claude gửi lệnh so SHA-256 với mã Hugging Face ghi trong tiêu đề `x-linked-etag`; đã chạy thử với dữ liệu giả (đúng, lỗi, không lấy được mã): đúng cả ba.
  - LIVE-VERIFIED (ảnh Termux 23:13): lệnh in "Tệp đúng". SHA-256 của tệp trên điện thoại khớp mã của Hugging Face, tệp nguyên vẹn dù đã tải tiếp.
  - Chưa nhập vào app, chưa chạy Gemma.

### 20/12/2026 · Tham khảo mã cộng đồng trong Chat, Xưởng game và dự án

- Bản thử trên nền A05.47. Khi có cả quyền GitHub và Internet, có thể hỏi trực tiếp “Tìm kho GitHub game rắn săn mồi”. AI tự hành tự tra chủ đề hỗ trợ khi tạo hoặc sửa game và khi làm dự án trên máy hoặc GitHub. Không cần đăng nhập GitHub để tra cứu.
- Chỉ gửi truy vấn có sẵn theo chủ đề, không gửi lời nhắn, tệp hay token. Đọc tối đa hai kho công khai, hai tệp mỗi kho, mỗi tệp tối đa 64 KiB. Lọc liên kết tượng trưng, thư viện đóng gói và đường dẫn bất thường. Giới hạn lượt đọc theo thời gian và lưu kết quả trong RAM 15 phút.
- Phân tích tĩnh theo mẫu API. Hiện giấy phép nếu GitHub cung cấp, kỹ thuật và liên kết đến dòng tại đúng phiên bản. Chỉ chuyển gợi ý có sẵn trên máy cho mô hình khi đủ chỗ. Không tải cả dự án, sao chép mã vào lời nhắc hay thực thi mẫu. Không thay đổi luồng duyệt sửa tệp.
- Giới hạn: nhận diện theo từ khóa cho game web, Python, Pygame và Android Compose. Có thể bỏ sót hoặc nhận nhầm kỹ thuật. Không đo tốc độ hoặc chứng minh tính đúng của mã bên ngoài. Hết lượt API hay mất mạng thì vẫn có thể tiếp tục lập trình trên máy.
- Đã thử cục bộ với dữ liệu lấy từ hai kho công khai kubowania/Nokia3310-Snake và CodeExplainedRepo/Snake-JavaScript (bốn tệp). Nhận diện được hẹn giờ, vẽ ảnh và va chạm. Không đưa tệp mẫu bên ngoài vào kho. Chưa thử trên điện thoại. Xem kết quả CI của nhánh trước khi hợp nhất.

### 20/12: A05.48 — Hợp nhất PR #9 (GPT): tự tìm và phân tích mã GitHub công khai
- Tín gửi ảnh ChatGPT lúc 22:48: GPT đã mở PR #9 và đề nghị Claude hợp nhất rồi ký APK mới. Cùng với lời dặn trước "Hợp nhất phần gpt", Claude hợp nhất.
- PR #9: nhánh `dev/gpt/community-research-20261220` tại fccc94e, 4 commit, 10 tệp (+485/−16). Hợp nhất bằng commit b4ac69a (giữ nguyên lịch sử của GPT).
- Claude xem mã (DEVELOPMENT → TESTED):
  - An toàn: chỉ gửi truy vấn cố định theo 12 chủ đề, không gửi lời nhắn, tệp hay token. Gọi api.github.com không đăng nhập, không theo chuyển hướng. Kiểm tên kho và đường dẫn tệp. Không chạy mã tải về, không đưa mã ngoài vào lời nhắc, chỉ đưa gợi ý viết sẵn trên máy.
  - Giới hạn có sẵn: 2 kho, 2 tệp mỗi kho, tệp tối đa 64 KiB, 12 giây mỗi lần tra, nhớ kết quả 15 phút, dừng khi GitHub báo hết lượt.
- Claude sửa thêm sau khi hợp nhất:
  - Quyền GitHub: mô tả mới, nêu cả cách hỏi trong Chat và việc AI tự hành tự tra khi lập trình.
  - AI tự hành tự tra khi làm việc: cùng một kết quả (lấy lại từ bộ nhớ 15 phút) không báo lại mỗi lần sửa game; không báo khi không đọc được tệp nào. Tín hỏi trực tiếp thì luôn hiện.
  - Phiên bản 1.3-a05.48.
- Để nguyên (hiếm gặp): câu "tự tìm hiểu về github …" đi vào tìm kho GitHub, không vào AI tự học.
- Kiểm thử (TESTED):
  - JVM uiTest có native: 255/255 đạt, 11 bỏ qua. Gồm 7 bài mới của GPT: CommunityResearchTest 6 (dữ liệu mẫu, không dùng mạng), CommunityChatUiTest 1.
  - Cổng kết nối thật: CodeEdit, ProjectAgent, Terminal 20/20.
  - testDebugUnitTest: 255/255 đạt, 35 bỏ qua.
  - APK uiTest có native: có libaxt_qwen.so; dex có CommunityResearch và mô tả quyền mới.
- Kiểm với API GitHub thật (bài mới CommunityLiveTest, 2 bài, chỉ chạy khi `LIVE_GITHUB=1`; CI bỏ qua):
  - Máy phát triển chỉ được đọc kho của dự án: proxy của phiên chặn kho khác bằng mã 403. App báo "GitHub đang giới hạn lượt tra cứu" và không bịa kết quả. Bài tra kho cộng đồng vì vậy bị bỏ qua.
  - Đọc thật kho dự án, nhánh `claude/ui-chatgpt-20261216` (commit d5fa143): lấy commit mới nhất, cây thư mục, 2 tệp Kotlin. Nhận diện 2 kỹ thuật, liên kết trỏ đúng dòng (đã đối chiếu dòng 19 và 158 của AutoResearch.kt). Đạt.
  - Nhánh `main` không có tệp Kotlin nên báo "Chưa đọc được tệp mã phù hợp": đúng.
  - Chú ý: nhận diện theo từ khóa, chữ trong chuỗi ký tự cũng được tính (dòng 19 là chuỗi "remember").
- Giới hạn GitHub khi không đăng nhập (trên điện thoại dùng IP riêng): mỗi lần tra tối đa 1 lượt tìm và 8 lượt đọc. GitHub cho 10 lượt tìm mỗi phút và 60 lượt đọc mỗi giờ, nên khoảng 7 chủ đề mới mỗi giờ. Kết quả được nhớ 15 phút.
- Chưa LIVE: chưa thử trên RedMagic. Chưa tra kho cộng đồng thật từ máy phát triển (GPT đã thử với hai kho công khai, xem mục trên).
- GIT-VERIFIED (CI run 33, commit 254c300):
  - Các job build, apk và a05-native đều đạt. Workflow "Android APK baseline" run 163 cũng đạt.
  - APK phát hành 28.719.905 byte, SHA-256 830100fad35632d0c47748efc8da76ff2fa5cde65c8bb1072f3e2cb2fdcf06d6 (khớp digest).
  - Chứng chỉ a420f913…3b1a, versionName 1.3-a05.48, có libaxt_qwen.so.
  - Dex có CommunityResearch và mô tả quyền GitHub mới.
  - PR #9 trên GitHub đã chuyển sang trạng thái đã hợp nhất (b4ac69a).

### 20/12: A05.49 — Chơi thử: nạp game khi khung đã có kích thước
- Tín gửi ảnh 23:14 kèm lời "Phần chơi tets chưa được tốt": màn Chơi thử trắng, bảng "Chơi lại" bị cắt ở mép trên, 4 nút tròn trắng trên nền trắng.
- Nguyên nhân:
  - GameScreen nạp trang ngay lúc tạo WebView, khi khung còn 0×0. Game đọc innerWidth/innerHeight lúc khởi động nên canvas 0×0, rắn chết ngay.
  - Thân trang cao 0 px nên nền tối không được vẽ, mọi thứ canh giữa quanh mép trên.
  - Bước kiểm tự động đặt kích thước trước khi nạp, nên game qua kiểm mà vẫn hỏng khi chơi.
- Tái hiện bằng Chromium (Playwright): nạp ở 1×1 rồi mở rộng ra đúng hình như ảnh của Tín. Nạp đúng kích thước thì game bình thường.
- Sửa:
  - Chỉ nạp game khi WebView đã có chiều rộng và chiều cao (`GameSandbox.loadWhenSized`), giống bước kiểm.
  - Bảng "Lỗi khi chạy" nằm đè lên phần trên của game thay vì đẩy game xuống. Game giữ kích thước đã đo, nút ở dưới không bị cắt.
  - Mã app chèn vào trang (ảnh của Xưởng, bộ ghi sự kiện khi kiểm) không còn đứng trước `<!DOCTYPE>` khi trang thiếu `<head>`/`<html>`. Trước đây trang khi đó chạy ở chế độ cũ (quirks).
  - Phiên bản 1.3-a05.49.
- Kiểm thử (TESTED):
  - GameViewTest, 3 bài mới: chờ kích thước; chèn sau DOCTYPE; bảng lỗi không làm co khung game. Trả bố cục cũ về thì bài cuối trượt (1593 → 1467 px).
  - Toàn bộ JVM có native: 260/260 đạt, 13 bỏ qua.
  - Lần chạy đầu, DrawChatUiTest hết giờ chờ khi máy tải nặng. Chạy riêng đạt 5/5, chạy lại toàn bộ cũng đạt.
- GIT-VERIFIED (CI run 34, commit 57bfe4d):
  - Các job build, apk và a05-native đều đạt.
  - APK phát hành 28.719.905 byte, SHA-256 5f954066b869aed9f606eb53dffdb70d3e4994e18ec6bb6d77da8fdba222a705.
  - Chứng chỉ a420f913…3b1a, versionName 1.3-a05.49, có libaxt_qwen.so. Dex có GameSandbox.whenSized/loadWhenSized và GameStudio.headAt.
- Chưa LIVE: cần Tín mở lại game bằng Chơi thử trên bản A05.49.

### 20/12: Tín hỏi "Cái này chạy đc mã python không" rồi quyết: "Ok cho nó chạy đc tất cả cac loại mã dung lượng không quang trọng"
- Hiện tại: Chơi thử chỉ chạy HTML/JavaScript. Python chạy qua Termux (tab Terminal hoặc "Tạo dự án Python"). Game pygame được Xưởng viết lại thành game web.
- Kế hoạch A05.51 (trước ghi là A05.50; A05.50 nay dành cho lỗi Gemma và yêu cầu tra GitHub rồi viết game, xem mục dưới). Claude chọn hướng kỹ thuật:
  - Bộ chạy mã trong app, không cần mạng hay Termux. Mỗi lần chạy trong một WebView cách ly (WebAssembly, không mạng, không đọc tệp của app), có giới hạn thời gian.
  - Đợt 1: Python (Pyodide, CPython 3.14), JavaScript, TypeScript, SQL (SQLite), Lua. Đợt 2: C/C++ (clang), Ruby, PHP. Đợt 3: Java…
  - Nút "Chạy" trên khối mã trong chat, màn kết quả có "AI sửa lỗi này", và lệnh "chạy thử" chạy mã mới nhất.
  - Không chạy mã trực tiếp trong tiến trình app vì mã sẽ đọc hoặc xóa được mô hình và khóa của app.
- Đã thử Pyodide 314.0.8 (npm) trong Node: Python 3.14.2, nạp khoảng 2 giây, in tiếng Việt và báo lỗi đúng.

### 20/12: ảnh 23:25–23:37 của Tín, phân tích của GPT (ảnh 23:34)
- Ảnh 23:25 (2 ảnh): Tín dán yêu cầu "Tự tìm và phân tích ít nhất 2 kho mã nguồn mở trên GitHub liên quan đến game nhập vai 2D… tự viết game, chạy thử, phát hiện lỗi và sửa lỗi. Lưu lại kinh nghiệm… Báo cáo kết quả và nguồn tham khảo."
  - App chỉ hiện báo cáo GitHub "Nhập vai 2D" (fatihturgut/react-tilemaps-examples, error311/vimmonsters-academy), hiện 2 lần, không viết game.
  - LIVE-VERIFIED: tra GitHub thật chạy trên RedMagic.
  - Nguyên nhân: `send()` gặp câu đòi tra GitHub (`CodeTopic.asks`) thì chỉ báo cáo rồi dừng. (Ghi chú cũ "câu dài hơn 300 ký tự" là sai: câu dài 266 ký tự, `wantsNewGame` nhận được, nhưng nhánh tra GitHub đứng trước.)
- Ảnh 23:30 và 23:37: Gemma 4 E4B chạy được trên điện thoại (LIVE-VERIFIED: nhập tệp, trả lời; 3 phút 09 giây và 2 phút 52 giây).
  - Lỗi: in phần suy nghĩ bằng tiếng Anh, rồi ký hiệu `<channel|>`, rồi mới đến câu trả lời tiếng Việt. Ảnh 23:30 bị cắt ở "**Thiết kế".
  - Nguyên nhân: Gemma vẫn suy nghĩ dù lời nhắc đã đóng sẵn kênh suy nghĩ (giống mẫu chính thức). App chưa lọc phần suy nghĩ và ký hiệu điều khiển. Suy nghĩ ăn hết 512 token nên câu trả lời bị cắt.
- Ảnh 23:37: sau mã pygame, Tín nhắn "chạy thử". Xưởng báo pygame không chạy được trên điện thoại, viết lại thành game web và tự tra GitHub (epidemian/snake, 2 kỹ thuật). LIVE-VERIFIED: AI tự hành tự tra GitHub khi làm game.
- GPT (Tín chuyển ảnh 23:34) nêu 3 lỗi: sai công cụ (trả lời bằng Chat thay vì Xưởng game), kiểm thử bằng suy luận thay vì chạy thật, lỗi đầu ra.
  - Quy trình GPT đề xuất: hiểu yêu cầu → tra GitHub → chia việc → viết, lưu từng tệp → chạy thật → tự sửa, chạy lại → lưu kinh nghiệm, báo cáo.
  - GPT ưu tiên nâng bộ điều phối tự hành.
- Claude chọn thứ tự:
  1. A05.50: lọc suy nghĩ của Gemma, tăng token cho Gemma. Yêu cầu "tra GitHub rồi viết game" vào Xưởng game: tra (hiện báo cáo), viết, chạy thử thật, sửa lỗi, lưu kinh nghiệm, báo cáo nguồn.
  2. A05.51: bộ chạy mã trong app (mục trên). Python chạy thật trong app; pygame có thể chạy bằng gói pygame-ce của Pyodide, cần kiểm.
  3. Sau đó: nâng bộ điều phối (chia việc, nhiều tệp, viết tiếp khi hết token).
- 23:41 (ảnh ChatGPT, Tín chuyển): GPT chẩn đoán giống Claude và gợi ý Tín nhắn "Làm game nhập vai 2D, áp dụng những kỹ thuật vừa nghiên cứu trên GitHub".
- Khoảng 23:50, Tín: "Song thì tets hết tất cả chức năng lại còn sai sót gì thiếu gì thì sử lí luôn… tôi đi ngỉ tới 6h sáng", "Làm chắc nhé ko để mắc kỗi lòng vòng", "Ko có làm 30 song mất là ko đc", "Làm tới 6h sáng ko nghĩ sớm". Claude làm liên tục tới 6h, mỗi bước kiểm thử rồi mới phát hành.

### 20/12 (đêm): A05.50 — Gemma trả lời thẳng, không "suy nghĩ" tiếng Anh; "tra GitHub rồi viết game" chạy trọn quy trình
- Gemma 4: nguyên nhân thật và cách sửa (đã chạy mô hình thật):
  - Claude tải đúng tệp Tín dùng (Gemma 4 E4B Q4_K_M, 4.977.171.584 byte; lấy từ Docker Hub `ai/gemma4:e4b-q4_K_M`, là bản Unsloth, SHA-256 khớp) và dựng bộ máy C++ của app cho máy phát triển. Chạy đúng như điện thoại: lời nhắc của app, giải mã tham lam.
  - Lời nhắc A05.47 chép theo mẫu cũ trong tệp từ vựng của llama.cpp (bản 31B): cuối lời nhắc có sẵn một kênh suy nghĩ rỗng (`<|channel>thought` rồi `<channel|>`). Mẫu nằm trong chính tệp E4B (mới hơn) không có phần này.
  - Với lời nhắc cũ, E4B tái hiện đúng ảnh 23:37: viết suy luận tiếng Anh, rồi `<channel|>`, rồi mới trả lời. Hỏi "Xin chào, bạn là ai?" thì nó trả một khối JSON "action: respond", lặp hai lần.
  - Với lời nhắc theo mẫu của tệp E4B (đối chiếu bằng jinja2): trả lời ngay bằng tiếng Việt, không có chữ suy nghĩ nào. "Xin chào" mất 8 giây thay vì 15 giây. Đã sửa `GemmaPrompt.build` theo mẫu này.
  - Đã thử thêm cách cấm token `<|channel>` trong bộ máy C++: không giúp gì (mô hình vẫn suy luận mà không cần token đó) và còn làm mất dấu để ẩn suy luận. Đã bỏ, bộ máy C++ giữ nguyên như A05.49.
  - Phía app vẫn lọc phòng hờ: chỉ hiện phần trả lời (sau `<channel|>` cuối cùng; dừng ở `<|channel>` hay `<|tool_call>` mới), cả lúc đang viết và bản cuối. Câu trả lời cũ trong lịch sử bỏ phần suy nghĩ khi gửi lại cho Gemma (giống mẫu chính thức). Nếu chỉ có suy nghĩ mà hết lượt chữ: báo rõ.
  - Gemma được viết dài hơn: 768 token khi trò chuyện, 1024 khi lập trình (Qwen giữ 512/768). Gemma trả lời dài: bài rắn pygame vượt 900 token.
- "Tra GitHub rồi viết game":
  - `GameStudio.researchedGame`: câu vừa nhắc GitHub/kho mã/mã nguồn mở vừa đòi làm game web thì vào Xưởng game, kể cả câu dài, nhiều dòng.
  - "Tìm kho GitHub để làm game…" (để = mục đích) vẫn chỉ tìm kho như A05.48 của GPT.
  - Tên game lấy từ câu ("game nhập vai 2D"). Loại game quen (nhập vai, đi cảnh, rắn, bắn gạch…) có mô tả ngắn để mô hình nhỏ viết tốt hơn.
  - Quy trình: tra GitHub (luôn hiện báo cáo, không cần bật AI tự hành; thiếu quyền hay mạng thì nói rõ rồi vẫn viết game) → viết → chạy thử thật trong WebView → tự sửa tối đa 2 lần → lưu → ghi bài học (lỗi gặp khi chạy thử, kỹ thuật thấy trên GitHub bằng lời của app) → **Báo cáo**.
  - Báo cáo gồm: nguồn (kho, giấy phép); so sánh kho; kỹ thuật đã áp dụng (có trong mã game, kèm số dòng) và kỹ thuật chưa có; kết quả chạy thử; số bài học đã ghi.
- Kiểm thử (TESTED):
  - NativeModelLiveTest (mới, chạy khi có AXT_HOST_LIB và AXT_GGUF): bộ máy C++ của app + Gemma 4 E4B thật. Câu lập trình và câu chào: không có dấu kênh, toàn bộ đầu ra là câu trả lời, tiếng Việt từ dòng đầu, không trả JSON. 2/2 đạt.
  - Bài mới: GemmaTest (lời nhắc khớp mẫu E4B; lọc suy nghĩ theo đúng mẫu ảnh 23:30/23:37; lịch sử; độ dài), GameStudioTest (câu của Tín, câu GPT gợi ý, câu chỉ tìm kho, báo cáo), ResearchGameUiTest (cả quy trình trong giao diện với cổng GPT giả, không mạng).
  - Toàn bộ JVM có native (uiTest): 268/268 đạt, 15 bỏ qua (bài cần mô hình thật). Bản debug: 268/268 đạt, 35 bỏ qua; cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3 đều đạt.
  - RealModelUiTest (mới, chạy khi có mô hình): chạy cả app trên máy phát triển với Gemma thật (chat, Xưởng game, sửa game, tra GitHub rồi làm game, vẽ). Dùng cho đợt kiểm thử toàn bộ đêm 20/12.
  - DrawChatUiTest từng trượt chập chờn (A05.49 và lần chạy đầu A05.50): một bài mất khoảng 6 giây khi chạy riêng, vượt mức chờ 20 giây khi chạy cả bộ trên 4 luồng. Nâng mức chờ lên 60 giây; khi trượt thì in lỗi thật thay vì lỗi "giao diện chưa rảnh".
  - Phiên bản 1.3-a05.50.
- GIT-VERIFIED: CI run 35 (649ec73), cả 3 job đạt. APK 28.736.289 byte, SHA-256 8091ad6876e56d7afc2f4d62d01218f1aa4590205d3670104cc087cc27603a43, chứng chỉ a420f913…3b1a, versionName 1.3-a05.50, có libaxt_qwen.so. Trong dex có researchedGame, researchReport; không còn chuỗi lời nhắc cũ (kênh suy nghĩ rỗng). Chưa LIVE trên điện thoại.

### 20/12 (đêm): đợt kiểm thử toàn bộ bằng app thật + Gemma thật (Tín đi ngủ, Claude làm tới 6h)
- Cách thử: RealModelUiTest chạy cả app (Robolectric) trên máy phát triển với bộ máy C++ của app dựng cho máy này và tệp Gemma 4 E4B thật (cùng tệp với Tín), chế độ Offline + Trực tiếp như điện thoại. Game làm ra được chạy lại trong Chromium thật (như ô Chơi thử) để xem lỗi, nút, khung hình.
- Kết quả từng luồng:
  - Chat "Xin chào, bạn là ai?": trả lời tiếng Việt sau 11 giây, không có chữ suy nghĩ. ĐẠT.
  - Chat "Code game rắn săn mồi bằng Python": trả lời tiếng Việt có khối mã python, nhưng bị cắt ở 1024 token giữa mã (95 dòng, thiếu phần cuối) và chat không báo. LỖI → sửa trong A05.51.
  - Xưởng game "Làm game rắn săn mồi": Gemma viết 200 dòng, bị cắt ở 2048 token (thiếu cuối mã). App thấy "Mã bị cắt giữa chừng" và cho AI tự sửa, nhưng lời nhắc sửa (tệp đánh số dòng, 3.153 token) cộng phần trả lời vượt ngữ cảnh 4096 nên lượt sửa hỏng âm thầm. Kết quả "Đã tạo game … còn lỗi". LỖI → A05.51.
  - Sửa game "cho rắn chạy chậm hơn": lời nhắc 3.320 token + 796 token trả lời > 4096, bộ máy từ chối, app báo "Qwen chưa trả lời được (lỗi mô hình hoặc hết thời gian)" ngay lập tức (sai tên mô hình, sai nguyên nhân). LỖI → A05.51.
  - Tiêu đề "Xưởng game: AI viết game Làm game rắn săn mồi" lặp chữ. Lỗi nhỏ → A05.51.
  - Chạy lại với bộ máy A05.51 (17:50–18:01): tiêu đề đúng "AI viết game rắn săn mồi"; màn hình lúc 700 s còn đang hiện "EDIT 303-303" (chưa rõ là lượt sửa hay Gemma viết thừa sau khi đóng khối html) thì phiên bị treo, mất kết quả. Chưa kiểm chứng game xong hay chưa; chạy lại sau (xem mục dưới).
- Đo token Gemma (bộ đếm dùng đúng từ vựng trong tệp): tệp game 7 KB = 2.063 token; lời nhắc sửa đánh số dòng 3.320 token (~2,7 ký tự/token). Ước lượng cũ của app (3 ký tự/token, ngữ cảnh 4096) không đủ cho Gemma.
- 18:02–20:16 UTC phiên bị treo rồi máy chủ khởi động lại; bài thử đang chạy bị mất, làm lại từ 20:16.

### 20/12 (đêm): A05.51 — Xưởng game đủ chỗ cho Gemma (TESTED, GIT-VERIFIED)
- GIT-VERIFIED: CI run 36, commit 6b63894. APK 28.736.289 byte, SHA-256 5393bb791b76f9e5a6575a06ce121db99edb8b64e3518114117afe0e7251205a, chứng chỉ a420f913…, versionName 1.3-a05.51, có libaxt_qwen.so; dex có các chuỗi mới ("Vừa bắt đầu, chưa bấm gì", "__axtLost", "Yêu cầu quá dài cho AI trong máy", "còn dở", "Mã game quá dài cho AI trong máy"). Chưa LIVE.
- Bộ máy C++ (qwen_jni.cpp):
  - Ngữ cảnh tối đa 8192 token (trước 4096), mỗi lượt chỉ cấp đúng phần cần (lời nhắc + phần trả lời, làm tròn 256) nên lượt chat ngắn tốn ít RAM hơn trước. Gemma 4 E4B ở 8192 chỉ thêm khoảng 64 MB (chỉ 4/42 lớp giữ toàn bộ khóa/giá trị); Qwen3.5 là kiến trúc lai.
  - Tối đa 6144 token mới (trước 2048). Lần đầu đặt 4096 rồi 3072 cho game mới, nhưng chạy thử Gemma thật (máy chủ, lời nhắc thật "Làm game rắn săn mồi"): tới 3072 token (317 dòng, 11 KB) game vẫn đang viết dở phần điều khiển, nên nâng lên 6144.
  - Lời nhắc dài: phần trả lời co lại vừa chỗ còn lại thay vì báo lỗi. Chỉ từ chối khi lời nhắc chiếm gần hết ngữ cảnh.
  - Chạm giới hạn độ dài đầu ra: giữ phần đã viết thay vì báo lỗi.
- App:
  - Xưởng game: game mới (và viết lại cả tệp) dùng phần ngữ cảnh còn lại, tối đa 6144 token; sửa tối đa 1600 token.
  - Viết cả tệp game: dừng ngay khi khối ```html đã đóng sau </html> (phần Gemma viết thêm sau đó không dùng, trên điện thoại mỗi token tốn thời gian). Không áp dụng cho trả lời dạng EDIT.
  - Gemma khi lập trình trong chat: 2048 token (trước 1024).
  - Câu trả lời chạm giới hạn: chat ghi rõ "Câu trả lời đã dài tới giới hạn của AI trong máy nên còn dở…".
  - Lời nhắc quá dài: báo "Yêu cầu quá dài cho AI trong máy (vượt 8192 token ngữ cảnh)…" thay vì "lỗi mô hình". Lỗi ghi đúng tên mô hình (Gemma 4/Qwen…), không còn luôn ghi "Qwen".
  - Tiêu đề Xưởng game ghi tên game ("AI viết game rắn săn mồi"), không lặp cả câu yêu cầu.
  - Hai lỗi còn ghi "Qwen trên máy" (viết game, vẽ) nay ghi "AI trong máy".
- Chạy thử game trong app (GameSandbox.check):
  - Mới: bấm nút bắt đầu đang hiện ("Bắt đầu", "Chơi", "Start", không phải nút mũi tên) rồi 0,6 giây sau, khi chưa bấm gì thêm, xem trang có hiện chữ thua ("Game over", "thua", "kết thúc", "Chơi lại") mà lúc trước chưa có không. Có thì báo lỗi "Vừa bắt đầu, chưa bấm gì mà game đã thua ngay…" để AI sửa. Lý do: game rắn Gemma thật viết (378 dòng) để rắn đứng yên lúc bắt đầu nên 0,2 giây sau tự "cắn đuôi"; bản cũ không bấm "Bắt Đầu" nên không thấy, game qua kiểm tra.
  - Sửa lỗi ẩn: đoạn mã kiểm tra cũ khai báo biến `c` ở phạm vi toàn cục của trang; game nào có `const c`/`let c` ở ngoài cùng sẽ bị báo lỗi giả "Identifier 'c' has already been declared" và AI bị bắt sửa lỗi không có. Nay chạy trong hàm riêng.
  - Kiểm bằng Chromium thật (Playwright, chuỗi JS lấy đúng từ GameView.kt): game rắn của Gemma bị bắt (o=1); bản sửa hướng đi ban đầu và 2 game khác không bị báo nhầm (o=0).
- Đọc chỗ sửa (EDIT) của AI:
  - Gemma thật, được giao sửa lỗi trên (lời nhắc sửa 5.643 token, 1600 token trả lời, 167 giây trên máy chủ, 327 token): sửa đúng hai dòng (hướng đi ban đầu sang phải) nhưng viết "EDIT 157-157" rồi dòng mới, không có ``` bao quanh. Bộ đọc cũ cần ``` nên bỏ qua cả câu trả lời. Nay: không có khối ``` nào thì lấy các dòng sau mỗi EDIT tới EDIT kế tiếp.
  - Cũng trong câu đó, Gemma ghi "EDIT 326-326" (một dòng mở hàm xử lý phím) mà viết cả hàm mới 22 dòng; áp vào thì phần thân hàm cũ còn lại bên dưới, game không chạy. Nay app bỏ chỗ sửa làm lệch ngoặc ( [ { so với các dòng nó thay, trừ khi nó làm tệp cân ngoặc hơn (sửa lỗi thiếu "}"). Không còn chỗ sửa nào dùng được thì coi như AI chưa sửa được (luồng sửa theo yêu cầu sẽ viết lại cả tệp như trước).
  - Áp câu trả lời thật đó vào game thật: giữ 2 chỗ đúng, bỏ 2 chỗ lệch. Chạy trong Chromium: không còn lỗi, rắn tự đi sang phải (o=0).
- Phiên bản 1.3-a05.51. Kế hoạch "bộ chạy mã" (Python, JS…) dời sang A05.52.
- Gemma 4 E4B thật trên bộ máy C++ của app (máy chủ 4 lõi), lời nhắc thật của app:
  - Game mới "Làm game rắn săn mồi": 3.725 token, 378 dòng, 13.229 ký tự (dưới giới hạn 14.000), 639 giây; Gemma tự dừng ngay khi đóng khối html (không viết thêm). Chromium: chạy, có đủ 4 nút, nhưng thua ngay sau "Bắt Đầu" (lỗi đã nêu ở trên) → app A05.51 bắt được và cho sửa; Gemma sửa đúng (167 giây); game sau khi sửa chạy.
  - NativeModelLiveTest 3/3: lời chào 7 giây; code Python 55 giây (400 token); lời nhắc ~5.600 token (hơn hẳn ngữ cảnh 4096 cũ) được trả lời, phần trả lời co vừa chỗ.
  - Lần chạy đầu sau khi khởi động lại máy, NativeModelLiveTest báo "the model did not load": tệp 5 GB nạp lúc ổ đĩa còn nguội mất hơn 120 giây (giới hạn nạp của bộ máy). Chạy lại khi tệp đã trong bộ nhớ đệm: đạt. Điện thoại đọc bộ nhớ trong nhanh hơn nhiều; theo dõi khi Tín thử.
- TESTED: uiTest 278/278 (21 bỏ qua có chủ đích), debug 278/278 (41 bỏ qua), cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3. APK uiTest 1.3-a05.51 có chuỗi mới.
  - Lần chạy uiTest đầu có 1 bài trượt chập chờn: LearnChatUiTest.theAiStudiesOnTheWebAndUsesItsNotes (lỗi trạng thái Compose đọc từ luồng nền, trượt sau 0,2 giây, nghi coroutine của bài trước còn chạy). Chạy riêng lại 3 lần: 1 trượt, 2 đạt; chạy lại cả bộ: 278/278. Không liên quan thay đổi A05.51 (cùng loại với AutoUiTest và DrawChatUiTest trước đây). Ghi lại để xử lý sau.

### 20/12 (đêm): A05.52 — game dài của Gemma không bị coi là "quá dài" (TESTED, GIT-VERIFIED)
- GIT-VERIFIED: CI run 37, commit 013e152. APK 28.736.289 byte, SHA-256 ed36e5fe938bea3baeeeb93f8b4003be2036d75f7f36338df056b1b9bbafd457, chứng chỉ a420f913…, versionName 1.3-a05.52, có libaxt_qwen.so; dex có lời báo mới ("bỏ bớt chú thích, dòng trống") và các chuỗi A05.51. Chưa LIVE.
- Thử trọn luồng trong app bằng Gemma 4 E4B thật (RealModelUiTest.makeAndEditASnakeGame, bộ máy A05.51 dựng cho máy chủ, Robolectric):
  - "Làm game rắn săn mồi" → "Đã tạo game ran-san-moi · 396 dòng · chạy thử không thấy lỗi" (1.661 giây, trong đó ~16 phút máy chủ bị chia CPU cho lượt thử vẽ chạy cùng lúc; chạy riêng ~11 phút). Robolectric không chạy JavaScript nên phần chạy thử ở đây không có tác dụng; game được kiểm riêng trong Chromium: chạy, đủ 4 nút, không thua ngay (o=0).
  - "cho rắn chạy chậm hơn" → "Đã sửa game ran-san-moi · 396 dòng, sửa 2 chỗ" (140 giây): tốc độ 100 → 150 ms mỗi bước, và mỗi lần ăn mồi chậm đi 5 ms thay vì nhanh lên 2 ms. Chromium: vẫn chạy (o=0). Dòng sửa mất thụt lề (chỉ là hình thức).
  - Lần chạy đầu của bài này trượt sau 32 giây vì lỗi đa luồng của khung kiểm thử Compose ("Detected multithreaded access to SnapshotStateObserver") khi đọc màn hình lúc AI đang viết. Đã sửa bài kiểm thử: đọc màn hình tối đa 5 giây một lần, lần đọc va chạm thì thử lại; tệp theo dõi ghi từ hội thoại đã lưu. Không phải lỗi app.
- Game thật của Gemma dài 13.940 ký tự, chỉ dưới giới hạn 14.000 (đặt từ A05.30, khi ngữ cảnh còn 4096) đúng 60 ký tự; game dài hơn chút sẽ bị báo "Mã quá dài … cần gọn hơn dưới 150 dòng" và AI bị bắt sửa vô ích (sửa theo dòng không rút được 400 dòng xuống 150). Nâng giới hạn lên 16.000 ký tự (đánh số dòng ~6.900 token, còn ~1.300 token ngữ cảnh cho phần sửa); lời báo mới: "bỏ bớt chú thích, dòng trống và phần lặp lại".
- Phiên bản 1.3-a05.52. Bộ chạy mã dời sang A05.53.
- TESTED: uiTest 278/278 (21 bỏ qua có chủ đích), debug 278/278 (41 bỏ qua), cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3.
- Gemma thật vẽ "con kỳ lân" (đúng lời nhắc SVG của app, nhiệt độ 0,7, giới hạn 1500 token): viết xong trong 1.066 token (167 giây trên máy chủ), 18 hình, có ghi chú tên bộ phận, không bị cắt. Hình còn thô: thân và đầu tròn màu vàng nhạt, sừng tối màu, không có bờm; nhìn chưa ra kỳ lân. Giới hạn ở khả năng vẽ của mô hình nhỏ, không phải lỗi app. Với con vật phổ biến, nên dùng thư viện mẫu (A05.45).
- Chat bằng Gemma thật trong app (RealModelUiTest.chatGreetingAndCode, bộ máy A05.51/52): "Xin chào, bạn là ai?" trả lời ngay (10 giây). "Code game rắn săn mồi bằng Python" trả lời trọn trong 6 phút 43 giây trên máy chủ: 149 dòng mã python + giải thích, kết thúc tự nhiên, không bị cắt (A05.50 cắt ở 95 dòng), không có ghi chú "còn dở" (đúng, vì không chạm giới hạn). Mã biên dịch được; chạy bằng pygame với màn hình ảo 8 giây không lỗi.
- Luồng "Code game rắn săn mồi bằng Python" rồi "chạy thử" (RealModelUiTest.pythonGameThenPlay, Gemma thật): câu trả lời Python trọn vẹn (275 giây); "chạy thử" → app giải thích pygame cần cửa sổ đồ họa, Xưởng game viết lại thành game web "Rắn Săn Mồi - A XT AI" (835 giây): "Đã tạo game ran-san-moi-a · 414 dòng". Game dài 14.934 ký tự: bản A05.51 sẽ báo "quá dài", A05.52 thì không.
  - Chromium: game có lỗi cú pháp "Unexpected token ';'" ở dòng 152 (thiếu một "}" khi đóng mục nhan_vat trong bảng hình vẽ tự định nghĩa), nên không chạy. Robolectric không chạy JavaScript nên trong bài kiểm thử này app ghi "chạy thử không thấy lỗi"; trên điện thoại, phần chạy thử của app bắt lỗi này ("dòng 152: Uncaught SyntaxError…") và cho AI sửa.
  - Thử vòng tự sửa bằng Gemma thật với đúng lời nhắc sửa của app ("dòng 152: Uncaught SyntaxError: Unexpected token ';'", 6.191 token, vừa ngữ cảnh; 189 giây trên máy chủ): Gemma gửi 7 chỗ sửa nhưng không sửa đúng chỗ thiếu "}". Bộ lọc ngoặc của A05.51 bỏ 2 chỗ sẽ chép đôi cả khối mã (đúng), 5 chỗ còn lại vô hại nhưng lỗi vẫn còn. Trên điện thoại, sau 2 vòng sửa app sẽ lưu game kèm "còn lỗi".
  - Thí nghiệm (chưa đưa vào app): thêm vào lời nhắc sửa dòng "Trước dòng 152 còn ngoặc chưa đóng: { mở ở dòng 132, { mở ở dòng 142." Gemma vẫn sửa sai (đổi "};" thành "}" và chép lại cả khối SPRITES vào một dòng; 151 giây). Kết luận: chỉ ra vị trí ngoặc chưa đủ với mô hình nhỏ này.
  - Đề xuất A05.53 (chưa làm): app tự sửa lỗi cú pháp đơn giản không cần AI: thử chèn dấu đóng (} ) ]) quanh dòng báo lỗi, dùng chính WebView kiểm cú pháp (new Function) từng cách, giữ cách đầu tiên biên dịch được; chỉ khi không được mới giao AI. Ở game này đã thử bằng Node/Chromium: 6 cách chèn ( } ) ] ở đầu dòng 152 hoặc cuối dòng 151), 2 cách chèn "}" biên dịch được; chèn "}" cuối dòng 151 thì game chạy tốt trong Chromium (không lỗi, 4 nút có tác dụng, khung hình chuyển động, không thua ngay). Cân nhắc thêm lời dặn trong lời nhắc tạo game "lúc bắt đầu vật di chuyển phải có hướng đi". Bộ chạy mã (Python…) vẫn trong kế hoạch.

### 20/12 (đêm): A05.53 — app tự sửa lỗi cú pháp một dấu ngoặc, không cần AI (TESTED, GIT-VERIFIED)
- GIT-VERIFIED: CI run 38, commit a8b9665. APK 28.736.289 byte, SHA-256 d9f1a649d35c1c36cf40ebb219b4cb58badca7d4be103ee8f9ca85b46781cc54, chứng chỉ a420f913…, versionName 1.3-a05.53, có libaxt_qwen.so; dex có "App đã tự sửa (một dấu ngoặc)" và các chuỗi của A05.51/52.
- Lần chạy CI đầu trượt 1 bài: LearnChatUiTest.theAiStudiesOnTheWebAndUsesItsNotes ("Reading a state that was created after the snapshot was taken…", ném trong runTurn khi bấm gửi, lỗi chập chờn đã gặp ở A05.51, không liên quan thay đổi này). CI không phát hành APK khi trượt; chạy lại lần 2 thì đạt. Việc cần làm: sửa gốc lỗi chập chờn này (nghi trạng thái Compose bị ghi từ luồng nền).
- Vấn đề (A05.52, Gemma thật): game web dựng lại từ Python (414 dòng) lỗi "dòng 152: Uncaught SyntaxError: Unexpected token ';'" vì thiếu một "}" trong bảng hình vẽ tự định nghĩa; hai vòng AI sửa không tìm ra, game không chạy.
- Sửa: chạy thử thấy SyntaxError có số dòng thì app thử các cách đổi một ký tự ở dòng đó: thêm "}" ")" "]" ở cuối dòng trước hoặc đầu dòng, hoặc bỏ một dấu đóng trong dòng (tối đa 9 cách). Mỗi cách được chạy thử lại trong sandbox; cách đầu tiên làm bớt lỗi cú pháp được giữ, kèm tin nhắn "App đã tự sửa (một dấu ngoặc), không cần AI." Không cách nào hợp thì như cũ: AI sửa (tối đa 2 lần). Mỗi cách thử mất vài giây.
- Kiểm trên đúng game lỗi thật của Gemma (hàm Kotlin của app sinh 7 cách): cách đầu tiên (thêm "}" cuối dòng 151) hết lỗi cú pháp (node vm.Script, số dòng như WebView báo). Chromium chạy game đó: không lỗi, 5 nút hiện và có tác dụng, khung hình chuyển động, không thua ngay (o=0).
- Kiểm thử đơn vị mới: GameStudioTest.aMissingBracketAtASyntaxErrorIsAmongTheRepairs.
- Giới hạn: Robolectric không chạy JavaScript nên đoạn "WebView báo lỗi → app tự sửa" chưa chạy được trong kiểm thử tự động; cần thử trên điện thoại.
- Mỗi cách thử chờ 2,5 giây trong sandbox: nếu không cách nào hợp (ví dụ WebView báo số dòng khác), app mất thêm tối đa ~25 giây rồi chuyển sang AI sửa như cũ.
- TESTED: uiTest 279/279 (21 bỏ qua có chủ đích), debug 279/279 (41 bỏ qua), cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3. APK uiTest cục bộ có chuỗi "App đã tự sửa".
- Phiên bản 1.3-a05.53. Còn lại cho bản sau: lời nhắc tạo game dặn "lúc bắt đầu vật phải có hướng đi"; bộ chạy mã (Python…).

### 21/12 (sáng): A05.54 — app văng khi Gemma viết game: giữ phần đã viết, báo lý do (TESTED, GIT-VERIFIED)
- GIT-VERIFIED: CI run 39, commit b32c9cf. APK 28.752.673 byte, SHA-256 76d819f870e71df4374db3e3eee2621a8750d928f00f4325340778350e414c3a, chứng chỉ a420f913…, versionName 1.3-a05.54, có libaxt_qwen.so; dex có "App bị đóng khi AI đang làm việc" và các chuỗi của A05.51–53.
- Ảnh 06:41 của Tín (bản 1.3-a05.53, chế độ Offline, Gemma 4 E4B): "Làm game rắn săn mồi" thì app văng ("Bung ra mất đoạn chat"); mở lại chỉ còn câu hỏi, phần AI đang viết bị mất.
- Chưa rõ nguyên nhân: chưa có nhật ký lỗi từ điện thoại, máy phát triển không chạy được bản arm64.
  - Đo trên máy chủ (Gemma thật, lời nhắc tạo game của app): ngữ cảnh 7.936 (từ A05.51) dùng 3.210 MB bộ nhớ riêng + 4.757 MB tệp mô hình ánh xạ; ngữ cảnh 3.840 (như trước A05.51) dùng 2.979 MB bộ nhớ riêng. Ngữ cảnh lớn chỉ thêm khoảng 230 MB.
  - Nghi vấn: (1) Android đóng app vì thiếu bộ nhớ trong lúc viết game lâu (10–30 phút); (2) lỗi trạng thái Compose khi luồng của bộ máy AI ghi chữ lên màn hình (cùng loại lỗi với bài chập chờn LearnChatUiTest, ném trên luồng chính trong runTurn); (3) lỗi bộ máy C++ trên arm64.
- Sửa:
  - App lưu phần AI đang viết vào tệp (5 giây một lần). Nếu app bị đóng giữa lượt, lần mở sau đưa phần đó trở lại đoạn chat (có lưu vào lịch sử), kèm theo:
    - lý do Android ghi lại: thiếu bộ nhớ, app lỗi, bộ máy C++ lỗi, không phản hồi, bị buộc dừng, cập nhật…;
    - lúc đó app đang mở hay chạy nền, và app dùng bao nhiêu bộ nhớ;
    - chỗ lỗi: lỗi C++ đọc từ nhật ký lỗi của Android (Android 12 trở lên); app treo (ANR) thì ghi luồng chính đang làm gì; lỗi Java thì ghi tên lỗi và dòng mã (app tự ghi lại trước khi văng).
  - Gợi ý kèm theo: thiếu bộ nhớ thì đóng bớt ứng dụng khác; app ở nền thì đặt Pin "Không hạn chế".
  - Chữ AI đang viết nay được cập nhật lên màn hình trên luồng giao diện (trước đây luồng của bộ máy AI ghi thẳng). Chưa chứng minh đây là nguyên nhân: bài chập chờn chạy 8/8 lần đạt với cách cũ, 6/6 lần đạt với cách mới.
- Kiểm thử mới: TurnJournalTest (5 bài) và TurnJournalUiTest. Bài giao diện mở app sau một lượt bị đóng và thấy đủ: thông báo, lý do, chi tiết lỗi, phần mã đã viết; tin nhắn được lưu vào lịch sử; tệp nháp bị xoá.
- Phiên bản 1.3-a05.54.
- TESTED: uiTest 285/285 (21 bỏ qua có chủ đích), debug 285/285 (42 bỏ qua), cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3. APK uiTest cục bộ có chuỗi mới.

### 21/12 (sáng): A05.55 — nạp mô hình không đọc dồn cả tệp vào RAM (TESTED, GIT-VERIFIED)
- GIT-VERIFIED: CI run 40, commit af3ab61. APK 28.752.673 byte, SHA-256 46fcd7e3a5704de82af6a928be773d9b7099204c4d871f7f9abc0fd892051163, chứng chỉ a420f913…, versionName 1.3-a05.55. libaxt_qwen.so trong APK: __wrap_mmap xoá MAP_POPULATE rồi gọi mmap thật. dex có "RAM trống: lúc bắt đầu" và các chuỗi của A05.51–54.
- Ảnh 07:12 (bản A05.54): nhật ký mới bắt được lý do: "Android dừng app (tín hiệu 9), lúc đó app đang mở trên màn hình", khoảng 1 phút sau khi gửi "Làm game rắn săn mồi".
  - Chữ cuối cùng được lưu là bước tra GitHub. Bước này nhẹ (2 kho, tệp ≤ 64 KB, tối đa 12 giây); ngay sau nó là bước nạp mô hình.
  - Trước khi nạp, app đã kiểm RAM trống ≥ cỡ mô hình + 1 GB.
  - Máy không hỗ trợ báo riêng lý do "thiếu bộ nhớ" thì Android ghi "tín hiệu 9".
- Nguyên nhân tìm được: llama.cpp (bản ghim) nạp mô hình bằng mmap kèm MAP_POPULATE và POSIX_MADV_WILLNEED, tức đọc ngay toàn bộ 4,7 GB vào RAM. Trong tệp Gemma 4 E4B:
  - bảng per_layer_token_embd 1.848 MB (Q5_K), mỗi token chỉ đọc 1 dòng;
  - token_embd 360 MB;
  - các lớp còn lại khoảng 2,5 GB.
- Sửa (không sửa mã llama.cpp): libaxt_qwen.so bọc mmap/posix_madvise lúc liên kết (-Wl,--wrap), bỏ MAP_POPULATE và WILLNEED. Tệp được đọc dần khi dùng; khi thiếu bộ nhớ, Android bỏ trang rồi đọc lại thay vì dừng app.
- Đo trên máy chủ (bộ máy dựng giống điện thoại, không đóng gói lại trọng số, lời nhắc tạo game thật):
  - RAM dành cho tệp mô hình: 4.757 MB → 2.962 MB (bớt 1,8 GB); bộ nhớ riêng 526 MB như cũ.
  - Kết quả giống hệt từng byte (lời chào 16 token; game 300 token).
  - Thời gian: lời chào 5,4 → 5,5 giây; game 300 token 72,6 → 68,0 giây (token đầu 24,8 → 22,8 giây).
- Bản arm64 dựng bằng NDK: llama_mmap gọi __wrap_mmap và __wrap_posix_madvise; __wrap_mmap xoá bit 0x8000 (MAP_POPULATE) rồi gọi mmap thật (kiểm bằng llvm-objdump).
- Nhật ký lượt ghi thêm RAM trống lúc bắt đầu và lúc lưu cuối; tin nhắn khôi phục hiện cả hai số.
- NativeModelLiveTest 3/3 với bộ máy mới: lời chào 7,9 giây, câu hỏi lập trình 61,7 giây, lời nhắc dài 113,6 giây.
- Phiên bản 1.3-a05.55.
- TESTED: uiTest 286/286 (21 bỏ qua có chủ đích), debug 286/286 (42 bỏ qua), cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3. Chưa LIVE.

### 21/12: ảnh 07:48 và 19:29 của Tín → A05.56: mô hình Lập trình quá lớn so với RAM trống (TESTED, GIT-VERIFIED)
- Ảnh 07:48 (bản A05.55):
  - LIVE-VERIFIED: A05.55 đã cài; "lại" được Gemma 4 (ô Trò chuyện) trả lời trong 42 giây.
  - "python" (câu lập trình, dùng ô Lập trình): app bị đóng. Tin khôi phục: "Android dừng app (tín hiệu 9), lúc đó app đang mở trên màn hình, app dùng 3253 MB bộ nhớ. RAM trống: lúc bắt đầu 8383 MB, lần lưu cuối 8383 MB". AI chưa viết được gì.
  - Cả 3 lần bị đóng (06:41, 07:12, 07:48) đều là lượt lập trình.
- Ảnh 19:29 (Cài đặt) xác nhận mô hình trong từng ô:
  - Trò chuyện: Gemma 4 · 4.64 GiB.
  - Lập trình: Qwen3.5 · 6.95 GiB, tức bản 9B Q6_K.
  - Không có mô hình nào đang nạp. Cổng Termux chưa kết nối, GPT chưa cấu hình.
- Nguyên nhân:
  - Quy tắc cũ cho nạp mô hình nếu cỡ tệp ≤ RAM trống - 1 GB. Với 6,95 GiB (7.117 MB) và RAM trống 8.383 MB thì được nạp.
  - Mỗi token, mô hình 9B đọc gần hết tệp, cộng thêm ngữ cảnh khoảng 0,6 GB. Phần RAM còn lại cho hệ thống và app khác chỉ khoảng 1 GB, nên Android dừng app.
  - "RAM trống" của Android = MemFree + Cached. Trang của tệp mô hình đang đọc cũng tính là Cached, nên lần đo mỗi 4 giây không thấy RAM giảm và không dừng kịp.
- A05.56 (sửa):
  - GgufInfo.weights: đọc bảng tensor ở đầu tệp GGUF, tính phần trọng số mỗi token phải đọc. Bỏ các bảng mỗi token chỉ đọc 1 dòng: per_layer_token_embd; token_embd khi mô hình có output.weight riêng.
    - Gemma 4 E4B thật: tổng 4.731 MB, chỉ đọc theo dòng 1.848 MB, mỗi token đọc 2.883 MB.
    - Đọc mất 641 ms trên máy phát triển. Chỉ đọc một lần cho mỗi tệp (nhớ theo cỡ và giờ sửa tệp), không chạy trên luồng giao diện.
  - Lượng RAM cần = trọng số mỗi token đọc + 600 MB ngữ cảnh. Chưa đọc được bảng thì dùng cỡ tệp.
  - DeviceBudget.choose:
    - Mô hình được hỏi tới chỉ chạy khi RAM trống ≥ lượng cần + 3 GB.
    - Nếu không, dùng mô hình nhỏ nhất vừa RAM (chừa 1 GB, như cũ). Lý do ghi rõ, ví dụ "đổi mô hình vì thiếu RAM (mô hình Lập trình cần … MB RAM trống, đang có … MB)".
    - Chỉ có một mô hình thì vẫn chạy như cũ.
  - ModelWatch (tệp model-watch.txt), ghi trong lúc AI trong máy chạy:
    - ô, tệp, giai đoạn (nạp / đọc yêu cầu / viết), RAM trống, RAM app dùng (RSS);
    - cập nhật 2 giây một lần; xóa khi xong.
  - Lần mở sau khi bị đóng:
    - Tin khôi phục có thêm dòng "Lúc đó AI trong máy đang … mô hình Lập trình (Qwen3.5, tệp 7.5 GB), app dùng … MB, RAM trống … MB".
    - Nếu Android dừng app vì bộ nhớ (tín hiệu 9 hoặc báo thiếu bộ nhớ), app nhớ mô hình đó. Mô hình đó chỉ được chọn lại khi RAM trống hơn lúc bị đóng 2 GB, và chỉ khi có mô hình khác nhẹ hơn để dùng thay.
    - Tin nhắn nói rõ app sẽ làm gì từ giờ.
  - Cài đặt, dưới mỗi mô hình:
    - "Cần khoảng … MB RAM khi chạy". Mô hình nặng hơn có thêm ngưỡng RAM trống để được dùng.
    - Mô hình đã làm app bị đóng có dòng báo và nút "Dùng lại" (bỏ khóa).
  - Tin khôi phục không còn lặp số RAM lúc bắt đầu thành "lần lưu cuối" khi chưa lưu lần nào.
- Dự kiến trên máy Tín (cần kiểm thật):
  - Gemma cần khoảng 3.483 MB.
  - Qwen3.5-9B Q6_K cần khoảng 6,9–7,5 GB, nên chỉ được dùng khi RAM trống khoảng 10 GB trở lên.
  - Với RAM trống khoảng 8,4 GB như ảnh 07:48, câu lập trình và Xưởng game sẽ dùng Gemma.
- Tệp: GgufInfo.kt, EmbeddedModelGateway.kt (EmbeddedStatus.need/closedAt), DeviceBudget.kt, EmbeddedModels.kt, ModelWatch.kt (mới), TurnJournal.kt, MainActivity.kt, ui/EmbeddedSettings.kt, build.gradle.kts (a05.56); kiểm thử ModelMemoryTest.kt (mới).
- Kiểm thử:
  - ModelMemoryTest 7 bài: đọc bảng tensor (tệp tự dựng + Gemma thật), chọn mô hình theo số liệu máy Tín, mô hình đã làm app bị đóng, ModelWatch, tin nhắn.
  - ModelMemoryAppTest: đo một lần mỗi tệp, nhớ/bỏ khóa theo tệp.
  - ModelClosedUiTest: lần mở sau hiện đúng mô hình và lý do; câu lập trình chuyển sang mô hình Trò chuyện; Cài đặt có dòng báo và nút Dùng lại.
  - uiTest 295/295 (22 bỏ qua có chủ đích), dựng APK uiTest đạt.
  - debug 295/295 (44 bỏ qua có chủ đích) với cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3.
  - RealModelUiTest.chatGreetingAndCode với Gemma 4 E4B thật chạy trong app (bộ máy dựng cho máy chủ): lời chào 80 giây, "Code game rắn săn mồi bằng Python" 395 giây. App đọc được lượng trọng số của Gemma (2,6–3,0 GB) và không để lại tệp model-watch sau lượt.
- Phiên bản 1.3-a05.56. TESTED, chưa LIVE.
- CI run 41 (bbfa716) lần 1 trượt ở ResearchGameUiTest.aStudyAndBuildRequestIsDoneWholeAndReported: IndexOutOfBoundsException trong lúc Compose đo danh sách tin nhắn (LazyList, "Index 1, size 1"). Đây là lỗi chập chờn cùng loại với task LearnChatUiTest (tin nhắn đổi trong lúc đo), không liên quan phần A05.56; máy phát triển chạy bài này đạt ở cả 2 bộ. Đã cho chạy lại phần trượt.
- CI run 41 lần 2 (chạy lại phần trượt) đạt, APK đã lên bản phát hành `apk-claude-ui-chatgpt-20261216`.
- GIT-VERIFIED (tải APK từ GitHub về kiểm): 28.769.057 B, sha 58d43d28…, chứng chỉ a420f913…, versionName 1.3-a05.56, dấu commit bbfa716 run 41; có libaxt_qwen.so (2 ký hiệu bọc mmap/posix_madvise); dex có các chuỗi mới ("Cần khoảng", "từng làm app bị đóng khi RAM trống", "model-watch.txt", "Lúc đó AI trong máy", "per_layer_token_embd.weight", "Dùng lại") và chuỗi của A05.51–55. Chưa LIVE.


### 21/12 (tối): A05.57 — gốc lỗi kiểm thử chập chờn "Index 1, size 1" (TESTED, GIT-VERIFIED)
- Hiện tượng: CI run 38 (LearnChatUiTest) và run 41 lần 1 (ResearchGameUiTest) trượt vì IndexOutOfBoundsException "Index 1, size 1" lúc Compose đo danh sách tin nhắn; chạy lại thì đạt, nên bản mới lên chậm.
- Phân tích:
  - Ngăn xếp lỗi của run 41 đi từ Choreographer.doFrame vào đo LazyColumn. Lúc đo, bộ đo cũ thấy 1 mục, bộ đo mới thấy 2 mục: danh sách tin nhắn đổi ngay lúc luồng chính đang đo, tức là có luồng khác ghi vào.
  - Bộ ghi tạm (Snapshot.registerGlobalWriteObserver, chỉ ghi khi không ở luồng chính; không commit) chạy với cả bộ uiTest: 296 lần đổi trạng thái giao diện từ luồng DefaultDispatcher, trong đó 101 lần đổi danh sách tin nhắn. Tất cả nằm trong coroutine của rememberCoroutineScope/LaunchedEffect, ngay sau withContext(Dispatchers.IO).
  - Nguyên nhân: thư viện kiểm thử Compose 1.6.5 chạy các coroutine này bằng UnconfinedTestDispatcher (đã xem bytecode AndroidComposeUiTestEnvironment), nên phần sau withContext(IO) chạy tiếp trên luồng IO. Trên điện thoại (AndroidUiDispatcher), phần đó chạy trên luồng chính.
  - Trên điện thoại chỉ có 1 chỗ thật sự ghi từ luồng khác: chữ "Đang vẽ…" khi AI trong máy vẽ (mô hình gọi onPartial trên luồng của nó).
- Sửa:
  - Tệp mới ui/MainThread.kt:
    - rememberMainScope() = rememberCoroutineScope { Dispatchers.Main };
    - MainEffect = LaunchedEffect chạy trên luồng chính.
  - Dùng rememberMainScope() ở MainActivity, ChatScreen, CodeRepoScreen, LocalFilesView (2 chỗ), MemoryScreen, SettingsScreen. Dùng MainEffect cho 3 hiệu ứng đọc tệp rồi đổi trạng thái: lúc mở app, Xưởng, Bộ nhớ.
  - Trên điện thoại, coroutine vẫn chạy trên luồng chính và vẫn chạy sau (không chạy ngay) như trước.
  - Chữ "Đang vẽ…" nay đi qua partial(): đổi trên luồng chính như chữ chat từ A05.54, và lưu nhật ký 5 giây một lần.
  - ChatWindowsUiTest: lúc chờ có cho luồng chính chạy, vì lượt chat nay bắt đầu trên luồng chính như trên điện thoại.
- Tệp: ui/MainThread.kt (mới), MainActivity.kt, ui/ChatScreen.kt, ui/CodeRepoScreen.kt, ui/LocalFilesView.kt, ui/MemoryScreen.kt, ui/SettingsScreen.kt, ChatWindowsUiTest.kt, build.gradle.kts (a05.57).
- Kiểm thử:
  - Bộ ghi sau khi sửa: 0 lần đổi trạng thái từ luồng nền trên cả bộ uiTest (24 lần mở app, có dòng xác nhận bộ ghi đang chạy).
  - uiTest 295/295 (22 bỏ qua có chủ đích), dựng APK uiTest đạt, versionName 1.3-a05.57.
  - debug 295/295 (44 bỏ qua có chủ đích) với cổng Termux thật: CodeEditTest 6, ProjectAgentTest 10, TerminalTest 4, TerminalAgentTest 3.
  - RealModelUiTest.chatGreetingAndCode với Gemma 4 E4B thật trong app: lời chào 12 giây; "Code game rắn săn mồi bằng Python" 5 phút 55 giây (5.869 ký tự). Đạt.
- Với Tín: chức năng không đổi. App chỉ đổi giao diện trên luồng chính, CI bớt trượt ngẫu nhiên, nên bản mới lên nhanh hơn.
- GIT-VERIFIED (tải APK từ GitHub về kiểm): CI run 42 (42a3399) đạt ngay lần đầu; 28.769.057 B, sha 3460fded…, chứng chỉ a420f913…, versionName 1.3-a05.57, dấu commit 42a3399 run 42. Có libaxt_qwen.so (2 ký hiệu bọc mmap/posix_madvise). dex có MainThreadKt/rememberMainScope/MainEffect và các chuỗi của A05.51–56. Chưa LIVE.
