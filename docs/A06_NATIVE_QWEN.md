# A05.15 — Qwen chạy trong Android (PR thử nghiệm)
 
Đưa llama.cpp CPU ARM64 trực tiếp vào APK qua JNI, dùng mô hình GGUF Qwen2.5/Qwen3 có sẵn của Tín. Không cần Termux hoặc API cho chat ngoại tuyến nếu chọn nguồn Trực tiếp. Không ghi đè nhánh Claude hay dữ liệu hội thoại. Không tích hợp API mới, không tự bật các quyền. 
 
## Build
- Ghim llama.cpp b9590, commit `d2462f8f7ac6d80070a587ffebf6cd73730f4280`, cùng bản Termux Tín đã dùng, lấy bằng `bash scripts/a06/prepare-llama.sh`. Nguồn upstream: https://github.com/ggml-org/llama.cpp/tree/d2462f8f7ac6d80070a587ffebf6cd73730f4280.
- JDK 17, Gradle 8.7, SDK 34, NDK 28.2.13676358, CMake 3.22.1.
- `gradle -Pa05Native=true :app:testUiTestUnitTest :app:assembleUiTest`.
- Gói `.a05ui`, versionName v1.3-a05.15, cùng app ID để giữ dữ liệu khi ký đúng khóa cũ. APK CI ký debug riêng, **không gỡ app đang dùng để cài artifact CI**. Claude cần build/ký bằng khóa cũ sau review. Build A05.14 dự phòng không có cờ native vẫn hoạt động không cần NDK. Cờ cũ a06Native vẫn là alias tương thích, nhưng bản phát hành tiếp theo dùng a05Native. Không tạo ứng dụng/ID mới.
- Không đóng gói trọng số mô hình hay bí mật. Giấy phép llama.cpp được đóng gói theo build.
 
## Sử dụng
1. Cài APK A05.15 đã ký đúng. Cài đặt → Qwen trong ứng dụng → Nhập GGUF trò chuyện. Chọn Qwen3 1.7B GGUF hiện có trong Download.
2. Tùy chọn nhập Qwen2.5-Coder 7B Q4_K_M GGUF vào ô lập trình. Có thể chỉ dùng một mô hình cho cả hai tác vụ.
3. Chọn Trực tiếp. Thử Offline không bật Web/Terminal/Dự án. Chat không cần cổng 18787/18788. Chế độ GPT/Auto GPT giữ xác nhận hiện có.
4. AI chọn coder cho câu hỏi lập trình rõ ràng hoặc chế độ dự án/Terminal; nếu chưa có coder dùng model chat. Đổi model sẽ giải phóng model trước; context mới mỗi yêu cầu, RAM dự phòng 1 GiB, n_ctx 4096, 6 luồng tối đa, 512/768 token. Đây là giới hạn thử nghiệm, không phải số đo tốc độ.
5. Mô hình được sao chép vào bộ nhớ riêng app; bản gốc không bị sửa/xóa. Nhấn Giải phóng RAM khi cần; có thể chọn Termux để quay lại cách cũ.
 
## Nghiệm thu trên RedMagic (chưa LIVE)
- Import GGUF cũ, tắt Termux, thử "1+1 bằng bao nhiêu", câu hỏi tiếng Việt, nhiều lượt, emoji, thoát/mở ứng dụng. Xác minh nguồn "AI trong ứng dụng", không truy cập cổng, không gửi API.
- Hai slot: nhập coder, thử viết hàm Python và chat thường; xác minh chỉ giữ một model nạp, chuyển qua lại, đo thời gian và RAM/nhiệt; thử thay file, hủy picker, GGUF lỗi, thiếu RAM; kiểm tra source Termux/GPT cũ.
- Project/Terminal: bật Termux Bridge khi cần đọc/sửa tệp của Termux hoặc chạy TEST; xác nhận diff/lệnh vẫn hoạt động, quyền hiện có không đổi.
 
## Giới hạn
- Chỉ Qwen kiến trúc qwen2/qwen3 GGUF đơn ≤8 GiB (không hỗ trợ 122B, MoE hoặc split), CPU ARM64, KV context 4096. Không dùng Vulkan vì lỗi BF16 trước đó.
- Bản đầu là trả lời toàn văn sau suy luận, chưa stream từng token, chưa có hủy native tức thì, callback deadline CPU 180 giây; không cam kết tốc độ hay chất lượng. Hạn chế prompt và context còn nguyên ở HybridAssistant/ProjectAgent.
- Không nhúng trình biên dịch Python, Node hoặc Gradle; công cụ dự án vẫn chạy bằng Termux và quyền/kiểm tra hiện có. Không tự động gửi sang Termux nếu native thất bại; người dùng chọn nguồn Termux hoặc Auto GPT rõ ràng.
- CI build + unit tests không xác minh chất lượng suy luận thật; phải test trên máy và APK ký khóa cũ trước release. Chưa đánh dấu LIVE.

## Trạng thái CI trước khi đổi tên phiên bản
- Commit c6bc960: cả job Android baseline và native ARM64 thành công trên Actions run 49973032545; kiểm tra đóng gói thư viện ELF và giấy phép thành công. APK test CI có artifact, chưa ký khóa cũ và chưa LIVE.
- Tín yêu cầu giữ dòng nâng cấp A05; đổi tên bản phát hành native thành A05.15, không tách ứng dụng.
