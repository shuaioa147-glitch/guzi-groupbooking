<div align="center">

# 🎁 谷子拼团排表与合箱履约系统

**Guzi Group-Booking, Queueing & Multi-to-One Consolidation Fulfillment System**

*基于 2026 现代 Java 企业级技术栈构建的二次元衍生品 B/C 双端拼团与跨月合箱履约后端*

<p>
  <img src="https://img.shields.io/badge/JDK-17%20LTS-007396?style=flat-square&logo=openjdk&logoColor=white" alt="JDK 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.4.5-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 3.4.5" />
  <img src="https://img.shields.io/badge/MyBatis--Plus-3.5.9-1890FF?style=flat-square" alt="MyBatis-Plus" />
  <img src="https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat-square&logo=mysql&logoColor=white" alt="MySQL 8" />
  <img src="https://img.shields.io/badge/Redis-7.2%20%2B%20Lua-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis 7" />
  <img src="https://img.shields.io/badge/Redisson-3.45-E34F26?style=flat-square" alt="Redisson" />
  <img src="https://img.shields.io/badge/Sa--Token-1.39%20JWT-722ED1?style=flat-square" alt="Sa-Token" />
  <img src="https://img.shields.io/badge/FastExcel-1.1.0-217346?style=flat-square" alt="FastExcel" />
  <img src="https://img.shields.io/badge/Docker%20Compose-Ready-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker" />
</p>

</div>

---

## 一、项目定位与核心差异

普通电商/外卖系统的底层逻辑是 **“现货单卖、一手交钱一手交货”**；而二次元周边（谷子）拼团的核心商业模式是 **“多人众筹整盒盲抽 + 跨月预售零存整取式合箱发货”**。

| 核心维度 | 传统电商 / 外卖商城 | 本系统架构设计 |
| :--- | :--- | :--- |
| **商品建模** | 单品独立售卖 | **整盒强耦合商品池**：调价防亏本校验 + 热捆冷防死团配比 |
| **高并发处理** | Redis 仅做菜单查询缓存 | **Redis `ZSET` + Lua 原子抢坑** + 候补顺位队列 + 跑单自动递补 |
| **交易与物流** | 1 订单 = 1 支付 = 1 配送（强绑定） | **交易单与包裹单解耦**：经由“个人云储物柜”支持跨月多团**多对一合箱** |
| **状态机设计** | 单线 `status` 字段串行流转 | **资金轨 & 物理轨双轨并行**，合箱前执行唯一交汇红线校验 |
| **Excel 导出** | 原生 Apache POI 导出营收汇总 | **FastExcel** 流式导出整团财务对账表 + 跨团合箱打包配货单 |

---

## 二、核心业务与技术架构全景图

```mermaid
flowchart LR
    subgraph B["B 端：团长管理后台 (/admin/**)"]
        B1["整盒商品池建模\n调价防亏本 + 热捆冷校验"]
        B2["成团锁单 / 流团退款\n@AdminAuditLog AOP 留痕"]
        B3["批次到货一键入库\n仅推进物理轨"]
        B4["FastExcel 双表导出\n财务对账 + 配货单"]
    end

    subgraph Core["高并发与自动化引擎"]
        R1["Redis 7\nCache-Aside 旁路缓存"]
        R2["Redis ZSET + Lua\n毫秒级原子抢坑 & 候补队列"]
        R3["Redisson RDelayedQueue\n+ Spring Task 兜底\n超时释放 & 自动递补"]
        WS["WebSocket 长连接\n候补上位 / 新合箱实时推送"]
    end

    subgraph C["C 端：买家吃谷端 (/user/**)"]
        C1["浏览拼团池\n命中 Redis 缓存"]
        C2["热捆冷组合抢坑\n正式坑位 / 自动进候补"]
        C3["两段式支付\n付定金 -> 补尾款"]
        C4["个人云储物柜\n@RepeatSubmit 多对一合箱"]
    end

    B1 --> R1
    C1 --> R1
    C2 --> R2
    R2 --> R3
    R3 -->|"跑单递补上位"| WS
    WS --> C2
    B3 -->|"入库进虚拟仓"| C4
    C3 -->|"货款结清"| C4
    C4 -->|"补邮成功"| WS
    WS --> B4
```

---

## 三、核心亮点：双轨状态机与合箱红线

在核心枢纽表 `claim_item` 中，**资金状态**与**物理状态**彻底解耦、独立流转，完美应对“货已到仓但尾款未补”或“全款已清但厂商延期”的跨月预售场景：

```mermaid
flowchart TD
    subgraph F["轨道一：资金状态 (fund_status)"]
        F0["0 待付定金"] -->|"付定金 (条件更新防撞车)"| F1["1 已付定金·待补尾款"]
        F0 -->|"15分钟超时释放"| F3["3 超时释放 (扣信用分+递补)"]
        F1 -->|"补齐尾款"| F2["2 货款已结清"]
        F1 -->|"团长流团"| F4["4 已退款 (生成REFUND流水)"]
    end

    subgraph P["轨道二：物理状态 (physical_status)"]
        P0["0 预售未发"] --> P1["1 国际转运中"]
        P1 -->|"团长一键到货入库"| P2["2 已到团长仓 (进入云储物柜)"]
        P2 -->|"勾选多对一合箱"| P3["3 已合箱待发 (绑定parcel_id)"]
        P3 -->|"团长录入单号发货"| P4["4 已发货"]
        P4 -->|"买家确认收货"| P5["5 已签收"]
    end

    F2 -.->|"唯一交汇校验红线\nfund=2 AND physical=2\nAND parcel_id IS NULL"| M{"允许勾选合箱"}
    P2 -.-> M
    M --> P3
```

---

## 四、技术栈选型（2026 现代企业级栈）

| 维度 | 选型 | 核心用途 |
| :--- | :--- | :--- |
| **核心框架** | JDK 17 LTS + Spring Boot 3.4.5 | 现代 Jakarta EE 基座、内嵌 Tomcat、Spring MVC / AOP |
| **数据持久层** | MySQL 8.0 + MyBatis-Plus 3.5.9 | 10 张核心表、内置分页、`MetaObjectHandler` 自动填充、逻辑删除 |
| **缓存与并发** | Redis 7 + Redisson 3.45 + Lua | 旁路缓存一致性、`ZSET` + Lua 原子抢坑、`RDelayedQueue` 延迟递补 |
| **认证与安全** | Sa-Token 1.39 (`sa-token-jwt`) + BCrypt | 团长端/买家端多账号体系物理隔离、BCrypt 随机盐密码加密 |
| **实时通信** | Spring Boot WebSocket | 候补递补上位通知买家、新合箱包裹提醒团长 |
| **报表与存储** | FastExcel 1.1.0 + MinIO 8.5 | 低内存流式导出双 `.xlsx` 报表、S3 协议私有对象存储图片 |
| **文档与环境** | Springdoc OpenAPI 3 + Knife4j 4.5 + Docker Compose | 在线接口调试 (`/doc.html`)、一键编排本地中间件环境 |

---

## 五、工程模块结构

```text
guzi-group-buy/
├── docker-compose.yml            # 一键启动 MySQL 8 + Redis 7 + MinIO
├── sql/
│   └── schema.sql                # 10 张核心业务表初始化脚本
├── guzi-common/                  # 公共层：Result/PageResult、BusinessException、状态机枚举、Redis常量
├── guzi-pojo/                    # 模型层：严格分离 Entity / DTO / VO / FastExcel 导出模型
└── guzi-server/                  # 业务核心层
    ├── aspect/                   # AOP 实战：@AdminAuditLog 敏感操作留痕、@RepeatSubmit 防重提交
    ├── auth/                     # Sa-Token 双端独立鉴权工具（StpLeaderUtil / StpBuyerUtil）与 BCrypt
    ├── config/                   # SaToken、MyBatis-Plus、Jackson、Redisson、MinIO、OpenAPI、WebSocket
    ├── controller/               # 15 组 RESTful 接口（/admin/** 团长端、/user/** 买家端、/common/**）
    ├── service/                  # 核心业务编排（拼团池、抢坑排表、两段式支付、多对一合箱、递补、报表）
    ├── ws/                       # WebSocket 双向实时推送端点
    └── resources/
        ├── lua/claim_queue.lua   # Redis 原子抢坑排表 Lua 脚本
        └── static/ws-test.html   # 内置 WebSocket 实时推送验收台
```

---

## 六、快速启动指南

### 1. 一键启动中间件与自动建表
确保本机已运行 **Docker Desktop**，在项目根目录执行：
```bash
docker compose up -d
```
> 首次启动会自动拉起 **MySQL 8**（自动执行 `sql/schema.sql` 建好全部 10 张表）、**Redis 7** 和 **MinIO**。

### 2. 启动 Spring Boot 后端
使用 IntelliJ IDEA 打开项目（JDK 17），刷新 Maven 依赖后运行 `GuziApplication.main()`。  
系统启动时会自动初始化默认团长账号：**`admin` / `123456`**。

### 3. 在线验收地址
* **Knife4j 接口文档**：`http://localhost:8080/doc.html`
* **WebSocket 实时推送测试台**：`http://localhost:8080/ws-test.html`
* **MinIO 控制台**：`http://localhost:9001`（账号 `minioadmin` / 密码 `minioadmin123`）
