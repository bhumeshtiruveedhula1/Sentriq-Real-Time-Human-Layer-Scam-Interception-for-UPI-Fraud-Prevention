#!/usr/bin/env python3
"""
precompute_embeddings.py

Pre-computes sentence embeddings for all scam patterns in scam_patterns.json
using the sentence-transformers library (all-MiniLM-L6-v2).

Run this ONCE during build/release prep, then commit the updated
scam_patterns.json with real embeddings instead of empty arrays.

Requirements:
    pip install sentence-transformers

Usage:
    python scripts/precompute_embeddings.py \\
        --input app/src/main/assets/scam_patterns.json \\
        --output app/src/main/assets/scam_patterns.json

This script outputs the same JSON structure with 'embedding' arrays populated.
"""

import json
import argparse
import sys
from pathlib import Path


def precompute(input_path: str, output_path: str, model_name: str = "all-MiniLM-L6-v2"):
    try:
        from sentence_transformers import SentenceTransformer
    except ImportError:
        print("ERROR: sentence-transformers not installed.")
        print("Run: pip install sentence-transformers")
        sys.exit(1)

    print(f"Loading model: {model_name}")
    model = SentenceTransformer(model_name)

    with open(input_path, "r", encoding="utf-8") as f:
        patterns = json.load(f)

    texts = [p["text"] for p in patterns]

    print(f"Encoding {len(texts)} scam patterns...")
    embeddings = model.encode(
        texts,
        normalize_embeddings=True,    # L2 normalize (matches Android ONNX postprocessing)
        show_progress_bar=True
    )

    for i, pattern in enumerate(patterns):
        pattern["embedding"] = embeddings[i].tolist()

    with open(output_path, "w", encoding="utf-8") as f:
        json.dump(patterns, f, indent=2, ensure_ascii=False)

    print(f"✅ Wrote {len(patterns)} patterns with embeddings to: {output_path}")
    print(f"   Embedding dimension: {len(patterns[0]['embedding'])}")


def main():
    parser = argparse.ArgumentParser(description="Precompute scam pattern embeddings")
    parser.add_argument("--input", required=True, help="Input JSON path")
    parser.add_argument("--output", required=True, help="Output JSON path")
    parser.add_argument("--model", default="all-MiniLM-L6-v2", help="Sentence transformer model")
    args = parser.parse_args()

    precompute(args.input, args.output, args.model)


if __name__ == "__main__":
    main()
