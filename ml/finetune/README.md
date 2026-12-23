# FutureForge AI Mentor — Weight Fine-Tuning Pipeline

This folder contains everything needed to train a **real weight-updated FutureForge AI Mentor** (LoRA / SFT) using the curated dataset in `futureforge-ai/src/main/resources/rag/futureforge_finetune_dataset.jsonl`, evaluate it against golden checks, and swap `futureforge-ai` onto it with zero Java code changes.

## Recommended Base Model & Hosting Options

| Option | Base Model | When to Pick |
| :--- | :--- | :--- |
| **Together AI** (recommended fastest managed) | `meta-llama/Meta-Llama-3.1-8B-Instruct-Reference` | One-command managed LoRA + OpenAI-compatible serverless/dedicated endpoint |
| **Fireworks AI** | `llama-v3p1-8b-instruct` or `qwen2p5-7b-instruct` | Low-latency LoRA adapter serving |
| **Google Vertex AI** | Open-weight Llama/Gemma/Qwen SFT | Enterprise GCP IAM & VPC governance |
| **Colab / Local GPU (Unsloth)** | `unsloth/Qwen2.5-7B-Instruct-bnb-4bit` | Free/low-cost T4/A100 training & full weight ownership |

## Workflow

### 1. Validate & Build Deterministic Train/Val Splits
```bash
python3 ml/finetune/validate_and_split.py
```
Outputs `ml/finetune/data/train.jsonl` (85%) and `ml/finetune/data/val.jsonl` (15%) after checking valid JSON, role order (`system -> user -> assistant`), duplicate prompts, and leaked secrets.

### 2. Run Fine-Tuning
- **Managed (Together AI)** — dry-run first, then pass `--submit`:
  ```bash
  python3 ml/finetune/submit_together_job.py --dry-run
  TOGETHER_API_KEY="your-key" python3 ml/finetune/submit_together_job.py --submit
  ```
- **GPU / Colab (Unsloth LoRA)**:
  ```bash
  python3 ml/finetune/train_lora_unsloth.py \
    --train ml/finetune/data/train.jsonl \
    --val ml/finetune/data/val.jsonl \
    --save-merged
  ```

### 3. Evaluate Against Golden Checks
```bash
EVAL_BASE_URL="https://api.together.xyz/v1/chat/completions" \
EVAL_API_KEY="your-key" \
EVAL_MODEL="your-org/futureforge-mentor-v1" \
python3 ml/finetune/eval_model.py
```

### 4. Point FutureForge Backend at Your Fine-Tuned Model (Zero Code Changes)
Update only your environment variables (never commit `.env`):
```properties
GROQ_API_URL=https://api.together.xyz/v1/chat/completions
GROQ_MODEL=your-org/futureforge-mentor-v1
GROQ_API_KEY=your-provider-key
```

### 5. Local Apple Silicon (M4 / M-Series) MLX LoRA Workflow (100% Free)
Already trained on Apple M4 (`mlx-community/Qwen2.5-3B-Instruct-4bit` + `adapters/futureforge-mentor-mlx-best`, `55` iters, `lr=5e-5`, best val loss `2.313`):
```bash
chmod +x ml/finetune/start_local_model.sh
./ml/finetune/start_local_model.sh
```
> **Important `mlx_lm.server` note:** Always pass `"model": "default_model"` (not the Hugging Face repo name) so `mlx_lm.server` serves your loaded LoRA adapter instead of reloading raw base weights.

To switch `futureforge-ai/.env` onto the local MLX server:
```properties
GROQ_API_URL=http://127.0.0.1:8090/v1/chat/completions
GROQ_MODEL=default_model
GROQ_API_KEY=mlx-local
```
Note: Keep **RAG (`KnowledgeRetrievalService` + `futureforge_knowledge_base.json`)** enabled even after fine-tuning—weights teach persona, refusal style, and anti-cheat behavior, while RAG grounds exact policy facts (`95%` threshold, live per-student state, evolving curricula).
