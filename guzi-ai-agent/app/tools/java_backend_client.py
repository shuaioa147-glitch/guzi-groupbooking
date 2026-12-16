from typing import Any, Dict, Optional
import httpx

from app.config import settings


class JavaBackendClient:
    """
    异步 HTTP 客户端：负责让 Python AI Agent 真实调用 Java Spring Boot 3 后端的 RESTful API。
    体现“异构双服务架构”（Java 处理高并发交易/状态机 + Python 处理 RAG/Agent 编排）。
    """

    def __init__(self, base_url: Optional[str] = None) -> None:
        self.base_url = (base_url or settings.java_backend_url).rstrip("/")
        self._token_cache: Dict[str, str] = {}

    async def _ensure_token(self, role: str, explicit_token: Optional[str] = None) -> Optional[str]:
        """优先使用前端透传的 Token；未传时自动用默认演示账号向 Java Sa-Token 登录换取 JWT"""
        if explicit_token:
            return explicit_token
        if role in self._token_cache:
            return self._token_cache[role]

        login_path = "/admin/auth/login" if role == "leader" else "/user/auth/login"
        credentials = (
            {"username": "admin", "password": "123456"}
            if role == "leader"
            else {"username": "buyer01", "password": "123456"}
        )

        async with httpx.AsyncClient(timeout=8.0) as client:
            resp = await client.post(f"{self.base_url}{login_path}", json=credentials)
            payload = resp.json()
            if payload.get("code") == 200 and payload.get("data", {}).get("tokenValue"):
                token = payload["data"]["tokenValue"]
                self._token_cache[role] = token
                return token
        return None

    async def request(
        self,
        method: str,
        path: str,
        role: str = "buyer",
        explicit_token: Optional[str] = None,
        json_body: Optional[Dict[str, Any]] = None,
        params: Optional[Dict[str, Any]] = None,
    ) -> Dict[str, Any]:
        """统一请求封装：自动附加 Sa-Token Authorization 头，并优雅处理 Java 服务未启动场景"""
        try:
            token = await self._ensure_token(role, explicit_token)
            headers = {"Authorization": token} if token else {}
            async with httpx.AsyncClient(timeout=10.0) as client:
                resp = await client.request(
                    method=method.upper(),
                    url=f"{self.base_url}{path}",
                    headers=headers,
                    json=json_body,
                    params=params,
                )
                return resp.json()
        except httpx.ConnectError:
            return {
                "code": 503,
                "msg": f"无法连接到 Java 后端服务 ({self.base_url})，请先在 IDEA 中启动 GuziApplication（端口 8080）。",
                "data": None,
            }
        except Exception as exc:
            return {"code": 500, "msg": f"调用 Java 后端接口异常: {exc}", "data": None}


java_client = JavaBackendClient()
