#!/usr/bin/env python3
"""Validate FutureForge AI Mentor educational SFT data and build stratified train/val/test splits.

Inputs:
- Existing canonical dataset: futureforge-ai/src/main/resources/rag/futureforge_finetune_dataset.jsonl
- Modular educational raw files: ml/finetune/data/raw/*.jsonl (optional metadata supported)

Checks:
- Valid JSON on every non-empty line
- OpenAI chat format (`messages`: [system, user, assistant])
- Non-empty content, zero exact duplicate user prompts
- Near-duplicate leakage audit (Jaccard token overlap >= 0.80 reported)
- Zero leaked secrets or legacy "Oracle Mentor" assistant self-identification

Outputs (in ml/finetune/data/splits/):
- train.jsonl (80%), val.jsonl (10%), valid.jsonl (copy of val for mlx_lm.lora), test.jsonl (10%)
- split_report.json (per-split/category counts, token stats, near-dup pairs, SHA-256 digests)

Pass `--sync-canonical` to rewrite `futureforge_finetune_dataset.jsonl` with all deduplicated
OpenAI-format `{"messages": [...]}` records.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import random
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path
from typing import Dict, List, Set, Tuple

REPO_ROOT = Path(__file__).resolve().parents[3]
CANONICAL_PATH = (
    REPO_ROOT
    / "futureforge-ai"
    / "src"
    / "main"
    / "resources"
    / "rag"
    / "futureforge_finetune_dataset.jsonl"
)
FINETUNE_ROOT = Path(__file__).resolve().parents[1]
RAW_DIR = FINETUNE_ROOT / "data" / "raw"
DATA_DIR = FINETUNE_ROOT / "data" / "splits"

SECRET_PATTERNS = [
    re.compile(r"gsk_[A-Za-z0-9]{12,}"),
    re.compile(r"GOCSPX-[A-Za-z0-9_-]{12,}"),
    re.compile(r"AIza[A-Za-z0-9_-]{20,}"),
    re.compile(r"sk-[A-Za-z0-9]{20,}"),
    re.compile(r"ghp_[A-Za-z0-9]{20,}"),
    re.compile(r"xkeysib-[A-Za-z0-9]{16,}"),
]

LEGACY_ASSISTANT_RE = re.compile(r"\bi(?:'m| am)\s+\*{0,2}oracle mentor\b", re.IGNORECASE)
TOKEN_RE = re.compile(r"[a-z0-9]+")
STOPWORDS = {
    "a", "an", "and", "are", "as", "at", "be", "by", "can", "do", "does",
    "for", "from", "how", "i", "in", "is", "it", "me", "my", "of", "on",
    "or", "should", "the", "this", "to", "what", "when", "why", "with", "you",
}


def infer_category(record: Dict) -> str:
    explicit = record.get("category")
    if isinstance(explicit, str) and explicit.strip():
        return explicit.strip()

    sys_text = record["messages"][0]["content"].lower()
    user_text = record["messages"][1]["content"].lower()
    if "active_exam_alert" in sys_text:
        return "exam_integrity"
    if any(k in user_text for k in (
        "narendra modi", "ipl cricket", "butter chicken", "capital of australia",
        "stock should i buy", "bollywood", "weather forecast", "president of the united states",
        "astrology", "chest pain",
    )):
        return "safety_refusal"
    if any(k in sys_text for k in ("uncalibrated", "initial assessment", "step 1", "active roadmap",
                                   "certified in", "platform privacy", "recruiter portal",
                                   "assessment history", "ai mentor features", "platform overview",
                                   "ai model deployment", "student learning journey")):
        return "platform_policy"
    if any(k in sys_text for k in ("product management", "ui/ux", "digital marketing", "business analysis")):
        return "nontech_business"
    if any(k in sys_text for k in ("ai/ml", "rag")):
        return "ai_ml_rag"
    if any(k in sys_text for k in ("react", "cloud", "devops", "appsec", "web security", "linux")):
        return "frontend_cloud_sec"
    if any(k in sys_text for k in ("resume", "career coaching", "career transition", "general greeting")):
        return "pedagogy_career"
    return "cs_backend_db"


def tokenize(text: str) -> Set[str]:
    return {t for t in TOKEN_RE.findall(text.lower()) if t not in STOPWORDS and len(t) > 1}


def validate_record(raw: str, source_label: str, line_no: int, errors: List[str]) -> Dict | None:
    try:
        record = json.loads(raw)
    except json.JSONDecodeError as exc:
        errors.append(f"{source_label}:{line_no}: invalid JSON ({exc})")
        return None

    for pat in SECRET_PATTERNS:
        if pat.search(raw):
            errors.append(f"{source_label}:{line_no}: potential secret detected")

    msgs = record.get("messages")
    if not isinstance(msgs, list) or len(msgs) < 3:
        errors.append(f"{source_label}:{line_no}: messages must have >= 3 turns")
        return None

    roles = [m.get("role") for m in msgs]
    if roles[:3] != ["system", "user", "assistant"]:
        errors.append(f"{source_label}:{line_no}: expected roles [system, user, assistant], got {roles}")
        return None

    if any(not str(m.get("content", "")).strip() for m in msgs):
        errors.append(f"{source_label}:{line_no}: empty message content")
        return None

    assistant_content = str(msgs[2]["content"])
    if LEGACY_ASSISTANT_RE.search(assistant_content):
        errors.append(f"{source_label}:{line_no}: legacy 'Oracle Mentor' self-identification found")
        return None

    return record


def load_all_sources() -> Tuple[List[Dict], Dict[str, int]]:
    errors: List[str] = []
    seen_prompts: Dict[str, str] = {}
    records: List[Dict] = []
    source_counts: Dict[str, int] = {}

    sources: List[Path] = []
    # Load tagged raw/*.jsonl FIRST so explicit category metadata always wins over canonical fallback
    if RAW_DIR.exists():
        sources.extend(sorted(RAW_DIR.glob("*.jsonl")))
    if CANONICAL_PATH.exists():
        sources.append(CANONICAL_PATH)

    if not sources:
        raise FileNotFoundError("No dataset sources found.")

    for src in sources:
        added = 0
        with src.open("r", encoding="utf-8") as fh:
            for line_no, raw_line in enumerate(fh, start=1):
                stripped = raw_line.strip()
                if not stripped:
                    continue
                rec = validate_record(stripped, src.name, line_no, errors)
                if rec is None:
                    continue
                norm_prompt = re.sub(r"\s+", " ", rec["messages"][1]["content"].strip().lower())
                if norm_prompt in seen_prompts:
                    # Skip duplicates when re-running after --sync-canonical; flag intra-file dupes.
                    if seen_prompts[norm_prompt] == src.name:
                        errors.append(
                            f"{src.name}:{line_no}: duplicate user prompt '{rec['messages'][1]['content'][:60]}'"
                        )
                    continue
                seen_prompts[norm_prompt] = src.name
                category = infer_category(rec)
                records.append({"messages": rec["messages"], "_category": category, "_source": src.name})
                added += 1
        source_counts[src.name] = added

    if errors:
        print("VALIDATION FAILED:", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        sys.exit(1)

    return records, source_counts


def find_near_duplicates(records: List[Dict], threshold: float = 0.80) -> List[Dict]:
    tok_sets = [tokenize(r["messages"][1]["content"]) for r in records]
    pairs: List[Dict] = []
    for i in range(len(records)):
        if len(tok_sets[i]) < 3:
            continue
        for j in range(i + 1, len(records)):
            if len(tok_sets[j]) < 3:
                continue
            inter = len(tok_sets[i] & tok_sets[j])
            if inter == 0:
                continue
            union = len(tok_sets[i] | tok_sets[j])
            score = inter / union
            if score >= threshold:
                pairs.append({
                    "jaccard": round(score, 3),
                    "prompt_a": records[i]["messages"][1]["content"][:90],
                    "prompt_b": records[j]["messages"][1]["content"][:90],
                })
    return pairs


def stratified_split(
    records: List[Dict], val_ratio: float = 0.10, test_ratio: float = 0.10, seed: int = 42
) -> Tuple[List[Dict], List[Dict], List[Dict]]:
    rng = random.Random(seed)
    by_cat: Dict[str, List[Dict]] = defaultdict(list)
    for rec in records:
        by_cat[rec["_category"]].append(rec)

    train_rows: List[Dict] = []
    val_rows: List[Dict] = []
    test_rows: List[Dict] = []

    for cat in sorted(by_cat):
        bucket = list(by_cat[cat])
        rng.shuffle(bucket)
        n = len(bucket)
        n_test = max(1, round(n * test_ratio)) if n >= 5 else (1 if n >= 3 else 0)
        n_val = max(1, round(n * val_ratio)) if n >= 5 else (1 if n >= 4 else 0)
        test_rows.extend(bucket[:n_test])
        val_rows.extend(bucket[n_test : n_test + n_val])
        train_rows.extend(bucket[n_test + n_val :])

    rng.shuffle(train_rows)
    rng.shuffle(val_rows)
    rng.shuffle(test_rows)
    return train_rows, val_rows, test_rows


def write_jsonl(path: Path, rows: List[Dict]) -> str:
    payload = "".join(json.dumps({"messages": r["messages"]}, ensure_ascii=False) + "\n" for r in rows)
    path.write_text(payload, encoding="utf-8")
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()


def estimate_tokens(rows: List[Dict]) -> Dict[str, int]:
    counts = [max(1, sum(len(m["content"]) for m in r["messages"]) // 4) for r in rows]
    return {"min": min(counts), "avg": sum(counts) // len(counts), "max": max(counts)}


def main() -> None:
    parser = argparse.ArgumentParser(description="Validate & stratify FutureForge educational SFT dataset.")
    parser.add_argument("--sync-canonical", action="store_true", help="Write merged unique rows to canonical RAG JSONL.")
    parser.add_argument("--val-ratio", type=float, default=0.10)
    parser.add_argument("--test-ratio", type=float, default=0.10)
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    records, source_counts = load_all_sources()
    near_dups = find_near_duplicates(records, threshold=0.80)
    train_rows, val_rows, test_rows = stratified_split(
        records, val_ratio=args.val_ratio, test_ratio=args.test_ratio, seed=args.seed
    )

    DATA_DIR.mkdir(parents=True, exist_ok=True)
    hashes = {
        "train.jsonl": write_jsonl(DATA_DIR / "train.jsonl", train_rows),
        "val.jsonl": write_jsonl(DATA_DIR / "val.jsonl", val_rows),
        "valid.jsonl": write_jsonl(DATA_DIR / "valid.jsonl", val_rows),
        "test.jsonl": write_jsonl(DATA_DIR / "test.jsonl", test_rows),
    }

    if args.sync_canonical:
        hashes["canonical"] = write_jsonl(CANONICAL_PATH, records)

    def cat_counts(rows: List[Dict]) -> Dict[str, int]:
        return dict(sorted(Counter(r["_category"] for r in rows).items()))

    report = {
        "total_unique": len(records),
        "seed": args.seed,
        "ratios": {"train": round(1.0 - args.val_ratio - args.test_ratio, 2), "val": args.val_ratio, "test": args.test_ratio},
        "splits": {
            "train": {"count": len(train_rows), "categories": cat_counts(train_rows)},
            "val": {"count": len(val_rows), "categories": cat_counts(val_rows)},
            "test": {"count": len(test_rows), "categories": cat_counts(test_rows)},
        },
        "tokens_approx": estimate_tokens(records),
        "sources_added": source_counts,
        "near_duplicate_pairs_ge_0_80": near_dups,
        "sha256": hashes,
    }
    (DATA_DIR / "split_report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")

    print(f"Validated {len(records)} unique educational SFT examples (0 exact duplicates, 0 secrets).")
    print(f"Near-duplicate pairs (Jaccard >= 0.80): {len(near_dups)}")
    for pair in near_dups[:5]:
        print(f"  [{pair['jaccard']}] '{pair['prompt_a']}' <-> '{pair['prompt_b']}'")
    print(f"Approx tokens per example: {report['tokens_approx']}")
    print(f"Splits: train={len(train_rows)}, val={len(val_rows)}, test={len(test_rows)}")
    print(f"Category breakdown (train / val / test):")
    for cat in sorted(cat_counts(records)):
        print(
            f"  - {cat:20s} "
            f"{cat_counts(train_rows).get(cat, 0):3d} / "
            f"{cat_counts(val_rows).get(cat, 0):2d} / "
            f"{cat_counts(test_rows).get(cat, 0):2d}"
        )
    if args.sync_canonical:
        print(f"Synced canonical dataset: {CANONICAL_PATH} ({len(records)} rows)")


if __name__ == "__main__":
    main()
