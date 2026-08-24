<template>
  <div class="home-container">

    <!-- ══════════════════════════════════════════════
         欢迎横幅 - Aurora 极光风格
         深色多层渐变 + 几何光斑 + 玻璃信息卡 + 装饰几何
    ══════════════════════════════════════════════ -->
    <div class="hero-section">
      <!-- 背景层 -->
      <div class="hero-bg">
        <div class="hero-orb hero-orb-1"></div>
        <div class="hero-orb hero-orb-2"></div>
        <div class="hero-orb hero-orb-3"></div>
        <div class="hero-grid"></div>
        <div class="hero-noise"></div>
      </div>

      <!-- 装饰几何图形（右上 + 右下） -->
      <svg class="hero-deco hero-deco-1" viewBox="0 0 200 200" fill="none" aria-hidden="true">
        <defs>
          <linearGradient id="decoGrad1" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#a5b4fc" stop-opacity="0.4"/>
            <stop offset="100%" stop-color="#a5b4fc" stop-opacity="0"/>
          </linearGradient>
        </defs>
        <circle cx="100" cy="100" r="80" stroke="url(#decoGrad1)" stroke-width="1" fill="none"/>
        <circle cx="100" cy="100" r="60" stroke="url(#decoGrad1)" stroke-width="1" fill="none"/>
        <circle cx="100" cy="100" r="40" stroke="url(#decoGrad1)" stroke-width="1" fill="none"/>
        <circle cx="100" cy="100" r="6" fill="#a5b4fc" fill-opacity="0.5"/>
      </svg>
      <svg class="hero-deco hero-deco-2" viewBox="0 0 120 120" fill="none" aria-hidden="true">
        <defs>
          <linearGradient id="decoGrad2" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#f9a8d4" stop-opacity="0.5"/>
            <stop offset="100%" stop-color="#f9a8d4" stop-opacity="0"/>
          </linearGradient>
        </defs>
        <path d="M 10 60 L 60 10 L 110 60 L 60 110 Z" stroke="url(#decoGrad2)" stroke-width="1" fill="none"/>
        <path d="M 30 60 L 60 30 L 90 60 L 60 90 Z" stroke="url(#decoGrad2)" stroke-width="1" fill="none"/>
        <circle cx="60" cy="60" r="4" fill="#f9a8d4" fill-opacity="0.6"/>
      </svg>

      <div class="hero-content">
        <div class="hero-left">
          <div class="hero-tag">
            <span class="tag-pulse"></span>
            <span>实时数据 · {{ currentDate }} · {{ weekDay }}</span>
          </div>
          <h1 class="hero-title">
            {{ greeting }}，<span class="hero-name">{{ userStore.userInfo?.empName || '用户' }}</span>
          </h1>
          <p class="hero-subtitle">{{ roleWelcome }}</p>
        </div>

      </div>
    </div>

    <!-- KPI 统计行 -->
    <div class="kpi-strip">
      <!-- 员工 -->
      <template v-if="userStore.roleKey === 'EMPLOYEE'">
        <div class="kpi-tile">
          <div class="kpi-icon"><el-icon><Document /></el-icon></div>
          <div class="kpi-body">
            <span class="kpi-num">{{ stats.myBills }}</span>
            <span class="kpi-label">我的报销单</span>
          </div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon pink"><el-icon><Wallet /></el-icon></div>
          <div class="kpi-body">
            <span class="kpi-num">¥{{ (stats.totalExpense||0).toLocaleString() }}</span>
            <span class="kpi-label">累计报销金额</span>
          </div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon cyan"><el-icon><Promotion /></el-icon></div>
          <div class="kpi-body">
            <span class="kpi-num">{{ stats.travelCount }}</span>
            <span class="kpi-label">出差次数</span>
          </div>
        </div>
      </template>

      <!-- 部门主管 -->
      <template v-else-if="userStore.roleKey === 'DEPT_MANAGER'">
        <div class="kpi-tile">
          <div class="kpi-icon warn"><el-icon><Bell /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num warn">{{ stats.pendingApprovals }}</span><span class="kpi-label">待审批</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon"><el-icon><User /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.teamMembers }}</span><span class="kpi-label">团队成员</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon pink"><el-icon><Coin /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">¥{{ (stats.teamExpense||0).toLocaleString() }}</span><span class="kpi-label">团队报销</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon" :class="budgetUsagePercent>=90?'danger':budgetUsagePercent>=70?'warn':'ok'"><el-icon><TrendCharts /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num" :class="budgetUsagePercent>=90?'warn':''">{{ budgetUsagePercent }}%</span><span class="kpi-label">预算使用率</span></div>
        </div>
      </template>

      <!-- 财务 -->
      <template v-else-if="userStore.roleKey === 'FINANCE'">
        <div class="kpi-tile">
          <div class="kpi-icon warn"><el-icon><Wallet /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num warn">{{ stats.pendingPayments }}</span><span class="kpi-label">待付款</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon cyan"><el-icon><Money /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">¥{{ (stats.monthPayAmount||0).toLocaleString() }}</span><span class="kpi-label">本月付款</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon ok"><el-icon><Document /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.monthBills }}</span><span class="kpi-label">本月单据</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon amber"><el-icon><TrendCharts /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.invoiceRate }}%</span><span class="kpi-label">发票完整率</span></div>
        </div>
      </template>

      <!-- 企业管理员 -->
      <template v-else-if="userStore.roleKey === 'ENTERPRISE_ADMIN'">
        <div class="kpi-tile">
          <div class="kpi-icon"><el-icon><User /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.employees }}</span><span class="kpi-label">员工总数</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon pink"><el-icon><Coin /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">¥{{ (stats.totalBudget||0).toLocaleString() }}</span><span class="kpi-label">总预算</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon cyan"><el-icon><Document /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.monthBills }}</span><span class="kpi-label">本月单据</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon ok"><el-icon><TrendCharts /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">¥{{ (stats.avgExpense||0).toLocaleString() }}</span><span class="kpi-label">人均报销</span></div>
        </div>
      </template>

      <!-- 平台管理员 -->
      <template v-else-if="userStore.roleKey === 'PLATFORM_ADMIN'">
        <div class="kpi-tile">
          <div class="kpi-icon"><el-icon><OfficeBuilding /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.tenants }}</span><span class="kpi-label">企业总数</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon pink"><el-icon><User /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.users }}</span><span class="kpi-label">用户总数</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon cyan"><el-icon><Document /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">{{ stats.totalBills }}</span><span class="kpi-label">单据总数</span></div>
        </div>
        <div class="kpi-divider" />
        <div class="kpi-tile">
          <div class="kpi-icon ok"><el-icon><TrendCharts /></el-icon></div>
          <div class="kpi-body"><span class="kpi-num">¥{{ (stats.totalAmount||0).toLocaleString() }}</span><span class="kpi-label">总交易额</span></div>
        </div>
      </template>

      <!-- 默认 -->
      <template v-else>
        <div class="kpi-tile"><div class="kpi-icon warn"><el-icon><Document /></el-icon></div><div class="kpi-body"><span class="kpi-num warn">{{ stats.pendingBills }}</span><span class="kpi-label">待审批单据</span></div></div>
        <div class="kpi-divider" />
        <div class="kpi-tile"><div class="kpi-icon pink"><el-icon><Wallet /></el-icon></div><div class="kpi-body"><span class="kpi-num">¥{{ (stats.monthExpense||0).toLocaleString() }}</span><span class="kpi-label">本月报销金额</span></div></div>
        <div class="kpi-divider" />
        <div class="kpi-tile"><div class="kpi-icon cyan"><el-icon><Promotion /></el-icon></div><div class="kpi-body"><span class="kpi-num">{{ stats.travelCount }}</span><span class="kpi-label">出差次数</span></div></div>
        <div class="kpi-divider" />
        <div class="kpi-tile"><div class="kpi-icon ok"><el-icon><Coin /></el-icon></div><div class="kpi-body"><span class="kpi-num">¥{{ (stats.budgetSurplus||0).toLocaleString() }}</span><span class="kpi-label">剩余预算</span></div></div>
      </template>
    </div>

    <!-- ══════════════════════════════════════════════
         财务首页：图表区
         左 仪表盘(完成度) + 右 趋势图(6个月)，左右并排
    ══════════════════════════════════════════════ -->
    <div v-if="userStore.roleKey === 'FINANCE'" class="finance-hero-charts">
      <div class="finance-chart-card gauge-card">
        <div class="chart-card-header">
          <div class="chart-card-title">
            <span class="title-dot blue" />
            <span>本月付款完成度</span>
          </div>
          <div class="chart-card-meta">
            <span class="meta-label">已付</span>
            <span class="meta-val blue">¥{{ (stats.monthPayAmount||0).toLocaleString() }}</span>
            <span class="meta-sep">/</span>
            <span class="meta-label">待付</span>
            <span class="meta-val warn">¥{{ (stats.pendingPayAmount||0).toLocaleString() }}</span>
            <span class="meta-sep">/</span>
            <span class="meta-label">{{ stats.pendingPayments }} 笔</span>
          </div>
        </div>
        <div class="finance-gauge-wrapper">
          <BaseChart :option="financeGaugeOption" height="260px" />
        </div>
      </div>
      <div class="finance-chart-card trend-card">
        <div class="chart-card-header">
          <div class="chart-card-title">
            <span class="title-dot green" />
            <span>近 6 个月付款趋势</span>
          </div>
          <el-button type="primary" link @click="$router.push('/statistics/overview')">统计管理 →</el-button>
        </div>
        <BaseChart :option="financeTrendOption" height="260px" />
      </div>
    </div>

    <!-- ══════════════════════════════════════════════
         主内容区：左(主内容) + 右(侧边栏)
    ══════════════════════════════════════════════ -->
    <div class="home-main">

      <!-- ─────────── 左侧主内容 ─────────── -->
      <div class="main-col">

        <!-- 快捷操作 - 员工 -->
        <div v-if="userStore.roleKey === 'EMPLOYEE'" class="section-card">
          <div class="section-title">
            <span class="section-icon"><el-icon><Grid /></el-icon></span>
            <span>快捷入口</span>
          </div>
          <div class="quick-grid">
            <div class="quick-btn" @click="openAddTravel">
              <div class="quick-icon" style="background:linear-gradient(135deg,#5b6bf5,#7c3aed);box-shadow:0 4px 12px -4px rgba(91,107,245,0.4)"><el-icon><Promotion /></el-icon></div>
              <span>新建出差</span>
            </div>
            <div class="quick-btn" @click="openAddBill">
              <div class="quick-icon" style="background:linear-gradient(135deg,#7c3aed,#ec4899);box-shadow:0 4px 12px -4px rgba(124,58,237,0.4)"><el-icon><Document /></el-icon></div>
              <span>新建报销</span>
            </div>
            <div class="quick-btn" @click="openMyIncome">
              <div class="quick-icon" style="background:linear-gradient(135deg,#10b981,#06b6d4);box-shadow:0 4px 12px -4px rgba(16,185,129,0.4)"><el-icon><Wallet /></el-icon></div>
              <span>报销明细</span>
            </div>
          </div>
        </div>

        <!-- 快捷操作 - 部门主管 -->
        <div v-else-if="userStore.roleKey === 'DEPT_MANAGER'" class="section-card">
          <div class="section-title">
            <span class="section-icon"><el-icon><Grid /></el-icon></span>
            <span>快捷入口</span>
          </div>
          <div class="quick-grid">
            <div class="quick-btn" @click="openAddEmployee">
              <div class="quick-icon" style="background:linear-gradient(135deg,#5b6bf5,#7c3aed);box-shadow:0 4px 12px -4px rgba(91,107,245,0.4)"><el-icon><Plus /></el-icon></div>
              <span>新增员工</span>
            </div>
            <div class="quick-btn" @click="openAddTravel">
              <div class="quick-icon" style="background:linear-gradient(135deg,#7c3aed,#ec4899);box-shadow:0 4px 12px -4px rgba(124,58,237,0.4)"><el-icon><Promotion /></el-icon></div>
              <span>新增出差</span>
            </div>
            <div class="quick-btn" @click="auditHistoryVisible = true">
              <div class="quick-icon" style="background:linear-gradient(135deg,#06b6d4,#0ea5e9);box-shadow:0 4px 12px -4px rgba(6,182,212,0.4)"><el-icon><Clock /></el-icon></div>
              <span>审批历史</span>
            </div>
            <div class="quick-btn" @click="handleViewBudget">
              <div class="quick-icon" style="background:linear-gradient(135deg,#10b981,#06b6d4);box-shadow:0 4px 12px -4px rgba(16,185,129,0.4)"><el-icon><Coin /></el-icon></div>
              <span>查看预算</span>
            </div>
          </div>
        </div>

        <!-- 快捷操作 - 企业管理员 -->
        <div v-else-if="userStore.roleKey === 'ENTERPRISE_ADMIN'" class="section-card">
          <div class="section-title">
            <span class="section-icon"><el-icon><Grid /></el-icon></span>
            <span>快捷入口</span>
          </div>
          <div class="quick-grid">
            <div class="quick-btn" @click="$router.push('/enterprise/employee')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#5b6bf5,#7c3aed);box-shadow:0 4px 12px -4px rgba(91,107,245,0.4)"><el-icon><User /></el-icon></div>
              <span>员工管理</span>
            </div>
            <div class="quick-btn" @click="$router.push('/enterprise/department')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#7c3aed,#ec4899);box-shadow:0 4px 12px -4px rgba(124,58,237,0.4)"><el-icon><OfficeBuilding /></el-icon></div>
              <span>部门管理</span>
            </div>
            <div class="quick-btn" @click="$router.push('/enterprise/budget')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#06b6d4,#0ea5e9);box-shadow:0 4px 12px -4px rgba(6,182,212,0.4)"><el-icon><Coin /></el-icon></div>
              <span>预算管理</span>
            </div>
            <div class="quick-btn" @click="$router.push('/enterprise/approvalRule')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#10b981,#06b6d4);box-shadow:0 4px 12px -4px rgba(16,185,129,0.4)"><el-icon><SetUp /></el-icon></div>
              <span>审批规则</span>
            </div>
            <div class="quick-btn" @click="openFinanceConfig">
              <div class="quick-icon" style="background:linear-gradient(135deg,#f59e0b,#f97316);box-shadow:0 4px 12px -4px rgba(245,158,11,0.4)"><el-icon><Calendar /></el-icon></div>
              <span>关账规则</span>
            </div>
          </div>
        </div>

        <!-- 快捷操作 - 平台管理员 -->
        <div v-else-if="userStore.roleKey === 'PLATFORM_ADMIN'" class="section-card">
          <div class="section-title">
            <span class="section-icon"><el-icon><Grid /></el-icon></span>
            <span>快捷入口</span>
          </div>
          <div class="quick-grid">
            <div class="quick-btn" @click="$router.push('/system/tenant')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#5b6bf5,#7c3aed);box-shadow:0 4px 12px -4px rgba(91,107,245,0.4)"><el-icon><OfficeBuilding /></el-icon></div>
              <span>租户管理</span>
            </div>
            <div class="quick-btn" @click="$router.push('/system/parameter')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#7c3aed,#ec4899);box-shadow:0 4px 12px -4px rgba(124,58,237,0.4)"><el-icon><Setting /></el-icon></div>
              <span>参数配置</span>
            </div>
            <div class="quick-btn" @click="$router.push('/system/operation')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#06b6d4,#0ea5e9);box-shadow:0 4px 12px -4px rgba(6,182,212,0.4)"><el-icon><Monitor /></el-icon></div>
              <span>运维管控</span>
            </div>
            <div class="quick-btn" @click="$router.push('/settings/permission')">
              <div class="quick-icon" style="background:linear-gradient(135deg,#10b981,#06b6d4);box-shadow:0 4px 12px -4px rgba(16,185,129,0.4)"><el-icon><Key /></el-icon></div>
              <span>权限菜单</span>
            </div>
          </div>
        </div>

        <!-- 部门预算概览 - 部门主管 -->
        <div v-if="userStore.roleKey === 'DEPT_MANAGER'" class="section-card mt">
          <div class="section-title">
            <span class="section-icon theme-pink"><el-icon><Coin /></el-icon></span>
            <span>部门预算使用概览</span>
            <el-button type="primary" link @click="handleViewBudget" style="margin-left:auto">详情 →</el-button>
          </div>
          <div class="dept-budget-layout">
            <div class="dept-chart"><BaseChart :option="deptBudgetDonutOption" height="240px" /></div>
            <div class="dept-info">
              <div class="info-row"><span class="info-lbl">本月预算总额</span><span class="info-val">¥{{ (stats.budgetTotal||0).toLocaleString() }}</span></div>
              <div class="info-row"><span class="info-lbl">已付款金额</span><span class="info-val used">¥{{ (stats.budgetUsed||0).toLocaleString() }}</span></div>
              <div class="info-row"><span class="info-lbl">剩余预算</span>
                <span class="info-val" :class="(stats.budgetTotal-stats.budgetUsed)<0?'neg':'pos'">
                  ¥{{ ((stats.budgetTotal||0)-(stats.budgetUsed||0)).toLocaleString() }}
                </span>
              </div>
              <div class="info-row"><span class="info-lbl">使用率</span>
                <span class="info-val" :class="budgetUsagePercent>=90?'neg':budgetUsagePercent>=70?'warn':'pos'">
                  {{ budgetUsagePercent }}%
                </span>
              </div>
            </div>
          </div>
        </div>

        <!-- 财务首页 - 最近流水（仅展示企业侧支出，员工收入不显示在本表） -->
        <div v-if="userStore.roleKey === 'FINANCE'" class="section-card mt">
          <div class="section-title">
            <span class="section-icon theme-cyan"><el-icon><List /></el-icon></span>
            <span>最近流水</span>
            <span class="section-tip">（仅展示企业支出）</span>
            <el-button type="primary" link @click="$router.push('/finance/ledger')" style="margin-left:auto">流水台账 →</el-button>
          </div>
          <div v-if="recentLedger.length === 0" class="empty-mini">
            <el-icon size="32" color="#dcdfe6"><Document /></el-icon>
            <span>暂无流水记录</span>
          </div>
          <div v-else class="ledger-list">
            <div v-for="item in recentLedger" :key="item.id" class="ledger-item">
              <div class="ledger-left">
                <div class="ledger-icon" :class="item.direction===1?'income':'expense'">
                  <el-icon><Top v-if="item.direction===1" /><Bottom v-if="item.direction===2" /></el-icon>
                </div>
                <div class="ledger-info">
                  <span class="ledger-biz">{{ item.bizNo || '—' }}</span>
                  <span class="ledger-meta">
                    {{ item.cardName || '' }} · {{ item.empName || '' }}
                    · {{ item.happenedTime ? formatLedgerTime(item.happenedTime) : '' }}
                  </span>
                </div>
              </div>
              <div class="ledger-right">
                <span class="ledger-amount" :class="item.direction===1?'income':'expense'">
                  {{ item.direction===1?'+':'-' }}¥{{ (item.amount||0).toLocaleString() }}
                </span>
                <el-tag :type="item.direction===1?'success':'danger'" size="small">
                  {{ item.direction===1?'收入':'支出' }}
                </el-tag>
              </div>
            </div>
          </div>
        </div>

        <!-- 企业概览 - 企业管理员 -->
        <div v-if="userStore.roleKey === 'ENTERPRISE_ADMIN'" class="section-card mt">
          <div class="section-title">
            <span class="section-icon theme-pink"><el-icon><TrendCharts /></el-icon></span>
            <span>本月各部门报销概览</span>
            <el-button type="primary" link style="margin-left:auto" @click="detailDialogVisible = true">查看详情</el-button>
          </div>
          <BaseChart :option="deptExpenseChartOption" height="280px" v-if="deptExpense.length>0" />
          <ResponsiveTable v-else :data="deptExpense">
            <template #columns>
            <el-table-column prop="deptName" label="部门" min-width="140" />
            <el-table-column prop="bills" label="单据数" width="100" align="center" />
            <el-table-column label="报销金额" min-width="120" align="right">
              <template #default="{ row }"><span class="money">¥{{ (row.totalAmount||0).toLocaleString() }}</span></template>
            </el-table-column>
            <el-table-column prop="budgetAmount" label="预算金额" min-width="120" align="right" />
            <el-table-column label="使用率" min-width="180">
              <template #default="{ row }">
                <el-progress :percentage="row.usageRate||0" :color="getProgressColor(row.usageRate||0)" :stroke-width="10" />
              </template>
            </el-table-column>
            </template>

            <template #card-header="{ row }">
              <span class="responsive-card__value" style="font-weight: 600;">{{ row.deptName }}</span>
              <span class="money" style="font-size: 13px;">¥{{ (row.totalAmount||0).toLocaleString() }}</span>
            </template>

            <template #card-body="{ row }">
              <div class="responsive-card__row">
                <span class="responsive-card__label">单据数</span>
                <span class="responsive-card__value">{{ row.bills || 0 }}</span>
              </div>
              <div class="responsive-card__row">
                <span class="responsive-card__label">预算金额</span>
                <span class="responsive-card__value">¥{{ (row.budgetAmount||0).toLocaleString() }}</span>
              </div>
              <div class="responsive-card__row responsive-card__full">
                <span class="responsive-card__label">使用率</span>
                <el-progress :percentage="row.usageRate||0" :color="getProgressColor(row.usageRate||0)" :stroke-width="10" />
              </div>
            </template>
          </ResponsiveTable>
        </div>

        <!-- 本月各部门报销概览 - 详情弹窗 -->
        <el-dialog v-model="detailDialogVisible" title="本月各部门报销详情" width="900px" top="6vh">
          <div class="detail-summary">
            <div class="summary-item">
              <span class="summary-label">部门总数</span>
              <span class="summary-value primary">{{ deptExpense.length }}</span>
              <span class="summary-unit">个</span>
            </div>
            <div class="summary-divider" />
            <div class="summary-item">
              <span class="summary-label">单据总数</span>
              <span class="summary-value">{{ deptExpenseSummary.bills }}</span>
              <span class="summary-unit">单</span>
            </div>
            <div class="summary-divider" />
            <div class="summary-item">
              <span class="summary-label">报销总额</span>
              <span class="summary-value warn">¥{{ (deptExpenseSummary.totalAmount||0).toLocaleString() }}</span>
            </div>
            <div class="summary-divider" />
            <div class="summary-item">
              <span class="summary-label">总预算</span>
              <span class="summary-value">¥{{ (deptExpenseSummary.budgetAmount||0).toLocaleString() }}</span>
            </div>
            <div class="summary-divider" />
            <div class="summary-item">
              <span class="summary-label">平均使用率</span>
              <span class="summary-value" :class="{ danger: deptExpenseSummary.usageRate >= 90 }">
                {{ deptExpenseSummary.usageRate }}%
              </span>
            </div>
          </div>

          <div class="detail-chart">
            <BaseChart :option="deptExpenseChartOption" height="260px" />
          </div>

          <el-table :data="deptExpense" border stripe size="small" max-height="380">
            <el-table-column type="index" label="#" width="50" align="center" />
            <el-table-column prop="deptName" label="部门名称" min-width="140" />
            <el-table-column prop="bills" label="单据数" width="100" align="center" />
            <el-table-column label="报销金额" min-width="140" align="right">
              <template #default="{ row }"><span class="money">¥{{ (row.totalAmount||0).toLocaleString() }}</span></template>
            </el-table-column>
            <el-table-column label="预算金额" min-width="140" align="right">
              <template #default="{ row }">
                <span class="money">¥{{ (row.budgetAmount||0).toLocaleString() }}</span>
              </template>
            </el-table-column>
            <el-table-column label="剩余预算" min-width="140" align="right">
              <template #default="{ row }">
                <span class="money" :class="{ danger: (row.budgetAmount - row.totalAmount) < 0 }">
                  ¥{{ ((row.budgetAmount||0) - (row.totalAmount||0)).toLocaleString() }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="使用率" min-width="200">
              <template #default="{ row }">
                <el-progress :percentage="row.usageRate||0" :color="getProgressColor(row.usageRate||0)" :stroke-width="12" />
              </template>
            </el-table-column>
          </el-table>

          <template #footer>
            <div class="dialog-footer">
              <el-button @click="detailDialogVisible = false">关闭</el-button>
              <el-button type="primary" @click="goReport">查看完整报表</el-button>
            </div>
          </template>
        </el-dialog>

        <!-- 平台概览 - 平台管理员 -->
        <div v-if="userStore.roleKey === 'PLATFORM_ADMIN'" class="section-card mt">
          <div class="section-title">
            <span class="section-icon theme-pink"><el-icon><OfficeBuilding /></el-icon></span>
            <span>最近注册企业</span>
            <el-button type="primary" link @click="$router.push('/system/tenant')" style="margin-left:auto">查看全部 →</el-button>
          </div>
          <ResponsiveTable :data="recentTenants">
            <template #columns>
            <el-table-column prop="companyName" label="企业名称" min-width="180" />
            <el-table-column prop="contactName" label="联系人" min-width="100" />
            <el-table-column prop="contactPhone" label="联系电话" min-width="130" />
            <el-table-column label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status===1?'success':'info'" size="small">{{ row.status===1?'正常':'冻结' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="注册时间" min-width="160" />
            </template>

            <template #card-header="{ row }">
              <span class="responsive-card__value" style="font-weight: 600;">{{ row.companyName }}</span>
              <el-tag :type="row.status===1?'success':'info'" size="small">{{ row.status===1?'正常':'冻结' }}</el-tag>
            </template>

            <template #card-body="{ row }">
              <div class="responsive-card__row">
                <span class="responsive-card__label">联系人</span>
                <span class="responsive-card__value">{{ row.contactName || '—' }}</span>
              </div>
              <div class="responsive-card__row">
                <span class="responsive-card__label">联系电话</span>
                <span class="responsive-card__value">{{ row.contactPhone || '—' }}</span>
              </div>
              <div class="responsive-card__row responsive-card__full">
                <span class="responsive-card__label">注册时间</span>
                <span class="responsive-card__value">{{ row.createTime || '—' }}</span>
              </div>
            </template>
          </ResponsiveTable>
        </div>

        <!-- 我的最近报销 - 员工
             参考财务"最近流水"卡片样式：固定高度 400px，内部列表可滚动 -->
        <div v-if="userStore.roleKey === 'EMPLOYEE'" class="section-card mt recent-bills-card">
          <div class="section-title">
            <span class="section-icon"><el-icon><Document /></el-icon></span>
            <span>我的最近报销</span>
            <span class="section-tip">最近 10 条</span>
            <el-button type="primary" link @click="$router.push('/expense/bill?type=mine')" style="margin-left:auto">查看全部 →</el-button>
          </div>

          <!-- 顶部 mini 汇总 -->
          <div class="bills-summary">
            <div class="bs-item">
              <span class="bs-label">审批中</span>
              <span class="bs-value pending">{{ billsSummary.pending }}</span>
            </div>
            <div class="bs-divider"></div>
            <div class="bs-item">
              <span class="bs-label">已付款</span>
              <span class="bs-value paid">{{ billsSummary.paid }}</span>
            </div>
            <div class="bs-divider"></div>
            <div class="bs-item">
              <span class="bs-label">合计金额</span>
              <span class="bs-value money">¥{{ billsSummary.totalAmount.toLocaleString() }}</span>
            </div>
          </div>

          <div v-if="recentBills.length === 0" class="empty-mini">
            <el-icon size="32" color="#dcdfe6"><Document /></el-icon>
            <span>暂无报销记录</span>
          </div>
          <div v-else class="ledger-list bills-list">
            <div v-for="row in recentBills" :key="row.id" class="ledger-item">
              <div class="ledger-left">
                <div class="ledger-icon" :class="getBillIconClass(row.status)">
                  <el-icon><Document /></el-icon>
                </div>
                <div class="ledger-info">
                  <span class="ledger-biz">{{ row.billNo || '—' }}</span>
                  <span class="ledger-meta">
                    {{ getStatusLabel('bill', row.status) }}
                    · {{ formatDateTime(row.createTime, 'MM-DD HH:mm') }}
                  </span>
                </div>
              </div>
              <div class="ledger-right">
                <span class="ledger-amount" :class="getBillAmountClass(row.status)">
                  ¥{{ (row.totalAmount || 0).toLocaleString() }}
                </span>
                <el-tag :type="getStatusColor('bill', row.status)" size="small">
                  {{ getStatusLabel('bill', row.status) }}
                </el-tag>
              </div>
            </div>
          </div>
        </div>

      </div>

      <!-- ─────────── 右侧边栏 ─────────── -->
      <div class="sidebar-col">

        <!-- 财务待办 -->
        <div v-if="userStore.roleKey === 'FINANCE'" class="todo-card">
          <div class="section-title sm">
            <span class="section-icon theme-amber"><el-icon><Bell /></el-icon></span>
            <span>财务待办</span>
            <span v-if="financeTodos.length>0" class="todo-count">{{ financeTodos.length }}</span>
          </div>
          <div class="todo-list">
            <div v-if="financeTodos.length===0" class="empty-state">
              <el-icon size="36" color="#dcdfe6"><SuccessFilled /></el-icon>
              <p>暂无待办</p>
            </div>
            <div v-else v-for="todo in financeTodos" :key="todo.id" class="todo-item" @click="handleFinanceTodo(todo)">
              <div class="todo-item-left">
                <div class="todo-dot" :class="todo.type==='warning'?'warn':'info'" />
                <div>
                  <p class="todo-title">{{ todo.title }}</p>
                  <p class="todo-desc">{{ todo.description }}</p>
                </div>
              </div>
              <el-button :type="getTodoBtnType(todo)" size="small" round>{{ getTodoBtnLabel(todo,'处理') }}</el-button>
            </div>
          </div>
        </div>

        <!-- 审批提醒 - 部门主管 -->
        <div v-if="userStore.roleKey === 'DEPT_MANAGER'" class="todo-card">
          <div class="section-title sm">
            <span class="section-icon theme-pink"><el-icon><Bell /></el-icon></span>
            <span>审批提醒</span>
            <span v-if="approvalTodos.length>0" class="todo-count">{{ approvalTodos.length }}</span>
          </div>
          <div class="todo-list">
            <div v-if="approvalTodos.length===0" class="empty-state">
              <el-icon size="36" color="#dcdfe6"><SuccessFilled /></el-icon>
              <p>暂无待审批</p>
            </div>
            <div v-else v-for="todo in approvalTodos" :key="todo.id" class="todo-item" @click="handleApproval(todo)">
              <div class="todo-item-left">
                <div class="todo-dot warn" />
                <div><p class="todo-title">{{ todo.title }}</p><p class="todo-desc">{{ todo.description }}</p></div>
              </div>
              <el-button type="warning" size="small" round>{{ getTodoBtnLabel(todo,'去审批') }}</el-button>
            </div>
          </div>
        </div>

        <!-- 我的待办 - 员工 -->
        <div v-if="userStore.roleKey === 'EMPLOYEE'" class="todo-card">
          <div class="section-title sm">
            <span class="section-icon"><el-icon><Bell /></el-icon></span>
            <span>我的待办</span>
            <span v-if="myTodos.length>0" class="todo-count">{{ myTodos.length }}</span>
          </div>
          <div class="todo-list">
            <div v-if="myTodos.length===0" class="empty-state">
              <el-icon size="36" color="#dcdfe6"><SuccessFilled /></el-icon>
              <p>暂无待办事项</p>
            </div>
            <div v-else v-for="todo in myTodos" :key="todo.id" class="todo-item" @click="handleTodo(todo)">
              <div class="todo-item-left">
                <div class="todo-dot info" />
                <div><p class="todo-title">{{ todo.title }}</p><p class="todo-desc">{{ todo.description }}</p></div>
              </div>
              <el-button :type="getTodoBtnType(todo)" size="small" round>{{ getTodoBtnLabel(todo,'处理') }}</el-button>
            </div>
          </div>
        </div>

        <!-- 企业待办 - 企业管理员 -->
        <div v-if="userStore.roleKey === 'ENTERPRISE_ADMIN'" class="todo-card">
          <div class="section-title sm">
            <span class="section-icon theme-ok"><el-icon><Bell /></el-icon></span>
            <span>管理提醒</span>
            <span v-if="adminTodos.length>0" class="todo-count">{{ adminTodos.length }}</span>
          </div>
          <div class="todo-list">
            <div v-if="adminTodos.length===0" class="empty-state">
              <el-icon size="36" color="#dcdfe6"><SuccessFilled /></el-icon>
              <p>暂无提醒</p>
            </div>
            <div v-else v-for="todo in adminTodos" :key="todo.id" class="todo-item" @click="handleAdminTodo(todo)">
              <div class="todo-item-left"><div class="todo-dot info" /><div><p class="todo-title">{{ todo.title }}</p><p class="todo-desc">{{ todo.description }}</p></div></div>
              <el-button :type="getTodoBtnType(todo)" size="small" round>{{ getTodoBtnLabel(todo,'查看') }}</el-button>
            </div>
          </div>
        </div>

        <!-- 平台待办 - 平台管理员 -->
        <div v-if="userStore.roleKey === 'PLATFORM_ADMIN'" class="todo-card">
          <div class="section-title sm">
            <span class="section-icon theme-amber"><el-icon><Bell /></el-icon></span>
            <span>平台提醒</span>
            <span v-if="platformTodos.length>0" class="todo-count">{{ platformTodos.length }}</span>
          </div>
          <div class="todo-list">
            <div v-if="platformTodos.length===0" class="empty-state">
              <el-icon size="36" color="#dcdfe6"><SuccessFilled /></el-icon>
              <p>暂无提醒</p>
            </div>
            <div v-else v-for="todo in platformTodos" :key="todo.id" class="todo-item" @click="handlePlatformTodo(todo)">
              <div class="todo-item-left"><div class="todo-dot info" /><div><p class="todo-title">{{ todo.title }}</p><p class="todo-desc">{{ todo.description }}</p></div></div>
              <el-button :type="getTodoBtnType(todo)" size="small" round>{{ getTodoBtnLabel(todo,'查看') }}</el-button>
            </div>
          </div>
        </div>

        <!-- 系统通知（所有角色都有）
             参考手机短信样式：默认只展示类型 + 标题 + 时间，正文进弹窗看。 -->
        <div class="notice-card">
          <div class="section-title sm">
            <span class="section-icon theme-cyan"><el-icon><Bell /></el-icon></span>
            <span>系统通知</span>
            <el-badge v-if="unreadCount>0" :value="unreadCount" type="primary" style="margin-left:6px" />
            <span
              v-if="unreadCount>0"
              class="notice-markall"
              @click.stop="markAllNotificationRead"
            >全部已读</span>
          </div>
          <div class="notice-list">
            <div v-if="!notifications||notifications.length===0" class="notice-empty">
              <el-icon size="36" color="#dcdfe6"><BellFilled /></el-icon>
              <p>暂无系统通知</p>
            </div>
            <div
              v-for="notice in notifications"
              :key="notice.id"
              class="notice-item sms-row"
              :class="notice.isRead===0?'unread':''"
              @click="openNotification(notice)"
            >
              <div class="sms-dot" v-if="notice.isRead===0"></div>
              <el-tag class="sms-tag" :type="getNoticeTagType(notice.type)" size="small">{{ notice.typeName || getNoticeTagLabel(notice.type) }}</el-tag>
              <div class="sms-body">
                <div class="sms-line1">
                  <span class="sms-title">{{ notice.title }}</span>
                </div>
                <div class="sms-line2" v-if="notice.content">
                  {{ notice.content }}
                </div>
              </div>
              <span class="sms-time">{{ notice.createTime }}</span>
            </div>
          </div>
        </div>

        <!-- 系统通知详情弹窗 -->
        <el-dialog
          v-model="noticeDialogVisible"
          width="520px"
          top="10vh"
          :show-close="false"
          class="notice-dialog"
        >
          <template #header>
            <div class="notice-dialog-header">
              <el-tag :type="getNoticeTagType(activeNotice?.type)" size="small">
                {{ activeNotice?.typeName || getNoticeTagLabel(activeNotice?.type) }}
              </el-tag>
              <span class="notice-dialog-title">{{ activeNotice?.title }}</span>
              <button class="notice-dialog-close" @click="noticeDialogVisible = false">
                <el-icon><Close /></el-icon>
              </button>
            </div>
          </template>

          <div class="notice-dialog-body" v-if="activeNotice">
            <div class="notice-dialog-time">
              <el-icon><Clock /></el-icon>
              <span>{{ activeNotice.createTime }}</span>
            </div>
            <div class="notice-dialog-content">{{ activeNotice.content || '（无正文）' }}</div>
          </div>

          <template #footer>
            <div class="notice-dialog-footer">
              <el-button :disabled="noticeIndex===0" @click="prevNotice">
                <el-icon><ArrowLeft /></el-icon><span>上一条</span>
              </el-button>
              <span class="notice-dialog-index">
                {{ noticeIndex + 1 }} / {{ notifications.length }}
              </span>
              <el-button :disabled="noticeIndex>=notifications.length-1" @click="nextNotice">
                <span>下一条</span><el-icon><ArrowRight /></el-icon>
              </el-button>
            </div>
          </template>
        </el-dialog>
      </div>
    </div>

    <!-- Dialogs -->
    <AuditHistoryDialog v-model="auditHistoryVisible" />
    <el-dialog v-model="addEmployeeVisible" title="新增员工" width="600px">
      <el-form ref="employeeFormRef" :model="employeeForm" :rules="employeeRules" label-width="100px">
        <!-- 部门主管：只读显示自己的部门；企业管理员：选择部门 -->
        <el-form-item v-if="userStore.roleKey === 'DEPT_MANAGER'" label="所属部门">
          <el-input :model-value="myDeptName" disabled />
        </el-form-item>
        <el-form-item v-else label="所属部门" prop="deptId">
          <el-select v-model="employeeForm.deptId" placeholder="请选择部门" style="width:100%"><el-option v-for="d in deptList" :key="d.id" :label="d.deptName" :value="d.id" /></el-select>
        </el-form-item>
        <el-form-item label="员工姓名" prop="empName"><el-input v-model="employeeForm.empName" placeholder="请输入员工姓名" maxlength="20" /></el-form-item>
        <el-form-item label="手机号" prop="phone"><el-input v-model="employeeForm.phone" placeholder="请输入手机号" maxlength="11" /></el-form-item>
        <!-- 仅企业管理员可选角色；部门主管创建的员工默认为普通员工 -->
        <el-form-item v-if="userStore.roleKey !== 'DEPT_MANAGER'" label="角色" prop="roleId">
          <el-select v-model="employeeForm.roleId" placeholder="请选择角色" style="width:100%"><el-option v-for="r in roleList" :key="r.id" :label="r.roleName" :value="r.id" /></el-select>
        </el-form-item>
        <el-form-item label="银行卡号" prop="bankCardNo"><el-input v-model="employeeForm.bankCardNo" placeholder="请输入银行卡号" maxlength="19" /></el-form-item>
        <el-form-item label="开户银行" prop="bankName"><el-input v-model="employeeForm.bankName" placeholder="请输入开户银行" /></el-form-item>
        <el-alert
          v-if="userStore.roleKey === 'DEPT_MANAGER'"
          type="info" :closable="false" show-icon
          title="新员工默认密码为 123456，角色为普通员工，首次登录后可自行修改"
          style="margin-top: 4px" />
        <el-form-item v-else label="初始密码" prop="password"><el-input v-model="employeeForm.password" type="password" placeholder="请输入初始密码" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addEmployeeVisible=false">取消</el-button>
        <el-button type="primary" @click="handleSaveEmployee" :loading="employeeSaveLoading">确定</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="addTravelVisible" title="新增出差申请" width="600px">
      <el-form ref="travelFormRef" :model="travelForm" :rules="travelRules" label-width="100px">
        <el-form-item label="出差地点" prop="travelAddr"><el-input v-model="travelForm.travelAddr" placeholder="请输入出差地点" /></el-form-item>
        <el-form-item label="开始日期" prop="travelStart"><el-date-picker v-model="travelForm.travelStart" type="date" placeholder="请选择开始日期" style="width:100%" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="结束日期" prop="travelEnd"><el-date-picker v-model="travelForm.travelEnd" type="date" placeholder="请选择结束日期" style="width:100%" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="出差事由" prop="travelReason"><el-input v-model="travelForm.travelReason" type="textarea" :rows="3" placeholder="请输入出差事由" /></el-form-item>
        <el-form-item label="预估费用" prop="estimateAmount"><el-input-number v-model="travelForm.estimateAmount" :min="0" :precision="2" style="width:100%" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addTravelVisible=false">取消</el-button>
        <el-button @click="handleSaveTravelDraft" :loading="travelSaveLoading">保存草稿</el-button>
        <el-button type="primary" @click="handleSubmitTravel" :loading="travelSaveLoading">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 新建报销单（员工快捷入口） -->
    <el-dialog v-model="addBillVisible" title="新建报销单" width="720px" :close-on-click-modal="false">
      <el-form ref="billFormRef" :model="billForm" :rules="billRules" label-width="100px">
        <el-form-item label="关联出差单" prop="travelId">
          <el-select v-model="billForm.travelId" placeholder="请选择出差单" style="width:100%">
            <el-option v-for="t in travelOptions" :key="t.id" :label="t.label" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="报销月份" prop="closeMonth">
          <el-date-picker v-model="billForm.closeMonth" type="month" placeholder="选择月份（当月或前6个月内）" value-format="YYYY-MM" style="width:100%" :disabled-date="disabledCloseMonth" />
        </el-form-item>
        <el-form-item label="费用明细">
          <el-table :data="billForm.items" border size="default" style="width:100%">
            <el-table-column label="费用类型" width="180">
              <template #default="{ $index }">
                <el-select v-model="billForm.items[$index].costType" placeholder="请选择" style="width:100%">
                  <el-option label="交通费" :value="1" />
                  <el-option label="住宿费" :value="2" />
                  <el-option label="餐饮费" :value="3" />
                  <el-option label="出差补贴" :value="4" />
                  <el-option label="业务招待费" :value="5" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="金额" width="180">
              <template #default="{ $index }">
                <el-input-number v-model="billForm.items[$index].amount" :min="0" :precision="2" size="default" style="width:100%" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ $index }">
                <el-button type="danger" link :disabled="billForm.items.length<=1" @click="removeBillItem($index)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div style="margin-top:8px"><el-button type="primary" link @click="addBillItem"><el-icon><Plus /></el-icon>新增明细</el-button></div>
        </el-form-item>
        <el-form-item label="合计金额">
          <span class="money-strong">¥{{ billTotalAmount }}</span>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="billForm.remark" type="textarea" :rows="2" placeholder="报销备注说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addBillVisible=false">取消</el-button>
        <el-button type="primary" :loading="billSaveLoading" @click="handleSubmitBill">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 报销明细（员工收入汇总） -->
    <el-dialog v-model="myIncomeVisible" title="报销明细" width="560px">
      <div v-loading="myIncomeLoading">
        <div class="income-cards" v-if="myIncomeData">
          <div class="income-card">
            <div class="income-card__label">本月到账</div>
            <div class="income-card__value">¥{{ (myIncomeData.monthIncome||0).toLocaleString() }}</div>
          </div>
          <div class="income-card">
            <div class="income-card__label">累计到账</div>
            <div class="income-card__value">¥{{ (myIncomeData.totalIncome||0).toLocaleString() }}</div>
          </div>
          <div class="income-card">
            <div class="income-card__label">到账笔数</div>
            <div class="income-card__value">{{ myIncomeData.totalCount||0 }}</div>
          </div>
          <div class="income-card">
            <div class="income-card__label">最近到账</div>
            <div class="income-card__value income-card__value--sm">{{ formatDateTime(myIncomeData.lastIncomeTime) || '—' }}</div>
          </div>
        </div>
        <div v-else-if="!myIncomeLoading" class="empty-mini">
          <el-icon size="32" color="#dcdfe6"><Wallet /></el-icon>
          <span>暂无到账记录</span>
        </div>
      </div>
      <template #footer>
        <el-button @click="myIncomeVisible=false">关闭</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="budgetDialogVisible" title="部门预算详情" width="480px">
      <div class="budget-detail" v-if="budgetDetail">
        <div class="budget-header">
          <el-icon style="color:#10b981"><Coin /></el-icon>
          <span class="budget-month">{{ budgetDetail.budgetMonth?.replace('-','年')+'月' }}</span>
        </div>
        <div class="budget-circle-wrapper">
          <el-progress type="circle" :percentage="budgetUsagePercent" :color="getBudgetProgressColor(budgetUsagePercent)" :width="140" :stroke-width="12">
            <template #default>
              <div class="circle-content">
                <span class="percent-value">{{ budgetUsagePercent }}%</span>
                <span class="percent-label">使用率</span>
              </div>
            </template>
          </el-progress>
        </div>
        <div class="budget-cards">
          <div class="budget-card"><div class="card-icon total"><el-icon><Money /></el-icon></div><div class="card-info"><span class="card-label">月度总预算</span><span class="card-value total">¥{{ (budgetDetail.totalAmount||0).toLocaleString() }}</span></div></div>
          <div class="budget-card"><div class="card-icon used"><el-icon><Wallet /></el-icon></div><div class="card-info"><span class="card-label">已使用</span><span class="card-value">¥{{ (budgetDetail.usedAmount||0).toLocaleString() }}</span></div></div>
          <div class="budget-card"><div class="card-icon" :class="budgetDetail.surplusAmount<0?'negative':'surplus'"><el-icon><Wallet /></el-icon></div><div class="card-info"><span class="card-label">剩余预算</span><span class="card-value" :class="budgetDetail.surplusAmount<0?'negative':'surplus'">¥{{ (budgetDetail.surplusAmount||0).toLocaleString() }}</span></div></div>
        </div>
      </div>
      <div v-else style="padding:40px 0;text-align:center;color:#6b7280">暂无预算数据</div>
    </el-dialog>

    <!-- 关账规则配置弹窗（仅企业管理员） -->
    <el-dialog v-model="financeConfigVisible" title="月度关账规则配置" width="640px" top="6vh" :close-on-click-modal="false">
      <div class="fc-tip">
        <el-icon><InfoFilled /></el-icon>
        <span>由企业管理员维护，修改后立即生效（Redis 缓存自动失效）</span>
      </div>
      <el-form :model="configForm" label-width="130px" label-position="right">
        <el-form-item label="每月关账日">
          <el-input-number v-model="configForm.closeDay" :min="1" :max="31" :step="1" />
          <span class="fc-hint">1 - 31 号，默认 28 号</span>
        </el-form-item>
        <el-form-item label="是否允许解账">
          <el-switch
            v-model="allowReopenSwitch"
            active-text="允许"
            inactive-text="禁止"
            inline-prompt
            style="--el-switch-on-color: #13ce66; --el-switch-off-color: #ff4949;"
          />
          <span class="fc-hint">关闭后任何人（含你本人）都无法解账</span>
        </el-form-item>
        <el-form-item label="解账宽限期(天)">
          <el-input-number v-model="configForm.allowReopenDays" :min="0" :max="365" :step="1" :disabled="!allowReopenSwitch" />
          <span class="fc-hint">关账后多少天内允许解账，0 = 不限制</span>
        </el-form-item>
        <el-form-item label="关账后允许提交">
          <el-switch
            v-model="allowPostSubmitSwitch"
            active-text="允许"
            inactive-text="禁止"
            inline-prompt
            style="--el-switch-on-color: #13ce66; --el-switch-off-color: #ff4949;"
          />
          <span class="fc-hint">仅放开发起，修改 / 审批仍拦截</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="financeConfigVisible = false">取消</el-button>
        <el-button type="primary" :loading="configSaving" :disabled="!configDirty" @click="saveFinanceConfigFn">保存配置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { getStatusLabel, getStatusColor, formatDateTime } from '@/utils'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getDepartmentList, getRoleList, addEmployee, getMyDeptBudget } from '@/api/enterprise'
import { addTravel, submitTravel, addAndSubmitExpenseBill, getTravelList, uploadInvoice } from '@/api/expense'
import { getLedgerList, getFinanceConfig, saveFinanceConfig, getMyIncomeSummary } from '@/api/finance'
import ResponsiveTable from '@/components/ResponsiveTable.vue'
import dayjs from 'dayjs'
import AuditHistoryDialog from '@/components/dialogs/AuditHistoryDialog.vue'
import BaseChart from '@/components/BaseChart.vue'
import {
  getEmployeeDashboard,
  getDeptManagerDashboard,
  getFinanceDashboard,
  getEnterpriseAdminDashboard,
  getPlatformAdminDashboard,
  markNotifRead,
  markAllNotifRead
} from '@/api/dashboard'

const userStore = useUserStore()
const router = useRouter()

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 12) return '早上好'
  if (h < 18) return '下午好'
  return '晚上好'
})
const currentDate = computed(() => dayjs().format('YYYY年MM月DD日'))
const weekDay = computed(() => ['周日','周一','周二','周三','周四','周五','周六'][new Date().getDay()])

const roleWelcome = computed(() => ({
  'EMPLOYEE': '期待您的每一次出差汇报',
  'DEPT_MANAGER': '团队管理，尽在掌握',
  'FINANCE': '财务管控，高效支付',
  'ENTERPRISE_ADMIN': '企业运营，尽在掌控',
  'PLATFORM_ADMIN': '平台运营，服务至上'
}[userStore.roleKey] || '欢迎使用云途智报企业差旅报销SaaS管控平台'))

// 金额格式化：>1万显示「X.XX万」，否则正常显示
const formatMoney = (v) => {
  const n = Number(v) || 0
  if (n >= 10000) return (n / 10000).toFixed(n >= 100000 ? 0 : 1) + 'w'
  return n.toLocaleString()
}

const stats = ref({
  myBills:0,totalExpense:0,travelCount:0,pendingApprovals:0,teamMembers:0,teamExpense:0,
  budgetTotal:0,budgetUsage:0,pendingPayments:0,monthPayAmount:0,monthBills:0,invoiceRate:0,
  employees:0,totalBudget:0,avgExpense:0,tenants:0,users:0,totalBills:0,totalAmount:0,
  pendingBills:0,monthExpense:0,budgetSurplus:0,pendingPayAmount:0,monthlyPayStats:[]
})
const recentBills = ref([])
// 我的最近报销 - 顶部 mini 汇总（审批中 / 已付款 / 合计金额）
const billsSummary = computed(() => {
  let pending = 0, paid = 0, totalAmount = 0
  for (const b of recentBills.value) {
    const s = Number(b.status)
    if (s === 1 || s === 2 || s === 3) pending++     // 一级/二级审批中 + 待付款
    else if (s === 6) paid++                          // 已付款
    if (b.totalAmount && Number.isFinite(Number(b.totalAmount))) {
      totalAmount += Number(b.totalAmount)
    }
  }
  return { pending, paid, totalAmount }
})
// 报销单状态 → 图标配色类（沿用 ledger-icon 视觉规范）
const getBillIconClass = (status) => {
  const s = Number(status)
  if (s === 4) return 'rejected'        // 已驳回 - 红
  if (s === 6) return 'done'            // 已付款 - 绿
  if (s === 1 || s === 2 || s === 3) return 'pending'  // 审批中/待付款 - 黄
  if (s === 5) return 'draft'           // 已作废 - 灰
  return 'draft'                        // 待提交 - 灰
}
// 报销单状态 → 金额配色（仅已付款高亮，已驳回/作废置灰）
const getBillAmountClass = (status) => {
  const s = Number(status)
  if (s === 6) return 'income'   // 已付款 - 绿色，正向
  if (s === 4 || s === 5) return 'expense' // 驳回/作废 - 红色警示
  return ''
}
const recentLedger = ref([])
const deptExpense = ref([])
const detailDialogVisible = ref(false)


// 部门报销概览汇总：单据/金额/预算/平均使用率
const deptExpenseSummary = computed(() => {
  const list = deptExpense.value || []
  const bills = list.reduce((s, d) => s + (Number(d.bills) || 0), 0)
  const totalAmount = list.reduce((s, d) => s + (Number(d.totalAmount) || 0), 0)
  const budgetAmount = list.reduce((s, d) => s + (Number(d.budgetAmount) || 0), 0)
  const rateCount = list.filter(d => Number(d.budgetAmount) > 0).length
  const weightedRate = budgetAmount > 0
    ? Math.round((totalAmount / budgetAmount) * 100)
    : (rateCount > 0 ? Math.round(list.reduce((s, d) => s + (Number(d.usageRate) || 0), 0) / list.length) : 0)
  return { bills, totalAmount, budgetAmount, usageRate: weightedRate }
})

const goReport = () => {
  detailDialogVisible.value = false
  router.push('/finance/report')
}

// 时间格式化
const formatLedgerTime = (ts) => {
  if (!ts) return ''
  const d = new Date(ts)
  const now = new Date()
  const diff = now - d
  if (diff < 86400000) {
    return dayjs(ts).format('HH:mm')
  } else if (diff < 86400000 * 7) {
    return dayjs(ts).format('MM/DD HH:mm')
  } else {
    return dayjs(ts).format('YYYY/MM/DD')
  }
}
const recentTenants = ref([])

const budgetUsagePercent = computed(() => {
  const used = stats.value.budgetUsed||0, total = stats.value.budgetTotal||0
  return total > 0 ? Math.round((used/total)*100) : 0
})

// 部门报销对比图 - 双 Y 轴（预算/已付柱 + 使用率折线 + 90%预警线）
// 设计：
// 1. 双柱渐变（预算-深灰、已付-绿青），圆角顶部
// 2. 使用率折线：橙红渐变 + 渐变区域填充
// 3. 90% 预警线：红色虚线 + 端点标签
// 4. 淡虚线网格、极简坐标轴、精致 tooltip
const deptExpenseChartOption = computed(() => {
  const list = deptExpense.value || []
  if (!list.length) {
    return {
      graphic: [{ type: 'text', left: 'center', top: 'middle', style: { text: '暂无部门报销数据', fontSize: 13, fill: '#9ca3af' } }]
    }
  }
  const names = list.map(d => d.deptName)
  const budget = list.map(d => Number(d.budgetAmount) || 0)
  const used = list.map(d => Number(d.totalAmount) || 0)
  const rate = list.map(d => Number(d.usageRate) || 0)
  return {
    color: ['#374151', '#10b981', '#f97316'],
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(91,107,245,0.04)' } },
      backgroundColor: 'rgba(15,12,41,0.92)',
      borderColor: 'transparent',
      textStyle: { color: '#fff', fontSize: 12 },
      padding: [10, 14],
      formatter: params => {
        let html = `<div style="font-weight:600;margin-bottom:6px">${params[0].axisValue}</div>`
        const colorMap = { '预算': '#9ca3af', '已付款': '#34d399', '使用率': '#fbbf24' }
        params.forEach(p => {
          const isRate = p.seriesName === '使用率'
          const prefix = isRate ? '' : '¥'
          const suffix = isRate ? '%' : ''
          html += `<div style="margin-top:3px">${p.marker}${p.seriesName}：<b style="color:${colorMap[p.seriesName]}">${prefix}${(p.value || 0).toLocaleString()}${suffix}</b></div>`
        })
        return html
      }
    },
    legend: {
      data: ['预算', '已付款', '使用率'],
      top: 8,
      right: 15,
      icon: 'roundRect',
      itemWidth: 10,
      itemHeight: 10,
      textStyle: { color: '#6b7280', fontSize: 12 },
      itemGap: 16
    },
    grid: { left: 50, right: 100, top: 40, bottom: 28, containLabel: true },
    xAxis: [{
      type: 'category',
      data: names,
      axisPointer: { type: 'shadow' },
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#9ca3af', fontSize: 11, margin: 12, interval: 0, rotate: names.length > 5 ? 20 : 0 }
    }],
    yAxis: [
      {
        type: 'value',
        name: '金额',
        nameTextStyle: { color: '#9ca3af', fontSize: 11, padding: [0, 0, 0, -20] },
        axisLabel: { formatter: v => v >= 10000 ? v / 10000 + 'w' : v, color: '#9ca3af', fontSize: 11 },
        splitLine: { lineStyle: { color: '#f3f4f6', type: 'dashed' } },
        axisLine: { show: false },
        axisTick: { show: false }
      },
      {
        type: 'value',
        name: '',
        nameTextStyle: { color: '#9ca3af', fontSize: 11 },
        min: 0,
        max: 100,
        axisLabel: { formatter: '{value}%', color: '#9ca3af', fontSize: 11 },
        splitLine: { show: false },
        axisLine: { show: false },
        axisTick: { show: false }
      }
    ],
    series: [
      {
        name: '预算',
        type: 'bar',
        data: budget,
        barMaxWidth: 18,
        barGap: '20%',
        itemStyle: {
          borderRadius: [6, 6, 0, 0],
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: '#4b5563' },
              { offset: 1, color: '#1f2937' }
            ]
          }
        }
      },
      {
        name: '已付款',
        type: 'bar',
        data: used,
        barMaxWidth: 18,
        itemStyle: {
          borderRadius: [6, 6, 0, 0],
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: '#34d399' },
              { offset: 1, color: '#10b981' }
            ]
          }
        }
      },
      {
        name: '使用率',
        type: 'line',
        yAxisIndex: 1,
        data: rate,
        smooth: true,
        symbol: 'circle',
        symbolSize: 8,
        itemStyle: { color: '#f97316', borderColor: '#fff', borderWidth: 2 },
        lineStyle: { width: 2.5, color: '#f97316' },
        areaStyle: {
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(249,115,22,0.2)' },
              { offset: 1, color: 'rgba(249,115,22,0)' }
            ]
          }
        },
        markLine: {
          symbol: 'none',
          silent: true,
          label: { formatter: '90% 预警', color: '#ef4444', fontSize: 11, position: 'end' },
          lineStyle: { color: '#ef4444', type: 'dashed', width: 1.5 },
          data: [{ yAxis: 90 }]
        }
      }
    ]
  }
})

// 部门主管预算环形图 - 双环高级版
// 设计：内环主进度（三色渐变 + 阴影），外环极淡背景轨
// 中心大数字根据使用率变色：>=90 红 / >=70 橙 / <70 紫蓝
const deptBudgetDonutOption = computed(() => {
  const total = Number(stats.value.budgetTotal) || 0
  const used = Number(stats.value.budgetUsed) || 0
  const surplus = Math.max(total - used, 0)
  const percent = total > 0 ? Math.round((used / total) * 100) : 0
  const over = percent >= 90
  const warn = percent >= 70 && percent < 90
  // 主色：>=90 红 / >=70 橙 / <70 紫蓝
  const mainStops = over
    ? [{ offset: 0, color: '#f97316' }, { offset: 1, color: '#ef4444' }]
    : warn
      ? [{ offset: 0, color: '#fbbf24' }, { offset: 1, color: '#f59e0b' }]
      : [{ offset: 0, color: '#5b6bf5' }, { offset: 0.5, color: '#7c3aed' }, { offset: 1, color: '#ec4899' }]
  const shadowColor = over ? 'rgba(239,68,68,0.3)' : warn ? 'rgba(245,158,11,0.3)' : 'rgba(124,58,237,0.3)'
  const textColor = over ? '#ef4444' : warn ? '#f59e0b' : '#111827'
  return {
    color: over ? ['#ef4444', '#f3f4f6'] : warn ? ['#f59e0b', '#f3f4f6'] : ['#7c3aed', '#f3f4f6'],
    tooltip: {
      show: true,
      backgroundColor: 'rgba(15,12,41,0.92)',
      borderColor: 'transparent',
      textStyle: { color: '#fff', fontSize: 12 },
      padding: [10, 14],
      formatter: () => `<div style="font-weight:600;margin-bottom:6px">部门预算使用</div>
        <div style="opacity:0.7">已使用：<b style="color:${over ? '#fca5a5' : warn ? '#fcd34d' : '#a78bfa'}">¥${used.toLocaleString()}</b></div>
        <div style="opacity:0.7">剩余：<b style="color:#34d399">¥${surplus.toLocaleString()}</b></div>
        <div style="opacity:0.7;margin-top:4px;border-top:1px solid rgba(255,255,255,0.1);padding-top:4px">总预算：¥${total.toLocaleString()}</div>`
    },
    series: [
      {
        // 外环（背景轨）
        type: 'pie',
        radius: ['78%', '88%'],
        center: ['50%', '50%'],
        avoidLabelOverlap: false,
        silent: true,
        label: { show: false },
        labelLine: { show: false },
        data: [{ value: 100, itemStyle: { color: '#f3f4f6' } }]
      },
      {
        // 内环（主进度）
        type: 'pie',
        radius: ['58%', '78%'],
        center: ['50%', '50%'],
        avoidLabelOverlap: false,
        label: { show: false },
        labelLine: { show: false },
        itemStyle: {
          borderRadius: 8,
          borderColor: '#fff',
          borderWidth: 2
        },
        data: [
          {
            value: percent,
            itemStyle: {
              color: {
                type: 'linear', x: 0, y: 0, x2: 1, y2: 1,
                colorStops: mainStops
              },
              shadowColor,
              shadowBlur: 10
            }
          },
          { value: 100 - percent, itemStyle: { color: '#f9fafb' } }
        ]
      }
    ],
    graphic: [
      {
        type: 'text',
        left: 'center',
        top: '44%',
        style: { text: percent + '%', fontSize: 28, fontWeight: 'bold', fill: textColor, textAlign: 'center', fontFamily: 'system-ui, -apple-system, "Segoe UI", sans-serif' }
      },
      {
        type: 'text',
        left: 'center',
        top: '60%',
        style: { text: '使用率', fontSize: 11, fill: '#9ca3af', textAlign: 'center' }
      }
    ]
  }
})

// 财务仪表盘
// 设计：双层渐变（cyan→blue），背景环更细，中心大数字带阴影，刻度数字淡灰
const buildFinanceGauge = (paid, pendingAmt) => {
  const total = paid + pendingAmt
  const pct = total > 0 ? Math.min(100, Math.round((paid / total) * 100)) : 0
  return {
    tooltip: {
      show: true,
      backgroundColor: 'rgba(15,12,41,0.92)',
      borderColor: 'transparent',
      textStyle: { color: '#fff', fontSize: 12 },
      padding: [10, 14],
      formatter: () => `<div style="font-weight:600;margin-bottom:6px">本月付款完成度</div>
        <div style="opacity:0.7">已付：<b style="color:#34d399">¥${paid.toLocaleString()}</b></div>
        <div style="opacity:0.7">待付：<b style="color:#fbbf24">¥${pendingAmt.toLocaleString()}</b></div>
        <div style="opacity:0.7;margin-top:4px;border-top:1px solid rgba(255,255,255,0.1);padding-top:4px">合计：¥${total.toLocaleString()}</div>`
    },
    series: [{
      type: 'gauge',
      radius: '92%',
      center: ['50%', '58%'],
      startAngle: 200,
      endAngle: -20,
      min: 0,
      max: 100,
      // 进度条：双层渐变（青→蓝），加圆角
      progress: {
        show: true,
        width: 18,
        roundCap: true,
        itemStyle: {
          color: {
            type: 'linear', x: 0, y: 0, x2: 1, y2: 0,
            colorStops: [
              { offset: 0, color: '#06b6d4' },
              { offset: 0.5, color: '#3b82f6' },
              { offset: 1, color: '#7c3aed' }
            ]
          },
          shadowColor: 'rgba(91,107,245,0.4)',
          shadowBlur: 8
        }
      },
      // 背景环：极淡
      axisLine: {
        lineStyle: { width: 18, color: [[1, '#f3f4f6']] }
      },
      pointer: { show: false },
      axisTick: { show: false },
      splitLine: { show: false },
      axisLabel: { color: '#9ca3af', fontSize: 10, distance: -32 },
      anchor: { show: false },
      title: { show: false },
      detail: {
        valueAnimation: true,
        formatter: (v) => `{v|${v}%}\n{lbl|完成度}`,
        rich: {
          v: {
            fontSize: 32, fontWeight: 'bold',
            color: '#111827',
            fontFamily: 'system-ui, -apple-system, "Segoe UI", sans-serif',
            letterSpacing: -1
          },
          lbl: { fontSize: 11, color: '#9ca3af', padding: [4, 0, 0, 0] }
        },
        offsetCenter: [0, '8%']
      },
      data: [{ value: pct }]
    }]
  }
}

const financeGaugeOption = computed(() => {
  const paid = Number(stats.value.monthPayAmount) || 0
  const pendingAmt = Number(stats.value.pendingPayAmount) || 0
  return buildFinanceGauge(paid, pendingAmt)
})

// 财务趋势图 - 6 个月付款趋势
// 设计：柱状渐变（cyan→blue），平滑曲线，淡虚线网格，精致 tooltip
const financeTrendOption = computed(() => {
  const list = stats.value.monthlyPayStats || []
  if (!list.length) {
    return {
      graphic: [{ type: 'text', left: 'center', top: 'middle', style: { text: '暂无付款数据', fontSize: 13, fill: '#9ca3af' } }]
    }
  }
  const months = list.map(d => d.month)
  const amounts = list.map(d => Number(d.payAmount) || 0)
  const counts = list.map(d => Number(d.billCount) || 0)
  const curMonth = new Date().toISOString().slice(0, 7)
  return {
    color: ['#06b6d4', '#a78bfa'],
    tooltip: {
      trigger: 'axis',
      axisPointer: {
        type: 'cross',
        crossStyle: { color: '#9ca3af', width: 1, type: 'dashed' },
        lineStyle: { color: '#9ca3af', width: 1, type: 'dashed' }
      },
      backgroundColor: 'rgba(15,12,41,0.92)',
      borderColor: 'transparent',
      textStyle: { color: '#fff', fontSize: 12 },
      padding: [10, 14],
      formatter: params => {
        const m = params[0].axisValue
        let html = `<div style="font-weight:600;margin-bottom:6px">${m}${m === curMonth ? ' <span style="color:#34d399;font-size:10px">●当前</span>' : ''}</div>`
        params.forEach(p => {
          const isAmt = p.seriesName === '付款金额'
          html += `<div style="margin-top:3px">${p.marker}${p.seriesName}：<b style="color:${isAmt ? '#22d3ee' : '#c4b5fd'}">${isAmt ? '¥' + (p.value || 0).toLocaleString() : p.value + ' 笔'}</b></div>`
        })
        return html
      }
    },
    legend: {
      // 显式声明 data，只显示 series 对应的图例项，避免 yAxis.name 被 ECharts 误识别为图例
      data: ['付款金额', '付款笔数'],
      top: 8,
      right: 0,
      icon: 'roundRect',
      itemWidth: 10,
      itemHeight: 10,
      itemGap: 16,
      textStyle: { color: '#6b7280', fontSize: 12 }
    },
    grid: { left: 50, right: 50, top: 40, bottom: 28, containLabel: true },
    xAxis: [{
      type: 'category',
      data: months,
      axisPointer: { type: 'shadow' },
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#9ca3af', fontSize: 11, margin: 12 }
    }],
    yAxis: [
      {
        type: 'value',
        // 不设 name，避免被 ECharts 当作图例项（yAxis.name 会被自动加入 legend）
        nameTextStyle: { color: '#9ca3af', fontSize: 11, padding: [0, 0, 0, -20] },
        axisLabel: {
          formatter: v => v >= 10000 ? v / 10000 + 'w' : v,
          color: '#9ca3af', fontSize: 11
        },
        splitLine: { lineStyle: { color: '#f3f4f6', type: 'dashed' } },
        axisLine: { show: false },
        axisTick: { show: false }
      },
      {
        type: 'value',
        // 不设 name，避免被 ECharts 当作图例项（yAxis.name 会被自动加入 legend）
        nameTextStyle: { color: '#9ca3af', fontSize: 11 },
        axisLabel: { color: '#9ca3af', fontSize: 11 },
        splitLine: { show: false },
        axisLine: { show: false },
        axisTick: { show: false }
      }
    ],
    series: [
      {
        name: '付款金额',
        type: 'bar',
        data: amounts,
        barMaxWidth: 22,
        itemStyle: {
          borderRadius: [6, 6, 0, 0],
          color: params => {
            const isCur = months[params.dataIndex] === curMonth
            return {
              type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
              colorStops: isCur ? [
                { offset: 0, color: '#7c3aed' },
                { offset: 1, color: '#a78bfa' }
              ] : [
                { offset: 0, color: '#22d3ee' },
                { offset: 1, color: '#06b6d4' }
              ]
            }
          }
        }
      },
      {
        name: '付款笔数',
        type: 'line',
        yAxisIndex: 1,
        data: counts,
        smooth: true,
        symbol: 'circle',
        symbolSize: 7,
        itemStyle: { color: '#a78bfa', borderColor: '#fff', borderWidth: 2 },
        lineStyle: { width: 2.5, color: '#a78bfa' },
        areaStyle: {
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(167,139,250,0.25)' },
              { offset: 1, color: 'rgba(167,139,250,0)' }
            ]
          }
        }
      }
    ]
  }
})

// 数据
const myTodos = ref([])
const approvalTodos = ref([])
const financeTodos = ref([])
const adminTodos = ref([])
const platformTodos = ref([])
const notifications = ref([])
const unreadCount = ref(0)
const getNoticeTagType = t => ({'NOTICE':'info','REMIND':'warning','NOTIFY':'success'}[t]||'')
// 类型 → 中文兜底（万一后端没回 typeName 也能正常显示）
const getNoticeTagLabel = (type) => ({'NOTICE':'公告','REMIND':'提醒','NOTIFY':'通知'}[type] || '消息')

// 系统通知详情弹窗（手机短信式）
const noticeDialogVisible = ref(false)
const activeNotice = ref(null)
const noticeIndex = ref(0)
// 打开通知详情弹窗（前端标记已读，不依赖后端接口；前端内存里的 isRead 重置，下次拉数据会刷新）
const openNotification = (notice) => {
  if (!notice) return
  const idx = notifications.value.findIndex(n => n.id === notice.id)
  noticeIndex.value = idx >= 0 ? idx : 0
  activeNotice.value = { ...notice }
  noticeDialogVisible.value = true
  if (notice.isRead === 0) {
    notice.isRead = 1
    if (unreadCount.value > 0) unreadCount.value--
    markNotifRead(notice.id).catch(() => {})
  }
}
const prevNotice = () => {
  if (noticeIndex.value <= 0) return
  noticeIndex.value--
  const n = notifications.value[noticeIndex.value]
  if (n) {
    activeNotice.value = { ...n }
    if (n.isRead === 0) {
      n.isRead = 1
      if (unreadCount.value > 0) unreadCount.value--
      markNotifRead(n.id).catch(() => {})
    }
  }
}
const nextNotice = () => {
  if (noticeIndex.value >= notifications.value.length - 1) return
  noticeIndex.value++
  const n = notifications.value[noticeIndex.value]
  if (n) {
    activeNotice.value = { ...n }
    if (n.isRead === 0) {
      n.isRead = 1
      if (unreadCount.value > 0) unreadCount.value--
      markNotifRead(n.id).catch(() => {})
    }
  }
}
const markAllNotificationRead = () => {
  for (const n of notifications.value) n.isRead = 1
  unreadCount.value = 0
  markAllNotifRead().then(() => ElMessage.success('已全部标记为已读')).catch(() => {})
}
const getProgressColor = p => p>=90?'#ef4444':p>=70?'#f59e0b':'#10b981'
const getBudgetProgressColor = p => p>=90?'#ef4444':p>=70?'#f59e0b':'#10b981'

const auditHistoryVisible = ref(false)
const addEmployeeVisible = ref(false)
const employeeFormRef = ref(null)
const employeeSaveLoading = ref(false)
const deptList = ref([])
const roleList = ref([])
const myDeptName = ref('')
const employeeForm = ref({empName:'',phone:'',deptId:null,roleId:null,bankCardNo:'',bankName:'',password:'',status:1})
const employeeRules = computed(() => {
  const base = {
    empName:[{required:true,message:'请输入员工姓名',trigger:'blur'}],
    phone:[{required:true,message:'请输入手机号',trigger:'blur'},{pattern:/^1[3-9]\d{9}$/,message:'手机号格式不正确',trigger:'blur'}],
  }
  if (userStore.roleKey === 'DEPT_MANAGER') return base
  return {
    ...base,
    deptId:[{required:true,message:'请选择部门',trigger:'change'}],
    roleId:[{required:true,message:'请选择角色',trigger:'change'}],
    password:[{required:true,message:'请输入初始密码',trigger:'blur'},{min:6,message:'密码至少6位',trigger:'blur'}]
  }
})
const addTravelVisible = ref(false)
const travelFormRef = ref(null)
const travelSaveLoading = ref(false)
const travelForm = ref({travelAddr:'',travelStart:'',travelEnd:'',travelReason:'',estimateAmount:0})
const travelRules = {
  travelAddr:[{required:true,message:'请输入出差地点',trigger:'blur'}],
  travelStart:[{required:true,message:'请选择开始日期',trigger:'change'}],
  travelEnd:[{required:true,message:'请选择结束日期',trigger:'change'}],
  travelReason:[{required:true,message:'请输入出差事由',trigger:'blur'}]
}
const budgetDialogVisible = ref(false)
const budgetDetail = ref(null)

const handleViewBudget = async () => {
  try {
    const res = await getMyDeptBudget({ month: dayjs().format('YYYY-MM') })
    budgetDetail.value = res.data || res
    budgetDialogVisible.value = true
  } catch { budgetDetail.value = null; budgetDialogVisible.value = true }
}
const openAddEmployee = async () => {
  Object.assign(employeeForm.value,{empName:'',phone:'',deptId:null,roleId:null,bankCardNo:'',bankName:'',password:'',status:1})
  if (userStore.roleKey === 'DEPT_MANAGER') {
    // 部门主管：加载部门列表只为显示自己的部门名，不需要角色列表
    if (!deptList.value.length) try { const r=await getDepartmentList(); deptList.value=Array.isArray(r.data)?r.data:[] } catch {}
    const d = deptList.value.find(x => x.id === userStore.deptId)
    myDeptName.value = d?.deptName || '我的部门'
  } else {
    if (!deptList.value.length) try { const r=await getDepartmentList(); deptList.value=Array.isArray(r.data)?r.data:[] } catch {}
    if (!roleList.value.length) try { const r=await getRoleList(); roleList.value=Array.isArray(r.data)?r.data:[] } catch {}
  }
  addEmployeeVisible.value = true
}
const handleSaveEmployee = async () => {
  try { await employeeFormRef.value.validate(); employeeSaveLoading.value=true; await addEmployee(employeeForm.value); ElMessage.success('新增成功'); addEmployeeVisible.value=false }
  catch(e){console.error(e)} finally {employeeSaveLoading.value=false}
}
const openAddTravel = () => { travelForm.value={travelAddr:'',travelStart:'',travelEnd:'',travelReason:'',estimateAmount:0}; addTravelVisible.value=true }
const handleSaveTravelDraft = async () => {
  try { await travelFormRef.value.validate(); travelSaveLoading.value=true; await addTravel(travelForm.value); ElMessage.success('保存成功'); addTravelVisible.value=false }
  catch(e){console.error(e)} finally {travelSaveLoading.value=false}
}
const handleSubmitTravel = async () => {
  try { await travelFormRef.value.validate(); travelSaveLoading.value=true; const r=await addTravel(travelForm.value); await submitTravel(r.data); ElMessage.success('提交成功'); addTravelVisible.value=false }
  catch(e){console.error(e)} finally {travelSaveLoading.value=false}
}

// ===== 新建报销单（员工快捷入口） =====
const addBillVisible = ref(false)
const billSaveLoading = ref(false)
const billFormRef = ref(null)
const billForm = ref({ travelId: null, closeMonth: '', remark: '', items: [{ costType: null, amount: 0 }] })
const travelOptions = ref([])
// 报销月份限制：当月 + 前 6 个月（不允许选未来月，也不允许选超过 6 个月的历史月份）
const disabledCloseMonth = (time) => {
  const now = new Date()
  const minMonth = new Date(now.getFullYear(), now.getMonth() - 5, 1)
  const maxMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0) // 当月最后一天
  return time.getTime() < minMonth.getTime() || time.getTime() > maxMonth.getTime()
}
// 日期限制：不可选未来日期（出差的开始/结束日期）
const disabledFutureDate = (time) => time.getTime() > Date.now()
const billRules = {
  travelId: [{ required: true, message: '请选择出差单', trigger: 'change' }],
  closeMonth: [{ required: true, message: '请选择报销月份', trigger: 'change' }]
}
const billTotalAmount = computed(() => (billForm.value.items || []).reduce((s, it) => s + (Number(it.amount) || 0), 0).toFixed(2))
const addBillItem = () => billForm.value.items.push({ costType: null, amount: 0 })
const removeBillItem = (i) => { if (billForm.value.items.length > 1) billForm.value.items.splice(i, 1) }

const loadTravelOptions = async () => {
  try {
    const res = await getTravelList({ page: 1, size: 200, status: 2 })
    // 后端 PageResult 的 data 直接是数组（非 {records:[...]}），需兼容数组/对象两种结构
    const list = Array.isArray(res?.data) ? res.data : (res?.data?.records || res?.data?.list || [])
    travelOptions.value = list.map(t => ({ id: t.id, label: `${t.travelAddr || ''}（${t.travelStart || ''} ~ ${t.travelEnd || ''}）` }))
  } catch (e) { console.error(e) }
}

const openAddBill = async () => {
  // 报销月份默认取当月（YYYY-MM）
  const now = new Date()
  const defaultMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
  billForm.value = { travelId: null, closeMonth: defaultMonth, remark: '', items: [{ costType: null, amount: 0 }] }
  addBillVisible.value = true
  loadTravelOptions()
}

const handleSubmitBill = async () => {
  try {
    await billFormRef.value.validate()
    if (billForm.value.items.some(it => !it.costType || !(it.amount > 0))) {
      ElMessage.warning('请完善费用明细（费用类型 + 金额 > 0）')
      return
    }
    billSaveLoading.value = true
    await addAndSubmitExpenseBill(billForm.value)
    ElMessage.success('提交成功')
    addBillVisible.value = false
  } catch (e) { console.error(e) }
  finally { billSaveLoading.value = false }
}

// ===== 报销明细（员工收入汇总） =====
const myIncomeVisible = ref(false)
const myIncomeLoading = ref(false)
const myIncomeData = ref(null)
const openMyIncome = async () => {
  myIncomeVisible.value = true
  myIncomeLoading.value = true
  myIncomeData.value = null
  try {
    const res = await getMyIncomeSummary()
    myIncomeData.value = res?.data || res || null
  } catch (e) { console.error(e) }
  finally { myIncomeLoading.value = false }
}

const loading = ref(false)
let isMounted = true
watch(() => userStore.userInfo, (n) => { if (n && isMounted) loadDashboardData() })

const loadRecentLedger = async () => {
  try {
    // 设计口径：财务首页"最近流水"只展示企业侧的支出。
    // 原因：finance_bank_ledger 表只记录企业卡流水（direction=2），
    //      员工侧"收入"由 /my-income 接口汇总，不走本表。
    //      强行固定 direction=2，防止以后被误改成全部展示时再次出现"一笔付款两条"的视觉 bug。
    const res = await getLedgerList({ page: 1, pageSize: 6, direction: 2 })
    const list = Array.isArray(res?.data) ? res.data : []
    recentLedger.value = list.slice(0, 6)
  } catch (e) {
    console.warn('加载最近流水失败', e)
    recentLedger.value = []
  }
}

const loadDashboardData = async () => {
  loading.value = true
  try {
    let res = null
    switch (userStore.roleKey) {
      case 'EMPLOYEE': res = await getEmployeeDashboard(); break
      case 'DEPT_MANAGER': res = await getDeptManagerDashboard(); break
      case 'FINANCE': res = await getFinanceDashboard(); await loadRecentLedger(); break
      case 'ENTERPRISE_ADMIN': res = await getEnterpriseAdminDashboard(); break
      case 'PLATFORM_ADMIN': res = await getPlatformAdminDashboard(); break
    }
    const data = res?.data || res
    if (data && isMounted) {
      Object.assign(stats.value, data)
      // 列表字段统一用 || [] 兜底：后端返回 null/undefined 时清空旧数据，避免驳回单重新提交后待办残留
      recentBills.value = data.recentBills || []
      deptExpense.value = data.deptExpenseList || []
      recentTenants.value = data.recentTenants || []
      myTodos.value = data.myTodos || []
      approvalTodos.value = data.approvalTodos || []
      financeTodos.value = data.financeTodos || []
      adminTodos.value = data.adminTodos || []
      platformTodos.value = data.platformTodos || []
      notifications.value = data.notifications || []
      unreadCount.value = data.unreadCount || 0
    }
  } catch (e) { console.error('加载首页数据失败:', e) }
  finally { if (isMounted) loading.value = false }
}

onMounted(() => loadDashboardData())
onBeforeUnmount(() => { isMounted = false })

const handleTodo = t => { if (t.link) router.push(t.link) }
const handleApproval = t => { if (t?.link) router.push(t.link) }
const handlePayment = () => router.push('/finance/payment')
const handleFinanceTodo = t => { if (t.link) router.push(t.link) }
const handleAdminTodo = t => { if (t.link) router.push(t.link) }
const handlePlatformTodo = t => { if (t.link) router.push(t.link) }
const getTodoBtnType = t => ({warning:'warning',danger:'danger'}[t.type]||'primary')
const getTodoBtnLabel = (t, fallback) => {
  const l = t.link||''
  if (l.includes('/audit/')) return '去审批'
  if (l.includes('/finance/payment')) return '去付款'
  if (l.includes('/finance/')) return '去处理'
  if (l.includes('/expense/bill')||l.includes('/travel/apply')) return t.title?.includes('驳回')?'去修改':'去查看'
  if (l.includes('/enterprise/budget')) return '去查看'
  if (l.includes('/system/employee')) return '去激活'
  if (l.includes('/system/tenant')) return '去查看'
  return fallback
}

// =================== 月度关账规则配置（仅企业管理员） ===================
const financeConfigVisible = ref(false)
const configSaving = ref(false)
const configForm = reactive({
  closeDay: 28,
  allowReopen: 0,
  allowReopenDays: 5,
  allowPostSubmit: 0
})
const configSnapshot = ref('')

const allowReopenSwitch = computed({
  get: () => Number(configForm.allowReopen) === 1,
  set: (v) => { configForm.allowReopen = v ? 1 : 0 }
})
const allowPostSubmitSwitch = computed({
  get: () => Number(configForm.allowPostSubmit) === 1,
  set: (v) => { configForm.allowPostSubmit = v ? 1 : 0 }
})
const configDirty = computed(() => JSON.stringify(configForm) !== configSnapshot.value)

const openFinanceConfig = async () => {
  // 防御性拦截：就算按钮被误注入，平台管理员也开不了
  if (userStore.roleKey !== 'ENTERPRISE_ADMIN') {
    ElMessage.warning('仅企业管理员可配置关账规则')
    return
  }
  financeConfigVisible.value = true
  try {
    const res = await getFinanceConfig()
    const d = res?.data || {}
    configForm.closeDay = Number(d.closeDay ?? 28)
    configForm.allowReopen = Number(d.allowReopen ?? 0)
    configForm.allowReopenDays = Number(d.allowReopenDays ?? 5)
    configForm.allowPostSubmit = Number(d.allowPostSubmit ?? 0)
  } catch (_) {
    // 默认值由前端兜底
  }
  configSnapshot.value = JSON.stringify(configForm)
}

const saveFinanceConfigFn = async () => {
  if (!configDirty.value) return
  if (configForm.closeDay < 1 || configForm.closeDay > 31) {
    ElMessage.warning('关账日必须在 1-31 之间')
    return
  }
  if (configForm.allowReopenDays < 0) {
    ElMessage.warning('解账宽限期不能为负数')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认更新本租户的关账规则？\n• 关账日：${configForm.closeDay} 号\n• 允许解账：${allowReopenSwitch.value ? '是' : '否'}\n• 宽限期：${configForm.allowReopenDays} 天\n• 关账后允许提交：${allowPostSubmitSwitch.value ? '是' : '否'}`,
      '保存关账规则',
      { confirmButtonText: '确认保存', cancelButtonText: '取消', type: 'warning' }
    )
  } catch { return }
  configSaving.value = true
  try {
    await saveFinanceConfig({
      closeDay: configForm.closeDay,
      allowReopen: configForm.allowReopen,
      allowReopenDays: configForm.allowReopenDays,
      allowPostSubmit: configForm.allowPostSubmit
    })
    ElMessage.success('关账规则已更新')
    configSnapshot.value = JSON.stringify(configForm)
    financeConfigVisible.value = false
  } catch {
    // 错误已由 request.js 拦截器统一弹窗
  } finally {
    configSaving.value = false
  }
}
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

// ── 主内容容器：撑满视口，让 .home-main 的 flex:1 生效 ──
// 背景：极淡冷灰 + 顶部紫蓝光晕 + 微弱 dot grid，工程感与高级感并存
.home-container {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  padding: 0;
  background:
    // 顶部光晕：让 hero 区域像被光托起来
    radial-gradient(80% 40% at 50% 0%, rgba(91,107,245,0.06) 0%, transparent 60%),
    // 左下青色光晕做配重
    radial-gradient(40% 30% at 10% 100%, rgba(6,182,212,0.04) 0%, transparent 70%),
    // dot grid：极淡，避免塑料感
    radial-gradient(circle at 1px 1px, rgba(15,12,41,0.04) 1px, transparent 0),
    // 底色
    linear-gradient(180deg, #f8f9fc 0%, #f4f5f9 100%);
  background-size: auto, auto, 24px 24px, auto;
}

// ── 欢迎横幅 - Aurora 极光 ──
// 设计思路：
//   深色多层径向渐变作为底层 → 三个柔光斑营造极光 → 细网格做工程感 → 细噪点消除塑料感
//   玻璃质感的 stat 卡用 backdrop-filter frosted glass
.hero-section {
  position: relative;
  margin: 16px 16px 0;
  padding: 0;
  border-radius: 16px;
  overflow: hidden;
  isolation: isolate;          // 隔离 z-index 上下文，让背景层不溢出
  min-height: 168px;
  color: #fff;
  box-shadow:
    0 1px 2px rgba(15,12,41,0.04),
    0 8px 24px rgba(91,107,245,0.12),
    0 24px 48px -12px rgba(124,58,237,0.15);
}
.hero-bg {
  position: absolute; inset: 0; z-index: 0;
  background:
    // 顶层：极光光斑（粉/青/紫 三个色光叠加）
    radial-gradient(60% 80% at 80% 20%, rgba(236,72,153,0.35) 0%, transparent 60%),
    radial-gradient(50% 70% at 20% 80%, rgba(6,182,212,0.32) 0%, transparent 60%),
    radial-gradient(40% 60% at 60% 50%, rgba(124,58,237,0.25) 0%, transparent 70%),
    // 底层：深紫到深靛蓝的对角渐变
    linear-gradient(135deg, #1e1b4b 0%, #312e81 35%, #4c1d95 70%, #6d28d9 100%);
}
.hero-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(40px);
  opacity: 0.6;
  pointer-events: none;
  animation: orbFloat 20s ease-in-out infinite;
}
.hero-orb-1 {
  width: 280px; height: 280px;
  top: -100px; right: 20%;
  background: radial-gradient(circle, rgba(165,180,252,0.6), transparent 70%);
}
.hero-orb-2 {
  width: 320px; height: 320px;
  bottom: -140px; left: 10%;
  background: radial-gradient(circle, rgba(124,58,237,0.5), transparent 70%);
  animation-delay: -7s;
}
.hero-orb-3 {
  width: 200px; height: 200px;
  top: 30%; right: 5%;
  background: radial-gradient(circle, rgba(236,72,153,0.4), transparent 70%);
  animation-delay: -13s;
}
@keyframes orbFloat {
  0%, 100% { transform: translate(0, 0) scale(1); }
  50%      { transform: translate(30px, -20px) scale(1.08); }
}
// 细网格底纹 - 工程感
.hero-grid {
  position: absolute; inset: 0;
  background-image:
    linear-gradient(rgba(255,255,255,0.04) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255,255,255,0.04) 1px, transparent 1px);
  background-size: 32px 32px;
  mask-image: radial-gradient(ellipse at center, #000 30%, transparent 80%);
  -webkit-mask-image: radial-gradient(ellipse at center, #000 30%, transparent 80%);
  opacity: 0.6;
}
// 细噪点 - 消除塑料感（data-uri 化的极小 base64 噪点）
.hero-noise {
  position: absolute; inset: 0;
  background-image: url("data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='120' height='120'><filter id='n'><feTurbulence type='fractalNoise' baseFrequency='0.85' numOctaves='2' stitchTiles='stitch'/><feColorMatrix values='0 0 0 0 1 0 0 0 0 1 0 0 0 0 1 0 0 0 0.4 0'/></filter><rect width='100%25' height='100%25' filter='url(%23n)'/></svg>");
  opacity: 0.05;
  mix-blend-mode: overlay;
  pointer-events: none;
}
// 装饰几何图形（位于背景层之上、内容层之下）
.hero-deco {
  position: absolute;
  z-index: 0;
  pointer-events: none;
  animation: decoFloat 24s ease-in-out infinite;
}
.hero-deco-1 {
  width: 200px; height: 200px;
  top: -40px; right: 30%;
  opacity: 0.6;
}
.hero-deco-2 {
  width: 120px; height: 120px;
  bottom: -20px; right: 8%;
  opacity: 0.5;
  animation-delay: -12s;
}
@keyframes decoFloat {
  0%, 100% { transform: translate(0, 0) rotate(0deg); }
  50%      { transform: translate(-15px, 10px) rotate(8deg); }
}
// 内容层
.hero-content {
  position: relative; z-index: 1;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 28px 36px;
  gap: 24px;
}
.hero-left { display: flex; flex-direction: column; gap: 10px; min-width: 0; }
// 顶部实时数据 tag
.hero-tag {
  display: inline-flex; align-items: center; gap: 8px;
  padding: 5px 12px;
  background: rgba(255,255,255,0.1);
  border: 1px solid rgba(255,255,255,0.15);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  border-radius: 100px;
  font-size: 12px; font-weight: 500; letter-spacing: 0.3px;
  color: rgba(255,255,255,0.9);
  width: fit-content;
}
.tag-pulse {
  width: 6px; height: 6px; border-radius: 50%;
  background: #34d399;
  box-shadow: 0 0 0 0 rgba(52,211,153,0.7);
  animation: pulse 2s infinite;
}
@keyframes pulse {
  0%   { box-shadow: 0 0 0 0 rgba(52,211,153,0.7); }
  70%  { box-shadow: 0 0 0 6px rgba(52,211,153,0); }
  100% { box-shadow: 0 0 0 0 rgba(52,211,153,0); }
}
.hero-title {
  font-size: 26px; font-weight: 700; margin: 0;
  letter-spacing: -0.3px;
  line-height: 1.3;
  color: #fff;

  @media (max-width: 767px) { font-size: 20px; line-height: 1.35; }
  @media (max-width: 479px) { font-size: 18px; }
}
.hero-name {
  background: linear-gradient(135deg, #fff 0%, #c4b5fd 100%);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  color: transparent;
  font-weight: 700;
}
.hero-subtitle {
  font-size: 14px; margin: 0;
  color: rgba(255,255,255,0.72);
  font-weight: 400;
  letter-spacing: 0.2px;
}
// ── KPI 统计条 - 玻璃拟态 + 悬浮动效 ──
// 设计思路：
//   1. 整条作为一张大卡，内部 4 个 tile 共享容器
//   2. 每个 tile hover 时：底色变浅 + 上移 + 出现顶部 accent 渐变线
//   3. 数字使用 tabular-nums 与渐变描边字体，等宽对齐，更精致
//   4. 图标背景从纯色改为渐变 + 内部白色图标
.kpi-strip {
  display: flex;
  align-items: stretch;
  background: #fff;
  border-radius: 16px;
  padding: 8px;
  margin: 16px 16px 0;
  border: 1px solid rgba(15,12,41,0.05);
  box-shadow:
    0 1px 2px rgba(15,12,41,0.04),
    0 4px 12px rgba(15,12,41,0.04);
  position: relative;
  overflow: hidden;
}
.kpi-tile {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border-radius: 12px;
  position: relative;
  cursor: default;
  transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
  overflow: hidden;
  // 顶部 hover 渐变线
  &::before {
    content: '';
    position: absolute;
    top: 0; left: 20%; right: 20%;
    height: 2px;
    background: linear-gradient(90deg, transparent, #5b6bf5, transparent);
    opacity: 0;
    transition: opacity 0.25s, left 0.25s, right 0.25s;
  }
  &:hover {
    background: linear-gradient(135deg, rgba(91,107,245,0.04) 0%, rgba(124,58,237,0.04) 100%);
    transform: translateY(-2px);
    box-shadow: 0 8px 20px -8px rgba(91,107,245,0.15);
  }
  &:hover::before {
    opacity: 1;
    left: 10%; right: 10%;
  }
}
.kpi-icon {
  width: 48px; height: 48px;
  border-radius: 13px;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
  position: relative;
  // 默认：紫蓝渐变
  background: linear-gradient(135deg, #5b6bf5 0%, #7c3aed 100%);
  box-shadow:
    0 4px 12px -4px rgba(91,107,245,0.4),
    inset 0 1px 0 rgba(255,255,255,0.2);
  &.warn   { background: linear-gradient(135deg, #f59e0b 0%, #ef4444 100%); box-shadow: 0 4px 12px -4px rgba(245,158,11,0.4), inset 0 1px 0 rgba(255,255,255,0.2); }
  &.danger { background: linear-gradient(135deg, #ef4444 0%, #dc2626 100%); box-shadow: 0 4px 12px -4px rgba(239,68,68,0.4), inset 0 1px 0 rgba(255,255,255,0.2); }
  &.ok     { background: linear-gradient(135deg, #10b981 0%, #059669 100%); box-shadow: 0 4px 12px -4px rgba(16,185,129,0.4), inset 0 1px 0 rgba(255,255,255,0.2); }
  &.cyan   { background: linear-gradient(135deg, #06b6d4 0%, #0ea5e9 100%); box-shadow: 0 4px 12px -4px rgba(6,182,212,0.4), inset 0 1px 0 rgba(255,255,255,0.2); }
  &.pink   { background: linear-gradient(135deg, #f5576c 0%, #ec4899 100%); box-shadow: 0 4px 12px -4px rgba(245,87,108,0.4), inset 0 1px 0 rgba(255,255,255,0.2); }
  &.amber  { background: linear-gradient(135deg, #f59e0b 0%, #f97316 100%); box-shadow: 0 4px 12px -4px rgba(245,158,11,0.4), inset 0 1px 0 rgba(255,255,255,0.2); }
  .el-icon {
    font-size: 24px;
    color: #fff;
    // 让 Element Plus 默认的细线条图标看起来更"重"：
    // 用 filter 加深 + 轻微放大；视觉效果接近 filled 实心
    filter: drop-shadow(0 1px 1px rgba(0,0,0,0.15));
  }
}
.kpi-divider {
  width: 1px;
  height: 36px;
  background: linear-gradient(to bottom, transparent, #e5e7eb, transparent);
  flex-shrink: 0;
  margin: 0 4px;
  align-self: center;
}
.kpi-body {
  display: flex; flex-direction: column; gap: 2px; min-width: 0;
  .kpi-num {
    font-size: 22px; font-weight: 700;
    color: #111827;
    line-height: 1.2;
    font-variant-numeric: tabular-nums;
    letter-spacing: -0.5px;
    // 数字渐变
    background: linear-gradient(135deg, #111827 0%, #4b5563 100%);
    -webkit-background-clip: text;
    background-clip: text;
    -webkit-text-fill-color: transparent;
    color: transparent;
    &.warn { background: linear-gradient(135deg, #ef4444 0%, #f59e0b 100%); -webkit-background-clip: text; background-clip: text; -webkit-text-fill-color: transparent; }
  }
  .kpi-label {
    font-size: 12px;
    color: #6b7280;
    font-weight: 500;
    letter-spacing: 0.2px;
  }
}

// ── 财务图表区 - 左右并排 ──
// 仪表盘固定 380px，趋势图占据剩余空间，高度统一 260px
// <1100px 自动堆叠为上下排布
.finance-hero-charts {
  display: grid;
  grid-template-columns: 380px 1fr;
  gap: 16px;
  padding: 16px 16px 0;
}
// 财务首页图表卡 - 全宽展示
// 视觉：白底 + 圆角 16px + 1px 极淡边框 + 多层阴影；header 含彩色色块标题
.finance-chart-card {
  background: #fff;
  border-radius: 16px;
  padding: 22px 24px 18px;
  border: 1px solid rgba(15,12,41,0.05);
  box-shadow:
    0 1px 2px rgba(15,12,41,0.03),
    0 4px 12px rgba(15,12,41,0.04);
  transition: box-shadow 0.25s, border-color 0.25s;
  &:hover {
    box-shadow:
      0 1px 2px rgba(15,12,41,0.03),
      0 8px 24px rgba(15,12,41,0.06);
    border-color: rgba(91,107,245,0.1);
  }
}
.chart-card-header {
  display: flex; justify-content: space-between; align-items: center;
  flex-wrap: wrap; gap: 8px;
  margin-bottom: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid #f3f4f6;
}
.chart-card-title {
  display: flex; align-items: center; gap: 10px;
  font-size: 15px; font-weight: 600; color: #111827;
  letter-spacing: -0.2px;
}
.title-dot {
  width: 10px; height: 10px; border-radius: 50%;
  flex-shrink: 0;
  box-shadow: 0 0 0 3px rgba(0,0,0,0.04);
  &.blue  { background: linear-gradient(135deg, #06b6d4, #7c3aed); }
  &.green { background: linear-gradient(135deg, #10b981, #34d399); }
  &.pink  { background: linear-gradient(135deg, #f5576c, #ec4899); }
  &.amber { background: linear-gradient(135deg, #f59e0b, #f97316); }
}
.chart-card-meta {
  display: flex; align-items: center; gap: 6px; font-size: 13px;
  .meta-label { color: #6b7280; }
  .meta-sep { color: #dcdfe6; }
  .meta-val { font-weight: 600;
    &.blue { color: #06b6d4; }
    &.warn { color: #ef4444; }
  }
}
.finance-gauge-wrapper {}

// ── 主内容区（Flex 嵌套 + 右栏 flex:1 双卡布局，强制左右底部对齐） ──
// 设计要点：
//   1. 外层 .home-main 用 flex row，让左右两栏成为真正的 flex 兄弟
//   2. .main-col 用 flex:1 min-height:0 占据剩余宽度，内部三张 section-card 按内容自然排列
//   3. .sidebar-col 用 flex:none 固定 320px 宽，内部两张卡（todo + notice）都用 flex:1 均分右栏高度
//   4. 关键：右栏的两张卡用 flex:1 让右栏总高度被填满，而右栏父元素再被左栏内容撑高
//   5. 左栏高度 = 右栏高度（取 max），右栏内部两张卡均分，底部自动对齐
.home-main {
  display: flex;
  flex-direction: row;
  align-items: stretch;
  gap: 16px;
  padding: 16px;
}
.main-col {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.sidebar-col {
  flex: none;
  width: 320px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;          // flex 子项必填，否则 flex:1 不生效
}

// ── 通用卡片 ──
// 卡片间距由父级 .main-col / .sidebar-col 的 gap: 16px 控制，
// 这里去掉 margin-bottom 防止双重间距把页面拉得太松散。
// 视觉规格：白底 + 16px 圆角 + 1px 极淡边框 + 双层投影（近 + 远）
.section-card {
  background: #fff;
  border-radius: 16px;
  padding: 22px 24px;
  border: 1px solid rgba(15,12,41,0.05);
  box-shadow:
    0 1px 2px rgba(15,12,41,0.03),
    0 4px 12px rgba(15,12,41,0.04);
  transition: box-shadow 0.25s, border-color 0.25s;
  &:hover {
    box-shadow:
      0 1px 2px rgba(15,12,41,0.03),
      0 8px 24px rgba(15,12,41,0.06);
    border-color: rgba(91,107,245,0.1);
  }
}
.section-title {
  display: flex; align-items: center; gap: 10px;
  font-size: 15px; font-weight: 600; color: #111827; margin-bottom: 18px;
  letter-spacing: -0.2px;
  &.sm { font-size: 14px; margin-bottom: 14px; }
}
.section-icon {
  width: 36px; height: 36px; border-radius: 10px;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
  // 默认：紫蓝渐变
  background: linear-gradient(135deg, rgba(91,107,245,0.12), rgba(124,58,237,0.12));
  color: #5b6bf5;
  box-shadow: inset 0 1px 0 rgba(255,255,255,0.5);
  .el-icon { font-size: 18px; color: inherit; filter: drop-shadow(0 1px 1px rgba(15,12,41,0.05)); }
  // 主题变体
  &.theme-cyan  { background: linear-gradient(135deg, rgba(6,182,212,0.12), rgba(14,165,233,0.12));  color: #06b6d4; }
  &.theme-pink  { background: linear-gradient(135deg, rgba(245,87,108,0.12), rgba(236,72,153,0.12));  color: #f5576c; }
  &.theme-amber { background: linear-gradient(135deg, rgba(245,158,11,0.12), rgba(249,115,22,0.12));  color: #f59e0b; }
  &.theme-ok    { background: linear-gradient(135deg, rgba(16,185,129,0.12), rgba(5,150,105,0.12));   color: #10b981; }
}
.section-tip {
  font-size: 12px; color: #6b7280; font-weight: 400;
  padding: 2px 10px; background: #f3f4f6; border-radius: 10px;
  letter-spacing: 0.2px;
}

// ── 快捷入口 ──
// 设计目标：4 个按钮时铺成 4 列、5 个按钮时铺成 5 列，宽度完全铺满不留空列。
// 实现要点：
// 1. auto-fit（不是 auto-fill）：空轨道会被合并 → 不出现"4 个按钮留 5 列空一列"
// 2. minmax(0, 1fr)：去掉了 180px 下限，每列才能真正等分卡片宽度
// 3. min-width 在 .quick-btn 上设置，作为"卡片太窄时纵向堆叠"的兜底
// 视觉：浅色玻璃底 + 渐变图标 + 顶部 1px 高光 + hover 整卡微抬 + 图标 360° 旋转
.quick-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(0, 1fr));
  gap: 12px;
}
.quick-btn {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 20px 8px 16px;
  border-radius: 12px;
  background: linear-gradient(180deg, #fafbff 0%, #f5f7fc 100%);
  border: 1px solid rgba(15,12,41,0.04);
  cursor: pointer;
  min-width: 0;
  min-height: 100px;
  overflow: hidden;
  transition: all 0.28s cubic-bezier(0.4, 0, 0.2, 1);
  // 顶部 1px 高光线
  &::before {
    content: '';
    position: absolute;
    top: 0; left: 10%; right: 10%;
    height: 1px;
    background: linear-gradient(90deg, transparent, rgba(255,255,255,0.8), transparent);
    opacity: 0.6;
  }
  &:hover {
    background: linear-gradient(180deg, #fff 0%, #f8faff 100%);
    transform: translateY(-3px);
    border-color: rgba(91,107,245,0.18);
    box-shadow:
      0 1px 2px rgba(15,12,41,0.04),
      0 10px 24px -8px rgba(91,107,245,0.18);
  }
  .quick-icon {
    width: 46px; height: 46px;
    border-radius: 13px;
    display: flex; align-items: center; justify-content: center;
    flex-shrink: 0;
    position: relative;
    // 顶部斜光高光：用伪元素做斜向亮带
    &::after {
      content: '';
      position: absolute;
      top: 0; left: 0; right: 0;
      height: 50%;
      background: linear-gradient(180deg, rgba(255,255,255,0.3), transparent);
      border-radius: 13px 13px 0 0;
      pointer-events: none;
    }
    .el-icon {
      font-size: 22px;
      color: #fff;
      transition: transform 0.4s cubic-bezier(0.4, 0, 0.2, 1);
      position: relative;
      z-index: 1;
      filter: drop-shadow(0 1px 2px rgba(0,0,0,0.15));
    }
  }
  &:hover .quick-icon .el-icon { transform: scale(1.1) rotate(-6deg); }
  span {
    font-size: 13px;
    color: #374151;
    font-weight: 500;
    text-align: center;
    max-width: 100%;
    overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
    line-height: 1.4;
    letter-spacing: 0.2px;
  }
}

// 关账规则按钮在企业管理员卡片中作为「第 5 个」存在；
// 通过 :nth-child(5n) 让其在被 auto-fit 布局时仍然保持较好的视觉对齐
.quick-grid .quick-btn:nth-child(5n) .quick-icon { box-shadow: 0 0 0 2px rgba(250,112,154,0.15); }

// 极窄屏（< 480px）兜底：单列堆叠，按钮不再被压扁
@media (max-width: 480px) {
  .quick-grid { grid-template-columns: 1fr; }
}

// ── 部门主管预算布局 ──
.dept-budget-layout {
  display: grid; grid-template-columns: 240px 1fr; gap: 20px; align-items: center;
}
.dept-info { display: flex; flex-direction: column; gap: 10px; }
.info-row {
  display: flex; justify-content: space-between; align-items: center;
  padding: 10px 14px; background: #f9fafb; border-radius: 8px;
  .info-lbl { font-size: 13px; color: #6b7280; }
  .info-val { font-size: 15px; font-weight: 600; color: #303133;
    &.used { color: #f5576c; }
    &.pos { color: #10b981; }
    &.neg { color: #ef4444; }
    &.warn { color: #f59e0b; }
  }
}

// ── 待办卡片（右栏内部双卡均分高度，强制底部对齐） ──
// 右栏靠外层 flex stretch 等高拉伸；右栏内部两张卡用 flex:1 平分右栏高度
// 这样无论左栏多高，右栏两张卡都会填满到右栏底部，永远对齐左栏底部
// 视觉：玻璃白卡 + 1px 极淡边框 + 内部 padding 更宽
.todo-card {
  background: #fff; border-radius: 16px; padding: 20px 22px;
  border: 1px solid rgba(15,12,41,0.05);
  box-shadow:
    0 1px 2px rgba(15,12,41,0.03),
    0 4px 12px rgba(15,12,41,0.04);
  display: flex; flex-direction: column;
  flex: 1 1 0;
  min-height: 0;
  overflow: hidden;
  transition: box-shadow 0.25s, border-color 0.25s;
  &:hover {
    box-shadow:
      0 1px 2px rgba(15,12,41,0.03),
      0 8px 24px rgba(15,12,41,0.06);
    border-color: rgba(91,107,245,0.1);
  }
}
.todo-count {
  background: linear-gradient(135deg, #ef4444 0%, #f97316 100%);
  color: #fff; border-radius: 10px;
  padding: 1px 8px; font-size: 11px; font-weight: 600;
  margin-left: auto;
  box-shadow: 0 2px 6px -2px rgba(239,68,68,0.5);
  letter-spacing: 0.2px;
}
.todo-list { display: flex; flex-direction: column; }
.empty-state {
  text-align: center; padding: 28px 0;
  p { color: #c0c4cc; font-size: 13px; margin-top: 8px; }
}
.todo-item {
  display: flex; justify-content: space-between; align-items: flex-start;
  padding: 12px 8px; border-bottom: 1px solid #f3f4f6; border-radius: 8px;
  cursor: pointer; gap: 10px;
  transition: background 0.2s;
  &:last-child { border-bottom: none; }
  &:hover {
    background: linear-gradient(90deg, rgba(91,107,245,0.04), rgba(124,58,237,0.04));
  }
  &:hover .todo-title { color: #5b6bf5; }
}
.todo-item-left { display: flex; align-items: flex-start; gap: 10px; flex: 1; min-width: 0; }
.todo-item-left > div:not(.todo-dot) { flex: 1; min-width: 0; }
.todo-dot {
  width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; margin-top: 7px;
  box-shadow: 0 0 0 3px rgba(91,107,245,0.12);
  &.warn { background: #ef4444; box-shadow: 0 0 0 3px rgba(239,68,68,0.12); }
  &.info { background: #5b6bf5; box-shadow: 0 0 0 3px rgba(91,107,245,0.12); }
}
.todo-title { font-size: 14px; font-weight: 500; color: #111827; line-height: 1.4; letter-spacing: 0.1px; transition: color 0.2s; }
.todo-desc { font-size: 12px; color: #6b7280; margin-top: 4px; line-height: 1.5; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

// ── 通知卡片（右栏内部双卡均分高度） ──
// 与 todo-card 配对，flex:1 1 0 平分右栏高度，底部自动对齐左栏
.notice-card {
  background: #fff; border-radius: 16px; padding: 20px 22px;
  border: 1px solid rgba(15,12,41,0.05);
  box-shadow:
    0 1px 2px rgba(15,12,41,0.03),
    0 4px 12px rgba(15,12,41,0.04);
  display: flex; flex-direction: column;
  overflow: hidden;
  flex: 1 1 0;
  min-height: 0;
  transition: box-shadow 0.25s, border-color 0.25s;
  &:hover {
    box-shadow:
      0 1px 2px rgba(15,12,41,0.03),
      0 8px 24px rgba(15,12,41,0.06);
    border-color: rgba(91,107,245,0.1);
  }
}
.notice-list {
  display: flex; flex-direction: column;
  overflow-y: auto;
  flex: 1;
  &::-webkit-scrollbar { width: 4px; }
  &::-webkit-scrollbar-thumb { background: #dcdfe6; border-radius: 2px; }
}
.notice-empty {
  display: flex; flex-direction: column; align-items: center;
  justify-content: center; padding: 36px 0; gap: 8px;
  color: #c0c4cc; font-size: 13px;
  p { margin: 0; }
}
.notice-markall {
  margin-left: 8px; font-size: 12px; color: #6b7280;
  cursor: pointer; user-select: none;
  transition: color 0.2s;
  &:hover { color: #1f2937; }
}

// —— 手机短信式列表项（每条紧凑、只露标题+摘要一行）——
// 整行可点；未读：左侧蓝点 + tag 高亮 + 标题加粗
.sms-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 10px;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  transition: background 0.18s;
  border-bottom: 1px solid #f9fafb;
  &:last-child { border-bottom: none; }
  &:hover { background: #f9fafb; }
  // 未读：左侧 8px 小蓝点
  &.unread .sms-title { color: #303133; font-weight: 600; }
  &.unread .sms-tag { transform: scale(1); }
  &.unread { background: #f5faff; }
}
.sms-dot {
  width: 8px; height: 8px; border-radius: 50%;
  background: #5b6bf5;
  flex-shrink: 0;
  // 已读时不显示（用 v-if 控制，但 .unread{} 已自动命中）
}
.sms-tag { flex-shrink: 0; }
.sms-body { flex: 1; min-width: 0; }
.sms-line1 {
  display: flex; align-items: center; gap: 6px;
  margin-bottom: 3px;
}
.sms-title {
  font-size: 13px; color: #4b5563;
  font-weight: 500;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  flex: 1; min-width: 0;
}
.sms-line2 {
  font-size: 12px; color: #6b7280;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  max-width: 100%;
}
.sms-time {
  font-size: 11px; color: #c0c4cc;
  flex-shrink: 0; white-space: nowrap;
  align-self: flex-start;
  margin-top: 2px;
}

// —— 通知详情弹窗（手机短信式：上半部分信息块，下半部分带左侧强调色的内容卡片）——
.notice-dialog {
  border-radius: 14px;
  overflow: hidden;
  box-shadow: 0 20px 60px rgba(15, 12, 41, 0.18);
  .el-dialog__header { padding: 0; margin: 0; }
  .el-dialog__body {
    padding: 0 24px;
    background: #fff;
  }
  .el-dialog__footer {
    padding: 14px 24px 18px 24px;
    background: #fff;
    border-top: 1px solid #f3f4f6;
  }
}
// 顶部信息条：标签 + 标题 + 关闭按钮；左侧带一根细色条按 type 区分公告/提醒/通知
.notice-dialog-header {
  display: flex; align-items: center; gap: 10px;
  padding: 18px 24px 14px 24px;
  border-bottom: 1px solid #f3f4f6;
  position: relative;
  background: linear-gradient(180deg, #fafbff 0%, #ffffff 100%);
  &::before {
    content: '';
    position: absolute;
    left: 0; top: 0; bottom: 0;
    width: 4px;
    background: linear-gradient(180deg, $brand-primary 0%, #7e8bf9 100%);
    border-radius: 0 2px 2px 0;
  }
}
.notice-dialog-title {
  font-size: 15px; font-weight: 600; color: #111827;
  flex: 1; min-width: 0;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  letter-spacing: 0.2px;
}
// 右上角关闭按钮：圆形灰色，hover 变红，更直观
.notice-dialog-close {
  border: none; background: transparent;
  width: 30px; height: 30px; border-radius: 50%;
  cursor: pointer;
  display: flex; align-items: center; justify-content: center;
  color: #6b7280;
  flex-shrink: 0;
  transition: all 0.2s;
  &:hover { background: #fee2e2; color: #ef4444; transform: rotate(90deg); }
  .el-icon { font-size: 16px; }
}
.notice-dialog-body {
  padding: 18px 0 6px 0;
}
.notice-dialog-time {
  display: inline-flex; align-items: center; gap: 6px;
  color: #6b7280; font-size: 12px;
  margin-bottom: 14px;
  padding: 4px 10px;
  background: #f3f4f6;
  border-radius: 999px;
  .el-icon { font-size: 13px; }
}
// 正文区：柔和卡片 + 左侧主色色条 + 内容支持换行 / 链接
.notice-dialog-content {
  font-size: 14px;
  color: #1f2937;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
  background: linear-gradient(180deg, #f8f9ff 0%, #f5f6ff 100%);
  padding: 16px 18px;
  border-radius: 10px;
  border-left: 3px solid $brand-primary;
  box-shadow: 0 1px 2px rgba(15, 12, 41, 0.04) inset;
  max-height: 360px;
  overflow-y: auto;
  &::-webkit-scrollbar { width: 4px; }
  &::-webkit-scrollbar-thumb { background: #d1d5db; border-radius: 2px; }
}
.notice-dialog-footer {
  display: flex; justify-content: space-between; align-items: center;
  gap: 8px;
  .el-button {
    padding: 8px 16px;
    font-size: 13px;
    border-radius: 8px;
  }
}
.notice-dialog-index {
  font-size: 13px; color: #6b7280;
  font-variant-numeric: tabular-nums;
  background: #f3f4f6;
  padding: 4px 10px;
  border-radius: 999px;
}

// ── 报销明细弹窗 ──
.income-cards {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px;

  @media (max-width: 479px) { grid-template-columns: 1fr; gap: 10px; }
}
.income-card {
  padding: 18px 16px;
  border-radius: 10px;
  background: linear-gradient(135deg, rgba(91,107,245,0.06), rgba(124,58,237,0.04));
  border: 1px solid rgba(91,107,245,0.1);
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.income-card__label {
  font-size: 12px; color: #6b7280;
}
.income-card__value {
  font-size: 22px; font-weight: 600; color: #5b6bf5;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
}
.income-card__value--sm {
  font-size: 14px; font-weight: 500; color: #374151;
  font-family: inherit;
}

// ── 流水列表 ──
.empty-mini {
  display: flex; flex-direction: column; align-items: center; gap: 8px;
  padding: 32px 0; color: #c0c4cc; font-size: 13px;
  min-height: 120px;        // 与有数据时的卡片高度接近，避免空状态瞬间塌陷
  justify-content: center;
}
.ledger-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  height: 400px;           // 固定高度（不再是 max-height），无论 1 条还是 10 条都恒定
  overflow-y: auto;         // 超长时卡内滚动，参考系统通知卡片的做法
  &::-webkit-scrollbar { width: 4px; }
  &::-webkit-scrollbar-thumb { background: #dcdfe6; border-radius: 2px; }
}
.ledger-item {
  display: flex; align-items: center; justify-content: space-between;
  padding: 10px 12px; border-radius: 8px;
  background: #f9fafb; transition: background 0.2s; cursor: default;
  &:hover { background: rgba(91,107,245,0.08); }
}
.ledger-left { display: flex; align-items: center; gap: 12px; flex: 1; min-width: 0; }
.ledger-icon {
  width: 34px; height: 34px; border-radius: 8px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  &.income { background: rgba(16,185,129,0.1); .el-icon { color: #10b981; font-size: 18px; } }
  &.expense { background: rgba(239,68,68,0.1); .el-icon { color: #ef4444; font-size: 18px; } }
}
.ledger-info { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.ledger-biz { font-size: 13px; font-weight: 500; color: #303133; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.ledger-meta { font-size: 11px; color: #6b7280; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.ledger-right { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.ledger-amount {
  font-size: 15px; font-weight: 700;
  &.income { color: #10b981; }
  &.expense { color: #ef4444; }
}

// ── 我的最近报销 - 员工 ──
// 固定高度 400px，内部纵向 flex，超出滚动。视觉参考财务"最近流水"。
.recent-bills-card {
  display: flex;
  flex-direction: column;
  height: 400px;            // 固定高度（与 .ledger-list 一致）
  overflow: hidden;
}
// 顶部 mini 汇总条（审批中 / 已付款 / 合计金额）
.bills-summary {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 14px;
  background: #f9fafc;
  border-radius: 10px;
  margin-bottom: 10px;
  flex-shrink: 0;
}
.bs-item { display: flex; align-items: baseline; gap: 6px; flex: 1; min-width: 0; }
.bs-label { font-size: 12px; color: #6b7280; flex-shrink: 0; }
.bs-value {
  font-size: 16px;
  font-weight: 700;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  &.pending { color: #f59e0b; }
  &.paid    { color: #10b981; }
  &.money   { color: #ef4444; }
}
.bs-divider {
  width: 1px; height: 18px; background: #ebeef5; flex-shrink: 0;
}
// 列表区直接复用 .ledger-list 的样式（高度 400px）。
// 这里给它一个 max-height 兜底，避免父级 flex 计算失效时溢出。
.bills-list { max-height: calc(400px - 130px); }   // 400 - 标题 ~40 - 汇总 ~70 - padding ~20

// 报销单状态的 icon 配色（沿用 ledger-icon 视觉风格，扩展 4 类；
// 与财务流水 income/expense 共用基础宽高样式）
.ledger-icon {
  &.pending  { background: rgba(230,162,60,0.12);  .el-icon { color: #f59e0b; } }
  &.rejected { background: rgba(239,68,68,0.1); .el-icon { color: #ef4444; } }
  &.done     { background: rgba(16,185,129,0.1);  .el-icon { color: #10b981; } }
  &.draft    { background: rgba(107,114,128,0.1); .el-icon { color: #6b7280; } }
}

// ── 通用样式 ──
.money { color: #ef4444; font-weight: 600; }
.money-strong { color: #5b6bf5; font-weight: 700; font-size: 18px; font-family: 'SF Mono', Menlo, Consolas, monospace; }

// ── 预算详情弹窗 ──
.budget-detail { padding: 10px 0; }
.budget-header { display: flex; align-items: center; justify-content: center; gap: 8px; margin-bottom: 20px; .el-icon { font-size: 22px; } .budget-month { font-size: 18px; font-weight: 600; color: #303133; } }
.budget-circle-wrapper { display: flex; justify-content: center; margin-bottom: 20px; }
.circle-content { display: flex; flex-direction: column; align-items: center; .percent-value { font-size: 26px; font-weight: 700; color: #303133; } .percent-label { font-size: 12px; color: #6b7280; margin-top: 4px; } }
.budget-cards { display: flex; flex-direction: column; gap: 10px; }
.budget-card { display: flex; align-items: center; gap: 12px; padding: 12px 14px; background: #f9fafb; border-radius: 10px; }
.card-icon { width: 36px; height: 36px; border-radius: 8px; display: flex; align-items: center; justify-content: center; font-size: 18px; color: #fff; &.total { background: linear-gradient(135deg,#5b6bf5,#7c3aed); } &.used { background: linear-gradient(135deg,#7c3aed,#ef4444); } &.surplus { background: linear-gradient(135deg,#10b981,#38f9d7); } &.negative { background: linear-gradient(135deg,#ef4444,#f59e0b); } }
.card-info { flex: 1; display: flex; justify-content: space-between; align-items: center; .card-label { font-size: 13px; color: #4b5563; } .card-value { font-weight: 600; font-size: 14px; color: #303133; &.total { color: #667eea; } &.surplus { color: #10b981; } &.negative { color: #ef4444; } } }

// ── 响应式：小屏幕时右栏移到底部，不阻断主流程 ──
// 重要：sidebar-col 必须保持 column 方向，让 todo-card / notice-card
// 通过 flex: 1 1 0 共享父级高度（= 与左栏 max 等高），这样 .notice-list
// 内部的 flex:1 才能撑开滚动区。改成 row 方向会导致 flex 高度计算失败。
@media (max-width: 1100px) {
  .home-main { flex-direction: column; align-items: stretch; }
  .sidebar-col { width: 100%; min-height: 0; }
  .finance-hero-charts { grid-template-columns: 1fr; }
  .dept-budget-layout { grid-template-columns: 1fr; }
}

// ── 部门报销详情弹窗 ──
.detail-summary {
  display: flex;
  align-items: center;
  background: linear-gradient(135deg, #f9fafb, #e8eef7);
  border-radius: 8px;
  padding: 16px 20px;
  margin-bottom: 16px;
}
.summary-item {
  display: flex;
  align-items: baseline;
  gap: 6px;
  padding: 0 18px;
}
.summary-item:first-child { padding-left: 0; }
.summary-label { color: #6b7280; font-size: 13px; }
.summary-value {
  font-size: 20px;
  font-weight: 700;
  color: #303133;
}
.summary-value.primary { color: #5b6bf5; }
.summary-value.warn { color: #ef4444; }
.summary-value.danger { color: #ef4444; }
.summary-unit { color: #6b7280; font-size: 12px; }
.summary-divider { width: 1px; height: 32px; background: #e5e7eb; }
.detail-chart {
  margin-bottom: 16px;
  border-radius: 6px;
  background: #f9fafb;
  padding: 8px;
}
.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
@media (max-width: 768px) {
  .detail-summary { flex-wrap: wrap; gap: 12px; }
  .summary-divider { display: none; }
  .summary-item { padding: 0 10px; }
}

// ── 关账规则配置弹窗 ──
.fc-tip {
  background: #ecf5ff;
  color: #5b6bf5;
  border-radius: 6px;
  padding: 10px 14px;
  margin-bottom: 18px;
  font-size: 13px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.fc-hint {
  margin-left: 12px;
  font-size: 12px;
  color: #6b7280;
}

// ═══════════════════════════════════════════════════════════
//  Dashboard 全局响应式
//  断点：992 (平板) / 768 (手机) / 480 (超小屏)
//  策略：KPI 4→2 列，hero 紧凑化，section-card padding 收缩，
//        流水/通知 400px 固定高度改为自适应
// ═══════════════════════════════════════════════════════════

// ── 平板（< 992px） ──
@media (max-width: 991px) {
  .hero-section { margin: 12px 12px 0; padding: 22px 22px; border-radius: 14px; }
  .kpi-strip { margin: 12px 12px 0; padding: 6px; gap: 6px; }
  .finance-hero-charts { grid-template-columns: 1fr; }
  .section-card { padding: 18px 20px; }
  .quick-grid { gap: 10px; }

  // 平板时 sidebar 切到 column 后，todo / notice 卡需要最小高度，
  // 否则 .notice-list 内部 flex:1 会塌成 0
  .todo-card, .notice-card { min-height: 220px; }
}

// ── 移动端（< 768px） ──
@media (max-width: 767px) {
  // 装饰层全部隐藏
  .hero-orb, .hero-grid, .hero-noise, .hero-deco { display: none !important; }

  .home-container { padding: 0; }

  // ── Hero 区：紧凑、padding 小 ──
  .hero-section {
    margin: 10px 10px 0;
    padding: 18px 16px;
    border-radius: 12px;
    min-height: auto;
  }
  .hero-content { padding: 0; gap: 12px; flex-direction: column; align-items: flex-start; }
  .hero-title { font-size: 20px; }
  .hero-subtitle { font-size: 13px; }
  .hero-tag { font-size: 11px; padding: 4px 10px; }

  // ── KPI：2 列网格 + 数字字号缩小 ──
  .kpi-strip {
    margin: 10px 10px 0;
    padding: 8px;
    gap: 8px;
    border-radius: 12px;
    flex-wrap: wrap;
  }
  .kpi-tile {
    flex: 1 1 calc(50% - 4px);   // 2 列
    padding: 12px 12px;
    gap: 10px;
    min-width: 0;
  }
  .kpi-divider { display: none; }
  .kpi-icon { width: 36px; height: 36px; }
  .kpi-icon .el-icon { font-size: 18px; }
  .kpi-num { font-size: 17px; }
  .kpi-label { font-size: 11px; }

  // ── Section card：padding 收缩、margin 减小 ──
  .section-card { padding: 14px 14px; border-radius: 12px; }
  .section-title { font-size: 14px; margin-bottom: 12px; }
  .section-icon { width: 30px; height: 30px; }
  .section-icon .el-icon { font-size: 16px; }

  // ── 财务图表：padding 减小、图表高度自适应 ──
  .finance-hero-charts { padding: 10px 10px 0; gap: 10px; }
  .finance-chart-card { padding: 14px 16px; border-radius: 12px; }
  .chart-card-header { flex-direction: column; align-items: flex-start; gap: 6px; margin-bottom: 12px; padding-bottom: 10px; }
  .chart-card-title { font-size: 14px; }
  .chart-card-meta { font-size: 12px; flex-wrap: wrap; }

  // ── 快捷入口：3 列 → 2 列 (避免 5 个按钮时太挤) ──
  .quick-grid { grid-template-columns: repeat(2, 1fr); gap: 10px; }
  .quick-btn { min-height: 90px; padding: 16px 8px 14px; }
  .quick-icon { width: 40px; height: 40px; }
  .quick-icon .el-icon { font-size: 20px; }
  .quick-btn span { font-size: 12.5px; }

  // ── 部门预算布局：图表 + 信息全部纵向 ──
  .dept-budget-layout { grid-template-columns: 1fr; gap: 14px; }
  .dept-chart { min-height: 200px; }
  .info-row { padding: 8px 12px; }
  .info-lbl { font-size: 12px; }
  .info-val { font-size: 14px; }

  // ── 流水列表：固定 400px 改为自适应，避免移动端占用太多空间 ──
  .ledger-list { height: auto; max-height: 320px; }
  .recent-bills-card { height: auto; }
  .bills-list { max-height: 280px; }

  // ── 待办 / 通知卡片：固定高度 + 内部滚动 ──
  // 防止通知过多时把页面拉得超长；max-height 保证内容可滚动
  .sidebar-col { width: 100%; gap: 10px; }
  .todo-card, .notice-card {
    min-height: 220px;
    max-height: 340px;          // 限制上限，避免无限增长
    flex: 0 0 auto;             // 不再强行均分高度
    overflow: hidden;
  }
  .notice-list, .todo-list {
    flex: 1 1 auto;
    min-height: 0;
    overflow-y: auto;           // 内容超出时卡片内滚动
  }

  // ── 弹窗内的 summary 条：换行显示 ──
  .detail-summary { flex-wrap: wrap; gap: 10px 14px; padding: 12px 14px; }
  .summary-divider { display: none; }
  .summary-item { padding: 0; flex: 1 1 calc(50% - 7px); }
  .summary-value { font-size: 16px; }
}

// ── 超小屏（< 480px） ──
@media (max-width: 479px) {
  .hero-section { margin: 8px 8px 0; padding: 14px 12px; }
  .hero-title { font-size: 18px; }
  .kpi-strip { margin: 8px 8px 0; }
  .section-card { padding: 12px 12px; }
  .todo-card, .notice-card { min-height: 200px; max-height: 300px; }

  // 弹窗 footer 按钮纵向
  .dialog-footer { flex-direction: column; gap: 8px; }
  .dialog-footer .el-button { width: 100%; }

  // 通知弹窗 header
  .notice-dialog-header { padding: 14px 16px 10px; }
  .notice-dialog-body { padding: 14px 0 4px; }
  .notice-dialog-content { padding: 12px 14px; font-size: 13.5px; }
}
</style>
