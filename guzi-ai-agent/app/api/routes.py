from typing import Any, Dict, List
from fastapi import APIRouter, Request
from fastapi.responses import StreamingResponse

from app.agent.memory import session_memory
from app.schemas.chat import ChatRequest, ChatResponse, RagChunkVO, RagSearchRequest
from app.tools.tool_registry import TOOL_SCHEMAS

router = APIRouter(prefix="/api", tags=["Guzi AI Agent"])


@router.get("/health", summary="服务健康检查与当前运行模式")
async def health(request: Request) -> Dict[str, Any]:
    orchestrator = request.app.state.orchestrator
    retriever = request.app.state.retriever
    return {
        "status": "RUNNING",
        "service": "guzi-ai-agent",
        "mode": orchestrator.mode,
        "indexed_chunks": len(retriever.chunks),
        "registered_tools": len(TOOL_SCHEMAS),
    }


@router.get("/tools", summary="查看已注册的 Agent Function Calling 工具列表")
async def list_tools() -> Dict[str, Any]:
    return {
        "count": len(TOOL_SCHEMAS),
        "tools": [
            {
                "name": t["function"]["name"],
                "description": t["function"]["description"],
                "parameters": t["function"]["parameters"],
            }
            for t in TOOL_SCHEMAS
        ],
    }


@router.post("/rag/search", response_model=List[RagChunkVO], summary="独立测试 BM25+向量 RRF 混合检索")
async def rag_search(body: RagSearchRequest, request: Request) -> List[RagChunkVO]:
    retriever = request.app.state.retriever
    return retriever.search(body.query, top_k=body.top_k)


@router.post("/rag/reload", summary="热重载本地 Markdown 知识库索引")
async def rag_reload(request: Request) -> Dict[str, Any]:
    retriever = request.app.state.retriever
    count = retriever.reload()
    return {"status": "reloaded", "indexed_chunks": count}


@router.post("/chat", response_model=ChatResponse, summary="多轮 Agent 对话（非流式完整 JSON）")
async def chat(body: ChatRequest, request: Request) -> ChatResponse:
    orchestrator = request.app.state.orchestrator
    return await orchestrator.run(body)


@router.post("/chat/stream", summary="多轮 Agent 对话（SSE 实时流式推送：RAG来源 + Tool轨迹 + 打字机吐字）")
async def chat_stream(body: ChatRequest, request: Request) -> StreamingResponse:
    orchestrator = request.app.state.orchestrator
    return StreamingResponse(
        orchestrator.stream(body),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "Connection": "keep-alive",
            "X-Accel-Buffering": "no",
        },
    )


@router.delete("/session/{session_id}", summary="清空指定会话的多轮短期记忆")
async def clear_session(session_id: str) -> Dict[str, str]:
    session_memory.clear(session_id)
    return {"status": "cleared", "session_id": session_id}
