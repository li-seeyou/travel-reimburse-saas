<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Coin /></el-icon>
        </div>
        <div>
          <div class="page-header__title">预算管理</div>
          <div class="page-header__desc">按部门分配月度预算，实时跟踪占用与剩余</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd">
          <el-icon><Plus /></el-icon><span>分配预算</span>
        </el-button>
      </div>
    </div>

    <!-- 汇总条 -->
    <div class="summary-bar">
      <div class="summary-item">
        <el-icon class="summary-icon icon-primary"><Coin /></el-icon>
        <div>
          <div class="summary-value money">¥{{ totalBudget.toLocaleString() }}</div>
          <div class="summary-label">月度总预算</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-warning"><Document /></el-icon>
        <div>
          <div class="summary-value">¥{{ totalUsed.toLocaleString() }}</div>
          <div class="summary-label">已占用</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-success"><Wallet /></el-icon>
        <div>
          <div class="summary-value" :class="totalSurplus < 0 ? 'text-danger' : 'text-success'">¥{{ totalSurplus.toLocaleString() }}</div>
          <div class="summary-label">剩余预算</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-info"><DataLine /></el-icon>
        <div>
          <div class="summary-value">{{ avgUsage }}%</div>
          <div class="summary-label">平均使用率</div>
        </div>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="预算月份">
          <el-date-picker v-model="searchForm.budgetMonth" type="month" placeholder="请选择月份"
            value-format="YYYY-MM" format="YYYY-MM" style="width: 160px" @change="handleSearch" />
        </el-form-item>
        <el-form-item label="部门">
          <el-select v-model="searchForm.deptId" placeholder="全部" clearable style="width: 180px">
            <el-option v-for="dept in deptList" :key="dept.id" :label="dept.deptName" :value="dept.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 表格卡片 -->
    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          部门月度预算
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
      </div>

      <div v-if="tableData.length > 0" class="budget-chart-wrapper">
        <BaseChart :option="budgetChartOption" height="320px" />
      </div>

      <ResponsiveTable :data="tableData" :loading="loading" style="width: 100%">
        <template #columns>
        <el-table-column prop="deptName" label="部门名称" min-width="180">
          <template #default="{ row }">
            <div class="dept-cell">
              <div class="dept-cell-icon"><el-icon><OfficeBuilding /></el-icon></div>
              <span class="dept-cell-name">{{ row.deptName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="budgetMonth" label="预算月份" min-width="120" align="center">
          <template #default="{ row }">
            <span class="month-cell">
              <el-icon><Calendar /></el-icon>
              {{ row.budgetMonth?.replace('-', '年') + '月' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="月度总预算" min-width="140" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="usedAmount" label="已占用" min-width="140" align="right">
          <template #default="{ row }"><span class="text-warning">¥{{ row.usedAmount?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="surplusAmount" label="剩余预算" min-width="140" align="right">
          <template #default="{ row }">
            <span :class="row.surplusAmount < 0 ? 'text-danger' : 'text-success'">¥{{ row.surplusAmount?.toLocaleString() }}</span>
          </template>
        </el-table-column>
        <el-table-column label="使用率" min-width="220">
          <template #default="{ row }">
            <div class="usage-cell">
              <el-progress
                :percentage="row.totalAmount > 0 ? Math.round((row.usedAmount / row.totalAmount) * 100) : 0"
                :color="getProgressColor(row)" :stroke-width="8" :show-text="false" style="flex:1" />
              <span class="usage-text" :class="getUsageTextClass(row)">
                {{ row.totalAmount > 0 ? Math.round((row.usedAmount / row.totalAmount) * 100) : 0 }}%
              </span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="updateTime" label="更新时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.updateTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">调整</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.deptName }}</span>
          <span class="status-tag" :class="row.surplusAmount < 0 ? 'status-rejected' : (row.totalAmount > 0 && (row.usedAmount / row.totalAmount) >= 0.8 ? 'status-pending' : 'status-approved')">
            {{ row.totalAmount > 0 ? Math.round((row.usedAmount / row.totalAmount) * 100) : 0 }}%
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">预算月份</span>
            <span class="responsive-card__value">{{ row.budgetMonth?.replace('-', '年') + '月' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">总预算</span>
            <span class="responsive-card__value money">¥{{ row.totalAmount?.toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">已占用</span>
            <span class="responsive-card__value text-warning">¥{{ row.usedAmount?.toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">剩余预算</span>
            <span class="responsive-card__value" :class="row.surplusAmount < 0 ? 'text-danger' : 'text-success'">¥{{ row.surplusAmount?.toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">更新时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.updateTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleEdit(row)">调整</el-button>
        </template>
      </ResponsiveTable>

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="540px">
      <div class="dialog-form-wrapper">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
          <el-form-item label="部门" prop="deptId">
            <el-select v-model="form.deptId" placeholder="请选择部门" style="width: 100%">
              <el-option v-for="dept in deptList" :key="dept.id" :label="dept.deptName" :value="dept.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="预算月份" prop="budgetMonth">
            <el-date-picker v-model="form.budgetMonth" type="month" placeholder="请选择月份"
              value-format="YYYY-MM" format="YYYY-MM" style="width: 100%" />
          </el-form-item>
          <el-form-item label="月度总预算" prop="totalAmount">
            <el-input-number v-model="form.totalAmount" :min="0" :precision="2" :step="10000" style="width: 100%" />
          </el-form-item>
          <el-form-item label="说明">
            <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="预算调整说明" />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSubmit" :loading="submitLoading">确定</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Coin, Document, Wallet, DataLine, OfficeBuilding, Calendar,
  Search, Refresh, RefreshLeft, Plus
} from '@element-plus/icons-vue'
import { getBudgetList, saveBudget, getDepartmentList } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import BaseChart from '@/components/BaseChart.vue'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('分配预算')
const tableData = ref([])
const deptList = ref([])
const formRef = ref(null)
let isMounted = true

const nowMonth = new Date().toISOString().slice(0, 7)
const searchForm = reactive({ budgetMonth: nowMonth, deptId: null })
const pagination = reactive({ page: 1, size: 10, total: 0 })
const form = reactive({ id: null, deptId: null, budgetMonth: '', totalAmount: 0, remark: '' })
const rules = {
  deptId: [{ required: true, message: '请选择部门', trigger: 'change' }],
  budgetMonth: [{ required: true, message: '请选择月份', trigger: 'change' }],
  totalAmount: [{ required: true, message: '请输入预算金额', trigger: 'blur' }]
}

const getProgressColor = (row) => {
  const percent = row.totalAmount > 0 ? (row.usedAmount / row.totalAmount) * 100 : 0
  if (percent >= 100) return '#ef4444'
  if (percent >= 80) return '#f59e0b'
  return '#10b981'
}
const getUsageTextClass = (row) => {
  const percent = row.totalAmount > 0 ? (row.usedAmount / row.totalAmount) * 100 : 0
  if (percent >= 100) return 'text-danger'
  if (percent >= 80) return 'text-warning'
  return 'text-success'
}

const deptMap = ref({})

// 汇总统计
const totalBudget = computed(() => tableData.value.reduce((s, r) => s + (Number(r.totalAmount) || 0), 0))
const totalUsed = computed(() => tableData.value.reduce((s, r) => s + (Number(r.usedAmount) || 0), 0))
const totalSurplus = computed(() => totalBudget.value - totalUsed.value)
const avgUsage = computed(() => {
  if (!tableData.value.length) return 0
  const sum = tableData.value.reduce((s, r) => {
    const p = r.totalAmount > 0 ? (r.usedAmount / r.totalAmount) * 100 : 0
    return s + p
  }, 0)
  return Math.round(sum / tableData.value.length)
})

const budgetChartOption = computed(() => {
  const list = tableData.value || []
  if (list.length === 0) return {}
  const sorted = [...list].sort((a, b) => (b.totalAmount || 0) - (a.totalAmount || 0))
  const names = sorted.map(d => d.deptName || `部门${d.deptId}`)
  const used = sorted.map(d => Number(d.usedAmount) || 0)
  const surplus = sorted.map(d => Math.max((Number(d.totalAmount) || 0) - (Number(d.usedAmount) || 0), 0))
  const total = sorted.map(d => Number(d.totalAmount) || 0)
  return {
    title: {
      text: '部门预算分配与使用概览',
      left: 'center', top: 8,
      textStyle: { fontSize: 14, fontWeight: 'normal', color: '#64748b' }
    },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params) => {
        const idx = params[0].dataIndex
        let html = `<div style="font-weight:600;margin-bottom:4px">${names[idx]}</div>`
        params.forEach(p => {
          html += `<div>${p.marker}${p.seriesName}：<b>¥${(p.value || 0).toLocaleString()}</b></div>`
        })
        html += `<div style="border-top:1px solid #eee;margin-top:4px;padding-top:4px">总预算：<b>¥${total[idx].toLocaleString()}</b></div>`
        const pct = total[idx] > 0 ? Math.round((used[idx] / total[idx]) * 100) : 0
        html += `<div>使用率：<b>${pct}%</b></div>`
        return html
      }
    },
    legend: { data: ['已使用', '剩余'], top: 36 },
    grid: { left: 110, right: 60, top: 80, bottom: 30 },
    xAxis: { type: 'value', name: '金额(元)', axisLabel: { formatter: (v) => v >= 10000 ? (v / 10000) + '万' : v } },
    yAxis: { type: 'category', data: names, inverse: true, axisLabel: { fontSize: 12 } },
    series: [
      {
        name: '已使用', type: 'bar', stack: 'total', data: used,
        itemStyle: {
          color: (params) => {
            const t = total[params.dataIndex] || 0
            const u = used[params.dataIndex] || 0
            const pct = t > 0 ? u / t : 0
            if (pct >= 1) return '#ef4444'
            if (pct >= 0.8) return '#f59e0b'
            return '#10b981'
          },
          borderRadius: [0, 4, 4, 0]
        },
        label: {
          show: true, position: 'inside',
          formatter: (p) => {
            const t = total[p.dataIndex] || 0
            const u = used[p.dataIndex] || 0
            const pct = t > 0 ? Math.round((u / t) * 100) : 0
            return pct + '%'
          },
          color: '#fff', fontWeight: 'bold'
        },
        barMaxWidth: 28
      },
      {
        name: '剩余', type: 'bar', stack: 'total', data: surplus,
        itemStyle: { color: '#e2e8f0' },
        label: { show: true, position: 'right', formatter: (p) => '¥' + (p.value || 0).toLocaleString(), color: '#94a3b8', fontSize: 11 },
        barMaxWidth: 28
      }
    ]
  }
})

const loadDepts = async () => {
  try {
    const res = await getDepartmentList()
    if (isMounted) {
      const depts = Array.isArray(res.data) ? res.data : []
      deptList.value = depts
      deptMap.value = depts.reduce((map, dept) => { map[dept.id] = dept.deptName; return map }, {})
    }
  } catch { if (isMounted) deptList.value = [] }
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getBudgetList({ ...searchForm, page: pagination.page, size: pagination.size })
    if (isMounted) {
      const list = Array.isArray(res.data) ? res.data : []
      list.forEach(item => {
        item.deptName = deptMap.value[item.deptId] || item.deptName || `部门${item.deptId}`
      })
      tableData.value = list
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 10
    }
  } catch (error) { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { searchForm.budgetMonth = nowMonth; searchForm.deptId = null; handleSearch() }

const handleAdd = () => {
  dialogTitle.value = '分配预算'
  Object.assign(form, { id: null, deptId: null, budgetMonth: nowMonth, totalAmount: 0, remark: '' })
  dialogVisible.value = true
}
const handleEdit = (row) => {
  dialogTitle.value = '调整预算'
  Object.assign(form, { id: row.id, deptId: row.deptId, budgetMonth: row.budgetMonth, totalAmount: row.totalAmount, remark: '' })
  dialogVisible.value = true
}

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    await saveBudget(form)
    if (isMounted) { ElMessage.success('操作成功'); dialogVisible.value = false; loadData() }
  } catch (error) { if (error?.message) ElMessage.error(error.message) }
  finally { if (isMounted) submitLoading.value = false }
}

onMounted(async () => { isMounted = true; await loadDepts(); loadData() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.summary-bar {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 18px 24px;
  margin-bottom: 18px;
  display: flex;
  align-items: center;
  gap: 28px;
  flex-wrap: wrap;

  .summary-item { display: flex; align-items: center; gap: 12px; }
  .summary-icon {
    width: 40px; height: 40px; border-radius: 10px;
    display: flex; align-items: center; justify-content: center; font-size: 20px;
    &.icon-primary { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
    &.icon-info { background: rgba(6, 182, 212, 0.1); color: $brand-accent; }
    &.icon-success { background: rgba(16, 185, 129, 0.1); color: $brand-success; }
    &.icon-warning { background: rgba(245, 158, 11, 0.1); color: $brand-warning; }
  }
  .summary-value { font-size: 18px; font-weight: 700; color: $gray-900; font-variant-numeric: tabular-nums; line-height: 1.2; }
  .summary-label { font-size: 12px; color: $gray-500; margin-top: 2px; }
  .summary-divider { width: 1px; height: 28px; background: $gray-200; }
}

.budget-chart-wrapper {
  padding: 20px;
  background: $gray-50;
  border-bottom: 1px solid $gray-100;
}

.dept-cell {
  display: flex; align-items: center; gap: 8px;
  .dept-cell-icon {
    width: 26px; height: 26px; border-radius: 6px;
    background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
    color: $brand-primary;
    display: flex; align-items: center; justify-content: center;
    font-size: 13px; flex-shrink: 0;
  }
  .dept-cell-name { color: $gray-900; font-weight: 500; }
}

.usage-cell { display: flex; align-items: center; gap: 10px; }
.usage-text { font-size: 13px; font-weight: 600; min-width: 40px; text-align: right; font-variant-numeric: tabular-nums; }

.month-cell {
  display: inline-flex; align-items: center; gap: 4px;
  font-size: 13px; color: $gray-700;
  background: $gray-50; padding: 2px 8px; border-radius: 4px;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  .el-icon { font-size: 12px; color: $gray-400; }
}
.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }
.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }

// 弹窗内表单样式
.dialog-form-wrapper {
  :deep(.el-form-item) {
    margin-bottom: 20px;
  }
  :deep(.el-form-item:last-child) {
    margin-bottom: 0;
  }
  :deep(.el-form-item__label) {
    color: $gray-700;
    font-weight: 500;
    padding-bottom: 8px !important;
    line-height: 1.4;
  }
  :deep(.el-form-item__content) {
    line-height: 36px;
    font-size: 14px;
  }
}

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}

.link-text { color: $gray-900; font-weight: 600; font-size: 14px; }
.text-warning { color: $brand-warning; }
.text-danger { color: $brand-danger; }
.text-success { color: $brand-success; }
</style>
