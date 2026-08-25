# 部署与踩坑记录

> 本文档覆盖环境准备、部署步骤、XXL-JOB 调度集成，以及开发过程中真实踩过的坑。所有中间件地址、账号密码均通过环境变量注入，默认值见根目录 `.env.example`，请勿在文档或配置文件中硬编码生产环境的真实密码与服务器 IP。

---

## 一、环境要求

| 软件 | 版本 | 备注 |
|---|---|---|
| JDK | 17+ | |
| Maven | 3.8+ | settings.xml 的 `mirrorOf` 必须设为 `central` |
| Node.js | 18+ | |
| MySQL | 8.0+ | |
| Redis | 6.0+ | |
| RabbitMQ | 3.x | |
| Nacos | 2.x | |
| XXL-JOB Admin | 2.4+ | |
| Seata Server | 2.0+ | **规划集成**（当前可不部署） |

---

## 二、中间件准备

中间件推荐用 Docker 部署，地址、账号、密码通过根目录 `.env.example` 配置：

```
nacos        :8848   注册中心 + 配置中心
mysql        :3306   travel_reimburse（业务库）+ xxl_job（调度库）
redis        :6379
rabbitmq     :5672
xxl-job-admin:8080   accessToken 通过环境变量 XXL_JOB_ACCESS_TOKEN 配置
```

> 默认账号密码请参考 `.env.example`。**生产环境必须通过环境变量注入，不要使用示例默认值，也不要把真实服务器 IP 写进 README 或提交到仓库。**

规划集成 Seata 后启动 `seata-server`（存储模式 db，注册到 Nacos）。

---

## 三、初始化数据库

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS travel_reimburse DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
mysql -u root -p travel_reimburse < travel-reimburse-backend/sql/travel_reimburse.sql

# XXL-JOB 调度库
mysql -u root -p -e "CREATE DATABASE xxl_job DEFAULT CHARACTER SET utf8mb4"
mysql -u root -p xxl_job < travel-reimburse-backend/sql/xxl_job.sql

# 集成 Seata 后追加：
# mysql -u root -p -e "CREATE DATABASE seata DEFAULT CHARACTER SET utf8mb4"
# mysql -u root -p seata < seata-server/sql/mysql.sql
# 各业务服务库创建 undo_log 表（DDL 见 transaction.md）
```

---

## 四、启动后端（按顺序）

```bash
cd travel-reimburse-backend && mvn clean compile -DskipTests
# IDE 启动（依赖 Nacos 先就绪；规划集成 Seata 后还需先启动 seata-server）：
1. GatewayApplication          :8080
2. TenantUserApplication       :8081
3. ExpenseCoreApplication      :8082
4. AuditFlowApplication        :8083
5. FinanceSettleApplication    :8084（xxl-job 执行器 :9999）
```

> **Docker 一键部署**：全栈已容器化，编排文件见根目录 `docker-compose.yml`。核心命令 `docker compose build && docker compose up -d`。

---

## 五、启动前端

```bash
cd travel-reimburse-ui
npm install
npm run dev    # http://localhost:3000
```

---

## 六、XXL-JOB 部署指南

### 6.1 部署 xxl-job-admin

```bash
# Docker 部署（推荐）
docker run -d \
  --name xxl-job-admin \
  --restart=always \
  -p 8080:8080 \
  -e PARAMS="--spring.datasource.url=jdbc:mysql://${DB_HOST}:${DB_PORT}/xxl_job?useUnicode=true&characterEncoding=UTF-8&autoReconnect=true&serverTimezone=Asia/Shanghai \
  --spring.datasource.username=${DB_USERNAME} \
  --spring.datasource.password=${DB_PASSWORD} \
  --xxl.job.accessToken=${XXL_JOB_ACCESS_TOKEN}" \
  xuxueli/xxl-job-admin:2.4.1
```

> **注意**：xxl-job-admin 默认端口 8080 与 Gateway 冲突，建议改为 8090 或用 Nginx 反代。`${XXL_JOB_ACCESS_TOKEN}` 等环境变量从 `.env` 读取，不要硬编码。

### 6.2 配置执行器

在 `finance-settle-service/src/main/resources/application.yml` 中：

```yaml
xxl:
  job:
    admin:
      addresses: ${XXL_JOB_ADMIN_ADDR}            # admin 地址（环境变量）
    access-token: ${XXL_JOB_ACCESS_TOKEN}         # 与 admin 一致
    executor:
      appname: finance-settle-service             # 执行器名称
      port: 9999                                  # 执行器端口
      logpath: /data/xxl-job/log                  # 日志路径（需创建目录）
```

### 6.3 注册任务

1. 访问 xxl-job-admin 控制台（默认账号 admin/123456，**生产环境务必修改**）
2. **执行器管理** → 新增执行器 → AppName: `finance-settle-service`
3. **任务管理** → 新增任务：
   - 任务描述：月度关账提醒（给财务人员发"X天后关账"通知）
   - JobHandler：`monthClosingNotifyJob`
   - Cron：`0 0 1 * * ?`（每日凌晨 1 点执行）
   - 路由策略：第一个
4. 启动任务

### 6.4 验证

启动 `finance-settle-service` 后，在 admin 控制台查看：
- 执行器列表中 `finance-settle-service` 在线状态为"在线"
- 手动执行一次 `monthClosingNotifyJob`，查看调度日志
- 检查 `sys_notification` 表是否新增了 type=REMIND 且 biz_type=MONTH_CLOSE 的记录（接收人 role_key=FINANCE）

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

## 八、踩坑记录

| # | 坑 | 说明 |
|---|---|---|
| 1 | Redisson 版本 | 必须 **3.32.0**。曾用错误版本导致依赖下载失败；且 gateway 必须排除 Redisson（WebFlux 冲突） |
| 2 | Maven 镜像 | settings.xml `mirrorOf` 设为 `central`，否则华为云镜像会拦截 pom 里声明的直连仓库 |
| 3 | Lua 冷启动 | budget/bank_balance 脚本必须处理 key 不存在的情况（从 DB 回填），否则首次扣减直接失败 |
| 4 | ThreadLocal 串租户 | MQ 消费者必须"消息体恢复上下文 → finally 清理"，否则线程池复用会串数据 |
| 5 | JWT 密钥一致性 | tenant-user（签发）与 gateway（校验）必须同密钥；生产用 `JWT_SECRET` 环境变量（≥32 字符） |
| 6 | xxl-job token | 执行器 accessToken 必须与 admin 容器启动参数一致，否则 `registry fail: The access token is wrong`；改 token 后需重新构建并重启服务才生效 |
| 7 | 改后端必须重启 | 运行中的 JVM 不会加载新编译的 class（曾出现磁盘代码有合并逻辑但运行实例是旧版本的排查乌龙） |
| 8 | ECharts 图例重复 | 不显式声明 `legend.data` 时，ECharts 会从**所有带 name 的组件**（含 yAxis.name）收集图例项，导致重复 |
| 9 | 跨服务多写的边界 | 审批通过跨 3 服务多写当前用 Feign 串行 + 对账补偿；规划用 Seata AT 强化；银行付款场景**不引入 Seata**（长事务行锁雪崩） |
| 10 | 关账与业务的平衡 | 关账后 APPROVE/PAY 放行是刻意设计——存量单走完流程，否则关账会把进行中的单据卡死 |
| 11 | 中间件 IP 变更 | 服务器 IP 变更后需同步更新各服务配置（Nacos/Redis/RabbitMQ/xxl-job-admin 地址），并重建 xxl-job-admin 容器的 MySQL 连接串，重启所有业务服务 |
