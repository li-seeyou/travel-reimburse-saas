# 云途智报 企业差旅报销SaaS平台 - 后端

## 项目概述

本项目为多租户企业级差旅报销SaaS平台，支持多家企业入驻使用，实现企业部门预算管控、员工线上出差申请、发票上传核验、多级流程审批、财务付款结算全流程。

## 技术栈

- **基础框架**: SpringBoot 3.2 + SpringCloud Alibaba 2022.0.0
- **注册配置中心**: Nacos
- **数据库**: MySQL 8.0
- **ORM框架**: MyBatis-Plus 3.5.5
- **构建工具**: Maven
- **JDK版本**: JDK 17
- **认证**: JWT (JJWT 0.12.3)
- **缓存**: Redis + RedisUtil 工具类
- **文件存储**: 本地文件系统（发票图片/PDF，存储路径可配置）

## 项目结构

```
travel-reimburse-backend/
├── pom.xml                      # 父工程
├── db/
│   └── init.sql                 # 数据库初始化脚本（21张表 + 种子数据，统一入口）
├── common/                       # 公共模块
│   └── src/main/java/com/yuntu/common/
│       ├── result/               # 统一返回结果
│       ├── exception/            # 异常处理
│       ├── entity/              # 实体基类
│       ├── enums/               # 枚举类
│       ├── utils/               # 工具类（JwtUtil/RedisUtil/PasswordUtil）
│       ├── config/              # 配置类（Redis/WebMvc）
│       └── interceptor/         # 拦截器（UserContextInterceptor）
├── gateway-service/             # 网关服务 (端口8080)
│   └── src/main/java/com/yuntu/gateway/
│       ├── filter/             # JWT全局过滤器
│       └── config/             # CORS跨域配置
├── tenant-user-service/         # 租户用户服务 (端口8081)
│   └── src/main/java/com/yuntu/tenant/user/
│       ├── controller/          # 用户/租户/部门/角色控制器
│       ├── service/            # 业务逻辑（JWT登录/菜单生成）
│       ├── mapper/             # 数据访问
│       ├── entity/             # 实体（含PlatformTenant）
│       └── dto/                # 数据传输对象
├── expense-core-service/        # 差旅报销核心服务 (端口8082)
│   └── src/main/java/com/yuntu/expense/
│       ├── controller/         # 出差/报销/发票控制器
│       ├── service/            # 业务逻辑（MinioFileService）
│       ├── config/             # 文件存储配置
│       ├── mapper/             # 数据访问
│       ├── entity/             # 实体
│       └── dto/                # 数据传输对象
├── audit-flow-service/          # 审批流转服务 (端口8083)
│   └── src/main/java/com/yuntu/audit/
│       ├── controller/         # 审批控制器
│       ├── service/            # 业务逻辑
│       ├── mapper/             # 数据访问
│       ├── entity/             # 实体
│       └── dto/                # 数据传输对象
└── finance-settle-service/      # 财务结算服务 (端口8084)
    └── src/main/java/com/yuntu/finance/
        ├── controller/         # 付款/预算/报表控制器
        ├── service/            # 业务逻辑
        ├── mapper/             # 数据访问
        ├── entity/             # 实体
        └── dto/                # 数据传输对象
```

## 开发进度

| 阶段 | 内容 | 状态 |
|------|------|------|
| 阶段一 | 基础架构 + CRUD | ✅ 已完成 |
| 阶段二 | JWT认证 + Redis缓存 + 本地文件上传 | ✅ 已完成 |
| 阶段三 | RabbitMQ + 发票查重 | ✅ 已完成（RabbitMQ 银企直连 + Redis 发票查重） |
| 阶段四 | Redisson/Lua/限流/延迟队列 | ✅ 已完成（限流✅ 分布式锁✅ Lua✅[限流+预算/银行卡扣减] 延迟队列✅[审批超时+付款重试] 接口文档✅[Knife4j] SQL 整理✅） |
| 阶段五 | XXL-JOB/分库分表/生产优化 | 🟡 部分完成（XXL-JOB✅ 分库分表⬜） |

> **P0 核心生产能力补齐已于 2026-08-10 完成**，详见下方"P0 已完成功能"章节

## 已完成功能清单

### 核心业务闭环
- 出差申请 → 报销单 → 多级审批 → 银行付款 → 月度关账 → 对账 → 统计 → 报表导出

### 阶段三 RabbitMQ 银企直连异步流程
- [RabbitMQConfig](finance-settle-service/src/main/java/com/yuntu/finance/config/RabbitMQConfig.java)：Direct Exchange + 双队列（transfer/callback）+ 死信队列
- [MockBankService](finance-settle-service/src/main/java/com/yuntu/finance/service/MockBankService.java)：95% 成功率模拟，6 种失败原因池
- [BankCallbackConsumer](finance-settle-service/src/main/java/com/yuntu/finance/mq/BankCallbackConsumer.java)：手动 ACK + 租户上下文切换 + ThreadLocal 清理

### 阶段五 月结/对账/统计/报表
- [MonthClosingService](finance-settle-service/src/main/java/com/yuntu/finance/service/MonthClosingService.java)：Cache-Aside + 乐观锁 + 解账宽限期 + 关账前硬约束（2026-08-17：操作类型化拦截 SUBMIT/APPROVE/PAY）
- [MonthClosingJob](finance-settle-service/src/main/java/com/yuntu/finance/job/MonthClosingJob.java)：已废弃，保留仅为兼容旧调度器
- [MonthClosingNotifyJob](finance-settle-service/src/main/java/com/yuntu/finance/job/MonthClosingNotifyJob.java)：`@XxlJob("monthClosingNotifyJob")` 每月 25/27/28 号提醒财务人员手动关账
- [ReconciliationService](finance-settle-service/src/main/java/com/yuntu/finance/service/ReconciliationService.java)：企业卡汇总 + 员工收支 + 流水台账
- [StatisticsService](finance-settle-service/src/main/java/com/yuntu/finance/service/StatisticsService.java)：KPI + 部门/人员排行 + 费用类型 + 高额/频次/预算预警
- [ReportService](finance-settle-service/src/main/java/com/yuntu/finance/service/ReportService.java)：EasyExcel 部门/员工/发票三类报表

### 安全与多租户
- [TenantSecurity](common/src/main/java/com/yuntu/common/security/TenantSecurity.java)：防 tenantId 参数注入
- [RoleGuard](common/src/main/java/com/yuntu/common/security/RoleGuard.java)：11 种角色校验方法
- 关账拦截：通过 Feign 调用 MonthClosingClient，业务侧自动检查（SUBMIT/APPROVE/PAY 三类）

### P0 已完成功能（2026-08-10）

#### P0-1 Gateway 真实限流（Redis + Lua 令牌桶）
- [RateLimitFilter](gateway-service/src/main/java/com/yuntu/gateway/filter/RateLimitFilter.java)：全局过滤器，order=-200，先于 JWT 认证执行
- [token_bucket.lua](gateway-service/src/main/resources/lua/token_bucket.lua)：令牌桶 Lua 脚本，原子操作保证并发安全
- [RateLimitConfig](gateway-service/src/main/java/com/yuntu/gateway/config/RateLimitConfig.java)：ReactiveRedisTemplate + 脚本预加载
- [RateLimitProperties](gateway-service/src/main/java/com/yuntu/gateway/config/RateLimitProperties.java)：限流配置属性
- **双层限流**：全局 QPS（默认 1000）+ 用户/IP QPS（默认 100）
- **动态配置**：运行时读 Redis `sys:config:gateway:globalQps`/`userQps`，本地缓存 5s
- **降级策略**：Redis 异常时 fail-open 放行，避免限流故障拖垮全站
- **返回 429** + `Retry-After: 1` 头

#### P0-2 分布式锁（Redisson）
- [DistributedLock](common/src/main/java/com/yuntu/common/utils/DistributedLock.java)：基于 Redisson `RLock` 的通用分布式锁工具
  - 加锁：`RLock.tryLock(0, leaseMs, MILLISECONDS)` 非阻塞获取，默认 30s 过期
  - 释放：`isHeldByCurrentThread` 校验后 `unlock()`，防止误释放
  - 支持同一线程可重入（RLock 内部维护重入计数）
  - 公共 API：`execute / executeWithLock / tryLock / unlock / buildKey`
- 依赖：`org.redisson:redisson-spring-boot-starter:3.32.0`（在 common 引入，gateway-service 排除）
- **付款场景**：[FinancePaymentService.submitToBank](finance-settle-service/src/main/java/com/yuntu/finance/service/FinancePaymentService.java) 加锁 `lock:payment:{id}`，防止重复点击付款
- **回调场景**：`processBankCallbackSuccess/Fail` 加锁 `lock:payment_cb:{paymentId}`，防止 MQ 重复消费
- **关账场景**：[MonthClosingService.closeMonth/reopenMonth](finance-settle-service/src/main/java/com/yuntu/finance/service/MonthClosingService.java) 加锁 `lock:closing:{tenantId}:{month}`，防止并发关账

#### P0-3 发票查重 Redis 优化
- [InvoiceService](expense-core-service/src/main/java/com/yuntu/expense/service/InvoiceService.java)：Redis + DB 双层查重
  - **快速路径**：Redis `invoice:dedup:{tenantId}:{code}:{no}` 查重，~1ms
  - **兜底路径**：DB 查重，防止 Redis 数据丢失
  - **回填机制**：DB 命中但 Redis 未命中时，回填 Redis
  - **TTL 30 天**：自动过期，与发票生命周期一致
  - **删除联动**：删除发票时同步删除 Redis 标记
  - **降级策略**：Redis 异常时降级到 DB 查重

#### P0-4 XXL-JOB 调度集成
- [XxlJobConfig](finance-settle-service/src/main/java/com/yuntu/finance/config/XxlJobConfig.java)：执行器自动注册
- [MonthClosingNotifyJob](finance-settle-service/src/main/java/com/yuntu/finance/job/MonthClosingNotifyJob.java)：`@XxlJob("monthClosingNotifyJob")` 关账日临近提醒（替换已废弃的 monthClosingJob）
- **部署文档**：见下方"XXL-JOB 部署指南"章节

## XXL-JOB 部署指南

### 1. 初始化数据库

```bash
# 下载 xxl-job 官方 SQL 脚本
# https://github.com/xuxueli/xxl-job/blob/master/doc/db/tables_xxl_job.sql

mysql -u root -p -e "CREATE DATABASE xxl_job DEFAULT CHARACTER SET utf8mb4"
mysql -u root -p xxl_job < tables_xxl_job.sql
```

### 2. 部署 xxl-job-admin

```bash
# 方式一：Docker 部署（推荐）
docker run -d \
  --name xxl-job-admin \
  --restart=always \
  -p 8080:8080 \
  -e PARAMS="--spring.datasource.url=jdbc:mysql://192.168.100.128:3306/xxl_job?useUnicode=true&characterEncoding=UTF-8&autoReconnect=true&serverTimezone=Asia/Shanghai \
  --spring.datasource.username=root \
  --spring.datasource.password=your_password \
  --xxl.job.accessToken=your_token" \
  xuxueli/xxl-job-admin:2.4.1

# 方式二：下载源码编译
git clone https://github.com/xuxueli/xxl-job.git
cd xxl-job
mvn clean package -DskipTests
java -jar xxl-job-admin/target/xxl-job-admin-2.4.1.jar
```

> **注意**：xxl-job-admin 默认端口 8080 与 Gateway 冲突，建议改为 8090 或用 Nginx 反代

### 3. 配置执行器

在 `finance-settle-service/src/main/resources/application.yml` 中：

```yaml
xxl:
  job:
    admin:
      addresses: http://192.168.100.128:8090/xxl-job-admin  # admin 地址
    access-token: your_token                                  # 与 admin 一致
    executor:
      appname: finance-settle-service                         # 执行器名称
      port: 9999                                              # 执行器端口
      logpath: /data/xxl-job/log                              # 日志路径（需创建目录）
```

### 4. 注册任务

1. 访问 `http://192.168.100.128:8090/xxl-job-admin`（默认账号 admin/123456）
2. **执行器管理** → 新增执行器 → AppName: `finance-settle-service`
3. **任务管理** → 新增任务：
   - 任务描述：月度关账提醒（给财务人员发"X天后关账"通知）
   - JobHandler：`monthClosingNotifyJob`
   - Cron：`0 0 1 * * ?`（每日凌晨 1 点执行）
   - 路由策略：第一个
4. 启动任务
5. （**可选**）保留 `monthClosingJob` 任务为已废弃状态，本服务类内已不再做任何关账动作

### 5. 验证

启动 `finance-settle-service` 后，在 admin 控制台查看：
- 执行器列表中 `finance-settle-service` 在线状态为"在线"
- 手动执行一次 `monthClosingNotifyJob`，查看调度日志
- 检查 `sys_notification` 表是否新增了 type=REMIND 且 biz_type=MONTH_CLOSE 的记录（接收人 role_key=FINANCE）

### 6. 关账业务规则（2026-08-17 业务侧确认）

| 项目 | 规则 |
|---|---|
| 关账动作 | **财务人员手动点击**，系统不再自动关账 |
| close_day 含义 | 仅作为"提醒日"使用，xxl-job 在 close_day-3 / close_day-1 / close_day 各发一次提醒 |
| 关账硬约束 | 当月所有报销单必须不在 待提交/待审批/待付款/付款失败 状态才能关账，否则报错并列出明细 |
| 关账后 SUBMIT | 默认拒绝，受 `allow_post_submit=1` 放行 |
| 关账后 APPROVE | 允许继续（保证存量单走完审批） |
| 关账后 PAY | 允许继续（保证存量单走完付款） |
| 提醒接收人 | 仅本租户 role_key=FINANCE 的员工 |

## 优化路线图

### ✅ P0 核心生产能力补齐（已完成 2026-08-10）

| # | 任务 | 目标 | 状态 |
|---|------|------|------|
| P0-1 | Gateway 真实限流 | 基于 Redis + Lua 令牌桶，对接运维管控 QPS 配置 | ✅ 完成 |
| P0-2 | 分布式锁 | 付款/关账/回调场景并发安全（Redisson RLock） | ✅ 完成 |
| P0-3 | 发票查重 Redis 优化 | Redis 快速查重 + DB 兜底，TTL 30 天 | ✅ 完成 |
| P0-4 | xxl-job-admin 部署集成 | 月结任务真正可调度 | ✅ 完成 |

### ✅ P1 健壮性提升（已完成 2026-08-10）

| # | 任务 | 目标 | 状态 |
|---|------|------|------|
| P1-1 | 延迟队列 | RabbitMQ TTL + DLX 实现审批超时提醒、付款失败重试 | ✅ 完成 |
| P1-2 | Lua 原子脚本 | 预算扣减、银行卡余额扣减的原子性保证 | ✅ 完成 |
| P1-3 | 接口文档 | 引入 Knife4j，统一对外 API 文档 | ✅ 完成 |
| P1-4 | SQL 脚本整理 | 合并 db/ 下散乱 SQL 为一份完整 init.sql | ✅ 完成 |

#### P1-1 延迟队列（已完成 2026-08-10）

基于 RabbitMQ **TTL + DLX（死信交换机）** 模式实现，无需引入 RabbitMQ 延迟插件，覆盖两类业务场景：

##### 1. 审批超时提醒（audit-flow-service）

- **业务场景**：报销单/出差单提交审批后，若审批人在 `audit_day`（默认 7 天，配置于 `platform_tenant`）内未处理，发送系统提醒通知（`SysNotification` type=REMIND）给审批人。
- **触发时机**：[AuditRecordService.auditBill](audit-flow-service/src/main/java/com/yuntu/audit/service/AuditRecordService.java) 创建二级审批记录后调用 `sendAuditTimeoutMessage()`，向 `audit.timeout.delay.exchange` 投递延迟消息。
- **TTL**：24 小时（86400000ms），消息在 `audit.timeout.delay.queue` 中到期后转发到死信交换机 `handle.exchange`。
- **消费**：[AuditTimeoutConsumer](audit-flow-service/src/main/java/com/yuntu/audit/mq/AuditTimeoutConsumer.java) 监听 `handle.queue`，查询 `audit_record`：
  - `audit_result IS NULL`（仍未审批）→ 发送 `SysNotification(TYPE_REMIND)` 给审批人
  - `audit_result IS NOT NULL`（已审批）→ 静默丢弃，避免重复打扰
- **配置类**：[AuditDelayQueueConfig](audit-flow-service/src/main/java/com/yuntu/audit/config/AuditDelayQueueConfig.java)（声明 delay exchange/queue + handle exchange/queue + Jackson2JsonMessageConverter）

##### 2. 付款失败重试（finance-settle-service）

- **业务场景**：银行付款回调失败后，自动延迟重试，避免财务人员手动介入；重试达到上限仍失败则提醒财务。
- **触发时机**：[FinancePaymentService.doProcessBankCallbackFail](finance-settle-service/src/main/java/com/yuntu/finance/service/FinancePaymentService.java) 将付款状态更新为 `FAILED` 后调用 `sendPaymentRetryMessage()`，向 `payment.retry.delay.exchange` 投递首条延迟消息（retryCount=0）。
- **TTL**：30 秒（`PAYMENT_RETRY_TTL_MS=30000`），到期后转发到 `payment.retry.handle.exchange`。
- **重试上限**：3 次（`PAYMENT_RETRY_MAX=3`）。
- **消费**：[PaymentRetryConsumer](finance-settle-service/src/main/java/com/yuntu/finance/mq/PaymentRetryConsumer.java) 监听 `handle.queue`，查询 `finance_payment`：
  - `pay_status != FAILED`（已被人工或其他流程处理）→ 静默丢弃
  - `retryCount < maxRetry` → 调用 `retryPayment + submitToBank` 重新付款，并投递下一条延迟消息（retryCount+1）
  - `retryCount >= maxRetry` → 发送 `SysNotification(TYPE_REMIND)` 通知财务人员（`finance_emp_id`，兜底查租户 FINANCE 角色员工）
- **配置类**：[RabbitMQConfig](finance-settle-service/src/main/java/com/yuntu/finance/config/RabbitMQConfig.java) 中新增 PAYMENT_RETRY_DELAY/HANDLE 两套 exchange+queue+binding。

##### 架构与消息流向

```
【审批超时】
audit-flow-service
  └─ AuditRecordService.auditBill()
       └─ sendAuditTimeoutMessage()
            └─→ [audit.timeout.delay.exchange]
                     ↓ (TTL 24h)
                [audit.timeout.delay.queue]  (x-dead-letter-exchange → handle.exchange)
                     ↓ (到期死信)
                [handle.exchange] → [handle.queue]
                     ↓
                AuditTimeoutConsumer
                  ├─ audit_result IS NULL  → SysNotification(REMIND) → 审批人
                  └─ audit_result NOT NULL → ACK 丢弃

【付款失败重试】
finance-settle-service
  └─ doProcessBankCallbackFail()
       └─ sendPaymentRetryMessage(retryCount=0)
            └─→ [payment.retry.delay.exchange]
                     ↓ (TTL 30s)
                [payment.retry.delay.queue]  (x-dead-letter-exchange → payment.retry.handle.exchange)
                     ↓ (到期死信)
                [payment.retry.handle.exchange] → [payment.retry.handle.queue]
                     ↓
                PaymentRetryConsumer
                  ├─ pay_status != FAILED        → ACK 丢弃
                  ├─ retryCount < maxRetry(3)    → retryPayment + 投递下一条(retryCount+1)
                  └─ retryCount >= maxRetry(3)   → SysNotification(REMIND) → 财务
```

##### 幂等与可靠性设计

- **手动 ACK**：两个 Consumer 均采用 `channel.basicAck` 手动确认，业务异常时 `basicNack(requeue=false)` 进入死信，避免消息丢失。
- **租户上下文切换**：消费前从消息体恢复 `tenantId/empId` 写入 `LoginUserContext`，确保多租户隔离，处理完毕后清理 `ThreadLocal`。
- **状态幂等校验**：消费时先查 DB 最新状态（`audit_result` / `pay_status`），非目标状态直接 ACK 丢弃，防止"审批已完成但延迟消息仍触发"等重复消费场景。
- **重试链防丢失**：付款重试消息投递与 DB 状态更新在 `sendPaymentRetryMessage` 内串行执行；每条消息携带 `retryCount` 严格递增，避免无限循环。

#### P1-2 Lua 原子脚本（已完成 2026-08-10）
- [budget_deduct.lua](finance-settle-service/src/main/resources/lua/budget_deduct.lua)：预算扣减原子操作（GET surplus → 校验 → SET surplus-amount）
- [bank_balance_deduct.lua](finance-settle-service/src/main/resources/lua/bank_balance_deduct.lua)：银行卡余额扣减原子操作
- [RedisScriptConfig](finance-settle-service/src/main/java/com/yuntu/finance/config/RedisScriptConfig.java)：启动时预加载 Lua 脚本（DefaultRedisScript + ResourceScriptSource）
- [BudgetService.tryDeductBudget/restoreBudget](finance-settle-service/src/main/java/com/yuntu/finance/service/BudgetService.java)：Lua 原子扣减预算 + Redis 增量回补
- [FinancePaymentService.tryDeductBankBalance](finance-settle-service/src/main/java/com/yuntu/finance/service/FinancePaymentService.java)：付款回调时 Lua 原子扣减银行卡余额
- **冷启动**：Redis key 缺失时用 DB 初始值填充（首次访问）
- **降级策略**：Redis Lua 失败/异常 → 降级到 DB 条件 UPDATE（保留原 SQL 原子性）
- **DB 同步**：Lua 成功后仍执行 DB UPDATE，保证 Redis 与 DB 一致
- **预算扣减时机**：在 bill status=6 之前调用，确保 initSurplus 口径正确

#### P1-3 Knife4j 接口文档（已完成 2026-08-10）

基于 [Knife4j 4.5.0](https://doc.xiaominfo.com/) （OpenAPI 3 / jakarta-spring-boot-starter）为 4 个业务服务提供独立的 API 文档站点。

##### 访问地址

| 服务 | 端口 | 文档地址 | 分组名 |
|------|------|----------|--------|
| tenant-user-service | 8081 | http://localhost:8081/doc.html | tenant-user-service |
| expense-core-service | 8082 | http://localhost:8082/doc.html | expense-core-service |
| audit-flow-service | 8083 | http://localhost:8083/doc.html | audit-flow-service |
| finance-settle-service | 8084 | http://localhost:8084/doc.html | finance-settle-service |

> 各服务独立访问，无需登录鉴权即可浏览（生产环境应在网关层或 Nginx 限制访问）。

##### 实现要点

- **父 pom**：`knife4j.version=4.5.0`，在 `<dependencyManagement>` 引入 `com.github.xiaoymin:knife4j-openapi3-jakarta-spring-boot-starter`。
- **业务服务 pom**：4 个服务均引入 knife4j 依赖（不含版本号，由父 pom 统一管理）。
- **配置类**：每个服务在各自 `config` 包下新增 [OpenAPIConfig.java](tenant-user-service/src/main/java/com/yuntu/tenant/user/config/OpenAPIConfig.java)，定义 `GroupedOpenApi` 限定扫描 `controller` 包，标题/版本/服务名一致。
- **application.yml**：每个服务新增 `springdoc.api-docs.path` + `springdoc.swagger-ui.path` + `knife4j.enable=true` + `knife4j.setting.language=zh_cn`。

##### 不集成到 gateway-service 的原因

1. **gateway-service 基于 Spring WebFlux**，而 knife4j-openapi3-jakarta-spring-boot-starter 是 Servlet 栈依赖，强行集成会引发 `BeanDefinitionStoreException`。
2. **多服务聚合需额外组件**：gateway 聚合 Swagger 文档需要 `knife4j-aggregation-spring-boot-starter`，并维护各服务地址映射，增加运维成本。
3. **当前规模下独立文档更清晰**：4 个服务按业务边界拆分文档，调试时直接访问对应端口即可，避免聚合后的鉴权/路径前缀问题。
4. 如后续需要聚合，可在 gateway-service 单独引入 `springdoc-openapi-starter-webflux-ui`（WebFlux 原生）+ 配置各服务 OpenAPI 路径，不影响业务服务现状。

#### P1-4 SQL 脚本整理（已完成 2026-08-10）

将 `db/` 目录下散乱的 23 个 SQL 文件合并为一份完整的统一初始化入口 [init.sql](db/init.sql)。

##### 合并范围

| 来源文件 | 用途 | 合并内容 |
|----------|------|----------|
| travel_reimburse.sql | 最新 schema（17 张表，含 sys_notification） | 17 张表的 DROP + CREATE |
| travel_reimburse_data.sql | 种子数据 | 全部 INSERT 语句（10 张表有数据） |
| month_closing_ddl.sql | 月结/关账规则 | month_closing、finance_config 2 张表 |
| reconciliation_ddl.sql | 对账/银行流水 | finance_company_bank_card、finance_bank_ledger 2 张表 + 企业卡示例数据 |

最终 [init.sql](db/init.sql) 共包含 **21 张表 + 完整种子数据**，结构为：
1. 文件头注释（执行方式、来源说明）
2. `SET NAMES utf8mb4` + `SET FOREIGN_KEY_CHECKS=0`
3. 21 张表的 `DROP TABLE IF EXISTS` + `CREATE TABLE`
4. 全部 INSERT 语句（按表分组）
5. `SET FOREIGN_KEY_CHECKS=1`

##### 历史 ALTER 补丁的处理

以下 ALTER 语句已被新 CREATE TABLE 直接包含（字段已写入定义），**不合并入 init.sql**：

- `travel_reimburse.sql` 末尾的 `finance_payment` 字段补丁（`pay_method` / `card_id` / `bank_serial_no` / `callback_time`）
- `reconciliation_ddl.sql` 末尾的 `ALTER TABLE finance_payment ADD COLUMN card_id` + `ADD INDEX idx_card`
- `month_closing_alter.sql`（month_closing 字段重命名、finance_config DROP+重建，已直接采用 month_closing_ddl.sql 中的最新定义）

##### 未合并的调试/验证脚本

以下 19 个文件保留原状不动，仅供开发期排查使用，不属于初始化范围：

`check_*.sql`、`verify_*.sql`、`fix_*.sql`、`cleanup_test_data.sql`、`simulate_all_sql.sql`、`statistics_test_data.sql`、`month_closing_alter.sql`、`expense_bill.sql`、`final_verify.sql`

##### 执行方式

```bash
# 创建数据库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"

# 导入 init.sql
mysql -u root -p travel_reimburse < db/init.sql
```

### 🟢 P2 生产级优化

| # | 任务 | 目标 |
|---|------|------|
| P2-1 | 分库分表 | ShardingSphere 按 tenantId 分片 expense_bill、finance_payment |
| P2-2 | PDF 报表 | 补充 PDF 导出能力 |
| P2-3 | 链路追踪 | SkyWalking 或 Sleuth+Zipkin |
| P2-4 | 文档同步 | README 持续更新，反映真实状态 |

## 环境准备

1. **JDK 17** - 下载并配置环境变量
2. **MySQL 8.0** - 创建数据库并执行初始化脚本
3. **Nacos** - 下载并启动Nacos服务（默认端口8848，地址 `192.168.100.128:8848`）
4. **Redis** - 启动Redis服务（默认地址 `192.168.100.128:6379`）
5. **MinIO**（可选） - 用于发票文件存储（默认 `http://localhost:9000`）

## 快速开始

### 1. 初始化数据库

```bash
mysql -u test_user -p
source /path/to/db/init.sql
```

### 2. 编译项目

```bash
mvn clean install -DskipTests
```

### 3. 启动服务

```bash
# 1. 启动Gateway（必须最先启动）
java -jar gateway-service/target/gateway-service-1.0.0.jar

# 2. 启动Tenant-User-Service
java -jar tenant-user-service/target/tenant-user-service-1.0.0.jar

# 3. 启动Expense-Core-Service
java -jar expense-core-service/target/expense-core-service-1.0.0.jar

# 4. 启动Audit-Flow-Service
java -jar audit-flow-service/target/audit-flow-service-1.0.0.jar

# 5. 启动Finance-Settle-Service
java -jar finance-settle-service/target/finance-settle-service-1.0.0.jar
```

### 4. 验证服务

访问各服务健康检查：
- Gateway: http://localhost:8080
- Tenant-User: http://localhost:8081/actuator/health
- Expense-Core: http://localhost:8082/actuator/health
- Audit-Flow: http://localhost:8083/actuator/health
- Finance-Settle: http://localhost:8084/actuator/health

## API接口

### 用户登录
```http
POST /api/tenant-user-service/user/login
Content-Type: application/json

{
  "username": "13800138000",
  "password": "123456"
}
```

响应示例：
```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "userInfo": {
      "empId": 1,
      "tenantId": 1,
      "empName": "管理员",
      "roleKey": "ENTERPRISE_ADMIN",
      "menus": [...]
    }
  }
}
```

### 发送短信验证码
```http
POST /api/tenant-user-service/user/sendCode?phone=13800138000
```

### 出差申请列表
```http
GET /api/expense-core-service/travel/list
Authorization: Bearer {token}
```

### 上传发票
```http
POST /api/expense-core-service/invoice/upload
Authorization: Bearer {token}
Content-Type: multipart/form-data

file: [发票图片]
invoiceCode: 144031900110
invoiceNo: 12345678
totalPrice: 500.00
```

## 测试账号

> 所有密码均为 `123456`

| 手机号 | 姓名 | 角色 | 说明 |
|--------|------|------|------|
| `10000000000` | 平台管理员 | PLATFORM_ADMIN | 平台超级管理员，可管理所有租户 |
| `13800138000` | 管理员 | ENTERPRISE_ADMIN | 企业管理员 |
| `13800138001` | 部门经理 | DEPT_MANAGER | 部门主管 |
| `13800138002` | 普通员工 | EMPLOYEE | 普通员工 |
| `13800138003` | 财务人员 | FINANCE | 企业财务 |

## JWT Token 说明

- **有效期**: 12小时
- **Header**: `Authorization: Bearer {token}`
- **Payload包含**: empId(员工ID)、tenantId(租户ID)、roleKey(角色标识)、empName(姓名)、phone(手机号)
- **Gateway透传**: 验证后将用户信息通过请求头转发到下游服务

## Redis 缓存 Key 规范

| Key Pattern | 说明 | 过期时间 |
|-------------|------|----------|
| `login:emp:{empId}` | 登录Token | 7天 |
| `sms:code:{phone}` | 短信验证码 | 5分钟 |
| `token:blacklist:{token}` | Token黑名单 | 剩余有效期 |
| `cache:tenant:{tenantId}` | 租户信息 | 30分钟 |
| `cache:dept:{tenantId}:{deptId}` | 部门信息 | 10分钟 |
| `cache:emp:{tenantId}:{empId}` | 员工信息 | 10分钟 |
| `budget:surplus:{tenantId}:{deptId}:{month}` | 预算余额（P1-2 由 Lua 原子扣减） | 1小时 |
| `bank:balance:{cardId}` | 银行卡余额（P1-2 新增，Lua 原子扣减） | 30分钟 |
| `invoice:dedup:{tenantId}:{code}:{no}` | 发票查重（P0-3 新增） | 30天 |
| `rate_limit:global` | 全局限流令牌桶 | 3秒 |
| `rate_limit:user:{empId/ip}` | 用户限流令牌桶 | 3秒 |
| `sys:config:gateway:globalQps` | 全局 QPS 配置 | 永久 |
| `sys:config:gateway:userQps` | 用户 QPS 配置 | 永久 |
| `lock:payment:{paymentId}` | 付款分布式锁 | 30秒 |
| `lock:payment_cb:{paymentId}` | 付款回调分布式锁 | 30秒 |
| `lock:closing:{tenantId}:{month}` | 关账分布式锁 | 30秒 |

## License

MIT
