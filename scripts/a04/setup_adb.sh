#!/usr/bin/env bash
# A04 (tùy chọn): cài adb trong Ubuntu và ghép nối "Gỡ lỗi không dây" với chính điện thoại.
# Chạy trong phiên Termux MỚI, sau khi install_claude_code.sh chạy xong:
#   bash setup_adb.sh
# Trước khi chạy: bật Tùy chọn nhà phát triển -> Gỡ lỗi không dây (máy phải bắt Wi-Fi),
# chia đôi màn hình Termux với trang Cài đặt để nhìn thấy cổng và mã ghép nối.
# Cảnh báo: adb cho phép cài/gỡ ứng dụng và xóa dữ liệu. Tắt Gỡ lỗi không dây khi không dùng.
set -euo pipefail

fail() { printf '\n[A04] LỖI: %s\n' "$*" >&2; exit 1; }

[ -n "${PREFIX:-}" ] && [ -d "$PREFIX/bin" ] || fail "Hãy chạy script này trong Termux, không phải trong Ubuntu."
proot-distro login ubuntu -- true >/dev/null 2>&1 || fail "Chưa có Ubuntu. Chạy install_claude_code.sh trước."

work="$(mktemp -d "${TMPDIR:-$PREFIX/tmp}/a04adb.XXXXXX")"
trap 'rm -rf "$work"' EXIT

cat >"$work/adb.sh" <<'INSIDE'
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
ask_number() {
  local prompt="$1" value
  while true; do
    read -rp "$prompt" value
    [[ "$value" =~ ^[0-9]+$ ]] && { printf '%s' "$value"; return; }
    echo "Chỉ nhập số, thử lại." >&2
  done
}
if ! command -v adb >/dev/null 2>&1; then
  echo "[A04] Cài adb..."
  apt-get update
  apt-get install -y adb
fi
echo "[A04] Mở: Gỡ lỗi không dây -> Ghép nối thiết bị bằng mã ghép nối."
pair_port="$(ask_number 'Cổng ghép nối (số sau dấu : trên màn hình ghép nối): ')"
pair_code="$(ask_number 'Mã ghép nối 6 số: ')"
adb pair "127.0.0.1:$pair_port" "$pair_code"
echo "[A04] Đóng hộp ghép nối, nhìn cổng ở màn hình chính Gỡ lỗi không dây (Địa chỉ IP và cổng)."
conn_port="$(ask_number 'Cổng kết nối: ')"
adb connect "127.0.0.1:$conn_port"
adb devices -l
echo "[A04] Thấy dòng có chữ 'device' là đã kết nối. Chữ 'offline' hoặc 'unauthorized' là chưa được."
INSIDE

proot-distro login ubuntu --bind "$work:/a04" -- bash /a04/adb.sh
