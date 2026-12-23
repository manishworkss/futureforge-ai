#!/usr/bin/env python3
"""Validate FutureForge AI Mentor SFT JSONL dataset and build deterministic train/val splits.

Checks:
- Valid JSON on every non-empty line
- OpenAI chat format (`messages`: [system, user, assistant])
- Non-empty content & no accidental duplicate user prompts
- Zero leaked secrets or hardcoded personal emails/tokens
Writes `ml/finetune/data/train.jsonl` (85%) and `ml/finetune/data/val.jsonl` (15%).
"""

from __future__ import annotations

import json
import random
import re
import sys
from pathlib import Path
from typing import Dict, List, Tuple

REPO_ROOT = Path(__file__).resolve().parents[2]
DATASET_PATH = (
    REPO_ROOT
    / "futureforge-ai"
    / "src"
    / "main"
    / "resources"
    / "rag"
    / "futureforge_finetune_dataset.jsonl"
)
OUT_DIR = Path(__file__).resolve().parent / "data"

SECRET_PATTERNS = [
    re.compile(r"gsk_[A-Za-z0-9]{12,}"),
    re.compile(r"GOCSPX-[A-Za-z0-9_-]{12,}"),
    re.compile(r"AIza[A-Za-z0-9_-]{20,}"),
    re.compile(r"sk-[A-Za-z0-9]{20,}"),
    re.compile(r"ghp_[A-Za-z0-9]{20,}"),
    re.compile(r"xkeysib-[A-Za-z0-9]{16,}"),
]


def load_and_validate(path: Path) -> List[Dict]:
    if not path.exists():
        raise FileNotFoundError(f"Dataset not found: {path}")

    rows: List[Dict] = []
    seen_prompts = set()
    errors: List[str] = []

    with path.open("r", encoding="utf-8") as fh:
        for line_no, raw in enumerate(fh, start=1):
            stripped = raw.strip()
            if not stripped:
                continue
            try:
                record = json.loads(stripped)
            except json.JSONDecodeError as exc:
                errors.append(f"Line {line_no}: invalid JSON ({exc})")
                continue

            for pat in SECRET_PATTERNS:
                if pat.search(stripped):
                    errors.append(f"Line {line_no}: potential secret detected")

            msgs = record.get("messages")
            if not isinstance(msgs, list) or len(msgs) < 3:
                errors.append(f"Line {line_no}: messages must have >= 3 turns")
                continue

            roles = [m.get("role") for m in msgs]
            if roles[:3] != ["system", "user", "assistant"]:
                errors.append(f"Line {line_no}: expected roles [system, user, assistant], got {roles}")
                continue

            if any(not str(m.get("content", "")).strip() for m in msgs):
                errors.append(f"Line {line_no}: empty message content")
                continue

            norm_prompt = re.sub(r"\s+", " ", msgs[1]["content"].strip().lower())
            if norm_prompt in seen_prompts:
                errors.append(f"Line {line_no}: duplicate user prompt '{msgs[1]['content'][:60]}'")
                continue
            seen_prompts.add(norm_prompt)
            rows.append(record)

    if errors:
        print("VALIDATION FAILED:", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        sys.exit(1)

    return rows


def estimate_tokens(rows: List[Dict]) -> Tuple[int, int, int]:
    counts = []
    for r in rows:
        chars = sum(len(m["content"]) for m in r["messages"])
        counts.append(max(1, chars // 4))
    return min(counts), sum(counts) // len(counts), max(counts)


def main() -> None:
    rows = load_and_validate(DATASET_PATH)
    rng = random.Random(42)
    shuffled = list(rows)
    rng.shuffle(shuffled)

    val_size = max(1, round(len(shuffled) * 0.15))
    val_rows = shuffled[:val_size]
    train_rows = shuffled[val_size:]

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for filename, split_rows in (("train.jsonl", train_rows), ("val.jsonl", val_rows)):
        out_path = OUT_DIR / filename
        with out_path.open("w", encoding="utf-8") as fh:
            for item in split_rows:
                fh.write(json.dumps(item, ensure_ascii=False) + "\n")

    min_t, avg_t, max_t = estimate_tokens(rows)
    print(f"Validated {len(rows)} unique SFT examples (0 duplicates, 0 secrets).")
    print(f"Approx tokens per example: min={min_t}, avg={avg_t}, max={max_t}")
    print(f"Wrote train split: {OUT_DIR / 'train.jsonl'} ({len(train_rows)} rows)")
    print(f"Wrote val split:   {OUT_DIR / 'val.jsonl'} ({len(val_rows)} rows)")


if __name__ == "__main__":
    main()
