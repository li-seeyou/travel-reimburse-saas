<template>
  <div class="page-container">
    <!-- 页面头部：标题 + 描述 + 主操作 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Tickets /></el-icon>
        </div>
        <div>
          <div class="page-header__title">银行流水台账</div>
          <div class="page-header__desc">查询企业银行卡所有收支流水，按卡/员工/月份多维筛选</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <!-- 当前筛选的卡/员工提示 -->
    <div v-if="currentCardName || currentEmpName" class="active-filter">
      <span v-if="currentCardName" class="active-filter__chip">
        <el-icon><CreditCard /></el-icon> 银行卡：{{ currentCardName }}
      </span>
      <span v-if="currentEmpName" class="active-filter__chip">
        <el-icon><User /></el-icon> 员工：{{ currentEmpName }}
      </span>
      <el-button link type="primary" @click="clearFilter">清除筛选</el-button>
    </div>

    <div class="search-form">
      <el-form :inline="true" :model="form">
        <el-form-item label="银行卡">
          <el-select v-model="form.cardId" placeholder="全部银行卡" clearable filterable style="width: 220px;">
            <el-option v-for="c in cardOptions" :key="c.cardId" :label="c.cardName" :value="c.cardId" />
          </el-select>
        </el-form-item>
        <el-form-item label="员工">
          <el-select v-model="form.empId" placeholder="全部员工" clearable filterable style="width: 180px;">
            <el-option v-for="e in empOptions" :key="e.empId" :label="e.empName" :value="e.empId" />
          </el-select>
        </el-form-item>
        <el-form-item label="月份">
          <el-date-picker v-model="form.month" type="month" placeholder="全部月份" value-format="YYYY-MM" style="width: 160px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="onSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="reset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 汇总行（去掉"收入合计"，贴合报销系统语义） -->
    <div class="summary-bar">
      <div class="metric-card metric-card--expense">
        <div class="metric-card__icon">
          <el-icon><TopRight /></el-icon>
        </div>
        <div class="metric-card__body">
          <div class="metric-card__label">报销支出合计</div>
          <div class="metric-card__value">¥{{ Number(summary.expense || 0).toLocaleString() }}</div>
          <div class="metric-card__sub">本月/本筛选条件下企业卡所有报销付款汇总</div>
        </div>
      </div>
      <div class="metric-card metric-card--count">
        <div class="metric-card__icon">
          <el-icon><Document /></el-icon>
        </div>
        <div class="metric-card__body">
          <div class="metric-card__label">流水笔数</div>
          <div class="metric-card__value">{{ tableData.length }} <span class="metric-card__unit">笔</span></div>
          <div class="metric-card__sub">当前查询条件下的所有明细记录数</div>
        </div>
      </div>
    </div>

    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">流水明细</div>
      </div>
      <ResponsiveTable :data="pagedTableData" :loading="loading" style="width: 100%">
        <template #columns>
        <el-table-column prop="happenedTime" label="发生时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.happenedTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column prop="cardName" label="企业银行卡" min-width="200" />
        <el-table-column prop="cardNoSnapshot" label="卡号" width="140">
          <template #default="{ row }">
            <span class="mono">{{ row.cardNoSnapshot }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="amount" label="金额" width="160" align="right">
          <template #default="{ row }">
            <span :class="row.direction === 1 ? 'amount-positive' : 'amount-negative'">
              {{ row.direction === 1 ? '+' : '-' }}¥{{ Number(row.amount || 0).toLocaleString() }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="empName" label="关联员工" width="120" />
        <el-table-column prop="empCardNoSnapshot" label="员工卡号" width="140">
          <template #default="{ row }">
            <span class="mono">{{ row.empCardNoSnapshot }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="bizNo" label="业务单号" width="200" show-overflow-tooltip />
        <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ formatDateTime(row.happenedTime, 'YYYY-MM-DD HH:mm') }}</span>
          <span :class="row.direction === 1 ? 'status-tag status-approved' : 'status-tag status-cancelled'">
            <span class="status-dot" />
            {{ row.direction === 1 ? '收入' : '支出' }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">金额</span>
            <span class="responsive-card__value" :class="row.direction === 1 ? 'amount-positive' : 'amount-negative'">
              {{ row.direction === 1 ? '+' : '-' }}¥{{ Number(row.amount || 0).toLocaleString() }}
            </span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">企业银行卡</span>
            <span class="responsive-card__value">{{ row.cardName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">卡号</span>
            <span class="responsive-card__value mono">{{ row.cardNoSnapshot || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">关联员工</span>
            <span class="responsive-card__value">{{ row.empName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">员工卡号</span>
            <span class="responsive-card__value mono">{{ row.empCardNoSnapshot || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">业务单号</span>
            <span class="responsive-card__value">{{ row.bizNo || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">备注</span>
            <span class="responsive-card__value">{{ row.remark || '—' }}</span>
          </div>
        </template>

        <template #card-actions="{ row }" />
      </ResponsiveTable>

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper" />
      </div>
    </div>
  </div>
</template>

<script setup>
  import { ref, reactive, computed, watch, onMounted, onBeforeUnmount } from 'vue'
  import { useRoute } from 'vue-router'
  import { ElMessage } from 'element-plus'
  import { Tickets, Search, Refresh, RefreshLeft, CreditCard, User, TopRight, Document } from '@element-plus/icons-vue'
  import { getLedgerList, getReconciliationDashboard } from '@/api/finance'
  import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

  const route = useRoute()
  const loading = ref(false)
  let isMounted = true
  const tableData = ref([])
  const cardOptions = ref([])
  const empOptions = ref([])
  const currentCardName = ref('')
  const currentEmpName = ref('')
  const summary = ref({ income: 0, expense: 0 })

  // 分页（前端切片：一次性查询全量，前端按 size 切页，避免后端分页元数据缺失的问题）
  const pagination = reactive({ page: 1, size: 10, total: 0 })
  const pagedTableData = computed(() => {
    const start = (pagination.page - 1) * pagination.size
    return tableData.value.slice(start, start + pagination.size)
  })

  // 数据总量变小（筛选后）时，若当前页已不存在，自动回退到最后一页
  watch(() => pagination.total, (newTotal) => {
    if (!newTotal) {
      pagination.page = 1
      return
    }
    const maxPage = Math.max(1, Math.ceil(newTotal / pagination.size))
    if (pagination.page > maxPage) pagination.page = maxPage
  })

  const form = reactive({ cardId: null, empId: null, month: '' })

  const resetPage = () => { pagination.page = 1 }

  const onSearch = () => { resetPage(); loadData() }

  const loadDashboard = async () => {
    try {
      const res = await getReconciliationDashboard()
      const d = res.data || res || {}
      cardOptions.value = (d.cards || []).map(c => ({ cardId: c.cardId, cardName: c.cardName || c.cardNoMasked }))
      empOptions.value = (d.employees || []).map(e => ({ empId: e.empId, empName: e.empName }))
    } catch {}
  }

  const loadData = async () => {
    loading.value = true
    try {
      const params = { ...form }
      if (!params.month) delete params.month
      // 一次性拉全量（最多 1000 条），前端切片分页
      const res = await getLedgerList({ ...params, page: 1, size: 1000 })
      const data = Array.isArray(res.data) ? res.data : (Array.isArray(res) ? res : [])
      if (isMounted) {
        tableData.value = data
        pagination.total = data.length
        // 报销支出合计 / 流水笔数：基于完整数据汇总，不受当前页影响
        summary.value = {
          income: data.filter(r => r.direction === 1).reduce((s, r) => s + Number(r.amount || 0), 0),
          expense: data.filter(r => r.direction === 2).reduce((s, r) => s + Number(r.amount || 0), 0)
        }
      }
    } catch { if (isMounted) tableData.value = [] }
    finally { if (isMounted) loading.value = false }
  }

const reset = () => {
  Object.assign(form, { cardId: null, empId: null, month: '' })
  currentCardName.value = ''; currentEmpName.value = ''
  resetPage()
  loadData()
}

const clearFilter = () => {
  Object.assign(form, { cardId: null, empId: null, month: '' })
  currentCardName.value = ''; currentEmpName.value = ''
  resetPage()
  loadData()
}

onMounted(async () => {
    await loadDashboard()
    // 支持从其他页面跳转带 query 参数过来
    if (route.query.cardId) {
      form.cardId = Number(route.query.cardId)
      currentCardName.value = route.query.cardName || ''
    }
    if (route.query.empId) {
      form.empId = Number(route.query.empId)
      currentEmpName.value = route.query.empName || ''
    }
    loadData()
  })
  onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.active-filter {
  background: rgba(91, 107, 245, 0.06);
  border: 1px solid rgba(91, 107, 245, 0.18);
  border-radius: $radius-md;
  padding: 10px 18px;
  margin-bottom: 18px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.active-filter__chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: $gray-700;
  background: #fff;
  padding: 4px 10px;
  border-radius: 6px;
  .el-icon { color: $brand-primary; font-size: 12px; }
}

.summary-bar {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

// ===== 指标卡（metric-card） =====
.metric-card {
  display: flex;
  align-items: center;
  gap: 18px;
  background: #fff;
  border-radius: $radius-md;
  padding: 20px 24px;
  box-shadow: $shadow-card;
  border: 1px solid rgba(0, 0, 0, 0.04);
  transition: transform 0.18s ease, box-shadow 0.18s ease;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 8px 24px rgba(91, 107, 245, 0.12);
  }
}

.metric-card__icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  flex-shrink: 0;
}

.metric-card__body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.metric-card__label {
  font-size: 13px;
  color: $gray-500;
  font-weight: 500;
  letter-spacing: 0.3px;
}

.metric-card__value {
  font-size: 26px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  line-height: 1.2;
  color: $gray-900;
}

.metric-card__unit {
  font-size: 14px;
  font-weight: 500;
  color: $gray-500;
  margin-left: 4px;
}

.metric-card__sub {
  font-size: 12px;
  color: $gray-500;
  margin-top: 2px;
}

// 报销支出卡片（主色）
.metric-card--expense {
  .metric-card__icon {
    background: linear-gradient(135deg, rgba(245, 108, 108, 0.12), rgba(245, 108, 108, 0.04));
    color: $brand-danger;
  }
  .metric-card__value {
    color: $brand-danger;
  }
}

// 流水笔数卡片（中性色）
.metric-card--count {
  .metric-card__icon {
    background: linear-gradient(135deg, rgba(91, 107, 245, 0.12), rgba(91, 107, 245, 0.04));
    color: $brand-primary;
  }
  .metric-card__value {
    color: $brand-primary;
  }
}

// 等宽数字 / 卡号
.mono {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: $gray-700;
}

.amount-positive { color: $brand-success; font-weight: 600; font-variant-numeric: tabular-nums; }
.amount-negative { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  margin-right: 6px;
  flex-shrink: 0;
}

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}

.link-text { color: $gray-900; font-weight: 600; font-size: 13px; font-family: 'SF Mono', Menlo, Consolas, monospace; }
</style>
