# 云途智报 · 多租户企业差旅报销 SaaS 平台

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

## 目录

- [一、项目简介](#一项目简介)
- [二、✨ 核心技术亮点](#二-核心技术亮点)
- [三、技术栈选型与理由](#三技术栈选型与理由)
- [四、系统架构](#四系统架构)
- [五、角色体系与功能矩阵](#五角色体系与功能矩阵)
- [六、权限校验体系（三层防线）](#六权限校验体系三层防线)
- [七、核心功能实现链路详解](#七核心功能实现链路详解)
- [八、分布式事务与数据一致性](#八分布式事务与数据一致性)
- [九、数据库设计](#九数据库设计)
- [十、Redis Key 规范](#十redis-key-规范)
- [十一、前端架构](#十一前端架构)
- [十二、部署与快速开始](#十二部署与快速开始)
- [十三、测试账号](#十三测试账号)
- [十四、开发注意事项（踩坑记录）](#十四开发注意事项踩坑记录)

---

## 一、项目简介

「云途智报」是一个面向中大型企业的多租户差旅报销 SaaS 平台。系统围绕"出差申请 → 报销录入 → 发票查验 → 多级审批 → 银企直连付款 → 月结关账 → 对账报表"完整业务闭环，覆盖 5 个角色（平台管理员、企业管理员、部门主管、财务、普通员工）的协同流程。

后端按业务领域拆分为 5 个微服务（gateway / tenant-user / expense-core / audit-flow / finance-settle），通过 Nacos 注册发现 + RabbitMQ 异步消息 + OpenFeign 同步调用协作。核心难点在于：

- **多租户数据隔离**：所有业务表带 `tenant_id`，请求级 ThreadLocal 透传，绝不信任前端参数
- **多级审批规则匹配**：按金额区间动态匹配审批规则（小额免审、跳过部门审批、默认两级审批）
- **银企直连异步付款**：Redisson 防重 + MQ 解耦 + 模拟银行回调 + Lua 原子扣余额/预算
- **跨服务数据一致性**：当前用本地事务 + Feign 串行调用 + MQ 最终一致保证；规划引入 Seata AT 强化同步多写场景的强一致性（详见第八章）
- **月结关账硬约束**：关账前所有单据必须走完终态，关账后 SUBMIT 拒绝但 APPROVE/PAY 放行（存量单走完）

前端基于 Vue 3 + Element Plus，按角色差异化渲染看板与菜单，支持移动端适配。

---

## 二、✨ 核心技术亮点

> 本章按"**业务问题 → 技术难点 → 解决方案 → 为什么这样设计 → 最终行为**"的范式展开，避免技术名词堆砌。

### 1. 多租户与数据隔离

**业务问题**：SaaS 模式下，A 公司员工绝对不能看到 B 公司的报销单，且管理员不能通过伪造 `tenantId` 参数访问其他租户数据。

**技术难点**：
- 每个请求都要带租户上下文，但 Controller 不应该重复写"取 tenantId → 拼到 WHERE 条件"模板代码
- 前端可能伪造任何参数，包括 `tenantId`
- 横向越权（同一租户内，员工 A 改员工 B 的报销单）同样要拦截

**解决方案**：
1. **实体层**：`TenantEntity` 基类，所有业务表实体继承，自带 `tenant_id` 列
2. **网关透传**：JWT 解析出 `tenantId` 后写入请求头 `X-Tenant-Id`，下游服务**不重新解析 JWT**
3. **请求级 ThreadLocal**：`UserContextInterceptor`（common 模块）从请求头恢复 `LoginUserContext`，请求结束 `finally` 清理，防止 Tomcat 线程池复用串租户
4. **查询层**：所有 MyBatis-Plus Wrapper 强制 `.eq(tenantId, LoginUserContext.getTenantId())`
5. **后端 RoleGuard 校验**：`TenantSecurity.resolveTenantId(frontendTenantId)`——管理员传参时校验合法性，普通用户**强制覆盖**为上下文租户

**为什么这样设计**：
- 不信任前端 `tenantId` 是 SaaS 系统的安全底线——前端只是"建议"，后端用 ThreadLocal 上下文覆盖
- 网关统一鉴权后下游不重复解析 JWT，节省每请求一次 RSA 计算
- ThreadLocal 在请求结束必须清理，否则 Tomcat 线程池复用会导致下个请求拿到上个人的租户 ID（这是踩过的坑）

**最终行为**：
- A 公司员工请求 `/expense/list?tenantId=99` → 后端实际查 `WHERE tenant_id = {A的tenantId}`，前端传的 99 被丢弃
- 员工 A 调 `/expense/update?empId=99`（试图改员工 B 的单据）→ 后端校验 `bill.empId != 当前用户` → 403

---

### 2. 跨服务数据一致性（含 Seata 规划方案）

**业务问题**：报销单审批通过时，需要跨 3 个服务完成一组强相关写入：

```
audit-flow 服务     → 更新 audit_record（审批记录：已通过）
expense-core 服务   → 更新 expense_bill（单据状态：→ PENDING_PAYMENT）
finance 服务        → 扣减 dept_budget（部门预算 used_amount += 金额）
finance 服务        → 创建 finance_payment（待付款记录 PENDING）
```

**技术难点**：
- 任一步骤失败，理想情况下其他步骤应全部回滚——否则会出现"审批记录已通过，但单据还是审批中"的脏数据
- 数据分散在 3 个服务的库，不能用单一数据库本地事务
- 业务代码不应侵入过多事务控制逻辑

**当前方案**：**本地事务 + Feign 串行调用 + 失败告警**

当前实现中，`auditBill` 方法在 audit-flow 服务用本地事务更新 `audit_record`，然后通过 Feign 顺序调用 expense-core 更新单据状态、finance 扣减预算并创建付款单。任一中途失败会留下不一致数据，目前依赖**人工对账补偿**（财务日终核对）+ 业务告警日志兜底。

**规划方案：Seata AT 模式**（详见第八章）：

```
              ┌────────────────────────────┐
              │  TC (Transaction Coordinator)│
              │  seata-server 独立部署      │
              │  存储模式：db（MySQL）      │
              │  注册中心：复用 Nacos       │
              └─────────┬──────────────────┘
                        │ 协调全局提交/回滚
   ┌────────────────────┼────────────────────┐
   ▼                    ▼                    ▼
audit-flow          expense-core          finance-settle
(TM + RM)            (RM)                 (RM)
```

规划在 `AuditRecordService.auditBill` 方法上加 `@GlobalTransactional` 注解，由 Seata 自动生成 undo_log 反向补偿。**异步付款场景仍保留 MQ 最终一致方案**（Seata 不适合长事务，银行调用 2-10s 会长时间持有行锁导致雪崩）。

**为什么这样设计**：
- 当前方案够用——审批失败的频率极低，人工对账成本可接受
- 引入 Seata 是规划优化方向，对业务**零侵入**——只加一个注解
- 不适合用 TCC（需要手写 try/confirm/cancel 三个方法，业务侵入大）
- 异步付款场景**始终用 MQ 最终一致**（Seata 不适合长事务）

**最终行为**：
- 当前：审批通过后跨服务多写顺序执行，中途失败留告警日志由财务对账补偿
- 规划：审批通过、预算扣减、付款单创建**要么全部成功，要么全部回滚**，全局事务 ID（XID）通过请求头在服务间透传

---

### 3. 多级审批规则匹配（金额驱动）

**业务问题**：报销单审批流程不能一刀板——
- 100 元的打车费不该走两级审批（浪费主管和财务时间）
- 5 万元的招待费必须经过财务审
- 部门主管无权审批自己提交的单据（避免合规风险）

**技术难点**：
- 规则按金额区间匹配，要支持"上限不封顶"
- 规则可能被管理员中途修改，已流转中的单据要按新规则判定还是旧规则？
- 提交时匹配一次，一级通过时还要再匹配一次（决定是否进入二级）

**解决方案**：`audit_rule` 表 + 实时查询匹配

```sql
SELECT need_dept_audit, need_finance_audit, free_audit_threshold
FROM audit_rule
WHERE tenant_id = ? AND biz_type = 1 AND status = 1 AND is_deleted = 0
  AND min_amount <= ?
  AND (max_amount IS NULL OR max_amount >= ?)
ORDER BY min_amount ASC LIMIT 1
```

**三分支流转**：

| 分支 | 条件 | 单据状态去向 | 后续动作 |
|---|---|---|---|
| ① 小额免审 | `amount ≤ free_audit_threshold` | → PENDING_PAYMENT(3) | Feign 调 finance 写 PENDING 付款记录 |
| ② 跳过部门审批 | `need_dept_audit = 0` | → LEVEL2_APPROVAL(2) | 直接创建 level=2 财务审批记录 |
| ③ 默认 | `need_dept_audit = 1` | → LEVEL1_APPROVAL(1) | 创建 level=1 部门主管审批记录 |

**为什么这样设计**：
- 一级通过时**实时再查一次规则**（而非用提交时的快照），保证管理员中途改规则能生效
- 规则无匹配时用默认规则（需部门 + 需财务），防止漏配规则导致单据卡死
- `max_amount` 支持为 NULL 表示不封顶，避免大额单据无规则可匹配

**最终行为**：
- 员工提交 200 元报销 → 直接进入待付款（跳过两级审批）
- 员工提交 5 万元报销 → 部门主管审批 → 财务审批 → 待付款
- 管理员修改规则后，进行中的单据下次流转按新规则判定

---

### 4. 银企直连异步付款（Redisson + MQ + Lua）

**业务问题**：财务点击"付款"按钮后，需要调用银行接口完成实际打款。银行接口响应慢（2-10 秒），且有可能失败需要重试。

**技术难点**：
- 同步调用银行会阻塞 HTTP 线程池，并发下服务雪崩
- 财务可能误点多次"付款"按钮，造成重复打款
- 银行回调时机不可控，可能延迟、可能重复推送
- 银行卡余额扣减必须原子（防超扣），部门预算扣减同理

**解决方案**：**Redisson 防重 + MQ 异步化 + 模拟银行 + Lua 原子扣减**

```
财务点付款
  └─ submitToBank(paymentId)
       ├─ DistributedLock.executeWithLock("lock:payment:{id}", 30s)  ← Redisson RLock
       │    └─ 并发第二笔 tryLock(0) 失败 → 直接返回"正在处理中"
       └─ 投递 BankTransferMessage → bank.transfer.queue
            ▼
       MockBankService（模拟银行消费者）
       ├─ 模拟银行处理延迟（1-3 秒）
       ├─ 95% 成功率（6 种失败原因池：余额不足/系统维护/账户冻结...）
       └─ 构造 BankCallbackMessage 投递 bank.callback.exchange
            ▼
       银行回调消费者
       ├─ 恢复租户上下文（消息体带 tenantId/empId → ThreadLocal，finally 清理）
       ├─ 成功 → processBankCallbackSuccess：
       │    ├─ Redisson 锁 lock:payment_cb:{id}（防 MQ 重复投递）
       │    ├─ 更新 pay_status=SUCCESS + 银行流水号
       │    ├─ tryDeductBankBalance：Lua 原子扣银行卡余额
       │    │    └─ Lua 失败 → 降级 DB 条件 UPDATE（balance >= amount）
       │    ├─ tryDeductBudget：Lua 原子扣部门预算
       │    └─ 报销单 → PAID(6) + 写银行流水台账
       └─ 失败 → processBankCallbackFail：
            ├─ pay_status=FAILED + fail_reason
            └─ 投递 30s 延迟重试消息
                 ├─ retryCount < 3 → 重新提交银行
                 └─ retryCount ≥ 3 → 通知财务人工介入
```

**为什么这样设计**：
- **不用 Seata**——银行调用是长事务（2-10s），Seata 全局事务长时间持有行锁会导致并发雪崩
- **Redisson 而非自研 SETNX+Lua**：自带看门狗续期、可重入、释放防误删，代码量少且经过大规模生产验证
- **Lua 原子扣减**：`SELECT surplus → 判断 → UPDATE` 在高并发下存在竞态（两个请求同时读到 surplus=100 各扣 80 → 超扣）；Redis 单线程执行 Lua 天然原子，QPS 10w+
- **MQ 手动 ACK**：消费失败 `basicNack(requeue=false)` 进死信，不无限重投
- **状态机驱动幂等**：消费前查 DB 最新状态，已变更的 ACK 丢弃，防重复消费

**最终行为**：
- 财务连点 10 次"付款"按钮，只有第一次成功提交银行
- 银行回调重复推送 3 次，付款单状态只更新一次
- 银行卡余额 100 元，并发打款 80 + 80，只有第一笔成功（Lua 校验后第二笔返回失败）
- 银行接口失败 3 次后自动通知财务，不再无限重试

---

### 5. 发票查重（Redis + DB 双层）

**业务问题**：同一张发票不能被报销两次。员工可能在多张报销单里重复使用同一发票。

**技术难点**：
- 每次提交报销单都要查重，DB 唯一索引查询在高并发下压力集中
- Redis 可能宕机或缓存过期，需要 DB 兜底
- 误删发票后要清理 Redis 标记，否则误拦合法重报

**解决方案**：

```
上传发票
  ├─ 快速路径：Redis EXISTS invoice:dedup:{tenantId}:{code}:{no}
  │    └─ 命中即"发票已报销"
  ├─ 兜底路径：Redis 未命中 → DB 查 invoice_info
  │    └─ DB 命中但 Redis 未命中 → 回填 Redis
  └─ Redis 异常 → 降级纯 DB 查重（可用性优先）
删除发票 → 同步 DEL Redis 标记
```

**为什么这样设计**：
- Redis 单 key 查询 ~1ms，DB 索引查询 ~10ms，10 倍差距
- 双层兜底保证 Redis 数据丢失期间不会漏判
- Key TTL 30 天与报销周期一致，过期自动清理

**最终行为**：员工在报销单 A 上传发票 X 后删除，再在报销单 B 重新上传发票 X → 系统允许（X 未实际入账）

---

### 6. 月结关账硬约束 + 跨服务拦截

**业务问题**：月末财务需要"关账"——锁定当月数据用于对账报表。关账后不能再提交/审批/付款当月新单据。

**技术难点**：
- 关账是跨服务约束（expense-core 的提交、audit-flow 的审批、finance 的付款都要被拦截）
- 不能让存量单据卡死（已经在审批中的单据要走完流程）
- 不能用 Seata（关账是状态变更 + 大量数据锁定，长事务不合适）

**解决方案**：
1. **Redisson 锁**：`lock:closing:{tenantId}:{month}` 防并发关账
2. **乐观锁**：`UPDATE ... WHERE status=开放` 防两台实例同时关账
3. **硬约束校验**：扫描当月单据状态，存在待提交/待审批/待付款/付款失败 → 拒绝关账并列出明细
4. **跨服务 Feign 拦截**：`MonthClosingClient.checkCanOperate(tenantId, month, opType)`
5. **操作类型差异化**：关账后 SUBMIT 拒绝，APPROVE/PAY 放行（存量单走完）

**为什么这样设计**：
- SUBMIT 是新增单据，关账后不应再有关账月新单
- APPROVE/PAY 是存量单据的尾续流程，必须走完否则数据卡死
- Feign 失败 fail-open（关账校验服务挂了不能阻断业务，宁可漏拦也不能拖垮全站）

**最终行为**：
- 关账月 = 2026-08，员工 8 月 31 日提交报销单 → 后端拒绝"该月份已关账"
- 关账前，财务看到当月还有 3 笔待付款单 → 关账失败并显示这 3 笔明细
- 关账后，3 笔待付款单继续走完付款流程，不被关账拦截

---

### 7. 网关 Redis + Lua 令牌桶限流

**业务问题**：网关是统一入口，要防御恶意刷接口（如自动化攻击登录、爬数据）。

**技术难点**：
- 限流必须先于 JWT 校验（未认证的恶意流量不能消耗鉴权资源）
- Redis 限流故障不能拖垮全站业务（限流本身不能成为单点故障）
- 需要全局 + 用户级双层限流

**解决方案**：

```
请求 → RateLimitFilter（order=-200，先于 JwtAuthFilter 的 -100）
  ├─ 白名单（/user/login、swagger）→ 放行
  ├─ 全局限流：rate_limit:global（令牌桶）
  ├─ 用户限流：rate_limit:user:{empId|ip}
  ├─ 超限 → 429 + Retry-After: 1
  └─ Redis 异常 → 降级放行（fail-open）
```

**令牌桶 Lua 核心逻辑**：

```lua
HMGET key tokens ts          -- 当前令牌数 + 上次补充时间
首次访问 → tokens = capacity  -- 桶满
elapsed = now - ts
tokens = min(capacity, tokens + elapsed * rate)   -- 按时间补充
tokens >= 1 ? tokens-1 返回放行 : 返回拒绝
HMSET key tokens ts + PEXPIRE 3000
```

**为什么这样设计**：
- 限流层故障 fail-open：限流是保护措施，不能变成业务故障源
- Lua 原子：`GET tokens → 判断 → SET tokens-1` 三步必须原子，否则并发下超放
- 动态配置存 Redis `sys:config:gateway:globalQps`，运维管控页可改，本地缓存 5 秒

**最终行为**：
- 单 IP 每秒请求 > 100 → 第 101 个请求收到 429
- Redis 宕机 → 全站业务不受影响（限流失效但业务可用）

---

## 三、技术栈选型与理由

### 3.1 后端技术栈

| 分类 | 技术 | 版本 | 用途 | 为什么选它 |
|---|---|---|---|---|
| 基础框架 | Spring Boot | 3.2.0 | 应用骨架、自动装配 | 行业标准，3.x 支持 JDK17 + GraalVM |
| JDK | Java | 17 | 运行时 | LTS 版本，支持 record/switch 表达式/密封类 |
| 微服务治理 | Spring Cloud | 2023.0.0 | 微服务协调 | 与 Spring Boot 3.2 官方匹配版本 |
| 注册/配置中心 | Spring Cloud Alibaba + Nacos | 2022.0.0.0 | 服务注册发现 + 动态配置 | 一个组件同时搞定注册和配置，运维成本低 |
| API 网关 | Spring Cloud Gateway | - | 路由/JWT 鉴权/限流统一入口 | 基于 WebFlux 非阻塞，性能远超 Zuul |
| ORM | MyBatis-Plus | 3.5.5 | 持久层 | 比 JPA 更可控的 SQL；自带分页/逻辑删除 |
| 数据库 | MySQL | 8.0 | 业务数据 | utf8mb4 支持完整中文；InnoDB 行锁支撑并发 |
| 缓存 | Redis (Lettuce) | 6.x+ | 限流/锁/缓存/查重/预算 | 单线程原子性 + Lua = 分布式原子操作事实标准 |
| 分布式锁 | Redisson | 3.32.0 | 付款/回调/关账防并发 | 自带看门狗续期、可重入、释放防误删。**版本必须 3.32.0**（兼容 Spring Boot 3.2） |
| 分布式事务 | **Seata** | **2.0+（规划集成）** | **跨服务强一致性保障** | AT 模式对业务零侵入，自动生成 undo_log 反向补偿；适合"审批通过→扣预算+建付款单"等同步多写场景。**当前实现用本地事务+Feign+对账补偿，异步付款场景仍保留 MQ 最终一致方案**（详见第八章） |
| 消息队列 | RabbitMQ | 3.x | 异步付款/延迟队列 | 原生支持 TTL + DLX 实现延迟消息（无需插件） |
| 任务调度 | XXL-JOB | 2.4.1 | 关账提醒定时任务 | 可视化控制台、支持手动触发、执行日志留存 |
| 接口文档 | Knife4j | 4.5.0 | OpenAPI3 文档 | 基于 springdoc-openapi 2.x，UI 比 Swagger 原生好用 |
| 工具库 | Hutool | 5.8.23 | 通用工具 | 减少重复轮子 |
| JSON | Fastjson2 | 2.0.43 | 序列化 | 性能优于 Jackson |
| JWT | JJWT | 0.12.3 | 无状态令牌签发/校验 | 微服务下无状态认证标准 |
| Excel | EasyExcel | - | 报表导出 | 阿里出品，流式读写大数据量不 OOM |
| RPC | OpenFeign | - | 服务间调用 | 声明式 HTTP 客户端，配合 Nacos 负载均衡 |

### 3.2 前端技术栈

| 分类 | 技术 | 版本 | 用途 | 为什么选它 |
|---|---|---|---|---|
| 框架 | Vue | 3.4 | 视图层 | Composition API 逻辑复用更优 |
| 构建 | Vite | 5 | 开发/构建 | 冷启动毫秒级、HMR 极快 |
| UI 组件 | Element Plus | 2.6 | 组件库 | Vue3 生态最成熟的中文组件库 |
| 状态管理 | Pinia | 2.1 | 全局状态 | Vue3 官方推荐 |
| 路由 | Vue Router | 4.3 | SPA 路由 | `meta.roles` 天然适合前端 RBAC |
| HTTP | Axios | 1.6 | 请求库 | 拦截器机制统一处理 token 注入 |
| 图表 | ECharts | 5.5 | 数据可视化 | 财务统计（趋势/排行/分布）必需 |
| 日期 | Day.js | 1.11 | 日期处理 | 2KB 替代 Moment.js |

### 3.3 中间件部署拓扑

```
Linux 服务器 (192.168.100.131) —— Docker 容器
├── nacos        :8848   注册中心 + 配置中心
├── mysql        :3306   travel_reimburse（业务库）+ xxl_job（调度库）
├── redis        :6379   密码 123456
├── rabbitmq     :5672   guest/guest
└── xxl-job-admin:8080   accessToken=xxl-job-token-2026

Windows 开发机（IDEA 启动）
├── gateway-service         :8080
├── tenant-user-service     :8081
├── expense-core-service    :8082
├── audit-flow-service      :8083
├── finance-settle-service  :8084（含 xxl-job 执行器 :9999）
└── travel-reimburse-ui     :3000（Vite Dev Server）

规划新增（Seata 集成后）
└── seata-server            :8091   存储模式 db，注册到 Nacos
```

---

## 四、系统架构

### 4.1 微服务模块划分

```
travel-reimburse-backend
├── common                  # 公共模块：实体基类/工具/异常/拦截器/RoleGuard/Redisson 锁
├── gateway-service         # 网关 :8080   —— JWT 鉴权 + Redis+Lua 令牌桶限流 + 路由转发
├── tenant-user-service     # 租户用户 :8081 —— 登录/JWT 签发/租户/部门/员工/角色/菜单
├── expense-core-service    # 报销核心 :8082 —— 出差申请/报销单/发票查验查重
├── audit-flow-service      # 审批流 :8083  —— 多级审批/审批规则/超时提醒/时间线
└── finance-settle-service  # 财务结算 :8084 —— 付款/预算/月结关账/对账/统计/报表
```

**拆分原则**：按业务领域（DDD 思想）而非技术层拆分。每个服务可独立部署、独立扩容（如审批高峰只扩 audit-flow）。报销/出差/审批/付款虽然数据有关联，但通过 Feign（同步调用）+ MQ（最终一致）协作，规划集成 Seata 后再补充强一致保障。

### 4.2 一次请求的完整链路

```
浏览器
  │  Authorization: Bearer {jwt}
  ▼
Vite Dev Server :3000（/api 前缀代理）
  ▼
Gateway :8080
  │ ① RateLimitFilter（order=-200，先于鉴权）
  │    Redis+Lua 令牌桶：全局QPS(默认1000) + 用户/IP QPS(默认100)
  │    Redis 异常 → fail-open 放行
  │ ② JwtAuthFilter（order=-100）
  │    校验 JWT 签名/有效期 → 解析出用户身份
  │    透传请求头：X-Emp-Id / X-Tenant-Id / X-Role-Key / X-Emp-Name / X-Token / X-Dept-Id
  │ ③ 按路由规则 StripPrefix 后转发（lb://service-name 经 Nacos 负载均衡）
  ▼
业务服务（如 expense-core-service :8082）
  │ ④ UserContextInterceptor（common 模块）
  │    解析网关透传的头 → 写入 LoginUserContext（ThreadLocal）
  │    请求结束清理 ThreadLocal（防止线程池复用导致串号）
  │ ⑤ Controller → RoleGuard 手动角色校验（如 requireBusinessOrAdmin()）
  │ ⑥ Service 业务逻辑（TenantSecurity 防租户注入 + MyBatis-Plus 查询）
  │ ⑦ 统一响应 Result<T> + 全局异常处理器
  ▼
MySQL / Redis / RabbitMQ
```

### 4.3 common 模块关键组件

| 组件 | 文件 | 职责 |
|---|---|---|
| LoginUserContext | `common/.../utils/LoginUserContext.java` | ThreadLocal 保存当前用户（empId/tenantId/roleKey/deptId/empName） |
| UserContextInterceptor | `common/.../interceptor/UserContextInterceptor.java` | 从请求头恢复用户上下文，请求结束后清理 ThreadLocal |
| TenantEntity | `common/.../entity/TenantEntity.java` | 实体基类，自带 `tenant_id` 字段 |
| RoleGuard | `common/.../security/RoleGuard.java` | 角色守卫，7 种校验方法 |
| TenantSecurity | `common/.../security/TenantSecurity.java` | `resolveTenantId()` 防前端伪造；`validateRecordAccess()` 校验数据归属 |
| DistributedLock | `common/.../utils/DistributedLock.java` | Redisson RLock 封装：`executeWithLock(key, leaseMs, supplier)` |
| JwtUtil | `common/.../utils/JwtUtil.java` | 签发/解析 JWT，claims 含 tid/tname/emp/phone/role/rname/did |
| RedisUtil | `common/.../utils/RedisUtil.java` | Redis 操作工具类 |
| 全局异常处理 | `common/.../exception/` | BusinessException + @RestControllerAdvice 统一转 Result |

---

## 五、角色体系与功能矩阵

系统共 **5 个角色**（role_key），数据来源 `sys_employee.role_key` + `sys_role` 表：

| 功能 | PLATFORM_ADMIN<br>平台管理员 | ENTERPRISE_ADMIN<br>企业管理员 | DEPT_MANAGER<br>部门主管 | FINANCE<br>财务 | EMPLOYEE<br>普通员工 |
|---|:---:|:---:|:---:|:---:|:---:|
| 首页看板 | 全租户概览 | 企业概览 | 部门待审批+快捷入口 | 财务待办+付款趋势 | 我的待办+快捷入口 |
| 出差申请 | ✗ | ✗ | ✓ | ✓ | ✓ |
| 报销申请 | ✗ | ✗ | ✓ | ✓ | ✓ |
| 出差审批（level=1） | ✗ | ✗ | ✓（本部门） | ✗ | ✗ |
| 报销审批（level=1） | ✗ | ✗ | ✓（本部门） | ✗ | ✗ |
| 报销审批（level=2） | ✗ | ✗ | ✗ | ✓ | ✗ |
| 员工管理 | 全部租户 | 本企业 | 本部门 | ✗ | ✗ |
| 部门管理 | ✗ | ✓ | ✗ | ✗ | ✗ |
| 审批规则配置 | ✗ | ✓ | ✗ | ✗ | ✗ |
| 预算管理 | ✗ | ✓ | ✗ | ✗ | ✗ |
| 付款管理 | ✗ | ✗ | ✗ | ✓ | ✗ |
| 月度关账 | ✓ | ✓ | ✗ | ✓（执行人） | ✗ |
| 统计报表 | ✗ | ✗ | ✗ | ✓ | ✗ |
| 租户管理 | ✓ | ✗ | ✗ | ✗ | ✗ |
| 权限菜单管理 | ✓ | ✗ | ✗ | ✗ | ✗ |

### 审批级别与角色的映射

| audit_record.audit_level | 审批人角色 | 对应业务 |
|---|---|---|
| 1 | DEPT_MANAGER（部门主管） | 报销单一级审批 / 出差申请审批（唯一一级，通过即终态） |
| 2 | FINANCE（财务） | 报销单二级审批 |
| 3 | ENTERPRISE_ADMIN（总经理，预留） | 三级审批（当前未启用） |

### 待审批列表的数据可见性

| 当前角色 | 可见范围 |
|---|---|
| ENTERPRISE_ADMIN / PLATFORM_ADMIN | 全部审批记录 |
| FINANCE | 仅 `audit_level=2`（财务审批） |
| DEPT_MANAGER | 仅 `audit_level=1` 且 `dept_id=自己部门` |
| EMPLOYEE | 仅 `audit_emp_id=自己` |

---

## 六、权限校验体系（三层防线）

系统采用 **前端路由守卫 → 网关 JWT → 后端 RoleGuard** 三层防线，任何一层被绕过，下一层依然拦截。

### 6.1 第一层：前端路由守卫（用户体验层）

**文件**：`travel-reimburse-ui/src/router/index.js`

```
router.beforeEach
  ├─ to.meta.requiresAuth === false → 直接放行（登录页）
  ├─ 无 token → 跳转 /login
  ├─ Pinia 无 userInfo（页面刷新后）→ await getUserInfo() 从后端拉取
  ├─ allowedRoles = to.meta.roles
  │   ├─ 无 roles 限制 → 放行
  │   ├─ userRole ∈ roles → 放行
  │   └─ 否则 → 重定向 /home（兜底页）
```

**路由 meta.roles 示例**：

```js
{ path: '/finance', meta: { roles: ['FINANCE'] }, children: [
  { path: '/finance/payment',  meta: { roles: ['FINANCE'] } },
  { path: '/finance/month-closing', meta: { roles: ['FINANCE', 'ENTERPRISE_ADMIN', 'PLATFORM_ADMIN'] } }
]}
{ path: '/system', meta: { roles: ['PLATFORM_ADMIN'] } }   // 租户管理/参数
{ path: '/audit/travel', meta: { roles: ['DEPT_MANAGER'], bizType: 2 } }  // 出差审批
{ path: '/audit/expense', meta: { roles: ['DEPT_MANAGER', 'FINANCE'], bizType: 1 } }
```

> 前端权限只是体验层——直接输 URL 会被守卫拦，改本地代码伪造则被后两层拦截。

### 6.2 第二层：网关 JWT 鉴权（入口防线）

**文件**：`gateway-service/.../filter/JwtAuthFilter.java`（order=-100）

```
请求到达网关
  ├─ 白名单路径（/user/login、/user/sendCode、/user/resetPassword、/actuator、/swagger 等）→ 放行
  ├─ 取 Authorization: Bearer {token}
  │   ├─ 缺失 → 401
  │   ├─ JwtUtil 解析失败/过期 → 401
  │   └─ 校验通过 → 解析 claims：
  │        emp(tid)/tenantId(tid)/roleKey(role)/empName/phone/deptId(did)
  │      将用户身份写入请求头透传下游：
  │        X-Emp-Id / X-Tenant-Id / X-Role-Key / X-Emp-Name / X-Token / X-Dept-Id
  ▼
下游服务永远信任网关透传的头
```

**JWT Payload**：`tid`(tenantId) / `tname`(租户名) / `emp`(empId) / `phone` / `role`(roleKey) / `rname`(角色名) / `did`(deptId)，有效期 12 小时。

### 6.3 第三层：后端 RoleGuard（最终防线）

**文件**：`common/.../security/RoleGuard.java`，全部基于 `LoginUserContext.getRoleKey()` 判断。

| 方法 | 允许角色 | 典型使用场景 |
|---|---|---|
| `requirePlatformAdmin()` | PLATFORM_ADMIN | 租户管理、权限菜单管理 |
| `requireEnterpriseAdmin()` | ENTERPRISE_ADMIN | 保存/删除审批规则 |
| `requireEnterpriseOrPlatformAdmin()` | 企业+平台管理员 | 菜单管理接口 |
| `requireBusinessOrAdmin()` | 业务角色 + 管理员 | `/role/all` 角色下拉 |
| `requireAuditRole()` | DEPT_MANAGER / FINANCE | 审批操作 |
| `requireFinanceOrEnterpriseAdmin()` | FINANCE / ENTERPRISE_ADMIN | 财务相关接口 |

**使用方式为手动调用**（而非 AOP 注解），例如 `RoleController`：

```java
@GetMapping("/all")
public Result<List<Role>> all() {
    RoleGuard.requireBusinessOrAdmin();   // 业务角色或管理员才可拉取角色列表
    return Result.ok(roleMapper.selectList(null));
}
```

### 6.4 租户隔离与防越权（TenantSecurity）

**多租户三层隔离**：

1. **实体层**：所有业务表继承 `TenantEntity`，自带 `tenant_id` 列
2. **查询层**：所有查询 Wrapper 强制 `eq(tenantId, ...)`，值来自 `LoginUserContext.getTenantId()`，**绝不信任前端传的 tenantId**
3. **校验层**：`TenantSecurity.resolveTenantId(frontendTenantId)`——管理员传参时校验合法性，普通用户强制覆盖为上下文租户；`validateRecordAccess(recordTenantId)`——查出的数据若不属于当前租户直接拒绝

---

## 七、核心功能实现链路详解

### 7.1 登录认证链路

```
① 前端 POST /user/login {phone, password}
② EmployeeService.login：
   a. 按 phone 查 sys_employee → 不存在报"用户不存在"
   b. status=0 → "账号已被禁用"
   c. PasswordUtil.verify（兼容 BCrypt 与 MD5 两种存量格式）
   d. 查 sys_role 取 roleKey/roleName → 角色未配置则拒绝登录
   e. 查 platform_tenant 取租户名
   f. JwtUtil.generateToken(empId, tenantId, tenantName, empName, phone, roleKey, ...)
   g. getMenusByRole(roleKey) 按角色生成菜单树
③ 返回 LoginVO { token, userInfo:{empId, tenantId, empName, roleKey, deptId, menus[]} }
④ 前端 Pinia 存 token 到 localStorage，userInfo 到 store
⑤ 后续所有请求 axios 拦截器自动加 Authorization: Bearer {token}
```

### 7.2 报销单状态机（BillStatusEnum）

```
0 DRAFT(草稿) ──提交──► 1 LEVEL1_APPROVAL(一级审批中)
                              │ 主管通过且需财务
                              ▼
                        2 LEVEL2_APPROVAL(二级审批中)
                              │ 财务通过
                              ▼
                        3 PENDING_PAYMENT(待付款) ──付款成功──► 6 PAID(已付款)
任何审批中 ──驳回──► 4 REJECTED(已驳回) ──编辑重提──► 回到 1（重新匹配规则）
                        5 CANCELLED(已作废)
```

### 7.3 多级审批流转（auditBill 全逻辑）

**涉及文件**：`audit-flow-service/.../service/AuditRecordService.java`

```
auditBill(auditRecordId, result, opinion)
  │
  ├─ 前置校验
  │   ├─ 审批记录不存在 → 报错
  │   ├─ audit_result 非 NULL → "该记录已审批，不可重复操作"（幂等）
  │   ├─ 审批人身份：audit_emp_id 与当前用户比对
  │   │    └─ 例外：FINANCE/ENTERPRISE_ADMIN/PLATFORM_ADMIN 可强批任意记录
  │   └─ 关账检查：Feign 调 MonthClosingClient.checkCanOperate(..., "APPROVE")
  │        └─ 业务规则：关账后【允许】继续审批（存量单不被卡死）
  │
  ├─ 写审批记录：audit_result / audit_opinion / audit_time
  │
  ├─ 计算流转目标（bizType=1 报销单）
  │   ├─ result=1 且 level=1：
  │   │   ├─ 再查 matchRule(tenantId, 1, amount).needFinanceAudit
  │   │   ├─ 需要财务 → createNextLevel=true，单据 → LEVEL2_APPROVAL(2)
  │   │   └─ 不需要财务 → 单据 → PENDING_PAYMENT(3)（终态）
  │   ├─ result=1 且 level=2 → 单据 → PENDING_PAYMENT(3)（终态）
  │   └─ result=2（驳回，任意级）→ 单据 → REJECTED(4)
  │
  ├─ 终态通过时（result=1 且 !createNextLevel）三连动作：
  │   ├─ updateDeptBudget：dept_budget.used_amount += 金额（Feign 调 finance）
  │   ├─ createFinancePayment：finance_payment 插 PENDING(0) 记录（Feign 调 finance）
  │   └─ updateBillStatus：expense_bill → PENDING_PAYMENT(3)（Feign 调 expense-core）
  │       └─ 当前实现：Feign 串行调用 + 失败告警日志，由财务对账补偿
  │       └─ 规划优化：用 Seata @GlobalTransactional 包裹，任一失败全部回滚（详见第八章）
  │
  ├─ createNextLevel=true 时：
  │   ├─ 防孤儿校验：单据当前状态必须是 LEVEL2_APPROVAL，否则跳过（防重复消费）
  │   ├─ 查租户 FINANCE 角色员工作为审批人
  │   ├─ 插入 level=2 审批记录
  │   └─ sendAuditTimeoutMessage：投递 24h 超时提醒延迟消息
  │
  └─ 通知申请人（sendAuditResultNotification）
      ├─ 仅终态推送：一级通过进入二级【不通知】（避免打扰）
      ├─ 终态通过 → TYPE_NOTIFY「报销单已审批通过，请等待财务付款」
      └─ 驳回 → TYPE_REMIND「已被驳回，请根据驳回原因调整后重新提交」
```

### 7.4 审批超时提醒（RabbitMQ TTL + DLX 延迟队列）

**为什么用 TTL+DLX 而不是延迟插件/定时轮询**：RabbitMQ 原生支持无需装插件；相比 DB 轮询方案，无扫描开销、精度高（秒级）、天然分布式。

```
auditBill 创建二级记录后
  └─ convertAndSend(audit.timeout.delay.exchange, message)
       ▼
  audit.timeout.delay.queue（消息 TTL = 24h）
       │  到期无人消费 → 变成死信(Dead Letter)
       ▼
  x-dead-letter-exchange 绑定的 handle.exchange
       ▼
  handle.queue
       ▼
  AuditTimeoutConsumer 手动消费：
    ├─ 恢复租户上下文（消息体带 tenantId/empId 写入 LoginUserContext，处理完清理）
    ├─ 查 audit_record.audit_result：
    │   ├─ 非 NULL（已审批）→ ACK 静默丢弃【幂等关键】
    │   └─ NULL（仍未审批）→ 发 SysNotification(TYPE_REMIND) 给审批人 → ACK
    └─ 业务异常 → basicNack(requeue=false) 进死信，不无限重投
```

### 7.5 银企直连异步付款

**涉及文件**：
- `finance-settle-service/.../service/FinancePaymentService.java`
- `finance-settle-service/.../service/MockBankService.java`
- `finance-settle-service/.../mq/BankCallbackConsumer.java`
- `finance-settle-service/src/main/resources/lua/bank_balance_deduct.lua`

详见 [✨ 核心技术亮点 §4](#4-银企直连异步-付款redisson--mq--lua)。

### 7.6 预算管控（Lua 原子扣减）

**涉及文件**：
- `finance-settle-service/.../service/BudgetService.java`
- `finance-settle-service/src/main/resources/lua/budget_deduct.lua`
- `finance-settle-service/.../config/RedisScriptConfig.java`（脚本预加载）

**Lua 脚本逻辑**（budget_deduct.lua）：

```
1. GET budget:surplus:{tenantId}:{deptId}:{month}
2. key 不存在（冷启动）→ 不报错，返回特殊标记
   └─ Java 侧发现后从 DB dept_budget 回填 Redis 初始值，再重试脚本
3. surplus < amount → 返回失败（预算不足）
4. SET surplus - amount → 返回成功
```

**数据一致性**：Lua 成功后仍执行 DB `UPDATE dept_budget`（Redis 是快速判断层，DB 是事实层）；Redis 异常时降级为 DB 条件 UPDATE `WHERE surplus_amount >= ?`（利用行锁原子性）。

### 7.7 月结关账

**涉及文件**：
- `finance-settle-service/.../service/MonthClosingService.java`
- `finance-settle-service/.../job/MonthClosingNotifyJob.java`（@XxlJob("monthClosingNotifyJob")）
- `finance-settle-service/.../feign/MonthClosingClient.java`（供其他服务调用）

详见 [✨ 核心技术亮点 §6](#6-月结关账硬约束--跨服务拦截)。

### 7.8 通知机制（sys_notification）

| 场景 | 接收人 | 类型 | 触发点 |
|---|---|---|---|
| 报销单/出差单**终态通过** | 申请人 | NOTIFY | auditBill isFinal=true |
| 报销单/出差单**驳回** | 申请人 | REMIND | auditBill result=2 |
| 审批超 24h 未处理 | 审批人 | REMIND | AuditTimeoutConsumer |
| 付款重试 3 次仍失败 | 财务 | REMIND | PaymentRetryConsumer |
| 关账日临近（-3/-1/当天） | 本租户所有 FINANCE | REMIND | XXL-JOB |

**降噪设计**：一级通过进入二级**不通知**申请人（中间态静默）；财务新二级审批任务**不通知**（首页"财务待办"卡片已实时展示，再推送属噪音）。

### 7.9 网关限流

详见 [✨ 核心技术亮点 §7](#7-网关-redis--lua-令牌桶限流)。

### 7.10 首页看板（按角色差异化）

| 角色 | 看板内容 |
|---|---|
| EMPLOYEE | 我的待办（驳回请修改等，link 跳转对应页面）+ 系统通知 + 快捷入口 |
| DEPT_MANAGER | 待审批列表（出差/报销分开展示，link 分别跳 `/audit/travel?bizType=2`、`/audit/expense?bizType=1`）+ 快捷入口 |
| FINANCE | 财务待办（待审批单据数+列表）+ 近 6 个月付款趋势图（ECharts 双 Y 轴）+ KPI |
| ENTERPRISE_ADMIN | 企业总览（单据量/金额/预算使用率） |
| PLATFORM_ADMIN | 全租户概览 |

**前端权限细节**：`handleApproval(todo)` 按 `todo.link` 动态跳转（报销待办→报销审批页，出差待办→出差审批页，不写死路由）。

---

## 八、分布式事务与数据一致性

系统跨服务的写操作存在多种形态，**单一方案不能覆盖所有场景**。本系统当前采用 **本地事务 + Feign 串行调用 + MQ 最终一致性 + 失败告警**的组合策略，规划集成 Seata 强化同步多写场景的强一致性。

### 8.1 跨服务写操作分类与方案选型

| 场景 | 跨服务动作 | 一致性要求 | 当前选型 | 规划优化 |
|---|---|---|---|---|
| ① 报销审批通过 | audit-flow 更新 audit_record + expense-core 更新 bill 状态 + finance 扣预算 + finance 建付款单 | **强一致**（理想） | 本地事务 + Feign 串行 + 失败告警 + 财务对账补偿 | **Seata AT**（全 DB 操作、事务时长可控 < 5s） |
| ② 免审报销单写财务台账 | expense-core → Feign → finance 创建 PENDING 付款单 | 弱一致可接受 | **本地事务 + 失败告警** | 不优化（失败可手工补录） |
| ③ 银企直连付款 | finance 投递 MQ → 银行处理（2-10s）→ 回调扣余额/预算 | **最终一致** | **MQ + 状态机 + 幂等** | **不引入 Seata**（银行长事务会行锁雪崩） |
| ④ 关账校验 | expense-core/audit-flow → Feign → finance.checkCanOperate | 弱一致可接受 | **fail-open** | 不优化（业务要求 fail-open） |
| ⑤ 月结关账锁定 | finance 锁定当月单据 + 汇总对账 | 强一致 | **Redisson 锁 + 本地事务** | Seata AT 强化（可选） |
| ⑥ 付款失败重试 | MQ 重试消息 → 重新提交银行 → 更新状态 | 最终一致 | **MQ 延迟队列 + 状态机** | 不优化（重试语义与 Seata 不匹配） |

### 8.2 当前实现：本地事务 + Feign 串行 + 对账补偿（场景 ①）

**当前 `AuditRecordService.auditBill` 的实现**：

```java
@Transactional  // 仅本地事务
public void auditBill(Long auditRecordId, Integer result, String opinion) {
    // 1. 本地事务：更新审批记录（audit-flow 库）
    auditRecordMapper.updateById(auditRecord);

    // 2. 跨服务 Feign 串行调用（不在同一事务内）
    expenseBillClient.updateStatus(billId, PENDING_PAYMENT);   // 调 expense-core
    budgetClient.tryDeductBudget(tenantId, deptId, month, amount);  // 调 finance
    financePaymentClient.createPayment(bill);  // 调 finance

    // 任一步骤抛异常 → 本地事务回滚 audit_record，但下游服务的数据已写入
    // 当前依赖：财务日终对账补偿 + 告警日志
}
```

**当前方案的局限**：
- audit_record 已更新为"通过"但下游 Feign 调用失败 → 留下不一致数据
- 业务容忍度：审批失败频率极低（每天个位数），且金额有偏差时财务对账会立即发现
- 故障演练：手工在数据库修正状态即可恢复

### 8.3 规划方案：Seata AT 模式（强化场景 ①⑤）

**部署架构（规划）**：

```
              ┌────────────────────────────┐
              │  TC (Transaction Coordinator)│
              │  seata-server :8091         │
              │  存储模式：db（MySQL seata 库）│
              │  注册中心：复用 Nacos         │
              └─────────┬──────────────────┘
                        │ 协调全局提交/回滚
   ┌────────────────────┼────────────────────┐
   ▼                    ▼                    ▼
audit-flow          expense-core          finance-settle
(TM + RM)            (RM)                 (RM)
```

**TM/RM 职责**：

| 角色 | 服务 | 职责 |
|---|---|---|
| TM（事务发起者） | audit-flow | `@GlobalTransactional` 注解开启全局事务，生成 XID |
| RM（资源管理者） | audit-flow / expense-core / finance | 业务 SQL 执行前后自动生成 undo_log，分支事务注册到 TC |
| TC（事务协调者） | seata-server | 独立部署，维护全局事务状态，协调各 RM 提交/回滚 |

**XID 传播**：OpenFeign 拦截器自动将 XID 注入 HTTP 请求头 `Seata-XID`，下游服务从请求头恢复 XID 加入全局事务。

**undo_log 表 DDL**（每个业务服务库各自维护）：

```sql
CREATE TABLE undo_log (
  branch_id     BIGINT      NOT NULL COMMENT '分支事务ID',
  xid           VARCHAR(128) NOT NULL COMMENT '全局事务ID',
  context       VARCHAR(128) NOT NULL COMMENT '上下文',
  rollback_info LONGBLOB    NOT NULL COMMENT '回滚镜像（before/after image）',
  log_status    INT         NOT NULL COMMENT '状态',
  log_created   DATETIME(6) NOT NULL,
  log_modified  DATETIME(6) NOT NULL,
  UNIQUE KEY ux_undo_log (xid, branch_id)
);
```

**规划的全局事务边界**：

```java
@GlobalTransactional(timeoutMsec = 60000, rollbackFor = Exception.class)  // ← 新增注解
@Transactional
public void auditBill(Long auditRecordId, Integer result, String opinion) {
    auditRecordMapper.updateById(auditRecord);   // 自动生成 undo_log
    expenseBillClient.updateStatus(billId, PENDING_PAYMENT);  // XID 透传
    budgetClient.tryDeductBudget(tenantId, deptId, month, amount);
    financePaymentClient.createPayment(bill);
    // 任一失败 → 全局回滚，所有 RM 根据 undo_log 自动反向补偿
}
```

**自动反向补偿机制**：
1. 业务 SQL 执行前：Seata JDBC 代理拦截，生成 `before_image`（前镜像）
2. 业务 SQL 执行后：生成 `after_image`（后镜像）
3. 前后镜像序列化写入 `undo_log` 表
4. 全局事务**提交**：TC 通知各 RM 异步删除 undo_log（业务无感）
5. 全局事务**回滚**：TC 通知各 RM 根据 before_image **自动反向生成补偿 SQL** 并执行

**为什么选 AT 而非 TCC**：AT 对业务零侵入（只加注解）；TCC 需手写 try/confirm/cancel 三方法，业务侵入大。

### 8.4 当前已落地的最终一致性方案（场景 ②③④⑥）

异步场景的通用范式：**本地事务 + MQ 投递 + 消费端幂等 + 状态机驱动**。

```
生产端（如审批服务 auditBill）
  ├─ @Transactional 本地事务：更新 audit_record + 更新 expense_bill
  ├─ 事务提交后投递 MQ 消息（带 tenantId/empId/billId 等业务标识）
  └─ 投递失败仅告警不回滚（消息可由对账任务补偿）

消费端（如付款回调消费者）
  ├─ 恢复租户上下文（ThreadLocal 写入 → finally 清理）
  ├─ 消费前查 DB 最新状态：
  │   ├─ 状态已变更（已被处理）→ ACK 丢弃【幂等关键】
  │   └─ 状态符合预期 → 执行业务 + ACK
  ├─ 业务异常 → basicNack(requeue=false) 进死信（不无限重投）
  └─ 死信兜底：人工介入或告警
```

**为什么异步场景不引入 Seata**：
- 银行调用 2-10 秒，Seata 全局事务会**长时间持有行锁**，并发场景下直接雪崩
- 重试场景需要"失败 N 次后告警"的语义，Seata 是"一次失败整体回滚"，不匹配
- MQ 天然异步、解耦、可重投，与状态机配合更灵活

### 8.5 Seata 不适合的场景（明确边界）

| 场景 | 不引入 Seata 的原因 | 当前方案 |
|---|---|---|
| 银行付款（场景 ③） | 银行调用 2-10s，Seata 全局事务长时间持有行锁，并发场景雪崩 | MQ + 状态机 |
| 付款重试（场景 ⑥） | 重试语义"失败 N 次告警"与 Seata"一次失败回滚"不匹配 | MQ 延迟队列 |
| 关账校验（场景 ④） | 是查询非写入，且 fail-open 是业务要求 | Feign + try/catch |
| 免审台账写入（场景 ②） | 失败可手工补录，不阻断主流程 | 本地事务 + warn |

### 8.6 一致性保证总览

```
强一致（规划 Seata AT）           最终一致（已落地 MQ + 状态机）
├─ 审批通过多写                   ├─ 银行付款异步
├─ 关账锁定                      ├─ 付款失败重试
└─ 内部多表同步更新              └─ 跨服务异步通知

弱一致（已落地 fail-open/告警）    原子操作（已落地 Lua/Redisson 锁）
├─ 关账校验失败放行              ├─ 预算扣减（Lua 脚本）
├─ 免审台账失败补录              ├─ 付款提交（Redisson 锁）
└─ 跨服务读允许脏读              └─ 关账防并发（Redisson 锁）
```

---

## 九、数据库设计

**初始化入口**：`travel-reimburse-backend/db/init.sql`

```sql
CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
mysql -u root -p travel_reimburse < db/init.sql
```

### 9.1 表清单（按模块）

| 模块 | 表 | 说明 |
|---|---|---|
| 租户用户 | platform_tenant | 平台租户（企业），含关账日 close_day、审批时限 audit_day |
| | sys_department | 部门（树形，tenant_id 隔离） |
| | sys_employee | 员工（role_key + dept_id，登录账号） |
| | sys_role / sys_menu | 角色与菜单 |
| 报销核心 | travel_apply | 出差申请（状态：0待审/1审批中/2通过/3驳回） |
| | expense_bill | 报销单（状态：0-6 状态机见 7.2） |
| | expense_item | 费用明细行 |
| | invoice_info | 发票（code+no 唯一） |
| 审批流 | audit_record | 审批记录（bizType=1报销/2出差，audit_level 1/2/3） |
| | audit_rule | 审批规则（金额区间 + need_dept_audit + need_finance_audit + free_audit_threshold） |
| | sys_notification | 系统通知 |
| 财务 | finance_payment | 付款记录（pay_status：0待付款/1成功/2失败/3处理中，retry_count） |
| | dept_budget | 部门月度预算 |
| | finance_config | 财务配置 |
| 月结 | month_closing | 月结关账记录 |
| | finance_company_bank_card | 公司银行卡（余额） |
| | finance_bank_ledger | 银行流水台账 |
| Seata（规划） | undo_log | Seata AT 模式回滚镜像（集成后每服务库各自维护） |

### 9.2 通用字段约定

所有业务表统一携带：`tenant_id`（租户隔离）、`is_deleted`（MyBatis-Plus 逻辑删除）、`create_time` / `update_time`（审计）。

---

## 十、Redis Key 规范

| Key Pattern | 用途 | TTL | 写入方 |
|---|---|---|---|
| `login:emp:{empId}` | 登录态 | 7天 | tenant-user |
| `sms:code:{phone}` | 短信验证码 | 5分钟 | tenant-user |
| `cache:tenant:{tenantId}` 等 | 实体缓存 | 10-30分钟 | 各服务 |
| `rate_limit:global` | 全局限流令牌桶 | 3秒 | gateway |
| `rate_limit:user:{empId\|ip}` | 用户限流令牌桶 | 3秒 | gateway |
| `sys:config:gateway:globalQps/userQps` | 限流配置（动态） | 永久 | 运维管控 |
| `invoice:dedup:{tenantId}:{code}:{no}` | 发票查重 | 30天 | expense-core |
| `budget:surplus:{tenantId}:{deptId}:{month}` | 预算余额（Lua 原子扣减） | 1小时 | finance |
| `bank:balance:{cardId}` | 银行卡余额（Lua 原子扣减） | 30分钟 | finance |
| `lock:payment:{id}` | 付款提交锁 | 30秒 | finance（Redisson） |
| `lock:payment_cb:{id}` | 付款回调锁 | 30秒 | finance（Redisson） |
| `lock:closing:{tenantId}:{month}` | 关账锁 | 30秒 | finance（Redisson） |

---

## 十一、前端架构

### 11.1 目录结构

```
travel-reimburse-ui/src
├── api/            # 按域拆分的接口模块
├── utils/request.js# axios 实例 + 拦截器
├── store/user.js   # Pinia 用户态（token/userInfo/roleKey/deptId getters）
├── router/index.js # 路由表（asyncRoutes 含 meta.roles）+ 全局守卫
├── components/Layout.vue  # 侧边栏菜单（按角色过滤）+ 移动端抽屉导航
└── views/
    ├── home/           # 首页看板（按角色渲染不同卡片）
    ├── login/          # 登录
    ├── travel/apply/   # 出差申请
    ├── expense/bill/   # 报销申请
    ├── audit/myAudit/  # 审批中心（出差/报销共用组件，按 meta.bizType 区分）
    ├── dept/employee/  # 部门主管的员工管理
    ├── enterprise/     # 企业管理员（部门/预算/员工/审批规则 + 只读总览）
    ├── finance/        # 财务（付款/流水/银行账户/月结/报表/统计）
    ├── system/         # 平台管理员（租户/参数/运维）
    └── settings/       # 权限菜单管理
```

### 11.2 axios 封装要点

- **请求拦截**：自动注入 `Authorization: Bearer {token}`
- **响应拦截**：
  - blob/arraybuffer（Excel 下载）直接透传
  - 处理"双层包装"（Feign 转发时 Result 嵌套 Result 的场景）
  - Integer(0/1) → Boolean 字段转换
  - `code !== 200` → ElMessage.error + reject
  - `code === 401` → 跳登录页
- **防缓存**：dashboard 等强实时接口请求参数带 `_t: Date.now()`

### 11.3 移动端适配

- `< 992px`：侧边栏切换为汉堡菜单 + 抽屉导航
- 表格在移动端切换为卡片流
- 弹窗宽度自适应

---

## 十二、部署与快速开始

> **Docker 一键部署（推荐）**：全栈已容器化（11 容器：5 中间件 + 5 微服务 + 前端 Nginx），编排文件与详细指南见 [DEPLOY.md](./DEPLOY.md)。核心命令：`docker compose build && docker compose up -d`。

### 12.1 环境要求

| 软件 | 版本 | 备注 |
|---|---|---|
| JDK | 17+ | |
| Maven | 3.8+ | settings.xml 的 mirrorOf 必须设为 `central` |
| Node.js | 18+ | |
| MySQL | 8.0+ | |
| Redis | 6.0+ | |
| RabbitMQ | 3.x | |
| Nacos | 2.x | |
| XXL-JOB Admin | 2.4+ | |
| Seata Server | 2.0+ | **规划集成**（当前可不部署） |

### 12.2 中间件（Docker，服务器 192.168.100.131）

```bash
docker start nacos redis rabbitmq xxl-job-admin

# xxl-job-admin 需绑定 accessToken 与执行器一致：
#   --xxl.job.accessToken=xxl-job-token-2026
# 规划集成 Seata 后再启动 seata-server（存储模式 db，注册到 Nacos）
```

### 12.3 初始化数据库

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
mysql -u root -p travel_reimburse < travel-reimburse-backend/db/init.sql
# 集成 Seata 后追加：
# mysql -u root -p -e "CREATE DATABASE seata DEFAULT CHARACTER SET utf8mb4"
# mysql -u root -p seata < seata-server/sql/mysql.sql
# 各业务服务库创建 undo_log 表（DDL 见 §8.3）
```

### 12.4 启动后端（按顺序）

```bash
cd travel-reimburse-backend && mvn clean compile -DskipTests
# IDE 启动（依赖 Nacos 先就绪；规划集成 Seata 后还需先启动 seata-server）：
1. GatewayApplication          :8080
2. TenantUserApplication       :8081
3. ExpenseCoreApplication      :8082
4. AuditFlowApplication        :8083
5. FinanceSettleApplication    :8084（xxl-job 执行器 :9999）
```

### 12.5 启动前端

```bash
cd travel-reimburse-ui
npm install
npm run dev    # http://localhost:3000
```

### 12.6 XXL-JOB 任务注册

1. 访问 `http://192.168.100.131:8080/xxl-job-admin`（admin/123456）
2. 执行器管理 → 新增 → AppName: `finance-settle-service`
3. 任务管理 → 新增 → JobHandler: `monthClosingNotifyJob`、Cron: `0 0 1 * * ?`

### 12.7 接口文档（Knife4j）

| 服务 | 地址 |
|---|---|
| tenant-user-service | http://localhost:8081/doc.html |
| expense-core-service | http://localhost:8082/doc.html |
| audit-flow-service | http://localhost:8083/doc.html |
| finance-settle-service | http://localhost:8084/doc.html |

> Gateway（WebFlux）不集成 Knife4j（Servlet 栈依赖冲突），各服务独立文档。

---

## 十三、测试账号

> 密码统一 `123456`

| 手机号 | 角色 | role_key | 数据范围 |
|---|---|---|---|
| 10000000000 | 平台管理员 | PLATFORM_ADMIN | 所有租户 |
| 13800138000 | 企业管理员 | ENTERPRISE_ADMIN | 本企业 |
| 13800138001 | 部门经理 | DEPT_MANAGER | 本部门（一级审批人） |
| 13800138002 | 普通员工 | EMPLOYEE | 自己 |
| 13800138003 | 财务人员 | FINANCE | 本企业（二级审批人 + 付款执行人） |

---

## 十四、开发注意事项（踩坑记录）

| # | 坑 | 说明 |
|---|---|---|
| 1 | Redisson 版本 | 必须 **3.32.0**。曾用错误版本导致依赖下载失败；且 gateway 必须排除 Redisson（WebFlux 冲突） |
| 2 | Maven 镜像 | settings.xml `mirrorOf` 设为 `central`，否则华为云镜像会拦截 pom 里声明的直连仓库 |
| 3 | Lua 冷启动 | budget/bank_balance 脚本必须处理 key 不存在的情况（从 DB 回填），否则首次扣减直接失败 |
| 4 | ThreadLocal 串租户 | MQ 消费者必须"消息体恢复上下文 → finally 清理"，否则线程池复用会串数据 |
| 5 | JWT 密钥一致性 | tenant-user（签发）与 gateway（校验）必须同密钥；生产用 `JWT_SECRET` 环境变量（≥32 字符） |
| 6 | xxl-job token | 执行器 accessToken 必须与 admin 容器启动参数一致，否则 `registry fail: The access token is wrong` |
| 7 | 改后端必须重启 | 运行中的 JVM 不会加载新编译的 class（曾出现磁盘代码有合并逻辑但运行实例是旧版本的排查乌龙） |
| 8 | ECharts 图例重复 | 不显式声明 `legend.data` 时，ECharts 会从**所有带 name 的组件**（含 yAxis.name）收集图例项，导致重复 |
| 9 | 跨服务多写的边界 | 审批通过跨 3 服务多写当前用 Feign 串行 + 对账补偿；规划用 Seata AT 强化；银行付款场景**不引入 Seata**（长事务行锁雪崩） |
| 10 | 关账与业务的平衡 | 关账后 APPROVE/PAY 放行是刻意设计——存量单走完流程，否则关账会把进行中的单据卡死 |

---

## License

本项目仅供学习交流使用。
