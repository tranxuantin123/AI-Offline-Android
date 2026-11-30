# A04 — Claude Code chạy trên điện thoại (Termux + Ubuntu)

Tài liệu giao việc cho tác nhân thực hiện (GPT hoặc người). Tuân theo quy tắc báo cáo trong `AGENTS.md` trên nhánh main.

## Mục tiêu
Chủ dự án muốn một môi trường "như Termux" để Claude tự quản lý và thao tác trên điện thoại: chạy lệnh, cài công cụ lập trình, dùng adb. Hướng đã chọn: không viết lại Termux mà cài Claude Code (bản chính thức) trong Ubuntu chạy bằng proot-distro bên trong Termux hiện có.

Lý do không cài thẳng trong Termux: Claude Code chỉ phát hành bản Linux dùng glibc, Termux dùng Bionic nên chạy trực tiếp thường lỗi "Bad system call". Ubuntu trong proot cung cấp glibc.

## Phạm vi
- `scripts/a04/install_claude_code.sh`: cài `proot-distro`, Ubuntu, `curl`/`git`, Claude Code bằng trình cài chính thức `https://claude.ai/install.sh`, tạo lệnh `claude-phone` để mở Claude Code tại `~/duan` trong Ubuntu.
- `scripts/a04/setup_adb.sh` (tùy chọn): cài `adb` trong Ubuntu, ghép nối Gỡ lỗi không dây với `127.0.0.1`, kiểm tra `adb devices -l`.

## Ngoài phạm vi, không được làm
- Không cài lại/gỡ Termux, không chạy `pkg upgrade`, không dừng, đọc token hay sửa Termux Bridge, Agent, Vault.
- Không gắn thư mục home của Termux vào Ubuntu khi chưa có đồng ý của chủ dự án (sẽ lộ file Bridge cho Claude).
- Không bật chế độ bỏ qua xác nhận lệnh của Claude Code (`--dangerously-skip-permissions`).
- Không lưu mã đăng nhập, API key, mã ghép nối adb vào Git, log hay ảnh chụp công khai.
- Không sửa app Android, nhánh main hay các nhánh A01–A03.

## Yêu cầu
- Điện thoại ARM64, RAM nên từ 4 GB, Wi-Fi ổn định, vài GB trống.
- Termux bản F-Droid hoặc GitHub (bản Google Play thiếu tính năng).
- Tài khoản Claude Pro, Max, Team, Enterprise hoặc Console (có tính phí).

## Cách chạy (trong phiên Termux MỚI, không phải phiên đang chạy Bridge)
```sh
curl -fsSL https://raw.githubusercontent.com/tranxuantin123/AI-Offline-Android/dev/a04-claude-code-termux-20261130/scripts/a04/install_claude_code.sh -o a04.sh && bash a04.sh
claude-phone
```
Đăng nhập: sao chép link Claude in ra, dán vào trình duyệt (không bấm thẳng để tránh lặp đăng nhập), đồng ý, dán mã lại.

adb (tùy chọn):
```sh
curl -fsSL https://raw.githubusercontent.com/tranxuantin123/AI-Offline-Android/dev/a04-claude-code-termux-20261130/scripts/a04/setup_adb.sh -o a04adb.sh && bash a04adb.sh
```

## Tiêu chí nghiệm thu (phải có bằng chứng thật trên điện thoại)
1. `claude-phone` mở được Claude Code, đăng nhập xong; ghi lại `claude --version`.
2. Trong Claude Code, yêu cầu tạo và chạy một file Python hoặc Node nhỏ trong `~/duan`: chạy được.
3. (Nếu làm adb) `adb devices -l` hiện trạng thái `device`.
4. Termux Bridge vẫn chạy như trước (chỉ kiểm tra `http://127.0.0.1:8765/health` trả về như cũ, không thao tác khác).
5. Ghi kết quả vào `docs/PROGRESS.md`: PASS/FAIL từng tiêu chí, model điện thoại, phiên bản Android, lỗi gặp phải. Không ghi "thành công" khi chưa có bằng chứng.

## Lỗi thường gặp
- `claude: command not found` trong Ubuntu: chạy `. ~/.bashrc` hoặc dùng `claude-phone`.
- Tiến trình bị tắt khi chạy lâu (Android 12+): giữ Termux ở màn hình chính, bật wake lock trên thông báo Termux.
- `adb pair` lỗi: mã ghép nối hết hạn nhanh, mở lại hộp ghép nối và nhập ngay; máy phải đang bắt Wi-Fi.
- Cách cài này không được Anthropic hỗ trợ chính thức trên Android; nếu trình cài chính thức đổi cách hoạt động, báo lại thay vì tự chế cách vòng.
