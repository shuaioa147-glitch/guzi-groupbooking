import hashlib
import math
import re
from typing import List
from openai import OpenAI

from app.config import settings


def tokenize_zh_en(text: str) -> List[str]:
    """
    轻量中英文混合分词器（零 C++ 依赖）：
    - 英文/数字按词提取（如 bind_ratio、fund_status、8.00）
    - 中文提取单字 + 相邻双字词组（Bigram），极大提升中文语义与专有名词召回率
    """
    text_lower = text.lower()
    en_tokens = re.findall(r"[a-z0-9_]+(?:\.[0-9]+)?", text_lower)
    zh_runs = re.findall(r"[\u4e00-\u9fff]+", text_lower)
    zh_tokens: List[str] = []
    for run in zh_runs:
        for ch in run:
            zh_tokens.append(ch)
        for i in range(len(run) - 1):
            zh_tokens.append(run[i : i + 2])
    return en_tokens + zh_tokens


class EmbeddingAdapter:
    """
    向量编码适配器：
    - 若配置了远程 Embedding API（OpenAI/通义千问兼容），直接调用云端语义向量；
    - 未配置时自动降级为 256 维确定性特征哈希向量（L2 归一化），零额外费用即可跑通完整向量检索！
    """

    def __init__(self, dim: int = 256) -> None:
        self.dim = dim
        self._remote_client = None
        if settings.embedding_api_key and settings.embedding_base_url:
            self._remote_client = OpenAI(
                api_key=settings.embedding_api_key,
                base_url=settings.embedding_base_url,
            )

    def embed(self, text: str) -> List[float]:
        if self._remote_client is not None:
            try:
                resp = self._remote_client.embeddings.create(
                    model=settings.embedding_model,
                    input=text,
                )
                return resp.data[0].embedding
            except Exception:
                pass
        return self._local_hash_embedding(text)

    def _local_hash_embedding(self, text: str) -> List[float]:
        vec = [0.0] * self.dim
        tokens = tokenize_zh_en(text)
        if not tokens:
            return vec
        for tok in tokens:
            digest = hashlib.md5(tok.encode("utf-8")).digest()
            bucket = int.from_bytes(digest[:2], "big") % self.dim
            sign = 1.0 if (digest[2] & 1) == 0 else -1.0
            # 双字词与英文专有名词赋予更高权重
            weight = 2.0 if len(tok) >= 2 else 1.0
            vec[bucket] += sign * weight
        norm = math.sqrt(sum(v * v for v in vec)) or 1.0
        return [v / norm for v in vec]


def cosine_similarity(vec_a: List[float], vec_b: List[float]) -> float:
    """余弦相似度计算"""
    if not vec_a or not vec_b or len(vec_a) != len(vec_b):
        return 0.0
    dot = sum(a * b for a, b in zip(vec_a, vec_b))
    norm_a = math.sqrt(sum(a * a for a in vec_a))
    norm_b = math.sqrt(sum(b * b for b in vec_b))
    if norm_a == 0.0 or norm_b == 0.0:
        return 0.0
    return dot / (norm_a * norm_b)
