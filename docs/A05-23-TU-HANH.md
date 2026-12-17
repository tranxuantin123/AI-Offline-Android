# A05.23 — AI tự hành trên điện thoại

## Bắt đầu

1. Trong bản A05 có Qwen, nhập GGUF ở Cài đặt → Qwen trong ứng dụng. Chọn Trực tiếp. Có thể dùng Qwen3 1.7B để chat và Qwen2.5 Coder 7B cho lập trình. Chỉ một mô hình được nạp tại một thời điểm.
2. Mở Chat → + → AI tự hành → Cho phép và bật. Chế độ này mặc định tắt. Khi bật, app dùng mô hình cục bộ và tắt GPT, web thủ công và AI dùng Terminal tự do. Chấp nhận thông báo để có nút Dừng khi rời Chat.
3. Hỏi “Tra cứu Quảng Ngãi” hoặc “Cách dùng pathlib trong Python”. Kiểm tra đường dẫn ở cuối câu trả lời. Chạm nhãn AI tự hành để tắt. Chọn GPT hoặc chuyển sang Tìm trên web thủ công hay AI dùng Terminal cũng tắt tự hành.
4. Để làm việc trên tệp của điện thoại, mở cổng Termux bằng `ai-on --allow-run`. Bật quyền Chạy lệnh Termux nếu muốn kiểm thử. Ví dụ nhắn “Tạo dự án Python tính tổng hai số có kiểm thử”. Với dự án đã có, chọn thư mục ở Kho mã rồi bật thêm AI đọc & sửa dự án. Tắt nhãn dự án trước khi quay lại hỏi đáp thông thường.
5. Kiểm tra tên thư mục và các thay đổi. Chỉ chọn Ghi tất cả cho lượt đang làm nếu tin cậy. Khi Luôn hỏi trước khi xóa hoặc ghi đè được bật, sửa tệp cũ vẫn hỏi. Lệnh kiểm thử có thể chạy mã vừa được tạo hoặc sửa. Chọn Chạy để duyệt một lần. Chọn Cả lượt để duyệt lại cùng lệnh, cùng thư mục cho phần còn lại của nhiệm vụ. Bỏ qua sẽ dừng lượt.

## Giới hạn và dữ liệu

- Chat dùng quy tắc nhận biết truy vấn ngắn như “tra cứu …”, “tìm hiểu …”, “… là gì” hoặc “… là ai”. Chủ đề được gửi đến Wikipedia tiếng Việt, sau đó tiếng Anh nếu cần. Bộ lọc loại nhiều dạng dữ liệu riêng tư nhưng không thể nhận ra mọi tên riêng. Không nhập bí mật vào câu tra cứu. Tệp đính kèm không được gửi cho công cụ tra cứu.
- Tài liệu lập trình lấy qua HTTPS từ các trang cố định của Python, Node.js, Android và Kotlin. Có giới hạn dung lượng, thời gian và không theo chuyển hướng. Trong luồng thực hiện dự án, chỉ các tên API có sẵn trong danh sách và khớp trang được đưa vào yêu cầu cho Qwen. Tra cứu không gửi nội dung kho, nhật ký kiểm thử, khóa hay lịch sử. Việc đọc kho GitHub vẫn dùng quyền GitHub riêng. Đây là các nguồn chọn trước, không bao gồm duyệt web tùy ý hoặc tin thời gian thực.
- Khi cần mạng, app chờ tối đa hai phút rồi thử lại thao tác đọc. Hết thời gian, chat có thể trả lời cục bộ với nhãn chưa xác minh. Nếu ứng dụng bị đóng, mở lại cùng cuộc trò chuyện trong hai phút để tiếp tục tra cứu chat còn chờ. Ứng dụng lưu mốc dự án trên máy theo các bước đã thực hiện. Gõ “tiếp tục” để đọc lại tệp. Không tự phát lại thao tác ghi, kiểm thử, gửi GitHub hay cài APK sau khi khởi động lại. Bản sửa GitHub chờ duyệt chỉ ở bộ nhớ của phiên.
- Dịch vụ chạy trong lượt người dùng bắt đầu, có thông báo và nút Dừng, tối đa 10 phút tính cả chờ xác nhận. Android có thể ngắt tiến trình khi thiếu RAM, tiết kiệm pin hoặc đóng ứng dụng. Không tự khởi động cùng máy. Giới hạn dự án mỗi lượt là 24 bước, 10 lần thay đổi và 3 lần kiểm thử. Hai lệnh kiểm thử có sẵn là `python -B -m unittest discover -v` và `node --test`. Android/Kotlin cần kiểm thử riêng.
- Dịch vụ tự hành, quyền thông báo và giữ CPU hoạt động chỉ khai báo cho biến thể `uiTest`. Không cần VPS hay API AI trả phí. Wi-Fi hoặc dữ liệu di động vẫn cần cho các lần tra cứu.

## Nghiệm thu trên RedMagic sau khi hợp nhất

- Cập nhật bằng bản đã ký cùng khóa A05. Giữ cả hai GGUF và ứng dụng hiện tại. Kiểm tra dữ liệu cũ cùng phiên bản sau cập nhật.
- Thử chat ngoại tuyến, bật tự hành, tra tài liệu, tắt mạng giữa lúc tra, bật lại. Kiểm tra nguồn. Chọn Dừng khi chờ rồi bật mạng, xác nhận câu đã dừng không xuất hiện lại.
- Thử khóa màn hình khi đang xử lý, kiểm tra thông báo và nút Dừng. Thử thu hồi quyền Internet và tạm dừng mọi quyền.
- Dùng thư mục thử riêng. Xác nhận dự án nằm trong thư mục mới. Thử từ chối kiểm thử, sau đó thử kiểm thử lỗi, sửa và chạy lại. Kiểm tra bản sao lưu trước khi sửa tệp cũ. Không coi nhận xét của mô hình là bằng chứng kiểm thử.
- Với kho GitHub, kiểm tra thay đổi chờ duyệt và Bỏ. Chỉ bấm Gửi khi thực sự muốn tạo nhánh mới.
