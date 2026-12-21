# Agent Reach — thử tích hợp vào A XT AI (21/12/2026)

Trạng thái: DEVELOPMENT. Nhánh GPT dựa trên A05.55, không đổi versionName, package ID, chữ ký, dữ liệu hay mô hình Qwen. Chưa phát hành APK.

## Phạm vi
- Nguồn: [Panniantong/Agent-Reach v1.6.2](https://github.com/Panniantong/Agent-Reach/releases/tag/v1.6.2), MIT, tích hợp CLI qua Termux; không sao chép mã nguồn Agent Reach vào app.
- Web tìm kiếm qua Exa; GitHub tìm kho công khai và đọc README; YouTube tìm video, đọc mô tả và lấy trích đoạn phụ đề có sẵn (ưu tiên vi/en). Không tải video, không phiên âm trả phí, không duyệt bằng tài khoản, không mở các kênh khác.
- Tự hành Offline vẫn ưu tiên bộ đọc công khai có sẵn. Nếu tra một chủ đề ngắn đã được AutoPlan lọc và không có kết quả, app thử Agent Reach web một lần. Kết quả chỉ là dữ liệu tham khảo cho câu trả lời, không điều khiển Terminal hay sửa tệp. Không tự chạy lại yêu cầu Agent Reach sau khi app bị đóng.
- Lệnh chat Agent Reach trả nguồn trực tiếp, ngay cả khi chưa nạp Qwen; không gửi qua GPT. Các luồng Xưởng/game, kho mã, tự sửa/kiểm thử vẫn giữ nguyên.
- Cổng /reach dùng xác thực ghép nối localhost và --allow-run, app kiểm quyền Internet, Termux và GitHub (nếu tra GitHub), kể cả quyền tạm dừng. Không có lệnh shell tự do, tùy chọn backend, upload, đọc tệp/tài khoản, lịch sử chat, đăng nhập hoặc cài tự động. Query công khai do người dùng nhập vẫn được gửi tới nhà cung cấp.
- Mỗi lượt tối đa 3 kết quả, 30 giây, 1 MiB đầu ra CLI, có giới hạn trích đoạn. Tách HOME/cache và biến môi trường khỏi Termux thông thường; không truyền các token/API key/cookie/proxy. Đây **không phải sandbox cấp hệ điều hành**: chương trình Python bên thứ ba vẫn chạy dưới UID Termux; cần xem xét mã/phụ thuộc trước khi cài.
- Public backend có giới hạn/lỗi/chặn theo dịch vụ, không bảo đảm miễn phí vĩnh viễn. Không thử vượt đăng nhập, giới hạn hoặc xác thực. Kết quả chưa kiểm chứng độc lập.

## Cài thử sau khi Claude duyệt và hợp nhất / build APK
1. Termux phải có Python >= 3.10, pip/venv, curl, sha256sum, và ai-on đang dùng. Nếu thiếu, cài gói phù hợp theo Termux.
2. Lấy `scripts/a05/install-agent-reach.sh` từ đúng nhánh đã duyệt; xem nội dung rồi chạy `bash install-agent-reach.sh`. Script tải đúng wheel v1.6.2 từ GitHub, kiểm SHA-256 công bố trong release, tạo môi trường riêng `~/.axt-agent-reach/v1.6.2/venv`. Các phụ thuộc PyPI do metadata wheel xác định, chưa ghim toàn bộ hash; không dùng package PyPI cùng tên để thay thế wheel. Không đụng GGUF/Termux hiện có.
3. Sau khi bản cổng mới vào nhánh Claude: dừng phiên ai-on cũ bằng Ctrl+C, chạy `ai-on --update --allow-run` trong Termux (thêm --gpt chỉ khi cần và đã có cấu hình của Tín). Giữ phiên mở; cài APK đã ký đúng khóa cũ. Không chạy --update trước khi bản cổng được hợp nhất.
4. Mở Cài đặt → Kiểm tra lại: Agent Reach 'Đã cài (chưa thử mạng)' chỉ xác nhận CLI tồn tại, không phải bằng chứng internet hoạt động. Bật các quyền ảnh hưởng theo ý Tín.

## Thử trực tiếp từ Chat
- `Agent Reach web kỹ thuật tối ưu game 2D`
- `Agent Reach github game canvas javascript`
- `Agent Reach github đọc Panniantong/Agent-Reach`
- `Agent Reach youtube hướng dẫn Godot`
- `Agent Reach youtube đọc https://www.youtube.com/watch?v=jNQXAC9IVRw`
- `Agent Reach youtube phụ đề https://www.youtube.com/watch?v=jNQXAC9IVRw`
- Tự hành: thử chủ đề công khai ngắn như `Tìm hiểu ...` không có kết quả từ bộ đọc cũ; nhận nguồn Agent Reach nếu Exa trả kết quả.

Không gửi bí mật, thông tin cá nhân hay mã riêng trong chủ đề tra. Nếu lỗi cài/không có phụ đề/nguồn giới hạn, app báo rõ; không tự cấu hình cookie hay browser. Termux/Android và từng dịch vụ thực tế chưa được thử.

## Kiểm thử / bàn giao
- Máy kiểm thử Python 3.12: 44/44 test gateway (34 cũ + 10 Agent Reach) đạt, kể cả HTTP bearer, quyền, lock, yêu cầu không hợp lệ, lọc đầu ra, tiến trình con, timeout và giới hạn đầu ra; subprocess kiểm thử thật cục bộ, nguồn công khai dùng giả lập. Bài cũ có ResourceWarning socket chưa đóng, không làm trượt suite.
- Shell installer: kiểm cú pháp bash -n. Không tải/cài wheel trên máy kiểm thử. Android SDK/Gradle không có tại môi trường này; 4 test Kotlin mới và các bản APK CI cần chạy. Gateway tests được thêm vào Android CI.
- Claude: xem diff, chạy CI test debug/uiTest/native, kiểm quyền/pause/attachment/restore với màn hình thật; trên RedMagic cài thử CLI, kiểm web/GitHub/YouTube và nhánh tự hành, kiểm RAM/timeout, sau đó mới đặt version và ký APK nếu đạt. Không kết luận LIVE hay hợp nhất trước khi xác minh.
