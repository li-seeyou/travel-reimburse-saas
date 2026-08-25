# 数据库设计与 Redis Key 规范

> 本文档覆盖数据库表清单、通用字段约定、Redis Key 全量规范，以及发票查重的 Redis + DB 双层方案。

---

## 一、数据库初始化

**初始化入口**：`travel-reimburse-backend/sql/travel_reimburse.sql`

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
mysql -u root -p travel_reimburse < travel-reimburse-backend/sql/travel_reimburse.sql
```

> 数据库连接地址、账号密码通过环境变量注入，见根目录 `.env.example`。规划集成 Seata 后还需创建 `seata` 库并在各业务服务库建 `undo_log` 表（DDL 见 [transaction.md](./transaction.md)）。

---

## 二、表清单（按模块）

| 模块 | 表 | 说明 |
|---|---|---|
| 租户用户 | platform_tenant | 平台租户（企业），含关账日 close_day、审批时限 audit_day |
| | sys_department | 部门（树形，tenant_id 隔离） |
| | sys_employee | 员工（role_key + dept_id，登录账号） |
| | sys_role / sys_menu | 角色与菜单 |
| 报销核心 | travel_apply | 出差申请（状态：0待审/1审批中/2通过/3驳回） |
| | expense_bill | 报销单（状态：0-6 状态机见 [architecture.md](./architecture.md)） |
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
| 调度 | xxl_job 库 | XXL-JOB 调度器表（见 `travel-reimburse-backend/sql/xxl_job.sql`） |
| Seata（规划） | undo_log | Seata AT 模式回滚镜像（集成后每服务库各自维护） |

---

## 三、通用字段约定

所有业务表统一携带：`tenant_id`（租户隔离）、`is_deleted`（MyBatis-Plus 逻辑删除）、`create_time` / `update_time`（审计）。

---

## 四、Redis Key 规范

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

## 五、发票查重（Redis + DB 双层）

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
- Redis 作为高频查重场景的快速路径，减少重复数据库查询；
- MySQL 唯一索引作为最终数据约束和 Redis 异常时的兜底；
- Redis 数据丢失或过期后，可通过数据库查询恢复判断结果。

**最终行为**：员工在报销单 A 上传发票 X 后删除，再在报销单 B 重新上传发票 X → 系统允许（X 未实际入账）
