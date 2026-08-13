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
        <el-form-item label="方向">
          <el-select v-model="form.direction" placeholder="全部" clearable style="width: 110px;">
            <el-option label="收入" :value="1" />
            <el-option label="支出" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadData"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="reset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 汇总行 -->
    <div class="summary-bar">
      <div class="summary-item">
        <span class="summary-item__label">收入合计</span>
        <span class="summary-item__value text-success">¥{{ Number(summary.income || 0).toLocaleString() }}</span>
      </div>
      <div class="summary-item">
        <span class="summary-item__label">支出合计</span>
        <span class="summary-item__value text-danger">¥{{ Number(summary.expense || 0).toLocaleString() }}</span>
      </div>
      <div class="summary-item">
        <span class="summary-item__label">流水笔数</span>
        <span class="summary-item__value">{{ tableData.length }} 笔</span>
      </div>
    </div>

    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">流水明细</div>
      </div>
      <el-table :data="tableData" v-loading="loading" show-summary :summary-method="summaryMethod" style="width: 100%">
        <el-table-column prop="happenedTime" label="发生时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.happenedTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column prop="cardName" label="企业银行卡" min-width="200" />
        <el-table-column prop="cardNoSnapshot" label="卡号" width="180">
          <template #default="{ row }">
            <span class="mono">{{ row.cardNoSnapshot }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="direction" label="方向" width="80" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.direction === 1 ? 'status-approved' : 'status-rejected'">
              <span class="status-dot" />
              {{ row.direction === 1 ? '收入' : '支出' }}
            </span>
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
        <el-table-column prop="empCardNoSnapshot" label="员工卡号" width="180">
          <template #default="{ row }">
            <span class="mono">{{ row.empCardNoSnapshot }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="bizNo" label="业务单号" width="200" show-overflow-tooltip />
        <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
      </el-table>
    </div>
  </div>
</template>

<script setup>
  import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
  import { useRoute } from 'vue-router'
  import { ElMessage } from 'element-plus'
  import { Tickets, Search, Refresh, RefreshLeft, CreditCard, User } from '@element-plus/icons-vue'
  import { getLedgerList, getReconciliationDashboard } from '@/api/finance'
  import { formatDateTime } from '@/utils'

  const route = useRoute()
  const loading = ref(false)
  let isMounted = true
  const tableData = ref([])
  const cardOptions = ref([])
  const empOptions = ref([])
  const currentCardName = ref('')
  const currentEmpName = ref('')
  const summary = ref({ income: 0, expense: 0 })

  const form = reactive({ cardId: null, empId: null, month: '', direction: null })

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
      if (!params.direction && params.direction !== 0) delete params.direction
      const res = await getLedgerList({ ...params, page: 1, size: 200 })
      const data = Array.isArray(res.data) ? res.data : (Array.isArray(res) ? res : [])
      if (isMounted) {
        tableData.value = data
        summary.value = {
          income: data.filter(r => r.direction === 1).reduce((s, r) => s + Number(r.amount || 0), 0),
          expense: data.filter(r => r.direction === 2).reduce((s, r) => s + Number(r.amount || 0), 0)
        }
      }
    } catch { if (isMounted) tableData.value = [] }
    finally { if (isMounted) loading.value = false }
  }

  const reset = () => {
    Object.assign(form, { cardId: null, empId: null, month: '', direction: null })
    currentCardName.value = ''; currentEmpName.value = ''
    loadData()
  }

  const clearFilter = () => {
    Object.assign(form, { cardId: null, empId: null, month: '', direction: null })
    currentCardName.value = ''; currentEmpName.value = ''
    loadData()
  }

  const summaryMethod = ({ columns, data }) => {
    const incomes = data.filter(r => r.direction === 1).reduce((s, r) => s + Number(r.amount || 0), 0)
    const expenses = data.filter(r => r.direction === 2).reduce((s, r) => s + Number(r.amount || 0), 0)
    return ['', '', '', '', '',
      `收入合计: ¥${incomes.toLocaleString()}   支出合计: ¥${expenses.toLocaleString()}   共 ${data.length} 笔`, '', '', '']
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
  background: #fff;
  padding: 16px 24px;
  border-radius: $radius-md;
  margin-bottom: 18px;
  box-shadow: $shadow-card;
  display: flex;
  gap: 48px;
}
.summary-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.summary-item__label {
  font-size: 12px;
  color: $gray-500;
}
.summary-item__value {
  font-size: 18px;
  font-weight: 600;
  color: $gray-900;
  font-variant-numeric: tabular-nums;
}

.text-success { color: $brand-success !important; }
.text-danger  { color: $brand-danger !important; }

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
</style>
