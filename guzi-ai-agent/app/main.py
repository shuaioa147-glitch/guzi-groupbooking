from contextlib import asynccontextmanager
from pathlib import Path
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles

from app.agent.orchestrator import GuziAgentOrchestrator
from app.api.routes import router as api_router
from app.config import settings
from app.rag.hybrid_retriever import HybridRetriever

STATIC_DIR = Path(__file__).resolve().parent.parent / "static"


@asynccontextmanager
async def lifespan(app: FastAPI):
    """FastAPI 现代生命周期钩子：启动时自动扫描知识库并构建 BM25 + 向量混合索引"""
    retriever = HybridRetriever(settings.knowledge_base_dir)
    orchestrator = GuziAgentOrchestrator(retriever)
    app.state.retriever = retriever
    app.state.orchestrator = orchestrator
    yield


app = FastAPI(
    title="谷子拼团 AI 智能体助手 (Guzi AI Agent)",
    version="1.0.0",
    description="基于 FastAPI + Hybrid RAG (BM25+向量 RRF) + ReAct Tool Calling + SSE 流式输出的异构 AI Agent 服务，实时对接 Java Spring Boot 3 后端。",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(api_router)

if STATIC_DIR.exists():
    app.mount("/static", StaticFiles(directory=str(STATIC_DIR)), name="static")


@app.get("/", include_in_schema=False)
async def index():
    """默认首页直接打开高颜值 AI Agent 流式对话演示台"""
    return FileResponse(str(STATIC_DIR / "index.html"))
