# A05.29 · Nhiệm vụ trên điện thoại

Gộp A05.24 đến A05.29 thành một bản. Chưa cần VPS, máy tính hoặc tài khoản API trả phí. Chỉ cài bản A05 đã được ký bằng khóa cập nhật của ứng dụng. Giữ bản đang cài và các tệp GGUF đến khi kiểm tra xong.

## Dùng trên RedMagic

1. Mở **Cài đặt → Qwen trong ứng dụng**. Chọn **Trực tiếp**. Có thể dùng Qwen3 1.7B cho trò chuyện và Qwen2.5 Coder 7B cho lập trình. Kiểm tra dung lượng trước khi nhập nếu chưa có mô hình.
2. Chọn **Chat → + → AI tự hành**. Khi bật, ứng dụng chỉ dùng mô hình cục bộ và cho phép Internet. Có thể tạm dừng trong **Quyền của AI**.
3. Mở **Chat → + → Nhiệm vụ**. Các mục **Tiến độ**, **Hẹn giờ**, **GitHub**, **Bộ nhớ** hoạt động trên máy này. Tác vụ đêm không chạy Terminal. Đọc, sửa và kiểm thử tệp dự án cục bộ vẫn cần cổng Termux.
4. Thử nghiệm trước với một thư mục mới hoặc một kho thử. Giữ bước duyệt lệnh và kiểm tra nội dung các tệp trước khi chạy bộ kiểm thử của dự án.

## Các thay đổi

### A05.24 · Tiến độ và tiếp tục

Giao việc như “Tạo dự án Python quản lý chi tiêu có kiểm thử”. Ứng dụng lập các bước theo loại việc và lưu tiến độ trong cuộc trò chuyện sau khi xác định được thư mục. Các dấu đã làm dựa trên thao tác thực tế. Thay đổi sau kiểm thử làm mất dấu đạt. Một lượt tự hành vẫn có giới hạn 10 phút, 24 bước, 10 thay đổi và 3 lần kiểm thử.

Đóng ứng dụng, rồi mở lại **đúng cuộc trò chuyện → + → Nhiệm vụ → Tiến độ → Tiếp tục từ mốc đã lưu**. Ứng dụng đọc lại thư mục và đòi hỏi đọc lại tệp trước khi sửa. Nếu chưa kịp lưu mốc, kiểm tra thư mục thực tế. Lệnh đang chạy dở, sự đồng ý cũ, bản nháp GitHub và thao tác gửi không tự chạy lại. Các thay đổi GitHub chưa gửi chỉ nằm trong phiên hiện tại.

### A05.25 · Đọc và đối chiếu

Trong Chat, tắt đọc dự án và bỏ tệp đính kèm khi tra cứu. Thử các câu sau.

- “Đối chiếu Hà Nội” gửi chủ đề ngắn đến Wikidata và Wikipedia tiếng Việt, tiếng Anh. Đây là các nguồn có liên quan. Xem từng liên kết để xác minh.
- “Đọc web https://docs.python.org/3/library/json.html https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/JSON” yêu cầu mở tối đa hai trang. Chỉ hỗ trợ các trang tài liệu công khai có tên miền và đường dẫn cho phép. Không theo chuyển hướng, không dùng URL có tham số, thông tin đăng nhập, cổng riêng hay địa chỉ nội bộ.
- “Cách dùng pathlib trong Python” mở hướng dẫn đã chọn sẵn. Trong chế độ dự án chỉ đưa tên API đã đối chiếu với danh sách cho phép vào yêu cầu lập trình. Không chạy lệnh lấy từ trang web.

Mô hình được yêu cầu nêu điểm chung và mâu thuẫn, có thể phân tích sai. Nếu thiếu dữ kiện hãy kiểm tra trực tiếp nguồn. Không gõ thông tin riêng tư vào chủ đề công khai.

### A05.26 · GitHub Actions và đề xuất sửa

Bật quyền GitHub, chọn **Kho mã → GitHub → kho và nhánh**, rồi **Chat → + → Nhiệm vụ → GitHub**. Có thể chỉ kiểm tra hoặc đề nghị Qwen sửa. Ưu tiên quy trình dựng APK A05 trên đúng nhánh và phiên bản. Nếu thiếu quyền đọc Actions hoặc Checks, thử kiểm tra quyền tài khoản của kho. Không nhập khóa vào Chat.

Khi GitHub báo lỗi, ứng dụng chỉ lấy chú thích có tệp mã và số dòng hợp lệ, phân loại lỗi trên máy. Không tải nhật ký, không mở URL do quy trình trả về. Nếu thiếu vị trí lỗi, mở liên kết GitHub để xem thêm. AI dừng đề xuất tự động ở bước này.

Đề xuất được giữ trong ứng dụng. Xem khác biệt trước khi gửi. Ứng dụng kiểm tra lại phiên bản, chỉ gửi khi người dùng duyệt một nhánh mới thuộc nhóm `ai/`. Quy trình có sẵn của kho A XT AI dựng lại khi thay đổi đủ điều kiện. Ứng dụng hẹn kiểm tra phiên bản vừa gửi, kể cả trên mạng tính dung lượng. Không tự nhập nhánh, cài APK hoặc yêu cầu chạy lại quy trình. Xem kết quả trong **Hẹn giờ**.

### A05.27 · Bộ nhớ cấu trúc

Lưu tối đa 24 mục riêng theo đường dẫn hoặc theo kho và nhánh. Chỉ mục tóm tắt ngôn ngữ, tệp chính, thư mục cấp đầu và dấu hiệu kiểm thử. Không lưu mã nguồn, nội dung lỗi hay câu hỏi trong chỉ mục. Lần sau, Qwen dùng chỉ mục cũ làm gợi ý và đọc lại cấu trúc hiện tại. Chọn **Bộ nhớ → Quên dự án** để gỡ một mục. Xóa toàn bộ lịch sử cũng xóa chỉ mục. Lịch và kết quả hẹn giờ được quản lý riêng.

### A05.28 · RAM, nhiệt độ và pin

Khi dùng Qwen trực tiếp, ứng dụng chỉ giữ một mô hình cùng lúc. Trước mỗi lượt, ứng dụng kiểm tra RAM khả dụng và dự phòng 1 GiB. Nếu mô hình ưu tiên không vừa, ứng dụng thử mô hình nhỏ hơn đã nhập. Khi pin yếu, máy nóng hoặc tiết kiệm pin, giảm xuống tối đa 3 luồng và ưu tiên tệp nhỏ. Máy báo quá nóng, pin xuống thấp hoặc RAM không đủ thì tạm dừng. Câu lệnh sửa mã bị cắt do quá tải không được chuyển cho bộ thực thi.

Đây là ngưỡng thử nghiệm của ứng dụng. Nhiệt độ hiển thị là cảm biến pin và có thể không có trên một số máy. Mục **Tiến độ** hiển thị lý do chọn mô hình. Việc chuyển sang mô hình nhỏ có thể làm giảm chất lượng lập trình.

### A05.29 · Hẹn giờ một lần

Chọn **Hẹn giờ** rồi nhập giờ theo đồng hồ máy. Nếu giờ đó đã qua, lịch chạy vào ngày mai. Có thể hẹn lập kế hoạch bằng Qwen trực tiếp, đọc tài liệu công khai hoặc xem GitHub Actions. Mặc định chờ cắm sạc, pin đủ và mạng không tính dung lượng cho công việc có mạng. Mục lập kế hoạch không cần kết nối khi chạy. Kết quả được lưu riêng trong ứng dụng. Thông báo chỉ báo có cập nhật.

Android có thể trì hoãn khi tiết kiệm pin, mất điều kiện chạy hoặc ứng dụng bị buộc dừng. Ứng dụng yêu cầu Android giữ lịch qua khởi động lại, kiểm tra lại quyền và chế độ khi bắt đầu, giới hạn 4 lần thử và bỏ qua sau 12 giờ trễ. Tối đa 12 mục gồm cả kết quả đã lưu. Có thể hủy lịch hoặc xóa từng kết quả. Hủy không thu hồi được một yêu cầu đọc đã gửi.

## Nghiệm thu còn cần trên thiết bị thật

- Cập nhật đè bằng bản ký đúng khóa, kiểm tra lịch sử và mô hình cũ còn nguyên.
- Thử tiếp tục dự án sau khi đóng ứng dụng giữa hai bước. Kiểm tra tệp và bản sao lưu, không chấp nhận ghi trùng.
- Xem nguồn tra cứu và thử rút quyền Internet khi đang chờ. Dùng một nhánh thử có chú thích lỗi, kiểm tra từng thay đổi trước khi quyết định gửi.
- Thử lập lịch sau vài phút, khóa màn hình, kiểm tra kết quả và thử hủy. Thử lại sau khi khởi động máy. Ghi nhận thời gian chạy thực tế.
- Kiểm tra chuyển hai mô hình khi sử dụng bình thường. Không cố làm nóng máy hay rút cạn pin.
