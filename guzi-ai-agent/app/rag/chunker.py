from dataclasses import dataclass
from pathlib import Path
from typing import List


@dataclass
class KnowledgeChunk:
    """带结构化元数据（来源文档 + 章节标题）的 RAG 知识切片"""
    chunk_id: str
    doc_name: str
    section: str
    content: str


def split_markdown_by_heading(file_path: Path, max_chars: int = 420, overlap: int = 60) -> List[KnowledgeChunk]:
    """
    Markdown 标题感知切分器（企业级 RAG 最佳实践）：
    1. 优先按二级标题(##)切分，保持业务规则语义完整，避免把规则从中间生硬截断；
    2. 超长段落按 max_chars 做带重叠窗口(overlap)的滑动切分，防止上下文丢失。
    """
    text = file_path.read_text(encoding="utf-8")
    doc_name = file_path.name
    lines = text.splitlines()

    current_section = file_path.stem
    buffer: List[str] = []
    sections: List[tuple[str, str]] = []

    for line in lines:
        stripped = line.strip()
        if stripped.startswith("## "):
            if buffer:
                sections.append((current_section, "\n".join(buffer).strip()))
                buffer = []
            current_section = stripped.lstrip("#").strip()
        elif stripped.startswith("# ") and not buffer:
            current_section = stripped.lstrip("#").strip()
        else:
            buffer.append(line)

    if buffer:
        sections.append((current_section, "\n".join(buffer).strip()))

    chunks: List[KnowledgeChunk] = []
    idx = 0
    for section_title, body in sections:
        if not body:
            continue
        if len(body) <= max_chars:
            idx += 1
            chunks.append(KnowledgeChunk(
                chunk_id=f"{file_path.stem}#{idx}",
                doc_name=doc_name,
                section=section_title,
                content=body,
            ))
        else:
            start = 0
            while start < len(body):
                end = min(len(body), start + max_chars)
                sub = body[start:end].strip()
                if sub:
                    idx += 1
                    chunks.append(KnowledgeChunk(
                        chunk_id=f"{file_path.stem}#{idx}",
                        doc_name=doc_name,
                        section=section_title,
                        content=sub,
                    ))
                if end == len(body):
                    break
                start = max(0, end - overlap)
    return chunks


def load_knowledge_base(kb_dir: str) -> List[KnowledgeChunk]:
    """扫描知识库目录下全部 Markdown 文件并切片"""
    base = Path(kb_dir)
    if not base.exists():
        return []
    all_chunks: List[KnowledgeChunk] = []
    for md_file in sorted(base.glob("*.md")):
        all_chunks.extend(split_markdown_by_heading(md_file))
    return all_chunks
