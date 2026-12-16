import math
from collections import Counter
from typing import Dict, List, Tuple

from app.rag.chunker import KnowledgeChunk, load_knowledge_base
from app.rag.embedder import EmbeddingAdapter, cosine_similarity, tokenize_zh_en
from app.schemas.chat import RagChunkVO


class HybridRetriever:
    """
    企业级混合检索引擎（BM25 稀疏关键词检索 + Dense 向量余弦检索 + RRF 倒数排名融合重排）

    面试核心亮点：
    1. 为什么不用纯向量检索？纯向量对专有名词（如 bind_ratio、fund_status、8.00元）容易召回不准；
    2. 为什么不用纯关键词？纯关键词无法应对口语化问法（如“搬家了地址咋办”对应“收货地址什么时候填”）；
    3. RRF（Reciprocal Rank Fusion）公式：score = 1/(k + rank_bm25) + 1/(k + rank_vec)，
       天然屏蔽两路打分尺度不一致问题，把精准命中且语义相关的切片排到最前！
    """

    def __init__(self, kb_dir: str) -> None:
        self.kb_dir = kb_dir
        self.embedder = EmbeddingAdapter()
        self.chunks: List[KnowledgeChunk] = []
        self.chunk_vectors: List[List[float]] = []
        self.chunk_tokens: List[List[str]] = []
        self.doc_freq: Dict[str, int] = {}
        self.avg_doc_len: float = 1.0
        self.reload()

    def reload(self) -> int:
        """重新加载知识库并构建 BM25 倒排统计与向量索引"""
        self.chunks = load_knowledge_base(self.kb_dir)
        self.chunk_vectors = []
        self.chunk_tokens = []
        self.doc_freq = {}

        total_len = 0
        for chunk in self.chunks:
            full_text = f"{chunk.section}\n{chunk.content}"
            tokens = tokenize_zh_en(full_text)
            self.chunk_tokens.append(tokens)
            total_len += len(tokens)
            for unique_tok in set(tokens):
                self.doc_freq[unique_tok] = self.doc_freq.get(unique_tok, 0) + 1
            self.chunk_vectors.append(self.embedder.embed(full_text))

        self.avg_doc_len = (total_len / len(self.chunks)) if self.chunks else 1.0
        return len(self.chunks)

    def search(self, query: str, top_k: int = 3) -> List[RagChunkVO]:
        if not self.chunks:
            return []

        # 路 1：BM25 词频逆文档频率打分
        bm25_scores = self._bm25_rank(query)
        bm25_order = [idx for idx, _ in sorted(bm25_scores, key=lambda x: x[1], reverse=True)]

        # 路 2：向量余弦相似度打分
        q_vec = self.embedder.embed(query)
        vec_scores = [
            (idx, cosine_similarity(q_vec, c_vec))
            for idx, c_vec in enumerate(self.chunk_vectors)
        ]
        vec_order = [idx for idx, _ in sorted(vec_scores, key=lambda x: x[1], reverse=True)]

        # RRF 融合重排（常数 k=60 为业界经典默认值）
        rrf_k = 60.0
        rrf_map: Dict[int, float] = {}
        for rank, idx in enumerate(bm25_order, start=1):
            rrf_map[idx] = rrf_map.get(idx, 0.0) + 1.0 / (rrf_k + rank)
        for rank, idx in enumerate(vec_order, start=1):
            rrf_map[idx] = rrf_map.get(idx, 0.0) + 1.0 / (rrf_k + rank)

        bm25_dict = dict(bm25_scores)
        vec_dict = dict(vec_scores)
        ranked = sorted(rrf_map.items(), key=lambda x: x[1], reverse=True)[:top_k]

        results: List[RagChunkVO] = []
        for idx, fused_score in ranked:
            # 过滤完全无关联的噪声切片
            if bm25_dict.get(idx, 0.0) <= 0.0 and vec_dict.get(idx, 0.0) < 0.08:
                continue
            chunk = self.chunks[idx]
            results.append(RagChunkVO(
                doc_name=chunk.doc_name,
                section=chunk.section,
                content=chunk.content,
                score=round(fused_score * 100, 2),
            ))
        return results

    def _bm25_rank(self, query: str, k1: float = 1.5, b: float = 0.75) -> List[Tuple[int, float]]:
        q_tokens = tokenize_zh_en(query)
        n_docs = len(self.chunks)
        scores: List[Tuple[int, float]] = []

        for idx, doc_tokens in enumerate(self.chunk_tokens):
            tf_counter = Counter(doc_tokens)
            doc_len = len(doc_tokens) or 1
            score = 0.0
            for tok in q_tokens:
                tf = tf_counter.get(tok, 0)
                if tf == 0:
                    continue
                df = self.doc_freq.get(tok, 0)
                idf = math.log(1.0 + (n_docs - df + 0.5) / (df + 0.5))
                denom = tf + k1 * (1.0 - b + b * (doc_len / self.avg_doc_len))
                score += idf * (tf * (k1 + 1.0)) / denom
            scores.append((idx, score))
        return scores
