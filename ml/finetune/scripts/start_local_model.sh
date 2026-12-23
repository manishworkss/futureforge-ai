#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
exec "$ROOT_DIR/.venv-mlx/bin/mlx_lm.server" \
  --model mlx-community/Qwen2.5-3B-Instruct-4bit \
  --adapter-path "$ROOT_DIR/adapters/${ADAPTER_NAME:-futureforge-mentor-mlx-best}" \
  --host 127.0.0.1 \
  --port "${PORT:-8090}"
