# 谷子拼团排表与合箱履约系统（Java Spring Boot 3 高并发后端）

> 基于 **JDK 17 + Spring Boot 3.4 + MyBatis-Plus + MySQL 8 + Redis 7 / Redisson + Lua + Sa-Token + WebSocket + FastExcel + MinIO** 构建的二次元衍生品（谷子）B/C 双端拼团排表与跨月合箱履约后端系统。
>
> 🤖 **配套 AI 智能体独立仓库（Python + FastAPI + Hybrid RAG + ReAct Tool Calling）**：👉 [shuaioa147-glitch/guzi-ai-agent](https://github.com/shuaioa147-glitch/guzi-ai-agent)

---

## 一、项目背景与核心痛点

传统电商/外卖系统的底层逻辑是“现货单卖、一手交钱一手交货”；而二次元周边（谷子）拼团的核心商业模式是 **“多人众筹整盒盲抽 + 跨月预售零存整取式合箱发货”**。本系统针对圈内团长与买家的四大真实痛点进行架构级重构：

1. **整盒强耦合防亏本**：设计 `group_pool + role_sku` 拼团商品池模型，发布开团及调价前基于 `BigDecimal` 自动校验整盒防亏本公式 $\sum(\text{单价}\times\text{坑位}) \ge \text{进货成本}$，并支持热捆冷配比（`HOT`/`NORMAL`/`COLD`）防死团前置校验与 `@AdminAuditLog` AOP 留痕。
2. **高并发排表与跑单自愈**：采用 **Redis `ZSET` + Lua 脚本** 实现毫秒级原子抢坑、防重占坑及正式坑位/候补队列自动分流；结合 **Redisson `RDelayedQueue` 延迟队列（主链路）+ Spring Task（低频兜底）** 实现超时未付定金自动释放、扣除跑单信用分、顺延递补并通过 **WebSocket** 实时推送上位通知。
3. **交易与履约解耦（双轨状态机 + 多对一合箱）**：将认领明细（`claim_item`）与合箱包裹单（`shipping_parcel`）解耦，独立维护**资金轨**（定金/尾款/退款）与**物理轨**（预售/入库/合箱/发货/签收）；引入个人云储物柜支持跨月多团合箱补邮，通过 **`@RepeatSubmit`（AOP + Redis `SETNX`）+ 数据库条件更新** 双重防护杜绝并发重合箱。
4. **团长刚需报表与数据看板**：采用新一代流式框架 **FastExcel** 一键导出《整团财务对账表》与《合箱打包配货单》，并提供适配 ECharts 的工作台经营看板。

---

## 二、技术栈（2026 现代 Java 企业级栈）

| 维度 | 选型 | 核心用途 |
| :--- | :--- | :--- |
| **核心框架** | JDK 17 LTS + Spring Boot 3.4.5 | 现代 Jakarta EE 基座、内嵌 Tomcat、Spring MVC / AOP |
| **数据持久层** | MySQL 8.0 + MyBatis-Plus 3.5.9 | 10 张核心表、内置分页插件、`MetaObjectHandler` 自动填充、逻辑删除 |
| **缓存与并发** | Redis 7 + Redisson 3.45 + Lua | Cache-Aside 旁路缓存、`ZSET` + Lua 原子抢坑、`RDelayedQueue` 延迟递补 |
| **认证与安全** | Sa-Token 1.39 (`sa-token-jwt`) + BCrypt | 团长端/买家端多账号体系物理隔离、BCrypt 随机盐密码加密 |
| **实时推送** | Spring Boot WebSocket | 候补上位提醒买家、新合箱补邮单提醒团长 |
| **报表与存储** | FastExcel 1.1.0 + MinIO 8.5 | 低内存流式导出双 `.xlsx` 报表、S3 协议私有对象存储图片 |
| **文档与部署** | Springdoc OpenAPI 3 + Knife4j 4.5 + Docker Compose | 在线接口调试 (`/doc.html`)、一键编排本地中间件环境 |

---

## 三、工程模块结构

```text
guzi-groupbooking/
├── docker-compose.yml            # 一键启动 MySQL 8 + Redis 7 + MinIO
├── sql/
│   └── schema.sql                # 10 张核心业务表初始化脚本
├── guzi-common/                  # 公共层：统一返回 Result/PageResult、业务异常、状态机枚举、Redis Key 常量
├── guzi-pojo/                    # 模型层：严格分离 Entity / DTO / VO / FastExcel 导出模型
└── guzi-server/                  # 业务核心层（端口 8080）
    ├── aspect/                   # AOP 实战：@AdminAuditLog 敏感操作留痕、@RepeatSubmit 防重提交
    ├── auth/                     # Sa-Token 双端独立鉴权工具（StpLeaderUtil / StpBuyerUtil）与 BCrypt
    ├── config/                   # SaToken、MyBatis-Plus、Jackson、Redisson、MinIO、OpenAPI、WebSocket 配置
    ├── controller/               # 15 组 RESTful 接口（/admin/** 团长端、/user/** 买家端、/common/** 公共）
    ├── service/                  # 拼团池、抢坑排表、两段式支付、多对一合箱、跑单递补、报表导出
    ├── ws/                       # WebSocket 双向实时推送端点
    └── resources/
        ├── lua/claim_queue.lua   # Redis 原子抢坑排表 Lua 脚本
        └── static/ws-test.html   # 内置 WebSocket 实时推送测试台
```

---

## 四、快速启动指南

### 1. 一键启动中间件与自动建表
```bash
docker compose up -d
```

### 2. 启动后端服务
使用 IntelliJ IDEA 打开项目（JDK 17），刷新 Maven 后运行 `GuziApplication.main()`（默认团长账号：`admin` / `123456`）。

### 3. 访问调试地址
* **Knife4j 在线接口文档**：`http://localhost:8080/doc.html`
* **WebSocket 实时推送验收台**：`http://localhost:8080/ws-test.html`
* **MinIO 控制台**：`http://localhost:9001`（账号 `minioadmin` / 密码 `minioadmin123`）
* **配套 Python AI 智能体仓库**：https://github.com/shuaioa147-glitch/guzi-ai-agent
