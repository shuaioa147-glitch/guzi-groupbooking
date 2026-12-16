# Guzi AI Agent · 谷子拼团智能体与 RAG 助手（Python + FastAPI）

> 基于 **Python 3.13 + FastAPI + Hybrid RAG（BM25 + 向量 RRF 融合重排）+ ReAct Tool Calling + SSE 流式输出** 构建的异构 AI 智能体服务，实时对接 Java Spring Boot 3 交易与履约后端。

---

## 核心技术亮点

1. **企业级 Hybrid RAG 混合检索（零黑盒）**
   - `app/rag/chunker.py`：Markdown 标题感知切分器（保留章节 Metadata + 重叠窗口 overlap）。
   - `app/rag/hybrid_retriever.py`：实现 **BM25 稀疏关键词检索 + 余弦相似度向量检索 + RRF（Reciprocal Rank Fusion）倒数排名融合重排**，兼顾专有名词（如 `bind_ratio`、`fund_status`）与口语化语义召回。
2. **ReAct 多轮 Tool Calling + 异构双服务联调**
   - `app/tools/tool_registry.py`：注册 6 个标准 OpenAI Function Calling 工具，通过异步 `httpx` 真实调用 Java 后端接口（查询排表/候补队列、查个人云储物柜与运费试算、团长防亏本调价规划、一键建草稿池、拉取经营看板）。
   - **工具级 RBAC 权限防护**：拦截买家越权调用团长敏感写操作/经营看板工具，防止提示词注入越权。
3. **双运行模式 + SSE 实时流式前端**
   - 配置 `.env` 中的 `LLM_API_KEY`（兼容 DeepSeek / 通义千问 / OpenAI）即启用真实大模型 ReAct 推理；
   - 未配置 Key 时自动启用 `local_fallback` 演示模式，依然真实执行 Hybrid RAG 检索与 Java 接口调用，零成本开箱验收。
   - 内置 `static/index.html` 流式对话台，支持实时展开查看 **RAG 引用切片** 与 **Tool Calling 调用轨迹**。

---

## 快速启动

```bash
cd guzi-ai-agent

# 1. 创建虚拟环境并安装依赖
python -m venv .venv
.venv\Scripts\pip install -r requirements.txt

# 2. (可选) 复制环境变量并填入 DeepSeek / 通义千问 API Key
copy .env.example .env

# 3. 启动 FastAPI 服务（端口 8000）
.venv\Scripts\uvicorn app.main:app --reload --port 8000
```

启动后访问：
- **AI 智能体流式演示台**：`http://localhost:8000`
- **FastAPI 自动接口文档**：`http://localhost:8000/docs`

### 运行自动化测试
```bash
.venv\Scripts\pytest -v
```
