#!/usr/bin/env python3
"""Submit a managed LoRA fine-tuning job to Together AI (OpenAI-compatible endpoint).

Defaults to --dry-run so no API upload or billing occurs accidentally.
Requires TOGETHER_API_KEY in environment when running with --submit.

Example:
  python ml/finetune/scripts/submit_together_job.py --dry-run
  TOGETHER_API_KEY=... python ml/finetune/scripts/submit_together_job.py --submit
"""

from __future__ import annotations

import argparse
import os
import sys
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parents[1]


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Submit FutureForge SFT job to Together AI")
    parser.add_argument("--train", default=str(BASE_DIR / "data" / "splits" / "train.jsonl"))
    parser.add_argument("--val", default=str(BASE_DIR / "data" / "splits" / "val.jsonl"))
    parser.add_argument("--model", default="meta-llama/Meta-Llama-3.1-8B-Instruct-Reference")
    parser.add_argument("--suffix", default="futureforge-mentor-v1")
    parser.add_argument("--epochs", type=int, default=3)
    parser.add_argument("--lr", type=float, default=1e-5)
    parser.add_argument("--submit", action="store_true", help="Actually upload files & start paid job")
    parser.add_argument("--dry-run", action="store_true", help="Print plan without calling API (default)")
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    train_path = Path(args.train)
    val_path = Path(args.val)
    if not train_path.exists() or not val_path.exists():
        print("Missing train/val splits. Run `python3 ml/finetune/scripts/validate_and_split.py` first.", file=sys.stderr)
        sys.exit(1)

    train_lines = sum(1 for l in train_path.open("r", encoding="utf-8") if l.strip())
    val_lines = sum(1 for l in val_path.open("r", encoding="utf-8") if l.strip())

    print("=== Together AI Fine-Tuning Job Plan ===")
    print(f"Base Model : {args.model}")
    print(f"Suffix     : {args.suffix}")
    print(f"Train File : {train_path} ({train_lines} examples)")
    print(f"Val File   : {val_path} ({val_lines} examples)")
    print(f"Epochs/LR  : {args.epochs} epochs, lr={args.lr}")

    if not args.submit:
        print("\n[DRY RUN] No files uploaded and no charges incurred. Pass --submit with TOGETHER_API_KEY set to launch.")
        return

    api_key = os.environ.get("TOGETHER_API_KEY")
    if not api_key:
        print("ERROR: TOGETHER_API_KEY is not set in environment.", file=sys.stderr)
        sys.exit(1)

    try:
        from together import Together
    except ImportError:
        print("Install SDK first: pip install together", file=sys.stderr)
        sys.exit(1)

    client = Together(api_key=api_key)
    train_resp = client.files.upload(file=str(train_path), purpose="fine-tune")
    val_resp = client.files.upload(file=str(val_path), purpose="fine-tune")
    print(f"Uploaded train file id={train_resp.id}, val file id={val_resp.id}")

    job = client.fine_tuning.create(
        training_file=train_resp.id,
        validation_file=val_resp.id,
        model=args.model,
        suffix=args.suffix,
        n_epochs=args.epochs,
        learning_rate=args.lr,
        lora=True,
    )
    print(f"Submitted job id={job.id}, status={job.status}")


if __name__ == "__main__":
    main()
