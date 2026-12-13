"""Multilingual semantic embeddings via paraphrase-multilingual-MiniLM-L12-v2 (384-d Hindi+English)."""

from typing import Dict, List
import numpy as np


MODEL_NAME = "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2"


def compute_multilingual_embeddings(catalog_items: List[Dict]) -> Dict[str, List[float]]:
    if not catalog_items:
        return {}
    from sentence_transformers import SentenceTransformer

    model = SentenceTransformer(MODEL_NAME)
    texts = [
        f"{item.get('title', '')} | {item.get('author_or_host', '')} | {item.get('language', '')} | {item.get('subtitle', '')}"
        for item in catalog_items
    ]
    vectors = model.encode(texts, normalize_embeddings=True, convert_to_numpy=True)
    return {
        item["slug"]: [round(float(v), 6) for v in vec]
        for item, vec in zip(catalog_items, vectors)
    }


def compute_role_locked_similarities(
    catalog_items: List[Dict],
    embeddings: Dict[str, List[float]],
    top_k: int = 10,
) -> Dict[str, List[str]]:
    by_role: Dict[str, List[Dict]] = {}
    for item in catalog_items:
        if item["slug"] in embeddings:
            by_role.setdefault(item["role"], []).append(item)

    result: Dict[str, List[str]] = {}
    for role, group in by_role.items():
        if len(group) < 2:
            continue
        mat = np.array([embeddings[it["slug"]] for it in group], dtype=np.float32)
        sims = mat @ mat.T  # Already L2-normalized
        for i, item in enumerate(group):
            scores = [(float(sims[i, j]), group[j]["slug"]) for j in range(len(group)) if i != j]
            scores.sort(reverse=True, key=lambda x: x[0])
            result[item["slug"]] = [slug for _, slug in scores[:top_k]]
    return result
