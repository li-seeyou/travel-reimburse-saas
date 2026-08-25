# 系统架构与技术栈

> 本文档覆盖微服务拆分、一次请求的完整链路、common 公共组件、角色权限矩阵、多级审批规则匹配、网关限流以及前端架构。对应的「业务问题 → 技术难点 → 解决方案 → 为什么这样设计」展开式说明，便于理解每一处选型的动机。

---

## 一、技术栈选型与理由

### 1.1 后端技术栈

| 分类 | 技术 | 版本 | 用途 | 为什么选它 |
|---|---|---|---|---|
| 基础框架 | Spring Boot | 3.2.0 | 应用骨架、自动装配 | 3.x 支持 JDK17 + GraalVM |
| JDK | Java | 17 | 运行时 | LTS 版本，支持 record / switch 表达式 / 密封类 |
| 微服务治理 | Spring Cloud | 2023.0.0 | 微服务协调 | 与 Spring Boot 3.2 官方匹配版本 |
| 注册/配置中心 | Spring Cloud Alibaba + Nacos | 2022.0.0.0 | 服务注册发现 + 动态配置 | 一个组件同时搞定注册和配置，运维成本低 |
| API 网关 | Spring Cloud Gateway | - | 路由 / JWT 鉴权 / 限流统一入口 | 基于 WebFlux 非阻塞模型，适合网关 IO 密集场景 |
| ORM | MyBatis-Plus | 3.5.5 | 持久层 | SQL 可控；自带分页 / 逻辑删除 |
| 数据库 | MySQL | 8.0 | 业务数据 | utf8mb4 支持完整中文；InnoDB 行锁支撑并发 |
| 缓存 | Redis (Lettuce) | 6.x+ | 限流 / 锁 / 缓存 / 查重 / 预算 | 单线程执行 Lua 保证原子性，满足限流与扣减场景的并发安全需求 |
| 分布式锁 | Redisson | 3.32.0 | 付款 / 回调 / 关账防并发 | 提供可重入锁、看门狗自动续期等能力，减少自定义分布式锁实现的复杂度。**版本必须 3.32.0**（兼容 Spring Boot 3.2） |
| 分布式事务 | **Seata** | **2.0+（规划集成）** | **跨服务强一致性保障** | AT 模式对业务零侵入，自动生成 undo_log 反向补偿；适合"审批通过→扣预算+建付款单"等同步多写场景。**当前实现用本地事务+Feign+对账补偿，异步付款场景仍保留 MQ 最终一致方案**（详见 [transaction.md](./transaction.md)） |
| 消息队列 | RabbitMQ | 3.x | 异步付款 / 延迟队列 | 原生支持 TTL + DLX 实现延迟消息（无需插件） |
| 任务调度 | XXL-JOB | 2.4.1 | 关账提醒定时任务 | 可视化控制台、支持手动触发、执行日志留存 |
| 接口文档 | Knife4j | 4.5.0 | OpenAPI3 文档 | 基于 springdoc-openapi 2.x，UI 体验较好 |
| 工具库 | Hutool | 5.8.23 | 通用工具 | 减少重复轮子 |
| JSON | Fastjson2 | 2.0.43 | 序列化 | 统一项目 JSON 编解码 |
| JWT | JJWT | 0.12.3 | 无状态令牌签发/校验 | 微服务下无状态认证方案 |
| Excel | EasyExcel | - | 报表导出 | 流式读写，大数据量导出不 OOM |
| RPC | OpenFeign | - | 服务间调用 | 声明式 HTTP 客户端，配合 Nacos 负载均衡 |

### 1.2 前端技术栈

| 分类 | 技术 | 版本 | 用途 | 为什么选它 |
|---|---|---|---|---|
| 框架 | Vue | 3.4 | 视图层 | Composition API 逻辑复用更优 |
| 构建 | Vite | 5 | 开发/构建 | 基于原生 ESM 的开发服务器，提供快速的开发反馈 |
| UI 组件 | Element Plus | 2.6 | 组件库 | Vue3 生态成熟的中文组件库 |
| 状态管理 | Pinia | 2.1 | 全局状态 | Vue3 官方推荐 |
| 路由 | Vue Router | 4.3 | SPA 路由 | `meta.roles` 适合前端 RBAC |
| HTTP | Axios | 1.6 | 请求库 | 拦截器机制统一处理 token 注入 |
| 图表 | ECharts | 5.5 | 数据可视化 | 财务统计（趋势 / 排行 / 分布）必需 |
| 日期 | Day.js | 1.11 | 日期处理 | 2KB 替代 Moment.js |

### 1.3 中间件部署拓扑

```
中间件容器（Docker 部署，地址通过 .env.example 配置）
├── nacos        :8848   注册中心 + 配置中心
├── mysql        :3306   travel_reimburse（业务库）+ xxl_job（调度库）
├── redis        :6379
├── rabbitmq     :5672
└── xxl-job-admin:8080   accessToken 通过环境变量 XXL_JOB_ACCESS_TOKEN 配置

开发机（IDE 启动）
├── gateway-service         :8080
├── tenant-user-service     :8081
├── expense-core-service    :8082
├── audit-flow-service      :8083
├── finance-settle-service  :8084（含 xxl-job 执行器 :9999）
└── travel-reimburse-ui     :3000（Vite Dev Server）

规划新增（Seata 集成后）
└── seata-server            :8091   存储模式 db，注册到 Nacos
```

> 默认账号密码与服务器地址请参考根目录 `.env.example`，生产环境必须通过环境变量注入，不要硬编码到配置文件或写进文档。

---

## 二、微服务模块划分

```
travel-reimburse-backend
├── common                  # 公共模块：实体基类 / 工具 / 异常 / 拦截器 / RoleGuard / Redisson 锁
├── gateway-service         # 网关 :8080   —— JWT 鉴权 + Redis+Lua 令牌桶限流 + 路由转发
├── tenant-user-service     # 租户用户 :8081 —— 登录 / JWT 签发 / 租户 / 部门 / 员工 / 角色 / 菜单
├── expense-core-service    # 报销核心 :8082 —— 出差申请 / 报销单 / 发票查验查重
├── audit-flow-service      # 审批流 :8083  —— 多级审批 / 审批规则 / 超时提醒 / 时间线
└── finance-settle-service  # 财务结算 :8084 —— 付款 / 预算 / 月结关账 / 对账 / 统计 / 报表
```

**拆分原则**：按业务领域（DDD 思想）而非技术层拆分。每个服务可独立部署、独立扩容（如审批高峰只扩 audit-flow）。报销 / 出差 / 审批 / 付款虽然数据有关联，但通过 Feign（同步调用）+ MQ（最终一致）协作，规划集成 Seata 后再补充强一致保障。

---

## 三、一次请求的完整链路

```
浏览器
  │  Authorization: Bearer {jwt}
  ▼
Vite Dev Server :3000（/api 前缀代理）
  ▼
Gateway :8080
  │ ① RateLimitFilter（order=-200，先于鉴权）
  │    Redis+Lua 令牌桶：全局 QPS（默认 1000）+ 用户/IP QPS（默认 100）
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

---

## 四、common 模块关键组件

| 组件 | 文件 | 职责 |
|---|---|---|
| LoginUserContext | `common/.../utils/LoginUserContext.java` | ThreadLocal 保存当前用户（empId / tenantId / roleKey / deptId / empName） |
| UserContextInterceptor | `common/.../interceptor/UserContextInterceptor.java` | 从请求头恢复用户上下文，请求结束后清理 ThreadLocal |
| TenantEntity | `common/.../entity/TenantEntity.java` | 实体基类，自带 `tenant_id` 字段 |
| RoleGuard | `common/.../security/RoleGuard.java` | 角色守卫，7 种校验方法 |
| TenantSecurity | `common/.../security/TenantSecurity.java` | `resolveTenantId()` 防前端伪造；`validateRecordAccess()` 校验数据归属 |
| DistributedLock | `common/.../utils/DistributedLock.java` | Redisson RLock 封装：`executeWithLock(key, leaseMs, supplier)` |
| JwtUtil | `common/.../utils/JwtUtil.java` | 签发 / 解析 JWT，claims 含 tid / tname / emp / phone / role / rname / did |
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

### 5.1 审批级别与角色的映射

| audit_record.audit_level | 审批人角色 | 对应业务 |
|---|---|---|
| 1 | DEPT_MANAGER（部门主管） | 报销单一级审批 / 出差申请审批（唯一一级，通过即终态） |
| 2 | FINANCE（财务） | 报销单二级审批 |
| 3 | ENTERPRISE_ADMIN（总经理，预留） | 三级审批（当前未启用） |

### 5.2 待审批列表的数据可见性

| 当前角色 | 可见范围 |
|---|---|
| ENTERPRISE_ADMIN / PLATFORM_ADMIN | 全部审批记录 |
| FINANCE | 仅 `audit_level=2`（财务审批） |
| DEPT_MANAGER | 仅 `audit_level=1` 且 `dept_id=自己部门` |
| EMPLOYEE | 仅 `audit_emp_id=自己` |

---

## 六、多级审批规则匹配（金额驱动）

**业务问题**：报销单审批流程不能一刀切——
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

## 七、网关 Redis + Lua 令牌桶限流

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
- 单 IP 每秒请求超过配置阈值 → 超限请求收到 429
- Redis 宕机 → 全站业务不受影响（限流失效但业务可用）

---

## 八、前端架构

### 8.1 目录结构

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

### 8.2 axios 封装要点

- **请求拦截**：自动注入 `Authorization: Bearer {token}`
- **响应拦截**：
  - blob / arraybuffer（Excel 下载）直接透传
  - 处理"双层包装"（Feign 转发时 Result 嵌套 Result 的场景）
  - Integer(0/1) → Boolean 字段转换
  - `code !== 200` → ElMessage.error + reject
  - `code === 401` → 跳登录页
- **防缓存**：dashboard 等强实时接口请求参数带 `_t: Date.now()`

### 8.3 移动端适配

- `< 992px`：侧边栏切换为汉堡菜单 + 抽屉导航
- 表格在移动端切换为卡片流
- 弹窗宽度自适应

### 8.4 首页看板（按角色差异化）

| 角色 | 看板内容 |
|---|---|
| EMPLOYEE | 我的待办（驳回请修改等，link 跳转对应页面）+ 系统通知 + 快捷入口 |
| DEPT_MANAGER | 待审批列表（出差/报销分开展示，link 分别跳 `/audit/travel?bizType=2`、`/audit/expense?bizType=1`）+ 快捷入口 |
| FINANCE | 财务待办（待审批单据数+列表）+ 近 6 个月付款趋势图（ECharts 双 Y 轴）+ KPI |
| ENTERPRISE_ADMIN | 企业总览（单据量/金额/预算使用率） |
| PLATFORM_ADMIN | 全租户概览 |

**前端权限细节**：`handleApproval(todo)` 按 `todo.link` 动态跳转（报销待办→报销审批页，出差待办→出差审批页，不写死路由）。
