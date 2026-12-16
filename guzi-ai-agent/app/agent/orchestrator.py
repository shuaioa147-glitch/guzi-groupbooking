import asyncio
import json
import re
from typing import Any, AsyncGenerator, Dict, List, Optional, Tuple
from openai import AsyncOpenAI

from app.agent.memory import session_memory
from app.config import settings
from app.rag.hybrid_retriever import HybridRetriever
from app.schemas.chat import ChatRequest, ChatResponse, RagChunkVO, ToolCallTrace
from app.tools.tool_registry import TOOL_SCHEMAS, execute_tool


SYSTEM_PROMPT_TEMPLATE = """你是《谷子拼团排表与合箱履约系统》的专属 AI 智能体助手（Guzi AI Agent）。
当前对话用户身份：{role_desc}。

工作原则：
1. 涉及拼团规则、热捆冷、双轨状态机、合箱红线、阶梯运费、跑单递补时，严格依据下方【RAG 知识库检索结果】回答，禁止编造规则。
2. 当用户需要查询实时拼团池、角色排表队列、个人云储物柜、团长工作台数据、或需要精准计算整盒调价方案/一键建团草稿时，主动调用对应工具（Tool Calling）获取真实数据，不要凭空猜测数字。
3. 严格遵守身份权限：普通买家(buyer)只能查公开团/排表/自己的云储物柜；团长(leader)可执行调价规划、一键建草稿池与查看经营看板。
4. 回答结构清晰、重点加粗、专业且友好。

【RAG 知识库检索结果】
{rag_context}
"""


class GuziAgentOrchestrator:
    """
    核心 Agent 编排引擎（RAG 混合检索 + 多轮 ReAct Tool Calling + SSE 流式输出）

    双运行模式设计：
    1. live_llm 模式：当 .env 配置了 LLM_API_KEY（支持 DeepSeek / 通义千问 / OpenAI 等兼容协议），
       执行完整多轮 ReAct Function Calling 循环并流式吐字；
    2. local_fallback 模式：未配置 API Key 时自动降级，依然真实执行 Hybrid RAG 检索与 Java 后端 Tool Calling，
       零成本即可在本地完整演示与答辩！
    """

    def __init__(self, retriever: HybridRetriever) -> None:
        self.retriever = retriever
        self._openai_client: Optional[AsyncOpenAI] = None
        if settings.has_live_llm:
            self._openai_client = AsyncOpenAI(
                api_key=settings.llm_api_key,
                base_url=settings.llm_base_url,
            )

    @property
    def mode(self) -> str:
        return "live_llm" if self._openai_client is not None else "local_fallback"

    async def run(self, req: ChatRequest) -> ChatResponse:
        """非流式完整执行入口"""
        rag_chunks = self.retriever.search(req.message, top_k=3)

        if self._openai_client is not None:
            answer, traces = await self._run_live_llm_react(req, rag_chunks)
        else:
            answer, traces = await self._run_local_fallback_agent(req, rag_chunks)

        session_memory.append(req.session_id, "user", req.message)
        session_memory.append(req.session_id, "assistant", answer)

        return ChatResponse(
            session_id=req.session_id,
            mode=self.mode,
            answer=answer,
            rag_sources=rag_chunks,
            tool_traces=traces,
        )

    async def stream(self, req: ChatRequest) -> AsyncGenerator[str, None]:
        """
        SSE（Server-Sent Events）流式输出入口：
        事件协议：
        - event: meta   -> 推送执行模式 + RAG 命中的知识来源
        - event: tool   -> 实时推送每一步 Tool Calling 参数与执行结果轨迹
        - event: token  -> 逐字流式吐出最终回答文本
        - event: done   -> 结束标记
        """
        rag_chunks = self.retriever.search(req.message, top_k=3)
        yield self._sse("meta", {
            "mode": self.mode,
            "session_id": req.session_id,
            "rag_sources": [c.model_dump() for c in rag_chunks],
        })

        if self._openai_client is not None:
            answer, traces = await self._run_live_llm_react(req, rag_chunks)
        else:
            answer, traces = await self._run_local_fallback_agent(req, rag_chunks)

        for trace in traces:
            yield self._sse("tool", trace.model_dump())

        # 按小块流式吐字，呈现丝滑打字机效果
        step = 6
        for i in range(0, len(answer), step):
            chunk_text = answer[i : i + step]
            yield self._sse("token", {"content": chunk_text})
            await asyncio.sleep(0.015)

        session_memory.append(req.session_id, "user", req.message)
        session_memory.append(req.session_id, "assistant", answer)
        yield self._sse("done", {"status": "completed"})

    async def _run_live_llm_react(
        self, req: ChatRequest, rag_chunks: List[RagChunkVO]
    ) -> Tuple[str, List[ToolCallTrace]]:
        """真实大模型 ReAct 多轮工具调用循环（最多 4 轮防死循环）"""
        assert self._openai_client is not None
        rag_text = self._format_rag_context(rag_chunks)
        role_desc = "团长管理员 (leader)" if req.role == "leader" else "C 端买家 (buyer)"

        messages: List[Dict[str, Any]] = [
            {"role": "system", "content": SYSTEM_PROMPT_TEMPLATE.format(role_desc=role_desc, rag_context=rag_text)},
            *session_memory.get_history(req.session_id),
            {"role": "user", "content": req.message},
        ]
        traces: List[ToolCallTrace] = []

        for _ in range(4):
            resp = await self._openai_client.chat.completions.create(
                model=settings.llm_model,
                messages=messages,
                tools=TOOL_SCHEMAS,
                tool_choice="auto",
                temperature=0.3,
            )
            msg = resp.choices[0].message
            if not msg.tool_calls:
                return msg.content or "（模型未返回内容）", traces

            # 将模型发起的工具调用记入消息历史
            messages.append({
                "role": "assistant",
                "content": msg.content or "",
                "tool_calls": [
                    {
                        "id": tc.id,
                        "type": "function",
                        "function": {"name": tc.function.name, "arguments": tc.function.arguments},
                    }
                    for tc in msg.tool_calls
                ],
            })

            # 逐个执行工具并把真实 Java 后端返回结果喂回给大模型
            for tc in msg.tool_calls:
                tool_name = tc.function.name
                try:
                    args = json.loads(tc.function.arguments or "{}")
                except json.JSONDecodeError:
                    args = {}
                tool_result = await execute_tool(tool_name, args, role=req.role, auth_token=req.auth_token)
                result_str = json.dumps(tool_result, ensure_ascii=False)
                traces.append(ToolCallTrace(
                    tool_name=tool_name,
                    arguments=args,
                    result_preview=result_str[:320],
                    success=tool_result.get("code", 200) in (200, None),
                ))
                messages.append({
                    "role": "tool",
                    "tool_call_id": tc.id,
                    "content": result_str,
                })

        return "已完成多轮工具调用，但未能收敛到最终回复，请尝试简化问题。", traces

    async def _run_local_fallback_agent(
        self, req: ChatRequest, rag_chunks: List[RagChunkVO]
    ) -> Tuple[str, List[ToolCallTrace]]:
        """
        本地零成本智能编排降级模式（未配置 LLM_API_KEY 时启用）：
        依然真实执行意图路由 -> 调用 Java 后端 Tool -> 结合 Hybrid RAG 切片输出结构化专业回答！
        """
        text = req.message
        traces: List[ToolCallTrace] = []
        sections: List[str] = []

        # 场景 1：团长整盒防亏本调价规划（甚至支持直接一键建草稿池！）
        if any(k in text for k in ["调价", "定价", "成本", "算账", "建团", "草稿"]):
            cost_match = re.search(r"(?:成本|总价|进货)[^\d]{0,4}(\d+(?:\.\d+)?)", text)
            box_match = re.search(r"(\d+)\s*盒", text)
            box_cost = float(cost_match.group(1)) if cost_match else 300.0
            box_count = int(box_match.group(1)) if box_match else 2

            plan_args = {
                "box_cost": box_cost,
                "box_count": box_count,
                "hot_roles": ["五条悟"],
                "normal_roles": ["伏黑惠"],
                "cold_roles": ["冷门配角"],
            }
            plan = await execute_tool("calculate_no_loss_pricing_plan", plan_args, role=req.role, auth_token=req.auth_token)
            traces.append(ToolCallTrace(
                tool_name="calculate_no_loss_pricing_plan",
                arguments=plan_args,
                result_preview=json.dumps(plan, ensure_ascii=False)[:320],
                success=True,
            ))

            lines = [
                f"### 🧮 智能防亏本调价规划（进货成本 ¥{plan['boxCost']} / {plan['boxCount']} 盒）",
                f"- **满团预计总售价**：`¥{plan['expectedTotalRevenue']}`（预计盈余 `+¥{plan['expectedProfit']}`，✅ 通过整盒防亏本校验）",
                f"- **推荐热捆冷配比**：`bind_ratio = {plan['recommendedBindRatio']}`（满足冷角坑位 ≥ 热角坑位）",
                "- **各角色建议定价**：",
            ]
            for s in plan["skus"]:
                lines.append(f"  - `{s['roleName']}`（{s['heatTag']}）：**¥{s['price']}** × {s['totalSlots']} 坑")

            # 若用户明确说“建团/建草稿”，顺手真实调用 Java 后端创建草稿池！
            if any(k in text for k in ["建团", "草稿", "创建"]):
                create_args = {
                    "category_id": 1,
                    "title": f"AI规划-{box_count}盒整盒拼团（成本{box_cost}元）",
                    "box_cost": plan["boxCost"],
                    "box_count": plan["boxCount"],
                    "bind_ratio": plan["recommendedBindRatio"],
                    "skus": plan["skus"],
                }
                create_res = await execute_tool("create_pool_draft_in_java", create_args, role=req.role, auth_token=req.auth_token)
                traces.append(ToolCallTrace(
                    tool_name="create_pool_draft_in_java",
                    arguments=create_args,
                    result_preview=json.dumps(create_res, ensure_ascii=False)[:320],
                    success=create_res.get("code") == 200,
                ))
                if create_res.get("code") == 200:
                    lines.append(f"\n✅ **已自动调用 Java 后端一键创建草稿池**，新商品池 ID：`{create_res.get('data')}`！")
                else:
                    lines.append(f"\n⚠️ 调用 Java 后端建团返回：{create_res.get('msg')}")

            sections.append("\n".join(lines))

        # 场景 2：查询个人云储物柜与合箱运费试算
        if any(k in text for k in ["储物柜", "虚拟仓", "合箱", "到货", "能发"]):
            wh = await execute_tool("check_my_warehouse_and_shipping", {}, role=req.role, auth_token=req.auth_token)
            traces.append(ToolCallTrace(
                tool_name="check_my_warehouse_and_shipping",
                arguments={},
                result_preview=json.dumps(wh, ensure_ascii=False)[:320],
                success=wh.get("code") == 200,
            ))
            if wh.get("code") == 200:
                sections.append(
                    f"### 📦 你的个人云储物柜实时状态（来自 Java 后端）\n"
                    f"- 已到团长仓总数：**{wh['totalInWarehouse']} 件**\n"
                    f"- 可直接勾选合箱（已结清货款）：**{wh['mergeableCount']} 件**，试算合并国内运费：**¥{wh['estimatedShippingFee']}**\n"
                    f"- 待补尾款件数：**{len(wh['waitBalanceItems'])} 件**（补齐尾款后即可一起合箱省运费）"
                )
            else:
                sections.append(f"### 📦 个人云储物柜查询\n⚠️ {wh.get('msg')}")

        # 场景 3：团长工作台经营看板
        if any(k in text for k in ["看板", "营收", "收款", "报表", "统计", "top", "热门"]):
            dash = await execute_tool("get_leader_dashboard", {}, role=req.role, auth_token=req.auth_token)
            traces.append(ToolCallTrace(
                tool_name="get_leader_dashboard",
                arguments={},
                result_preview=json.dumps(dash, ensure_ascii=False)[:320],
                success=dash.get("code") == 200,
            ))
            if dash.get("code") == 200 and dash.get("data"):
                d = dash["data"]
                sections.append(
                    f"### 📊 团长工作台实时经营复盘（来自 Java 后端）\n"
                    f"- 进行中拼团池：**{d.get('openingPoolCount')} 个** | 已成团：**{d.get('succeededPoolCount')} 个**\n"
                    f"- 待打包合箱包裹：**{d.get('waitPackParcelCount')} 箱** | 注册买家数：**{d.get('totalBuyerCount')} 人**\n"
                    f"- 累计总收款：**¥{d.get('totalIncomeAmount')}** | 累计退款：**¥{d.get('totalRefundAmount')}**\n"
                    f"- 热门认领角色 Top 榜单：`{', '.join(d.get('topRoleNames') or ['暂无数据'])}`"
                )
            else:
                sections.append(f"### 📊 经营数据看板查询\n⚠️ {dash.get('msg')}")

        # 场景 4：查询正在排表的拼团池 / 排表顺位
        if any(k in text for k in ["排表", "开团", "商品池", "五条悟", "候补", "坑位"]) and not sections:
            pools = await execute_tool("list_opening_pools", {}, role=req.role, auth_token=req.auth_token)
            traces.append(ToolCallTrace(
                tool_name="list_opening_pools",
                arguments={},
                result_preview=json.dumps(pools, ensure_ascii=False)[:320],
                success=pools.get("code") == 200,
            ))
            if pools.get("code") == 200:
                pool_list = pools.get("data") or []
                if pool_list:
                    first_pool_id = int(pool_list[0]["id"])
                    detail = await execute_tool(
                        "get_pool_detail_and_queue", {"pool_id": first_pool_id, "sku_id": 1},
                        role=req.role, auth_token=req.auth_token
                    )
                    traces.append(ToolCallTrace(
                        tool_name="get_pool_detail_and_queue",
                        arguments={"pool_id": first_pool_id, "sku_id": 1},
                        result_preview=json.dumps(detail, ensure_ascii=False)[:320],
                        success=True,
                    ))
                    sections.append(
                        f"### 🎯 当前排表中拼团池（共 {len(pool_list)} 个）\n"
                        f"- 最新开团：**{pool_list[0].get('title')}**（ID: `{first_pool_id}`，热捆冷配比 `1:{pool_list[0].get('bindRatio')}`）"
                    )
                else:
                    sections.append("### 🎯 当前排表中拼团池\n目前暂无正在排表中的商品池，请团长先在后台发布开团。")
            else:
                sections.append(f"### 🎯 实时排表查询\n⚠️ {pools.get('msg')}")

        # 结合 RAG 知识库检索切片给出精准规则解答
        if rag_chunks:
            kb_lines = ["### 📚 结合业务知识库（Hybrid RAG 混合检索）为你解答："]
            for idx, chunk in enumerate(rag_chunks[:2], start=1):
                kb_lines.append(f"**{idx}. [{chunk.section}]**（来源：`{chunk.doc_name}`，融合分 `{chunk.score}`）\n{chunk.content}")
            sections.append("\n\n".join(kb_lines))

        if not sections:
            sections.append(
                "你好！我是 **谷子拼团 AI 智能体助手**。你可以这样向我提问：\n"
                "- 🛍️ **买家**：`帮我查下云储物柜里哪些谷子可以合箱？` / `热捆冷和阶梯运费怎么算？` / `跑单递补机制是什么？`\n"
                "- 👑 **团长**：`我进了2盒成本300元，帮我算个不亏本调价方案并建草稿池` / `帮我拉一下今天的工作台经营看板`"
            )

        footer = "\n\n---\n> 💡 *当前运行在 `local_fallback` 零成本演示模式（已真实执行 Hybrid RAG + Java Tool Calling）。在 `.env` 中填入 DeepSeek / 通义千问 API Key 即可无缝切换真大模型 ReAct 推理！*"
        return "\n\n".join(sections) + footer, traces

    @staticmethod
    def _format_rag_context(chunks: List[RagChunkVO]) -> str:
        if not chunks:
            return "（未命中相关知识库切片）"
        return "\n\n".join(
            f"[{c.doc_name} - {c.section}]\n{c.content}" for c in chunks
        )

    @staticmethod
    def _sse(event: str, data: Dict[str, Any]) -> str:
        return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"
