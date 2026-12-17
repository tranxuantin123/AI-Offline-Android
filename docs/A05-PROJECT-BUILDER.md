# A05 — Trợ lý tạo và kiểm thử dự án (GPT, 17/12/2026)

Trạng thái: DEVELOPMENT. Gateway Python đã chạy 33/33 unit test tại môi trường GPT; chưa build APK Android, chưa chạy trên điện thoại. Cần Claude review/CI và ký bằng khóa cũ của Tín trước khi cài đè.

- Trong Kho mã → Trên máy chọn thư mục cha; Chat → + → AI tự đọc & sửa dự án. Yêu cầu "Tạo dự án Python mới tên demo, viết chương trình và unittest, chạy thử, sửa lỗi nếu có".
- PLAN hiển thị kế hoạch trong hội thoại. NEW tạo thư mục mới (không mở/ghi đè thư mục đã tồn tại), chuyển phạm vi làm việc của lần chạy vào đó. MKDIR tạo thư mục con. Các thay đổi đi qua hộp xác nhận ghi hiện có; tính vào giới hạn 10 thay đổi/24 bước.
- TEST chỉ chấp nhận profile python (unittest discover) hoặc node (node --test); hỏi xác nhận riêng mỗi lần, yêu cầu quyền chạy Termux. Cần sẵn Python/Node trên máy. Tối đa 3 lần chạy, 120 giây/lần. Không chạy shell do mô hình tùy ý tạo ở chế độ dự án. Kiểm thử thực thi mã dự án dưới quyền Termux, không phải sandbox; chỉ chấp nhận dự án tin cậy.
- Hiển thị kết quả thực của bộ kiểm thử, mã thoát, trạng thái chưa chạy/chưa có test/FAIL/PASS; gửi kết quả vào lượt AI tiếp theo để sửa rồi thử lại. Sau thay đổi cuối cùng phải kiểm thử lại. Tiến độ lưu trong cuộc chat. Bản tiếp theo thêm checkpoint riêng theo cuộc trò chuyện: mở lại chat, bật AI tự đọc & sửa dự án, nhắn 'Tiếp tục'. Không tự chạy khi mở app; bắt đọc lại tệp trước khi sửa, giữ quyền và giới hạn từng lượt. Không có đảm bảo lưu tức thời khi app bị hệ điều hành dừng giữa một thao tác.
- Gateway /fs/mkdir dùng chung ghép nối và --allow-run, tạo thư mục mới không ghi đè, từ chối đường dẫn tuyệt đối, .. và symlink. Các quyền và sao lưu hiện tại giữ nguyên.
- Gateway mặc định CPU (--device none -ngl 0) vì trên điện thoại Tín đã xác minh Qwen3 1.7B chạy CPU, còn biến LLAMA_* bị lọc và Vulkan gây vấn đề. Không đổi tên, package, khóa ký, hay mô hình.
- Kiểm thử Android cần chạy :app:testUiTestUnitTest (và test LIVE_GATEWAY với cổng thử), sau đó APK ký cũ mới kiểm thử trên thiết bị. Không dùng APK CI để ghi đè nếu khác chứng chỉ.

## Cập nhật kiểm thử
- Commit 281dccf đã qua GitHub Actions (Debug và A05 UI, run 49938514722). Bản thêm checkpoint cần CI mới; APK CI không dùng để cài đè vì khóa ký khác.
