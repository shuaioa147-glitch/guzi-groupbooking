from collections import defaultdict, deque
from typing import Deque, Dict, List


class SessionMemory:
    """
    多轮对话短期记忆管理器（滑动窗口机制）
    作用：按 session_id 保留最近 N 轮对话上下文，避免长对话无限膨胀撑爆大模型 Context Window。
    """

    def __init__(self, max_messages: int = 12) -> None:
        self.max_messages = max_messages
        self._store: Dict[str, Deque[Dict[str, str]]] = defaultdict(lambda: deque(maxlen=self.max_messages))

    def get_history(self, session_id: str) -> List[Dict[str, str]]:
        return list(self._store[session_id])

    def append(self, session_id: str, role: str, content: str) -> None:
        self._store[session_id].append({"role": role, "content": content})

    def clear(self, session_id: str) -> None:
        self._store.pop(session_id, None)


session_memory = SessionMemory(max_messages=12)
