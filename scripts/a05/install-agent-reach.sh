#!/data/data/com.termux/files/usr/bin/bash
# Explicit, user-run install. Never called automatically by the app/gateway.
set -euo pipefail
umask 077
ROOT="$HOME/.axt-agent-reach/v1.6.2"
VENV="$ROOT/venv"
WHEEL=agent_reach-1.6.2-py3-none-any.whl
DIGEST=09f4c416fafddd2d7a8c87c711002c258d5fe7e98c68d6f0f83fb1e0bf9f83d6
URL="https://github.com/Panniantong/Agent-Reach/releases/download/v1.6.2/$WHEEL"
for cmd in python curl sha256sum; do
    command -v "$cmd" >/dev/null || { echo "Thiếu $cmd. Cài gói Termux tương ứng trước."; exit 1; }
done
python -c 'import sys; assert sys.version_info >= (3, 10)'
mkdir -p "$ROOT"
if [ -e "$VENV" ]; then
    if [ -x "$VENV/bin/agent-reach" ] && [ -f "$ROOT/installed" ]; then
        echo 'Agent Reach v1.6.2 đã cài. Không thay đổi phiên hiện có.'; exit 0
    fi
    echo "Thư mục $VENV đã có nhưng chưa xác nhận cài xong. Kiểm tra trước khi cài lại."; exit 1
fi
TMP="$(mktemp -d "$ROOT/install.XXXXXXXX")"
trap 'rm -rf -- "$TMP"' EXIT
curl --proto '=https' --proto-redir '=https' --fail --silent --show-error --location --max-time 120 -o "$TMP/$WHEEL" "$URL"
printf '%s  %s\n' "$DIGEST" "$TMP/$WHEEL" | sha256sum -c -
python -m venv "$VENV"
# Isolated from user's pip configuration; dependencies resolved by upstream wheel metadata.
"$VENV/bin/python" -m pip --isolated install --no-input --disable-pip-version-check --index-url https://pypi.org/simple "$TMP/$WHEEL"
"$VENV/bin/python" -c 'from importlib.metadata import version; assert version("agent-reach") == "1.6.2"'
mkdir -p "$ROOT/home"
env -i HOME="$ROOT/home" PATH="$VENV/bin:$PREFIX/bin" LANG=C.UTF-8 "$VENV/bin/agent-reach" --help >/dev/null
touch "$ROOT/installed"
echo 'Agent Reach v1.6.2 đã cài. Chưa kiểm tra kết nối các nguồn.'
