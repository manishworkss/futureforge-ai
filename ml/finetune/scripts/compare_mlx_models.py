#!/usr/bin/env python3
"""Benchmark MLX base model vs LoRA adapters on the held-out `ml/finetune/data/splits/test.jsonl` split.

Runs `mlx_lm lora --test --test-batches -1` in the local `.venv-mlx` environment and records
exact Test Loss and Test Perplexity (`exp(loss)`) to `ml/finetune/evals/eval_benchmark.json`.
"""

from __future__ import annotations

import argparse
import json
import math
import re
import subprocess
import sys
from pathlib import Path
from typing import Dict, List, Optional

BASE_DIR = Path(__file__).resolve().parents[1]
DATA_DIR = BASE_DIR / "data" / "splits"
EVAL_DIR = BASE_DIR / "evals"
VENV_PYTHON = BASE_DIR / ".venv-mlx" / "bin" / "python"
LOSS_RE = re.compile(r"Test loss\s+([0-9]+\.[0-9]+)", re.IGNORECASE)


def run_test(model: str, adapter_path: Optional[str], max_seq_length: int) -> Dict:
    cmd = [
        str(VENV_PYTHON), "-m", "mlx_lm", "lora",
        "--model", model,
        "--data", str(DATA_DIR),
        "--test",
        "--test-batches", "-1",
        "--mask-prompt",
        "--max-seq-length", str(max_seq_length),
        "--adapter-path", adapter_path if adapter_path else "",
    ]
    label = adapter_path if adapter_path else "base-no-adapter"

    print(f"\n=== Evaluating on held-out test.jsonl: {label} ===", flush=True)
    proc = subprocess.run(cmd, text=True, capture_output=True)
    combined = (proc.stdout or "") + "\n" + (proc.stderr or "")
    match = LOSS_RE.search(combined)
    if proc.returncode != 0 or not match:
        print(combined[-1500:], file=sys.stderr)
        raise RuntimeError(f"Test evaluation failed for {label} (exit {proc.returncode})")

    loss = float(match.group(1))
    ppl = round(math.exp(loss), 3)
    print(f"  Test loss: {loss:.4f} | Test perplexity: {ppl:.3f}", flush=True)
    return {"label": label, "model": model, "adapter_path": adapter_path, "test_loss": loss, "test_perplexity": ppl}


def main() -> None:
    parser = argparse.ArgumentParser(description="Compare base vs LoRA adapters on held-out MLX test split.")
    parser.add_argument("--model", default="mlx-community/Qwen2.5-3B-Instruct-4bit")
    parser.add_argument("--adapter", action="append", default=[], help="Adapter directory path (repeatable).")
    parser.add_argument("--include-base", action="store_true")
    parser.add_argument("--max-seq-length", type=int, default=512)
    parser.add_argument("--out", default=str(EVAL_DIR / "eval_benchmark.json"))
    args = parser.parse_args()

    if not VENV_PYTHON.exists():
        raise FileNotFoundError(f"MLX virtualenv python not found: {VENV_PYTHON}")
    if not (DATA_DIR / "test.jsonl").exists():
        raise FileNotFoundError("Missing ml/finetune/data/splits/test.jsonl — run scripts/validate_and_split.py first.")

    rows: List[Dict] = []
    if args.include_base:
        rows.append(run_test(args.model, None, args.max_seq_length))
    for adp in args.adapter:
        if not Path(adp).exists():
            print(f"Skipping missing adapter: {adp}", file=sys.stderr)
            continue
        rows.append(run_test(args.model, adp, args.max_seq_length))

    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps({"model": args.model, "results": rows}, indent=2) + "\n", encoding="utf-8")
    print(f"\nSaved benchmark report: {out_path}")


if __name__ == "__main__":
    main()
