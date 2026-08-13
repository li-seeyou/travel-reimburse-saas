# travel-reimburse-saas

> 云途智报 —— 基于 SpringBoot 3.2 + SpringCloud Alibaba 2022 + Vue3 的多租户企业差旅报销 SaaS 平台。

集成 JWT 鉴权、Redis+Lua 令牌桶限流与原子预算扣减、RabbitMQ 银企直连异步付款、Redisson 分布式锁、TTL+DLX 延迟队列、XXL-JOB 月结关账、Knife4j 接口文档。覆盖 **出差申请 → 报销 → 多级审批 → 付款 → 月结对账 → 报表** 全流程。

---

## 一、项目简介

本项目是一个面向中大型企业的多租户差旅报销 SaaS 平台，采用微服务架构，支持租户隔离、多级审批、银企直连付款、部门预算管控、月结关账对账等核心能力。后端基于 Spring Cloud Alibaba 微服务生态，前端基于 Vue3 + Element Plus，提供完整的差旅报销业务闭环。

### 核心业务流程

```
出差申请 ──► 报销单录入(发票查验去重) ──► 多级审批(部门主管→财务→总经理)
                                              │  (TTL+DLX 超时提醒)
                                              ▼
                              银企直连异步付款 ◄── 预算原子扣减(Redisson+Lua)
                                  │  (RabbitMQ + 失败重试延迟队列)
                                  ▼
                              月结关账(XXL-JOB) ──► 对账核销 ──► 统计报表
```

---

## 二、技术栈

### 后端

| 分类 | 技术 | 版本 | 说明 |
| --- | --- | --- | --- |
| 基础框架 | Spring Boot | 3.2.0 | 核心框架 |
| 微服务 | Spring Cloud | 2023.0.0 | 微服务治理 |
| 微服务 | Spring Cloud Alibaba | 2022.0.0.0 | Nacos 注册中心 + 配置中心 |
| 网关 | Spring Cloud Gateway | - | 路由转发 / JWT 鉴权 / 限流 |
| ORM | MyBatis-Plus | 3.5.5 | 持久层 + 逻辑删除 + 分页 |
| 数据库 | MySQL | 8.x | utf8mb4 / utf8mb4_0900_ai_ci |
| 缓存 | Redis | 6.x+ | 限流 / 锁 / 缓存 / 发票去重 |
| 分布式锁 | Redisson | 3.32.0 | 付款 / 月结关账分布式锁 |
| 消息队列 | RabbitMQ | 3.x | 银企直连付款 / 延迟队列 |
| 任务调度 | XXL-JOB | - | 月结关账定时调度 |
| 接口文档 | Knife4j | 4.5.0 | OpenAPI3 / springdoc 2.x |
| 工具库 | Hutool | 5.8.23 | 通用工具 |
| JSON | Fastjson2 | 2.0.43 | JSON 序列化 |
| JDK | Java | 17 | - |

### 前端

| 分类 | 技术 | 版本 |
| --- | --- | --- |
| 框架 | Vue | 3.4.x |
| 构建工具 | Vite | 5.x |
| UI 组件 | Element Plus | 2.6.x |
| 状态管理 | Pinia | 2.1.x |
| 路由 | Vue Router | 4.3.x |
| HTTP | Axios | 1.6.x |
| 图表 | ECharts | 5.5.x |
| 日期 | Day.js | 1.11.x |

### 中间件

- **Nacos**：服务注册发现 + 配置中心
- **MySQL 8**：业务数据存储
- **Redis**：限流 / 分布式锁 / 缓存 / 发票去重 / 预算冷数据
- **RabbitMQ**：异步付款 / 延迟队列（审批超时提醒、付款失败重试）
- **XXL-JOB Admin**：月结关账调度中心

---

## 三、系统架构

### 3.1 微服务模块

```
travel-reimburse-backend
├── common                  # 公共模块（实体 / 工具 / 异常 / 拦截器 / JWT / Redisson 锁）
├── gateway-service         # 网关服务         :8080  JWT鉴权 + Redis+Lua令牌桶限流
├── tenant-user-service     # 租户用户服务     :8081  租户 / 部门 / 员工 / 登录 / JWT签发
├── expense-core-service    # 报销核心服务     :8082  出差申请 / 报销单 / 发票查验去重
├── audit-flow-service      # 审批流服务       :8083  多级审批 / 审批规则 / 超时提醒(TTL+DLX)
└── finance-settle-service  # 财务结算服务     :8084  付款 / 预算 / 月结关账 / 对账 / 报表
```

### 3.2 服务端口一览

| 服务 | 端口 | 说明 |
| --- | --- | --- |
| gateway-service | 8080 | API 网关统一入口 |
| tenant-user-service | 8081 | 租户与用户 |
| expense-core-service | 8082 | 报销核心 |
| audit-flow-service | 8083 | 审批流 |
| finance-settle-service | 8084 | 财务结算 |
| travel-reimburse-ui | 3000 | 前端开发服务 |
| Knife4j 文档 | 各服务 `/doc.html` | 接口文档 |

### 3.3 请求链路

```
浏览器 ──► Vite Dev Server(:3000) ──/api代理──► Gateway(:8080)
                                                  │  JwtAuthFilter 校验
                                                  │  RateLimitFilter 限流(Redis+Lua令牌桶)
                                                  ▼
                              ┌───────────────┬───────────────┬───────────────┐
                              ▼               ▼               ▼               ▼
                       tenant-user      expense-core     audit-flow     finance-settle
                         (:8081)          (:8082)          (:8083)          (:8084)
```

---

## 四、核心特性详解

### 4.1 JWT 鉴权 + 多租户隔离

- `tenant-user-service` 签发 JWT，`gateway-service` 全局过滤器 `JwtAuthFilter` 校验 token
- JWT 密钥通过环境变量 `JWT_SECRET` 注入（至少 32 字符），网关与用户服务须保持一致
- `UserContextInterceptor` 解析用户上下文，`TenantEntity` 自动填充 `tenantId` 实现租户隔离
- `TenantSecurity` / `RoleGuard` 提供租户越权校验与角色守卫

### 4.2 Redis + Lua 令牌桶限流（网关）

- `RateLimitFilter` 基于 Redis + Lua 脚本实现令牌桶算法，保证原子性与高性能
- Lua 脚本位置：[gateway-service/src/main/resources/lua/token_bucket.lua](travel-reimburse-backend/gateway-service/src/main/resources/lua/token_bucket.lua)
- 支持全局 QPS 与单用户/IP QPS 双维度限流，运行时优先读取 Redis 配置 `sys:config:gateway:globalQps` / `userQps`
- 网关已排除 Redisson 依赖，避免与 WebFlux 冲突
- 白名单路径（登录、发码、swagger 等）不限流

### 4.3 Redisson 分布式锁

- 付款流程、月结关账流程均使用 Redisson `RLock` 防止并发重复操作
- 统一封装于 [common/.../utils/DistributedLock.java](travel-reimburse-backend/common/src/main/java/com/yuntu/common/utils/DistributedLock.java)
- 锁粒度：付款按单据、关账按租户+月份

### 4.4 原子预算扣减 / 银行余额扣减（Lua 脚本）

- 预算扣减、银行账户余额扣减均通过预加载的 Lua 脚本保证原子性
- Lua 脚本启动时由 `RedisScriptConfig` 预加载：
  - [budget_deduct.lua](travel-reimburse-backend/finance-settle-service/src/main/resources/lua/budget_deduct.lua)
  - [bank_balance_deduct.lua](travel-reimburse-backend/finance-settle-service/src/main/resources/lua/bank_balance_deduct.lua)
- 实现 **冷启动处理**：Redis 中缺失预算/余额 key 时，自动从 DB 回填初始值

### 4.5 RabbitMQ 银企直连异步付款

- 报销单审批通过后，异步投递付款消息至 RabbitMQ，由 `finance-settle-service` 消费执行银企直连付款
- 手动 ACK + 重试机制（最多 3 次），确保消息不丢
- 付款失败进入延迟重试队列，最终失败转人工处理
- 涉及组件：`BankTransferMessage` / `BankCallbackConsumer` / `PaymentRetryConsumer`

### 4.6 TTL + DLX 延迟队列

#### 审批超时提醒（audit-flow-service）

- 二级审批记录创建后投递至延迟队列，TTL = 24h
- 超时未审批则转为死信，由 `AuditTimeoutConsumer` 消费并给审批人发送提醒通知
- 业务幂等：消费者校验 `audit_record.audit_result`，已审批的静默丢弃
- 配置见 [AuditDelayQueueConfig.java](travel-reimburse-backend/audit-flow-service/src/main/java/com/yuntu/audit/config/AuditDelayQueueConfig.java)

#### 付款失败重试（finance-settle-service）

- 付款失败消息进入延迟重试队列，按梯度延迟重试

### 4.7 发票查验去重

- 发票去重 Redis Key 格式：`invoice:dedup:{tenantId}:{code}:{no}`
- Redis 命中即判重，未命中则回查 DB 作为兜底，保证不重复报销

### 4.8 XXL-JOB 月结关账

- `finance-settle-service` 集成 XXL-JOB 执行器（appname: `finance-settle-service`，端口 9999）
- `MonthClosingJob` 执行月结关账：锁定当月单据、汇总对账、生成关账记录
- 关账过程使用 Redisson 分布式锁，防止重复关账
- 需独立部署 XXL-JOB Admin 调度中心

### 4.9 Knife4j 接口文档

- 各业务服务集成 Knife4j 4.5.0（适配 Spring Boot 3.2 + springdoc-openapi 2.x）
- 访问入口：`http://localhost:{port}/doc.html`（如财务服务 `http://localhost:8084/doc.html`）

---

## 五、数据库设计

### 5.1 初始化脚本

数据库统一初始化入口：[db/init.sql](travel-reimburse-backend/db/init.sql)

执行方式：

```bash
# 1. 建库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"

# 2. 导入表结构与种子数据（共 21 张表）
mysql -u root -p travel_reimburse < travel-reimburse-backend/db/init.sql
```

### 5.2 核心表（共 21 张）

| 模块 | 表名 | 说明 |
| --- | --- | --- |
| 租户用户 | sys_tenant / sys_employee / sys_department | 租户 / 员工 / 部门 |
| 报销核心 | travel_apply / expense_bill / expense_item / invoice_info | 出差申请 / 报销单 / 费用项 / 发票 |
| 审批流 | audit_record / audit_rule / sys_notification | 审批记录 / 审批规则 / 通知 |
| 财务结算 | finance_payment / dept_budget / finance_config | 付款 / 部门预算 / 财务配置 |
| 月结对账 | month_closing / finance_company_bank_card / finance_bank_ledger | 月结 / 公司银行卡 / 银行流水 |

> 表结构含统一的 `tenant_id`（租户隔离）、`is_deleted`（逻辑删除）、`create_time` / `update_time` 审计字段。

---

## 六、快速开始

### 6.1 环境准备

| 软件 | 版本要求 |
| --- | --- |
| JDK | 17+ |
| Maven | 3.8+ |
| Node.js | 18+ |
| MySQL | 8.0+ |
| Redis | 6.0+ |
| RabbitMQ | 3.x |
| Nacos | 2.x |
| XXL-JOB Admin | 2.4+（月结关账调度） |

### 6.2 配置环境变量

复制 [.env.example](.env.example) 为 `.env`，填入实际的中间件连接信息与 JWT 密钥：

```bash
cp .env.example .env
```

关键字段：

```dotenv
NACOS_ADDR=127.0.0.1:8848
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=travel_reimburse
DB_USERNAME=root
DB_PASSWORD=your_password
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
RABBITMQ_HOST=127.0.0.1
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest
XXL_JOB_ADMIN_ADDR=http://127.0.0.1:8080/xxl-job-admin
JWT_SECRET=your_random_secret_at_least_32_chars
```

> ⚠️ `JWT_SECRET` 至少 32 字符，且 `tenant-user-service` 与 `gateway-service` 必须使用同一个值。

### 6.3 初始化数据库

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
mysql -u root -p travel_reimburse < travel-reimburse-backend/db/init.sql
```

### 6.4 启动后端

后端服务依赖 Nacos，请先启动 Nacos。建议按以下顺序启动各微服务：

1. `gateway-service`（:8080）
2. `tenant-user-service`（:8081）
3. `expense-core-service`（:8082）
4. `audit-flow-service`（:8083）
5. `finance-settle-service`（:8084）

编译：

```bash
cd travel-reimburse-backend
mvn clean compile -DskipTests
```

各服务通过 IDE 运行对应的 `*Application.java` 主类即可。

### 6.5 启动前端

```bash
cd travel-reimburse-ui
npm install
npm run dev
```

前端默认运行在 `http://localhost:3000`，通过 Vite 代理将 `/api` 转发至网关 `http://localhost:8080`。

### 6.6 访问接口文档

| 服务 | 文档地址 |
| --- | --- |
| 报销核心 | http://localhost:8082/doc.html |
| 审批流 | http://localhost:8083/doc.html |
| 财务结算 | http://localhost:8084/doc.html |

---

## 七、项目结构

```
travel-reimburse-saas
├── travel-reimburse-backend/          # 后端微服务
│   ├── common/                        # 公共模块
│   ├── gateway-service/               # 网关 (JWT + 限流)
│   ├── tenant-user-service/           # 租户用户服务
│   ├── expense-core-service/          # 报销核心服务
│   ├── audit-flow-service/            # 审批流服务
│   ├── finance-settle-service/        # 财务结算服务
│   │   └── src/main/resources/lua/    # Lua 脚本(预算/余额扣减)
│   └── db/init.sql                    # 数据库初始化脚本
├── travel-reimburse-ui/               # Vue3 前端
│   └── src/
│       ├── api/                       # 接口请求
│       ├── views/                     # 页面
│       ├── components/                # 组件
│       ├── store/                     # Pinia 状态
│       └── router/                    # 路由
├── .env.example                       # 环境变量示例
├── .gitignore
└── README.md
```

---

## 八、功能模块清单

### 后端

- **租户用户**：租户管理、部门管理、员工管理、登录鉴权、JWT 签发
- **报销核心**：出差申请、报销单录入、费用项管理、发票查验去重、企业级单据查询
- **审批流**：多级审批（部门主管→财务→总经理）、审批规则配置、审批超时提醒、操作时间线
- **财务结算**：银企直连付款、部门预算管控、月结关账、对账核销、统计报表、公司银行卡管理
- **网关**：统一路由、JWT 鉴权、令牌桶限流
- **公共**：全局异常处理、用户上下文、租户隔离、Redisson 分布式锁、JWT 工具、Redis 工具

### 前端

- **首页看板**：数据概览
- **差旅管理**：出差申请、我的报销单
- **审批中心**：我的待办、审批历史
- **企业管理**：部门、员工、出差单、报销单、审批规则、部门预算、付款管理
- **财务中心**：付款管理、银行账户、银行流水、月结关账、统计报表（部门排名/人员排名/类型分布/总览）
- **个人中心**：我的收入、个人资料
- **系统设置**：租户管理、权限管理、系统参数、操作日志

---

## 九、开发说明

### 9.1 Maven 镜像配置

`pom.xml` 显式声明了 ID 为 `maven-central-direct` 的仓库直连 Maven Central，避免被 `settings.xml` 中 `mirrorOf=central` 的华为云镜像拦截（Redisson 部分构件在华为云镜像同步不全）。

### 9.2 版本兼容注意

- Redisson 版本须使用 **3.32.0** 以兼容 Spring Boot 3.2.0
- Knife4j 使用 **4.5.0**（`knife4j-openapi3-jakarta-spring-boot-starter`），自带 springdoc-openapi 2.2.0
- 网关服务须排除 Redisson 依赖，避免与 WebFlux 冲突

### 9.3 Lua 脚本冷启动

预算扣减、银行余额扣减的 Lua 脚本实现了冷启动处理：当 Redis 中对应 key 缺失时，自动从 DB 回填初始值后再执行扣减，无需人工预热。

---

## 十、License

本项目仅供学习交流使用。
