#!/usr/bin/env bash
# A04: cài Claude Code trong Ubuntu (proot-distro) chạy trên Termux.
# Chạy trong MỘT PHIÊN TERMUX MỚI (không phải trong Ubuntu):
#   bash install_claude_code.sh
# An toàn: không cài lại Termux, không chạy `pkg upgrade`, không dừng hay đọc Termux Bridge,
# không gắn thư mục home của Termux vào Ubuntu. Chạy lại nhiều lần vẫn được.
set -euo pipefail

log() { printf '\n[A04] %s\n' "$*"; }
fail() { printf '\n[A04] LỖI: %s\n' "$*" >&2; exit 1; }

[ -n "${PREFIX:-}" ] && [ -d "$PREFIX/bin" ] || fail "Hãy chạy script này trong Termux, không phải trong Ubuntu."
case "$(uname -m)" in
  aarch64 | arm64) ;;
  *) fail "Chỉ hỗ trợ điện thoại ARM64; máy này là $(uname -m)." ;;
esac

if ! command -v proot-distro >/dev/null 2>&1; then
  log "Cài proot-distro (không nâng cấp các gói khác)..."
  pkg install -y proot-distro
fi

if proot-distro login ubuntu -- true >/dev/null 2>&1; then
  log "Ubuntu đã có sẵn, bỏ qua bước cài Ubuntu."
else
  log "Cài Ubuntu (tải vài trăm MB, cần Wi-Fi ổn định)..."
  proot-distro install ubuntu
fi

work="$(mktemp -d "${TMPDIR:-$PREFIX/tmp}/a04.XXXXXX")"
trap 'rm -rf "$work"' EXIT

cat >"$work/inside.sh" <<'INSIDE'
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
echo "[A04] Cập nhật Ubuntu, cài curl và git..."
apt-get update
apt-get install -y curl git ca-certificates
export PATH="$HOME/.local/bin:$PATH"
if command -v claude >/dev/null 2>&1; then
  echo "[A04] Claude Code đã có, bỏ qua bước cài."
else
  echo "[A04] Cài Claude Code bằng trình cài chính thức..."
  curl -fsSL https://claude.ai/install.sh | bash
fi
grep -qs 'HOME/.local/bin' "$HOME/.bashrc" || echo 'export PATH="$HOME/.local/bin:$PATH"' >>"$HOME/.bashrc"
mkdir -p "$HOME/duan"
echo "[A04] Phiên bản Claude Code: $(claude --version)"
INSIDE

proot-distro login ubuntu --bind "$work:/a04" -- bash /a04/inside.sh

launcher="$PREFIX/bin/claude-phone"
cat >"$launcher" <<LAUNCHER
#!$PREFIX/bin/bash
# Mở Claude Code trong Ubuntu, thư mục làm việc ~/duan (bên trong Ubuntu).
exec proot-distro login ubuntu -- bash -c 'export PATH="\$HOME/.local/bin:\$PATH"; cd "\$HOME/duan" && exec claude "\$@"' claude-phone "\$@"
LAUNCHER
chmod 700 "$launcher"

log "XONG phần cài đặt. Bước tiếp theo:"
echo "  1. Gõ: claude-phone"
echo "  2. Sao chép đường link Claude in ra, dán vào trình duyệt (không bấm thẳng), đồng ý, rồi dán mã lại vào Termux."
echo "  3. Giữ Termux ở màn hình chính và bật wake lock trên thông báo Termux khi chạy lâu."
