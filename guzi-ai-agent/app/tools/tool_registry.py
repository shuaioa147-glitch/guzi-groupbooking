from decimal import Decimal, ROUND_HALF_UP
from datetime import datetime, timedelta
from typing import Any, Dict, List, Optional

from app.tools.java_backend_client import java_client


# ==============================================================================
# OpenAI 标准 Function Calling / Tool Calling Schema 注册表
# 大模型通过阅读这些 JSON Schema 自主决定“什么时候该调用哪个后端工具”以及传什么参数
# ==============================================================================
TOOL_SCHEMAS: List[Dict[str, Any]] = [
    {
        "type": "function",
        "function": {
            "name": "list_opening_pools",
            "description": "查询当前 Java 后端中所有正在排表中的谷子拼团商品池列表（买家端实时数据）。",
            "parameters": {"type": "object", "properties": {}, "required": []},
        },
    },
    {
        "type": "function",
        "function": {
            "name": "get_pool_detail_and_queue",
            "description": "查询指定拼团商品池的详细角色 SKU 列表、价格、盈亏测算，以及可选查询某个角色的 Redis ZSET 实时排表与候补队列。",
            "parameters": {
                "type": "object",
                "properties": {
                    "pool_id": {"type": "integer", "description": "拼团商品池 ID，例如 1"},
                    "sku_id": {"type": "integer", "description": "可选：角色 SKU ID，传入后会同时查询该角色的实时排表和候补名单"},
                },
                "required": ["pool_id"],
            },
        },
    },
    {
        "type": "function",
        "function": {
            "name": "check_my_warehouse_and_shipping",
            "description": "查询当前买家的个人云储物柜：列出哪些跨团谷子已到团长仓、哪些已结清可直接合箱、哪些还差尾款，并自动试算合箱阶梯运费。",
            "parameters": {"type": "object", "properties": {}, "required": []},
        },
    },
    {
        "type": "function",
        "function": {
            "name": "calculate_no_loss_pricing_plan",
            "description": "团长智能定价算账工具：根据整盒总成本、开团盒数和热/平/冷角色名单，用 Decimal 精确计算不亏本的热度调价方案与热捆冷配比校验。",
            "parameters": {
                "type": "object",
                "properties": {
                    "box_cost": {"type": "number", "description": "进货总成本价（元），例如 300"},
                    "box_count": {"type": "integer", "description": "开团盒数，默认 1"},
                    "hot_roles": {"type": "array", "items": {"type": "string"}, "description": "热门角色列表，例如 ['五条悟']"},
                    "normal_roles": {"type": "array", "items": {"type": "string"}, "description": "平角列表，例如 ['伏黑惠']"},
                    "cold_roles": {"type": "array", "items": {"type": "string"}, "description": "冷门角色列表，例如 ['配角A']"},
                },
                "required": ["box_cost", "hot_roles", "cold_roles"],
            },
        },
    },
    {
        "type": "function",
        "function": {
            "name": "create_pool_draft_in_java",
            "description": "团长专用写操作：将计算好的整盒调价方案直接调用 Java 后端接口 POST /admin/pool 一键创建为拼团商品池草稿。",
            "parameters": {
                "type": "object",
                "properties": {
                    "category_id": {"type": "integer", "description": "IP分类 ID，默认 1"},
                    "title": {"type": "string", "description": "拼团标题"},
                    "box_cost": {"type": "number", "description": "进货总成本价"},
                    "box_count": {"type": "integer", "description": "开团盒数"},
                    "bind_ratio": {"type": "integer", "description": "热捆冷配比（0不捆绑，1表示1热捆1冷）"},
                    "skus": {
                        "type": "array",
                        "items": {
                            "type": "object",
                            "properties": {
                                "roleName": {"type": "string"},
                                "heatTag": {"type": "string", "enum": ["HOT", "NORMAL", "COLD"]},
                                "price": {"type": "number"},
                                "totalSlots": {"type": "integer"},
                            },
                            "required": ["roleName", "heatTag", "price", "totalSlots"],
                        },
                    },
                },
                "required": ["title", "box_cost", "box_count", "skus"],
            },
        },
    },
    {
        "type": "function",
        "function": {
            "name": "get_leader_dashboard",
            "description": "团长专用：实时拉取 Java 后端工作台经营数据看板（进行中拼团数、待打包合箱数、累计总收款、热门角色 Top10）。",
            "parameters": {"type": "object", "properties": {}, "required": []},
        },
    },
]


def calculate_no_loss_pricing_plan(
    box_cost: float,
    box_count: int = 1,
    hot_roles: Optional[List[str]] = None,
    normal_roles: Optional[List[str]] = None,
    cold_roles: Optional[List[str]] = None,
) -> Dict[str, Any]:
    """
    高精度 Decimal 整盒防亏本调价引擎（复刻并与 Java BigDecimal 校验公式保持 100% 一致）
    权重规则：HOT = 1.45, NORMAL = 1.00, COLD = 0.55
    """
    hot_roles = hot_roles or ["热门主推"]
    normal_roles = normal_roles or []
    cold_roles = cold_roles or ["冷门配角"]
    box_count = max(1, int(box_count))

    cost_dec = Decimal(str(box_cost)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    # 目标总销售额预留 5% 缓冲空间，确保绝对不亏本
    target_total = (cost_dec * Decimal("1.05")).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)

    role_entries: List[tuple[str, str, Decimal]] = []
    for name in hot_roles:
        role_entries.append((name, "HOT", Decimal("1.45")))
    for name in normal_roles:
        role_entries.append((name, "NORMAL", Decimal("1.00")))
    for name in cold_roles:
        role_entries.append((name, "COLD", Decimal("0.55")))

    total_weight = sum(w * Decimal(box_count) for _, _, w in role_entries)
    skus: List[Dict[str, Any]] = []
    computed_total = Decimal("0.00")

    for name, tag, weight in role_entries:
        unit_price = (target_total * weight / total_weight).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
        sub_total = unit_price * Decimal(box_count)
        computed_total += sub_total
        skus.append({
            "roleName": name,
            "heatTag": tag,
            "price": float(unit_price),
            "totalSlots": box_count,
        })

    # 若四舍五入后略低于成本，自动把差额补齐到第一个 HOT 角色上，确保 100% 通过 Java 防亏本硬校验！
    if computed_total < cost_dec and skus:
        diff_per_slot = ((cost_dec - computed_total) / Decimal(box_count)).quantize(
            Decimal("0.01"), rounding=ROUND_HALF_UP
        ) + Decimal("0.01")
        skus[0]["price"] = float(
            (Decimal(str(skus[0]["price"])) + diff_per_slot).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
        )
        computed_total = sum(Decimal(str(s["price"])) * Decimal(s["totalSlots"]) for s in skus)

    # 自动评估推荐的热捆冷配比（满足 cold_slots >= hot_slots * bind_ratio）
    recommended_bind_ratio = 1 if len(cold_roles) >= len(hot_roles) else 0

    return {
        "boxCost": float(cost_dec),
        "boxCount": box_count,
        "expectedTotalRevenue": float(computed_total),
        "expectedProfit": float((computed_total - cost_dec).quantize(Decimal("0.01"))),
        "passNoLossCheck": computed_total >= cost_dec,
        "recommendedBindRatio": recommended_bind_ratio,
        "skus": skus,
    }


def _calc_shipping_fee(item_count: int) -> float:
    if item_count <= 0:
        return 0.0
    if item_count <= 5:
        return 8.0
    return float(8 + (item_count - 5))


async def execute_tool(
    tool_name: str,
    arguments: Dict[str, Any],
    role: str = "buyer",
    auth_token: Optional[str] = None,
) -> Dict[str, Any]:
    """统一安全工具分发器（由 Agent 编排器调用）"""
    if tool_name == "list_opening_pools":
        return await java_client.request("GET", "/user/pool/list", role="buyer", explicit_token=auth_token if role == "buyer" else None)

    if tool_name == "get_pool_detail_and_queue":
        pool_id = arguments.get("pool_id", 1)
        sku_id = arguments.get("sku_id")
        detail = await java_client.request(
            "GET", f"/user/pool/{pool_id}", role="buyer", explicit_token=auth_token if role == "buyer" else None
        )
        result: Dict[str, Any] = {"poolDetail": detail}
        if sku_id is not None:
            queue = await java_client.request(
                "GET", f"/user/claim/queue/{sku_id}", role="buyer", explicit_token=auth_token if role == "buyer" else None
            )
            result["skuQueue"] = queue
        return result

    if tool_name == "check_my_warehouse_and_shipping":
        resp = await java_client.request(
            "GET", "/user/parcel/warehouse", role="buyer", explicit_token=auth_token if role == "buyer" else None
        )
        if resp.get("code") == 200 and isinstance(resp.get("data"), list):
            items = resp["data"]
            mergeable = [i for i in items if i.get("canMerge")]
            wait_balance = [i for i in items if not i.get("canMerge")]
            return {
                "code": 200,
                "totalInWarehouse": len(items),
                "mergeableCount": len(mergeable),
                "estimatedShippingFee": _calc_shipping_fee(len(mergeable)),
                "mergeableItems": mergeable,
                "waitBalanceItems": wait_balance,
            }
        return resp

    if tool_name == "calculate_no_loss_pricing_plan":
        return calculate_no_loss_pricing_plan(
            box_cost=float(arguments.get("box_cost", 300)),
            box_count=int(arguments.get("box_count", 1)),
            hot_roles=arguments.get("hot_roles"),
            normal_roles=arguments.get("normal_roles"),
            cold_roles=arguments.get("cold_roles"),
        )

    if tool_name == "create_pool_draft_in_java":
        if role != "leader":
            return {"code": 403, "msg": "权限拦截：只有团长身份(leader)才能调用建团草稿工具！"}
        now = datetime.now()
        payload = {
            "categoryId": int(arguments.get("category_id", 1)),
            "title": arguments.get("title", "AI 智能规划整盒拼团"),
            "coverImage": "http://localhost:9000/guzi-images/cover.png",
            "boxCount": int(arguments.get("box_count", 1)),
            "boxCost": float(arguments.get("box_cost", 300)),
            "depositRate": 0.50,
            "bindRatio": int(arguments.get("bind_ratio", 1)),
            "minSuccessRate": 0.85,
            "openTime": (now + timedelta(minutes=5)).strftime("%Y-%m-%d %H:%M:%S"),
            "closeTime": (now + timedelta(days=15)).strftime("%Y-%m-%d %H:%M:%S"),
            "estimatedArrival": (now + timedelta(days=90)).strftime("%Y-%m"),
            "skus": arguments.get("skus", []),
        }
        return await java_client.request(
            "POST", "/admin/pool", role="leader", explicit_token=auth_token if role == "leader" else None, json_body=payload
        )

    if tool_name == "get_leader_dashboard":
        if role != "leader":
            return {"code": 403, "msg": "权限拦截：工作台经营数据看板仅限团长身份(leader)查看！"}
        return await java_client.request(
            "GET", "/admin/report/dashboard", role="leader", explicit_token=auth_token if role == "leader" else None
        )

    return {"code": 400, "msg": f"未知工具: {tool_name}"}
