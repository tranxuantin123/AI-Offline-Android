#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
sha=d2462f8f7ac6d80070a587ffebf6cd73730f4280
mkdir -p .deps
if [[ ! -d .deps/llama.cpp/.git ]]; then
    git init .deps/llama.cpp
    git -C .deps/llama.cpp remote add origin https://github.com/ggml-org/llama.cpp.git
    git -C .deps/llama.cpp fetch --depth=1 origin "$sha"
    git -C .deps/llama.cpp checkout --detach FETCH_HEAD
fi
[[ $(git -C .deps/llama.cpp rev-parse HEAD) == "$sha" ]] || { echo "Unexpected llama.cpp revision; keep your existing checkout and inspect it manually."; exit 1; }
[[ -z $(git -C .deps/llama.cpp status --porcelain) ]] || { echo "llama.cpp checkout contains local changes; inspect before building."; exit 1; }
mkdir -p .deps/llama-license
cp .deps/llama.cpp/LICENSE .deps/llama-license/llama.cpp-LICENSE.txt
