from pathlib import Path
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """
    全局配置中心（基于 pydantic-settings 自动读取 .env 与环境变量）
    """
    llm_api_key: str = ""
    llm_base_url: str = "https://api.deepseek.com/v1"
    llm_model: str = "deepseek-chat"

    embedding_api_key: str = ""
    embedding_base_url: str = ""
    embedding_model: str = "text-embedding-v3"

    java_backend_url: str = "http://localhost:8080"
    app_port: int = 8000

    # 知识库目录（自动定位到 guzi-ai-agent/data/knowledge_base）
    knowledge_base_dir: str = str(Path(__file__).resolve().parent.parent / "data" / "knowledge_base")

    model_config = SettingsConfigDict(
        env_file=str(Path(__file__).resolve().parent.parent / ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
    )

    @property
    def has_live_llm(self) -> bool:
        return bool(self.llm_api_key and self.llm_api_key.strip())


settings = Settings()
