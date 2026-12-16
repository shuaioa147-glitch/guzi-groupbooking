# 谷子拼团排表、合箱履约与 AI 智能体系统（Java + Python 异构双服务）

> **Java Spring Boot 3 高并发交易/履约后端** + **Python FastAPI Hybrid RAG & ReAct Tool Calling 智能体服务**，完整覆盖“整盒拼团防亏本 → Redis/Lua 高并发排表 → Redisson 延迟队列跑单自愈 → 双轨状态机虚拟仓合箱 → AI 智能体对话查询与自动建团”。

---

## 一、项目背景与核心架构亮点

传统电商/外卖系统的底层逻辑是“现货单卖、一手交钱一手交货”；而二次元周边（谷子）拼团的核心商业模式是 **“多人众筹整盒盲抽 + 跨月预售零存整取式合箱发货”**。本仓库采用 **Java + Python 异构双服务架构**，解决五大真实痛点：

1. **整盒强耦合防亏本（Java）**：设计 `group_pool + role_sku` 拼团商品池模型，发布开团及调价前基于 `BigDecimal` 自动校验整盒防亏本公式 $\sum(\text{单价}\times\text{坑位}) \ge \text{进货成本}$，并支持热捆冷配比（`HOT`/`NORMAL`/`COLD`）防死团前置校验与 `@AdminAuditLog` AOP 留痕。
2. **高并发排表与跑单自愈（Java + Redis/Redisson）**：采用 **Redis `ZSET` + Lua 脚本** 实现毫秒级原子抢坑、防重占坑及正式坑位/候补队列自动分流；结合 **Redisson `RDelayedQueue` 延迟队列（主链路）+ Spring Task（低频兜底）** 实现超时未付定金自动释放、扣除跑单信用分、顺延递补并通过 **WebSocket** 实时推送上位通知。
3. **交易与履约解耦（Java 双轨状态机）**：将认领明细（`claim_item`）与合箱包裹单（`shipping_parcel`）解耦，独立维护**资金轨**与**物理轨**；引入个人云储物柜支持跨月多团合箱补邮，通过 **`@RepeatSubmit`（AOP + Redis `SETNX`）+ 数据库条件更新** 双重防护杜绝并发重合箱。
4. **团长刚需报表与看板（Java + FastExcel）**：采用新一代流式框架 **FastExcel** 一键导出《整团财务对账表》与《合箱打包配货单》，并提供适配 ECharts 的工作台经营看板。
5. **Hybrid RAG + ReAct Tool Calling 智能体服务（Python + FastAPI）**：在 `guzi-ai-agent/` 下独立构建 Python AI 服务，实现 **Markdown 标题感知切分 + BM25/向量 RRF 混合检索**、**6 个标准 Function Calling 工具实时调用 Java 后端接口**、**工具级 RBAC 防提示词注入越权** 及 **SSE 流式对话前端演示台**。

---

## 二、技术栈（2026 现代双栈）

| 维度 | 选型 | 核心用途 |
| :--- | :--- | :--- |
| **Java 核心框架** | JDK 17 LTS + Spring Boot 3.4.5 | 现代 Jakarta EE 基座、内嵌 Tomcat、Spring MVC / AOP |
| **数据持久层** | MySQL 8.0 + MyBatis-Plus 3.5.9 | 10 张核心表、内置分页插件、`MetaObjectHandler` 自动填充、逻辑删除 |
| **缓存与并发** | Redis 7 + Redisson 3.45 + Lua | Cache-Aside 旁路缓存、`ZSET` + Lua 原子抢坑、`RDelayedQueue` 延迟递补 |
| **认证与安全** | Sa-Token 1.39 (`sa-token-jwt`) + BCrypt | 团长端/买家端多账号体系物理隔离、BCrypt 随机盐密码加密 |
| **实时与报表** | WebSocket + FastExcel 1.1.0 + MinIO 8.5 | 实时推送、低内存流式导出双 `.xlsx` 报表、S3 对象存储 |
| **Python AI 服务** | Python 3.13 + FastAPI + OpenAI SDK + httpx + pytest | Hybrid RAG (BM25+向量 RRF)、ReAct Tool Calling 跨服务调 Java、SSE 流式演示台 |
| **文档与部署** | Springdoc OpenAPI 3 + Knife4j 4.5 + Docker Compose | 在线接口调试、一键编排本地中间件环境 |

---

## 三、工程模块结构

```text
guzi-group-buy/
├── docker-compose.yml            # 一键启动 MySQL 8 + Redis 7 + MinIO
├── sql/
│   └── schema.sql                # 10 张核心业务表初始化脚本
├── guzi-common/                  # [Java] 公共层：统一返回 Result/PageResult、业务异常、状态机枚举
├── guzi-pojo/                    # [Java] 模型层：严格分离 Entity / DTO / VO / FastExcel 导出模型
├── guzi-server/                  # [Java] 高并发交易与履约核心服务（端口 8080）
│   ├── aspect/                   # AOP 实战：@AdminAuditLog 留痕、@RepeatSubmit 防重提交
│   ├── auth/                     # Sa-Token 双端独立鉴权工具（StpLeaderUtil / StpBuyerUtil）与 BCrypt
│   ├── controller/               # 15 组 RESTful 接口（/admin/** 团长端、/user/** 买家端、/common/** 公共）
│   ├── service/                  # 拼团池、抢坑排表、两段式支付、多对一合箱、跑单递补、报表导出
│   ├── ws/                       # WebSocket 双向实时推送端点
│   └── resources/
│       ├── lua/claim_queue.lua   # Redis 原子抢坑排表 Lua 脚本
│       └── static/ws-test.html   # 内置 WebSocket 实时推送测试台
└── guzi-ai-agent/                # [Python] AI 智能体与 Hybrid RAG 服务（端口 8000）
    ├── data/knowledge_base/      # 谷圈规则、热捆冷、双轨合箱运费 Markdown 知识库
    ├── app/rag/                  # Markdown 标题感知切分 + BM25/向量 RRF 混合检索引擎
    ├── app/tools/                # 6 个标准 Function Calling 工具（异步 httpx 对接 Java 后端 + 工具级 RBAC）
    ├── app/agent/                # ReAct 多轮编排器 + 滑动窗口会话记忆 + SSE 流式输出
    ├── static/index.html         # 暗黑科技风 AI 智能体流式对话与调用轨迹演示台
    └── tests/                    # pytest 自动化测试套件（5/5 全绿通过）
```

---

## 四、快速启动指南

### 1. 一键启动中间件与自动建表
```bash
docker compose up -d
```

### 2. 启动 Java 交易与履约后端（端口 8080）
使用 IntelliJ IDEA 打开项目（JDK 17），刷新 Maven 后运行 `GuziApplication.main()`（默认团长账号：`admin` / `123456`）。

### 3. 启动 Python AI 智能体服务（端口 8000）
```bash
cd guzi-ai-agent
python -m venv .venv
.venv\Scripts\pip install -r requirements.txt
# 可选：copy .env.example .env 并填入 DeepSeek/通义千问 API Key（不填自动启用本地演示模式）
.venv\Scripts\uvicorn app.main:app --reload --port 8000
```

### 4. 访问调试地址
* **AI 智能体流式对话演示台（Python）**：`http://localhost:8000`
* **FastAPI 自动接口文档（Python）**：`http://localhost:8000/docs`
* **Knife4j 在线接口文档（Java）**：`http://localhost:8080/doc.html`
* **WebSocket 实时推送验收台（Java）**：`http://localhost:8080/ws-test.html`
* **MinIO 控制台**：`http://localhost:9001`（账号 `minioadmin` / 密码 `minioadmin123`）
