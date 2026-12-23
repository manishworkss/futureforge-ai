#!/usr/bin/env python3
"""LoRA SFT training script for FutureForge AI Mentor using Unsloth / Hugging Face.

Intended to run on a GPU host (Google Colab T4/A100, RunPod, Lambda, or local CUDA).
Base model default: unsloth/Qwen2.5-7B-Instruct-bnb-4bit (fast, strong reasoning & JSON).
Alternative: unsloth/Meta-Llama-3.1-8B-Instruct-bnb-4bit.

Install on GPU machine:
  pip install "unsloth[colab-new]" trl datasets transformers accelerate bitsandbytes

Run:
  python ml/finetune/scripts/train_lora_unsloth.py --train ml/finetune/data/splits/train.jsonl --val ml/finetune/data/splits/val.jsonl
"""

from __future__ import annotations

import argparse
from pathlib import Path


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Fine-tune FutureForge AI Mentor with LoRA")
    parser.add_argument("--base-model", default="unsloth/Qwen2.5-7B-Instruct-bnb-4bit")
    parser.add_argument("--train", required=True, help="Path to train.jsonl")
    parser.add_argument("--val", required=True, help="Path to val.jsonl")
    parser.add_argument("--output-dir", default="outputs/futureforge-mentor-lora")
    parser.add_argument("--epochs", type=int, default=3)
    parser.add_argument("--lr", type=float, default=2e-4)
    parser.add_argument("--max-seq-length", type=int, default=2048)
    parser.add_argument("--batch-size", type=int, default=2)
    parser.add_argument("--grad-accum", type=int, default=4)
    parser.add_argument("--lora-r", type=int, default=16)
    parser.add_argument("--save-merged", action="store_true", help="Export merged 16-bit weights for vLLM/hosting")
    return parser.parse_args()


def main() -> None:
    args = parse_args()

    # GPU-only CUDA packages (installed on Colab/Kaggle/Linux GPU hosts, not macOS CPU).
    from datasets import load_dataset
    from trl import SFTTrainer  # type: ignore[import-not-found]  # pyright: ignore[reportMissingImports]
    from transformers import TrainingArguments  # type: ignore[import-not-found]  # pyright: ignore[reportMissingImports]
    from unsloth import FastLanguageModel  # type: ignore[import-not-found]  # pyright: ignore[reportMissingImports]

    model, tokenizer = FastLanguageModel.from_pretrained(
        model_name=args.base_model,
        max_seq_length=args.max_seq_length,
        dtype=None,
        load_in_4bit=True,
    )

    model = FastLanguageModel.get_peft_model(
        model,
        r=args.lora_r,
        target_modules=["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"],
        lora_alpha=args.lora_r,
        lora_dropout=0.05,
        bias="none",
        use_gradient_checkpointing="unsloth",
        random_state=42,
    )

    train_ds = load_dataset("json", data_files=args.train, split="train")
    val_ds = load_dataset("json", data_files=args.val, split="train")

    def format_chat(batch):
        texts = [
            tokenizer.apply_chat_template(msgs, tokenize=False, add_generation_prompt=False)
            for msgs in batch["messages"]
        ]
        return {"text": texts}

    train_ds = train_ds.map(format_chat, batched=True)
    val_ds = val_ds.map(format_chat, batched=True)

    output_dir = Path(args.output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)

    trainer = SFTTrainer(
        model=model,
        tokenizer=tokenizer,
        train_dataset=train_ds,
        eval_dataset=val_ds,
        dataset_text_field="text",
        max_seq_length=args.max_seq_length,
        packing=False,
        args=TrainingArguments(
            output_dir=str(output_dir),
            per_device_train_batch_size=args.batch_size,
            gradient_accumulation_steps=args.grad_accum,
            warmup_steps=3,
            num_train_epochs=args.epochs,
            learning_rate=args.lr,
            logging_steps=5,
            eval_strategy="epoch",
            save_strategy="epoch",
            load_best_model_at_end=True,
            optim="adamw_8bit",
            weight_decay=0.01,
            lr_scheduler_type="cosine",
            seed=42,
            report_to="none",
        ),
    )

    trainer.train()

    adapter_dir = output_dir / "adapter"
    model.save_pretrained(str(adapter_dir))
    tokenizer.save_pretrained(str(adapter_dir))
    print(f"Saved LoRA adapter to {adapter_dir}")

    if args.save_merged:
        merged_dir = output_dir / "merged-16bit"
        model.save_pretrained_merged(str(merged_dir), tokenizer, save_method="merged_16bit")
        print(f"Saved merged 16-bit model to {merged_dir}")


if __name__ == "__main__":
    main()
