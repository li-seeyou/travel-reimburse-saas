# 分布式事务与数据一致性

> 系统跨服务的写操作存在多种形态，**单一方案不能覆盖所有场景**。本系统当前采用 **本地事务 + Feign 串行调用 + MQ 最终一致性 + 失败告警** 的组合策略，规划集成 Seata 强化同步多写场景的强一致性。本文同时覆盖银企直连异步付款、月结关账等核心一致性场景。

---

## 一、跨服务写操作分类与方案选型

| 场景 | 跨服务动作 | 一致性要求 | 当前选型 | 规划优化 |
|---|---|---|---|---|
| ① 报销审批通过 | audit-flow 更新 audit_record + expense-core 更新 bill 状态 + finance 扣预算 + finance 建付款单 | **强一致**（理想） | 本地事务 + Feign 串行 + 失败告警 + 财务对账补偿 | **Seata AT**（全 DB 操作、事务时长可控 < 5s） |
| ② 免审报销单写财务台账 | expense-core → Feign → finance 创建 PENDING 付款单 | 弱一致可接受 | **本地事务 + 失败告警** | 不优化（失败可手工补录） |
| ③ 银企直连付款 | finance 投递 MQ → 银行处理（2-10s）→ 回调扣余额/预算 | **最终一致** | **MQ + 状态机 + 幂等** | **不引入 Seata**（银行长事务会行锁雪崩） |
| ④ 关账校验 | expense-core/audit-flow → Feign → finance.checkCanOperate | 弱一致可接受 | **fail-open** | 不优化（业务要求 fail-open） |
| ⑤ 月结关账锁定 | finance 锁定当月单据 + 汇总对账 | 强一致 | **Redisson 锁 + 本地事务** | Seata AT 强化（可选） |
| ⑥ 付款失败重试 | MQ 重试消息 → 重新提交银行 → 更新状态 | 最终一致 | **MQ 延迟队列 + 状态机** | 不优化（重试语义与 Seata 不匹配） |

---

## 二、当前实现：本地事务 + Feign 串行 + 对账补偿（场景 ①）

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

---

## 三、规划方案：Seata AT 模式（强化场景 ①⑤）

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

---

## 四、当前已落地的最终一致性方案（场景 ②③④⑥）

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

---

## 五、Seata 不适合的场景（明确边界）

| 场景 | 不引入 Seata 的原因 | 当前方案 |
|---|---|---|
| 银行付款（场景 ③） | 银行调用 2-10s，Seata 全局事务长时间持有行锁，并发场景雪崩 | MQ + 状态机 |
| 付款重试（场景 ⑥） | 重试语义"失败 N 次告警"与 Seata"一次失败回滚"不匹配 | MQ 延迟队列 |
| 关账校验（场景 ④） | 是查询非写入，且 fail-open 是业务要求 | Feign + try/catch |
| 免审台账写入（场景 ②） | 失败可手工补录，不阻断主流程 | 本地事务 + warn |

---

## 六、一致性保证总览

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

## 七、银企直连异步付款（Redisson + MQ + Lua）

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
- **Redisson 而非自研 SETNX+Lua**：自带看门狗续期、可重入、释放防误删，减少自定义分布式锁实现的复杂度
- **Lua 原子扣减**：`SELECT surplus → 判断 → UPDATE` 在并发场景下存在竞态（两个请求同时读到 surplus=100 各扣 80 → 超扣）；将"余额校验 + 扣减"合并为 Redis Lua 脚本中的一次原子操作，避免多个客户端在校验与扣减之间发生并发竞争，无需额外分布式锁
- **MQ 手动 ACK**：消费失败 `basicNack(requeue=false)` 进死信，不无限重投
- **状态机驱动幂等**：消费前查 DB 最新状态，已变更的 ACK 丢弃，防重复消费

**最终行为**：
- 财务连点 10 次"付款"按钮，只有第一次成功提交银行
- 银行回调重复推送 3 次，付款单状态只更新一次
- 银行卡余额 100 元，并发打款 80 + 80，只有第一笔成功（Lua 校验后第二笔返回失败）
- 银行接口失败 3 次后自动通知财务，不再无限重试

---

## 八、月结关账硬约束 + 跨服务拦截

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

### 关账业务规则

| 项目 | 规则 |
|---|---|
| 关账动作 | **财务人员手动点击**，系统不再自动关账 |
| close_day 含义 | 仅作为"提醒日"使用，xxl-job 在 close_day-3 / close_day-1 / close_day 各发一次提醒 |
| 关账硬约束 | 当月所有报销单必须不在 待提交/待审批/待付款/付款失败 状态才能关账，否则报错并列出明细 |
| 关账后 SUBMIT | 默认拒绝，受 `allow_post_submit=1` 放行 |
| 关账后 APPROVE | 允许继续（保证存量单走完审批） |
| 关账后 PAY | 允许继续（保证存量单走完付款） |
| 提醒接收人 | 仅本租户 role_key=FINANCE 的员工 |
