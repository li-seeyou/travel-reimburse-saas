﻿# 云途智报 · 多租户企业差旅报销 SaaS 平台

> 基于 **Spring Boot 3.2 + Spring Cloud Alibaba 2022 + Vue 3** 的微服务架构差旅报销 SaaS 系统。
> 覆盖 **出差申请 → 报销录入（发票查重）→ 多级审批 → 银企直连付款 → 月结关账 → 对账报表** 全业务闭环。

| 维度 | 状态 |
|---|---|
| 后端 | Spring Boot 3.2 · JDK 17 · Spring Cloud 2023.0.0 · Spring Cloud Alibaba 2022.0.0.0 |
| 分布式 | Nacos · Redisson 3.32.0 · RabbitMQ · XXL-JOB 2.4.1（Seata 规划集成） |
| 数据 | MySQL 8.0 · MyBatis-Plus 3.5.5 · Redis 6+ |
| 前端 | Vue 3.4 · Vite 5 · Element Plus 2.6 · Pinia · ECharts 5 |
| 状态 | ✅ 核心业务闭环完成（出差/报销/审批/付款/关账/报表全链路打通） |

---

## 一、项目简介

「云途智报」是一个面向中大型企业的多租户差旅报销 SaaS 平台。系统围绕"出差申请 → 报销录入 → 发票查验 → 多级审批 → 银企直连付款 → 月结关账 → 对账报表"完整业务闭环，覆盖 5 个角色（平台管理员、企业管理员、部门主管、财务、普通员工）的协同流程。

后端按业务领域拆分为 5 个微服务（gateway / tenant-user / expense-core / audit-flow / finance-settle），通过 Nacos 注册发现 + RabbitMQ 异步消息 + OpenFeign 同步调用协作。核心难点在于：

- **多租户数据隔离**：所有业务表带 `tenant_id`，请求级 ThreadLocal 透传，绝不信任前端参数
- **多级审批规则匹配**：按金额区间动态匹配审批规则（小额免审、跳过部门审批、默认两级审批）
- **银企直连异步付款**：Redisson 防重 + MQ 解耦 + 模拟银行回调 + Lua 原子扣余额/预算
- **跨服务数据一致性**：当前用本地事务 + Feign 串行调用 + MQ 最终一致保证；规划引入 Seata AT 强化同步多写场景的强一致性（详见 [transaction.md](./docs/transaction.md)）
- **月结关账硬约束**：关账前所有单据必须走完终态，关账后 SUBMIT 拒绝但 APPROVE/PAY 放行（存量单走完）

前端基于 Vue 3 + Element Plus，按角色差异化渲染看板与菜单，支持移动端适配。

---

## 二、核心功能

### 2.1 业务闭环

```
出差申请 → 报销单录入 → 发票上传核验（查重）→ 多级审批 → 银行付款 → 月度关账 → 对账 → 统计 → 报表导出
```

### 2.2 角色功能矩阵（简版）

| 功能 | 平台管理员 | 企业管理员 | 部门主管 | 财务 | 普通员工 |
|---|:---:|:---:|:---:|:---:|:---:|
| 出差/报销申请 | ✗ | ✗ | ✓ | ✓ | ✓ |
| 一级审批（部门） | ✗ | ✗ | ✓ | ✗ | ✗ |
| 二级审批（财务） | ✗ | ✗ | ✗ | ✓ | ✗ |
| 付款管理 | ✗ | ✗ | ✗ | ✓ | ✗ |
| 月度关账 | ✓ | ✓ | ✗ | ✓ | ✗ |
| 审批规则/预算 | ✗ | ✓ | ✗ | ✗ | ✗ |
| 统计报表 | ✗ | ✗ | ✗ | ✓ | ✗ |
| 租户/权限管理 | ✓ | ✗ | ✗ | ✗ | ✗ |

> 完整角色权限矩阵与数据可见性见 [architecture.md](./docs/architecture.md)。

---

## 三、系统架构

```
travel-reimburse-backend
├── common                  # 公共模块：实体基类 / 工具 / 异常 / 拦截器 / RoleGuard / Redisson 锁
├── gateway-service         # 网关 :8080   —— JWT 鉴权 + Redis+Lua 令牌桶限流 + 路由转发
├── tenant-user-service     # 租户用户 :8081 —— 登录 / JWT 签发 / 租户 / 部门 / 员工 / 角色 / 菜单
├── expense-core-service    # 报销核心 :8082 —— 出差申请 / 报销单 / 发票查验查重
├── audit-flow-service      # 审批流 :8083  —— 多级审批 / 审批规则 / 超时提醒 / 时间线
└── finance-settle-service  # 财务结算 :8084 —— 付款 / 预算 / 月结关账 / 对账 / 统计 / 报表
```

**拆分原则**：按业务领域（DDD 思想）而非技术层拆分，每个服务可独立部署、独立扩容。

```
浏览器 → Vite:3000 → Gateway:8080
                      ├─ RateLimitFilter（order=-200，Redis+Lua 令牌桶，先于鉴权）
                      └─ JwtAuthFilter（order=-100，解析身份透传请求头）
                            → 业务服务
                                ├─ UserContextInterceptor（ThreadLocal 上下文，请求结束清理）
                                ├─ RoleGuard 角色校验
                                └─ Service（TenantSecurity 防租户注入）
                                      → MySQL / Redis / RabbitMQ
```

> 一次请求的完整链路、common 模块组件、技术栈选型理由详见 [architecture.md](./docs/architecture.md)。

---

## 四、核心技术亮点

> 每个亮点遵循「业务问题 → 技术难点 → 解决方案 → 为什么这样设计 → 最终行为」展开，完整说明见对应文档。

### 1. 多租户与数据隔离

实体层带 `tenant_id`、网关透传 `X-Tenant-Id`、ThreadLocal 恢复上下文、查询层强制 `eq(tenantId)`、`TenantSecurity` 覆盖前端伪造的 `tenantId`。**不信任前端参数是 SaaS 安全底线**。详见 [security.md](./docs/security.md)。

### 2. 跨服务数据一致性（含 Seata 规划）

按场景分类选型：同步多写用「本地事务 + Feign 串行 + 对账补偿」（规划 Seata AT 强化）；异步付款用「MQ + 状态机 + 幂等」；银行付款**不引入 Seata**（长事务会行锁雪崩）。详见 [transaction.md](./docs/transaction.md)。

### 3. 多级审批规则匹配（金额驱动）

`audit_rule` 表按金额区间匹配，三分支流转（小额免审 / 跳过部门审批 / 默认两级）。一级通过时**实时再查一次规则**，保证管理员中途改规则能生效。详见 [architecture.md](./docs/architecture.md#六多级审批规则匹配金额驱动)。

### 4. 银企直连异步付款（Redisson + MQ + Lua）

Redisson 防重点付款 + MQ 异步化 + 模拟银行回调 + Lua 原子扣余额/预算。**Lua 原子扣减**：`SELECT surplus → 判断 → UPDATE` 在并发下存在竞态，将"余额校验 + 扣减"合并为 Redis Lua 脚本中的一次原子操作，避免多个客户端在校验与扣减之间发生并发竞争。详见 [transaction.md](./docs/transaction.md#七银企直连异步付款redisson--mq--lua)。

### 5. 发票查重（Redis + DB 双层）

Redis 作为高频查重场景的快速路径，减少重复数据库查询；MySQL 唯一索引作为最终数据约束和 Redis 异常时的兜底；Redis 数据丢失或过期后可通过数据库查询恢复判断结果。详见 [database.md](./docs/database.md#五发票查重redis--db-双层)。

### 6. 月结关账硬约束 + 跨服务拦截

Redisson 锁防并发关账 + 乐观锁防双实例同时关账 + 硬约束校验当月单据状态。**关账后 SUBMIT 拒绝但 APPROVE/PAY 放行**——存量单走完流程，否则关账会把进行中的单据卡死。详见 [transaction.md](./docs/transaction.md#八月结关账硬约束--跨服务拦截)。

### 7. 网关 Redis + Lua 令牌桶限流

限流先于 JWT 鉴权（order=-200），保护认证过滤器本身；双层限流（全局 + 用户/IP）；Redis 异常 fail-open 放行，限流不变成业务故障源。详见 [architecture.md](./docs/architecture.md#七网关-redis--lua-令牌桶限流)。

---

## 五、快速启动

> 默认账号密码、服务器地址请参考根目录 [`.env.example`](./.env.example)，复制为 `.env` 后填入实际值。**生产环境必须通过环境变量注入，不要硬编码到配置文件或写进文档。**

### 5.1 中间件（Docker）

```
nacos:8848  mysql:3306  redis:6379  rabbitmq:5672  xxl-job-admin:8080
```

### 5.2 初始化数据库

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
mysql -u root -p travel_reimburse < travel-reimburse-backend/sql/travel_reimburse.sql
```

### 5.3 启动后端（按顺序）

```bash
cd travel-reimburse-backend && mvn clean compile -DskipTests
# 1. GatewayApplication          :8080
# 2. TenantUserApplication       :8081
# 3. ExpenseCoreApplication      :8082
# 4. AuditFlowApplication        :8083
# 5. FinanceSettleApplication    :8084（xxl-job 执行器 :9999）
```

### 5.4 启动前端

```bash
cd travel-reimburse-ui
npm install
npm run dev    # http://localhost:3000
```

### 5.5 Docker 一键部署

全栈已容器化，编排文件见 [`docker-compose.yml`](./docker-compose.yml)：

```bash
docker compose build && docker compose up -d
```

> 完整部署步骤、XXL-JOB 调度集成、环境变量说明见 [troubleshooting.md](./docs/troubleshooting.md)。

---

## 六、测试账号

> 密码统一 `123456`（仅 Demo，生产环境务必修改）

| 手机号 | 角色 | role_key | 数据范围 |
|---|---|---|---|
| 10000000000 | 平台管理员 | PLATFORM_ADMIN | 所有租户 |
| 13800138000 | 企业管理员 | ENTERPRISE_ADMIN | 本企业 |
| 13800138001 | 部门经理 | DEPT_MANAGER | 本部门（一级审批人） |
| 13800138002 | 普通员工 | EMPLOYEE | 自己 |
| 13800138003 | 财务人员 | FINANCE | 本企业（二级审批人 + 付款执行人） |

---

## 七、接口文档（Knife4j）

| 服务 | 地址 |
|---|---|
| tenant-user-service | http://localhost:8081/doc.html |
| expense-core-service | http://localhost:8082/doc.html |
| audit-flow-service | http://localhost:8083/doc.html |
| finance-settle-service | http://localhost:8084/doc.html |

> Gateway（WebFlux）不集成 Knife4j（Servlet 栈依赖冲突），各服务独立文档。生产环境应在网关层或 Nginx 限制访问。

---

## 八、文档导航

详细的设计文档位于 [`docs/`](./docs) 目录：

| 文档 | 内容 |
|---|---|
| [architecture.md](./docs/architecture.md) | 技术栈选型理由、微服务拆分、一次请求链路、角色权限矩阵、多级审批规则、网关限流、前端架构 |
| [security.md](./docs/security.md) | 多租户数据隔离、权限校验三层防线（前端守卫 / 网关 JWT / 后端 RoleGuard）、JWT 密钥一致性 |
| [transaction.md](./docs/transaction.md) | 跨服务一致性选型、Seata AT 规划方案、银企直连异步付款、月结关账硬约束、Lua 原子扣减 |
| [database.md](./docs/database.md) | 数据库表清单、通用字段约定、Redis Key 全量规范、发票查重 Redis+DB 双层方案 |
| [troubleshooting.md](./docs/troubleshooting.md) | 环境准备、部署步骤、XXL-JOB 集成、踩坑记录 |

后端子项目另有独立的 [travel-reimburse-backend/README.md](./travel-reimburse-backend/README.md)，记录后端模块结构与开发进度。

---

## License

本项目仅供学习交流使用。
