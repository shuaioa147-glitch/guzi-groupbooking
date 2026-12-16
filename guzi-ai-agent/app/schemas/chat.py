from typing import Any, List, Optional
from pydantic import BaseModel, Field


class ChatRequest(BaseModel):
    """对话请求入参"""
    session_id: str = Field(default="default-session", description="多轮会话唯一标识")
    role: str = Field(default="buyer", description="当前对话身份：buyer(买家) / leader(团长)")
    message: str = Field(..., min_length=1, description="用户输入的自然语言问题或指令")
    auth_token: Optional[str] = Field(
        default=None,
        description="可选：Java 后端登录后的 Authorization Token（不传时 Agent 会自动用测试账号登录获取）",
    )


class RagChunkVO(BaseModel):
    """RAG 命中的知识切片"""
    doc_name: str
    section: str
    content: str
    score: float


class ToolCallTrace(BaseModel):
    """Agent 工具调用轨迹（透明展示思考与执行过程）"""
    tool_name: str
    arguments: dict[str, Any]
    result_preview: str
    success: bool = True


class ChatResponse(BaseModel):
    """非流式完整对话响应"""
    session_id: str
    mode: str = Field(description="执行模式：live_llm(真实大模型) / local_fallback(本地智能演示模式)")
    answer: str
    rag_sources: List[RagChunkVO] = Field(default_factory=list)
    tool_traces: List[ToolCallTrace] = Field(default_factory=list)


class RagSearchRequest(BaseModel):
    """独立 RAG 混合检索调试入参"""
    query: str = Field(..., min_length=1, description="检索问题")
    top_k: int = Field(default=3, ge=1, le=10, description="返回前 K 条最相关切片")
