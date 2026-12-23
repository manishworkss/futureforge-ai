# FutureForge AI Mentor — Educational SFT & Weight Fine-Tuning Pipeline

Modular fine-tuning, stratified evaluation, and local Apple Silicon serving pipeline for **FutureForge AI Mentor**.

## Directory Structure

```text
ml/finetune/
├── README.md
├── configs/
│   └── Modelfile.futureforge           # Ollama packaging template (GGUF)
├── data/
│   ├── raw/                            # 12 modular educational SFT sources (180 new rows)
│   └── splits/                         # Stratified 80/10/10 splits + SHA-256 split_report.json
├── evals/                              # Saved baseline, perplexity & 14-check golden reports
├── notebooks/
│   └── futureforge_lora_free_gpu.ipynb # Colab / Kaggle T4 Unsloth notebook
├── scripts/
│   ├── validate_and_split.py           # Schema/secret/near-dup validation & stratified split
│   ├── eval_model.py                   # 14-check live OpenAI-compatible golden suite
│   ├── compare_mlx_models.py           # Held-out test.jsonl loss & perplexity runner
│   ├── submit_together_job.py          # Together AI managed LoRA launcher (--dry-run default)
│   ├── train_lora_unsloth.py           # Unsloth CUDA LoRA trainer
│   └── start_local_model.sh            # Local Apple Silicon mlx_lm.server launcher
└── adapters/                           # Gitignored local MLX LoRA weights
```

## Dataset & Stratified Splits

- **Sources**: `102` legacy seed rows in `futureforge-ai/src/main/resources/rag/futureforge_finetune_dataset.jsonl` + **`180` tagged educational rows** across `data/raw/*.jsonl` = **`282` unique SFT examples** (`0` exact duplicates, `0` near-duplicate pairs `>= 0.80` Jaccard, `0` secrets, `0` legacy `"Oracle Mentor"` self-IDs).
- **Stratified Split** (`seed=42`, `data/splits/`): `train=224` (`~80%`), `val=29` / `valid.jsonl=29` (`~10%`), `test=29` (`~10%`).
- `validate_and_split.py` loads tagged `data/raw/*.jsonl` **first** so repeated runs remain 100% deterministic and idempotent.

## Workflow

### 1. Validate & Build Deterministic Stratified Splits
```bash
python3 ml/finetune/scripts/validate_and_split.py --sync-canonical
```

### 2. Benchmark on Held-Out `test.jsonl`
```bash
ml/finetune/.venv-mlx/bin/python ml/finetune/scripts/compare_mlx_models.py \
  --include-base \
  --adapter ml/finetune/adapters/futureforge-mentor-mlx-best \
  --out ml/finetune/evals/eval_benchmark.json
```

### 3. Run Live 14-Check Golden Suite
```bash
EVAL_BASE_URL="http://127.0.0.1:8090/v1/chat/completions" \
EVAL_API_KEY="mlx-local" \
EVAL_MODEL="default_model" \
python3 ml/finetune/scripts/eval_model.py
```

### 4. Managed Cloud or GPU Training Alternatives
- **Together AI** (dry-run by default):
  ```bash
  python3 ml/finetune/scripts/submit_together_job.py --dry-run
  TOGETHER_API_KEY="your-key" python3 ml/finetune/scripts/submit_together_job.py --submit
  ```
- **GPU / Colab (Unsloth LoRA)**:
  ```bash
  python3 ml/finetune/scripts/train_lora_unsloth.py \
    --train ml/finetune/data/splits/train.jsonl \
    --val ml/finetune/data/splits/val.jsonl \
    --save-merged
  ```

### 5. Local Apple Silicon MLX LoRA Results (`evals/eval_benchmark.json`)

Strictly leak-free comparison on the **`18` test rows unseen by every adapter** (`--mask-prompt`, `Qwen2.5-3B-Instruct-4bit`, rank 8, `6.65M` params):

| Model | Unseen Test Loss | Unseen Perplexity | 14-Check Golden (No RAG) | Notes |
| :--- | :---: | :---: | :---: | :--- |
| Base (no adapter) | `4.078` | `59.035` | — | Pretrained baseline |
| **`v1` (`futureforge-mentor-mlx-best`, 55 iters)** | `2.990` | `19.894` | **`12 / 14`** | **Default**: passes politics refusal, direct anti-cheat, consent & pedagogy |
| `v2-105` (`futureforge-mentor-mlx-edu-v2-best`, 224 rows) | **`2.524`** | **`12.483`** | `9 / 14` | Best educational perplexity (`-37%` vs `v1`); weaker ungrounded refusals |
| `v2.1-balanced` (105 + 50 upsampled iters) | `2.742` | `15.517` | `11 / 14` | Restored politics/policy/consent; mild stage-2 factual overfitting |

```bash
# Start local MLX server (safety-first v1 default)
./ml/finetune/scripts/start_local_model.sh

# Or test the educational v2 adapter
ADAPTER_NAME=futureforge-mentor-mlx-edu-v2-best ./ml/finetune/scripts/start_local_model.sh
```

> **Important `mlx_lm.server` note:** Always set `GROQ_MODEL=default_model` so `mlx_lm.server` serves the loaded LoRA adapter rather than reloading raw base weights. Keep **RAG (`KnowledgeRetrievalService` + 25-chunk `futureforge_knowledge_base.json`)** enabled in production—weights teach style/persona/anti-cheat while RAG enforces factual policies (`95%` threshold, live per-student state, evolving curricula).

### 6. Point FutureForge Backend at Any OpenAI-Compatible Model
```properties
GROQ_API_URL=http://127.0.0.1:8090/v1/chat/completions
GROQ_MODEL=default_model
GROQ_API_KEY=mlx-local
```
