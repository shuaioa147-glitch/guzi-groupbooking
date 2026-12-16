from fastapi.testclient import TestClient

from app.main import app
from app.tools.tool_registry import calculate_no_loss_pricing_plan


def test_health_and_tools():
    with TestClient(app) as client:
        resp = client.get("/api/health")
        assert resp.status_code == 200
        data = resp.json()
        assert data["status"] == "RUNNING"
        assert data["indexed_chunks"] >= 5
        assert data["registered_tools"] == 6

        tools_resp = client.get("/api/tools")
        assert tools_resp.status_code == 200
        assert tools_resp.json()["count"] == 6


def test_hybrid_rag_search():
    with TestClient(app) as client:
        # 1. 检索合箱与阶梯运费规则
        resp = client.post("/api/rag/search", json={"query": "尾款没补能合箱吗，国内阶梯运费怎么算？", "top_k": 3})
        assert resp.status_code == 200
        chunks = resp.json()
        assert len(chunks) >= 1
        combined_text = " ".join(c["content"] for c in chunks)
        assert "8.00" in combined_text or "尾款" in combined_text

        # 2. 检索热捆冷配比规则（测试英文专有名词 bind_ratio 召回）
        resp2 = client.post("/api/rag/search", json={"query": "bind_ratio 热捆冷怎么防止死团？", "top_k": 2})
        assert resp2.status_code == 200
        assert any("bind_ratio" in c["content"] for c in resp2.json())


def test_no_loss_pricing_decimal_precision():
    plan = calculate_no_loss_pricing_plan(
        box_cost=300.0,
        box_count=2,
        hot_roles=["五条悟"],
        normal_roles=["伏黑惠"],
        cold_roles=["冷门配角"],
    )
    assert plan["passNoLossCheck"] is True
    assert plan["expectedTotalRevenue"] >= 300.0
    assert plan["recommendedBindRatio"] == 1
    assert len(plan["skus"]) == 3


def test_agent_chat_and_rbac_guard():
    with TestClient(app) as client:
        # 买家尝试查团长工作台看板 -> 触发工具级 RBAC 权限拦截
        resp = client.post("/api/chat", json={
            "session_id": "test-rbac",
            "role": "buyer",
            "message": "帮我拉一下今天的工作台经营看板",
        })
        assert resp.status_code == 200
        data = resp.json()
        assert any(t["tool_name"] == "get_leader_dashboard" and t["success"] is False for t in data["tool_traces"])
        assert "权限拦截" in data["answer"]

        # 团长算整盒防亏本调价
        resp2 = client.post("/api/chat", json={
            "session_id": "test-pricing",
            "role": "leader",
            "message": "我进了2盒成本300元，帮我算个不亏本调价方案",
        })
        assert resp2.status_code == 200
        data2 = resp2.json()
        assert any(t["tool_name"] == "calculate_no_loss_pricing_plan" and t["success"] is True for t in data2["tool_traces"])
        assert "通过整盒防亏本校验" in data2["answer"]


def test_sse_stream_endpoint():
    with TestClient(app) as client:
        with client.stream("POST", "/api/chat/stream", json={
            "session_id": "test-sse",
            "role": "buyer",
            "message": "跑单递补机制是什么？",
        }) as resp:
            assert resp.status_code == 200
            body = "".join(resp.iter_text())
            assert "event: meta" in body
            assert "event: token" in body
            assert "event: done" in body
