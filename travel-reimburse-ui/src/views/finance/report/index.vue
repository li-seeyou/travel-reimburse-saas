<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><DataAnalysis /></el-icon>
        </div>
        <div>
          <div class="page-header__title">报表导出</div>
          <div class="page-header__desc">按月份导出部门费用与员工报销报表</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleExport" :loading="exporting">
          <el-icon><Download /></el-icon><span>导出 Excel</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="报表类型">
          <el-select v-model="searchForm.reportType" placeholder="请选择报表类型" style="width: 200px" @change="onReportTypeChange">
            <el-option label="部门费用报表" value="dept" />
            <el-option label="员工报销台账" value="employee" />
          </el-select>
        </el-form-item>
        <el-form-item label="月份">
          <el-date-picker v-model="searchForm.month" type="month" placeholder="选择月份" value-format="YYYY-MM" style="width: 160px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 汇总 -->
    <div class="summary-bar">
      <div class="summary-item">
        <el-icon class="summary-icon icon-primary"><Document /></el-icon>
        <div>
          <div class="summary-value">{{ tableData.length }}</div>
          <div class="summary-label">数据条数</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-danger"><Money /></el-icon>
        <div>
          <div class="summary-value money">¥{{ totalAmount.toLocaleString() }}</div>
          <div class="summary-label">合计金额</div>
        </div>
      </div>
      <div class="summary-divider"></div>
      <div class="summary-item">
        <el-icon class="summary-icon icon-info"><Calendar /></el-icon>
        <div>
          <div class="summary-value">{{ searchForm.month || '全部月份' }}</div>
          <div class="summary-label">统计月份</div>
        </div>
      </div>
    </div>

    <!-- 表格卡片 -->
    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          {{ reportTitle }}
          <span class="list-meta">共 {{ tableData.length }} 条</span>
        </div>
        <div class="table-toolbar__actions">
          <el-tag :type="searchForm.reportType === 'dept' ? '' : 'warning'" effect="light">
            {{ reportTitle }}
          </el-tag>
        </div>
      </div>

      <!-- 部门费用报表 -->
      <ResponsiveTable v-if="searchForm.reportType === 'dept'" :data="pagedTableData" :loading="loading">
        <template #columns>
        <el-table-column prop="deptName" label="部门名称" min-width="180">
          <template #default="{ row }">
            <div class="cell-with-icon">
              <el-icon><OfficeBuilding /></el-icon>
              <span>{{ row.deptName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="budgetTotal" label="月度预算" min-width="140" align="right">
          <template #default="{ row }"><span class="money-soft">¥{{ Number(row.budgetTotal || 0).toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="usedAmount" label="已使用" min-width="140" align="right">
          <template #default="{ row }"><span class="money">¥{{ Number(row.usedAmount || 0).toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="billCount" label="报销单数" min-width="100" align="center">
          <template #default="{ row }"><span class="link-text">{{ row.billCount ?? '-' }}</span></template>
        </el-table-column>
        <el-table-column label="使用率" min-width="200">
          <template #default="{ row }">
            <div class="usage-cell">
              <el-progress :percentage="row.budgetTotal > 0 ? Math.round((row.usedAmount / row.budgetTotal) * 100) : 0" :stroke-width="10" />
              <span class="usage-pct">{{ row.budgetTotal > 0 ? Math.round((row.usedAmount / row.budgetTotal) * 100) : 0 }}%</span>
            </div>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <div class="cell-with-icon">
            <el-icon><OfficeBuilding /></el-icon>
            <span>{{ row.deptName }}</span>
          </div>
          <span class="usage-pct" :style="{ color: row.budgetTotal > 0 ? (row.usedAmount / row.budgetTotal >= 0.8 ? 'var(--brand-danger)' : 'var(--brand-primary)') : 'var(--gray-500)' }">
            {{ row.budgetTotal > 0 ? Math.round((row.usedAmount / row.budgetTotal) * 100) : 0 }}%
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">月度预算</span>
            <span class="responsive-card__value money-soft">¥{{ Number(row.budgetTotal || 0).toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">已使用</span>
            <span class="responsive-card__value money">¥{{ Number(row.usedAmount || 0).toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">报销单数</span>
            <span class="responsive-card__value link-text">{{ row.billCount ?? '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">使用率</span>
            <el-progress :percentage="row.budgetTotal > 0 ? Math.round((row.usedAmount / row.budgetTotal) * 100) : 0" :stroke-width="10" />
          </div>
        </template>
      </ResponsiveTable>

      <!-- 员工报销台账 -->
      <ResponsiveTable v-else :data="pagedTableData" :loading="loading">
        <template #columns>
        <el-table-column prop="empName" label="员工姓名" min-width="120" />
        <el-table-column prop="deptName" label="所属部门" min-width="180">
          <template #default="{ row }">
            <div class="cell-with-icon">
              <el-icon><OfficeBuilding /></el-icon>
              <span>{{ row.deptName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="billCount" label="报销次数" min-width="100" align="center">
          <template #default="{ row }"><span class="link-text">{{ row.billCount }}</span></template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="报销总额" min-width="160" align="right">
          <template #default="{ row }"><span class="money">¥{{ Number(row.totalAmount || 0).toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="avgAmount" label="单次均额" min-width="140" align="right">
          <template #default="{ row }"><span class="money-soft">¥{{ Number(row.billCount > 0 ? (row.totalAmount / row.billCount) : 0).toLocaleString() }}</span></template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <div style="display: flex; flex-direction: column; gap: 2px; min-width: 0;">
            <span style="color: var(--gray-900); font-weight: 600;">{{ row.empName }}</span>
            <span style="color: var(--gray-500); font-size: 12px;">{{ row.deptName }}</span>
          </div>
          <span class="money">¥{{ Number(row.totalAmount || 0).toLocaleString() }}</span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">报销次数</span>
            <span class="responsive-card__value link-text">{{ row.billCount }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">单次均额</span>
            <span class="responsive-card__value money-soft">¥{{ Number(row.billCount > 0 ? (row.totalAmount / row.billCount) : 0).toLocaleString() }}</span>
          </div>
        </template>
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
import { ElMessage } from 'element-plus'
import { DataAnalysis, Download, Search, Refresh, RefreshLeft, Document, Money, Calendar, OfficeBuilding } from '@element-plus/icons-vue'
import {
  exportDeptReport, exportEmployeeReport,
  getDeptReportPreview, getEmployeeReportPreview
} from '@/api/finance'
import { getEmployeeList, getDepartmentList } from '@/api/enterprise'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false), exporting = ref(false), tableData = ref([])
const searchForm = reactive({ reportType: 'dept', month: '' })
const pagination = reactive({ page: 1, size: 10, total: 0 })
const reportTitle = computed(() => ({ dept: '部门费用报表', employee: '员工报销台账' }[searchForm.reportType] || '报表'))
const totalAmount = computed(() => tableData.value.reduce((sum, item) => sum + Number(item.usedAmount || item.totalPrice || item.totalAmount || 0), 0))
// 前端切片分页：loadData 一次拉全量，前端按 size 切页，避免每个报表后端分页元数据不一致
const pagedTableData = computed(() => {
  const start = (pagination.page - 1) * pagination.size
  return tableData.value.slice(start, start + pagination.size)
})
// 数据量变小（如切换报表类型/月份）时，若当前 page 已不存在，自动回退到最后一页
watch(() => pagination.total, (newTotal) => {
  if (!newTotal) { pagination.page = 1; return }
  const maxPage = Math.max(1, Math.ceil(newTotal / pagination.size))
  if (pagination.page > maxPage) pagination.page = maxPage
})
let isMounted = true

// 字典缓存：避免每次报表切换都重新拉
const empMap = ref(new Map())   // empId -> empName
const deptMap = ref(new Map())  // deptId -> deptName

async function ensureDicts() {
  if (empMap.value.size === 0) {
    try {
      const res = await getEmployeeList({ page: 1, size: 1000 })
      const list = Array.isArray(res.data) ? res.data : (Array.isArray(res) ? res : [])
      const m = new Map()
      list.forEach(e => m.set(e.empId || e.id, e.empName))
      empMap.value = m
    } catch {}
  }
  if (deptMap.value.size === 0) {
    try {
      const res = await getDepartmentList({ page: 1, size: 1000 })
      const list = Array.isArray(res.data) ? res.data : (Array.isArray(res) ? res : [])
      const m = new Map()
      list.forEach(d => m.set(d.deptId || d.id, d.deptName))
      deptMap.value = m
    } catch {}
  }
}

const loadData = async () => {
  loading.value = true
  tableData.value = []
  pagination.total = 0
  try {
    await ensureDicts()
    const params = {
      page: 1,
      size: 1000,        // 一次性拉全量，前端切片分页
      month: searchForm.month || undefined
    }

    if (searchForm.reportType === 'dept') {
      // 部门费用报表：预算列表 + 后端已统计 usedAmount/surplusAmount
      // 后端接口是 /finance-settle-service/budget/list，参数名是 budgetMonth
      const res = await getDeptReportPreview({ ...params, budgetMonth: params.month })
      const records = res.data || []
      tableData.value = records.map(r => ({
        ...r,
        budgetTotal: r.totalAmount ?? r.budgetTotal,
        deptName: r.deptName || deptMap.value.get(r.deptId) || ('部门' + r.deptId)
      }))
    } else {
      // 员工报销台账：报销单按 empId 聚合
      const res = await getEmployeeReportPreview(params)
      const records = res.data || []
      // 先按 empId 建好分组（含 empName/deptName），避免 O(n²) 的二次查找
      const grouped = new Map()
      records.forEach(b => {
        const key = b.empId
        if (key == null || key === undefined) return
        // 注意：后端 empId 可能是 number 也可能是 string，统一转 number 避免类型不一致导致聚合失败
        const numericKey = typeof key === 'string' ? Number(key) : key
        const cur = grouped.get(numericKey) || {
          empId: numericKey,
          deptId: b.deptId ?? null,
          empName: b.empName,
          deptName: b.deptName,
          billCount: 0,
          totalAmount: 0
        }
        cur.billCount += 1
        cur.totalAmount = Number(cur.totalAmount) + Number(b.totalAmount || 0)
        // 优先用报销单自带的 empName/deptName
        if (b.empName) cur.empName = b.empName
        if (b.deptName) cur.deptName = b.deptName
        if (b.deptId != null && (cur.deptId == null || cur.deptId === 0)) cur.deptId = b.deptId
        grouped.set(numericKey, cur)
      })
      tableData.value = Array.from(grouped.values()).map(row => ({
        ...row,
        totalAmount: Number(row.totalAmount.toFixed(2)),
        // 兜底：map 找不到时用 '员工+id' / '-' 显示
        empName: row.empName || empMap.value.get(row.empId) || ('员工' + row.empId),
        deptName: row.deptName || deptMap.value.get(row.deptId) || '-'
      }))
    }
    pagination.total = tableData.value.length
  } catch (e) {
    if (isMounted) {
      tableData.value = []
      ElMessage.error('加载报表预览失败：' + (e?.message || '请稍后重试'))
    }
  } finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { searchForm.month = ''; pagination.page = 1; loadData() }
const onReportTypeChange = () => { pagination.page = 1; loadData() }

const handleExport = async () => {
  try {
    exporting.value = true
    const params = { month: searchForm.month || undefined }
    let res, filename
    if (searchForm.reportType === 'dept') {
      res = await exportDeptReport(params)
      filename = '部门费用报表_' + (searchForm.month || new Date().toISOString().slice(0, 7)) + '.xlsx'
    } else {
      res = await exportEmployeeReport(params)
      filename = '员工报销台账_' + (searchForm.month || '全部') + '.xlsx'
    }
    if (!isMounted) return
    // 关键修复：request.js 对 blob 类型直接返回整个 axios response 对象
    // 必须取 response.data（真正的 Excel 字节流）才能写出有效的 xlsx
    const blobData = (res && res.data) !== undefined ? res.data : res
    const blob = blobData instanceof Blob ? blobData : new Blob([blobData], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url; link.download = filename; link.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败：' + (e?.message || '请稍后重试'))
  } finally { exporting.value = false }
}
onMounted(() => loadData())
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
  display: flex; align-items: center; gap: 28px; flex-wrap: wrap;

  .summary-item { display: flex; align-items: center; gap: 12px; }
  .summary-icon {
    width: 40px; height: 40px; border-radius: 10px;
    display: flex; align-items: center; justify-content: center; font-size: 20px;
    &.icon-primary { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
    &.icon-info { background: rgba(6, 182, 212, 0.1); color: $brand-accent; }
    &.icon-danger { background: rgba(239, 68, 68, 0.1); color: $brand-danger; }
  }
  .summary-value { font-size: 20px; font-weight: 700; color: $gray-900; font-variant-numeric: tabular-nums; line-height: 1.2; }
  .summary-label { font-size: 12px; color: $gray-500; margin-top: 2px; }
  .summary-divider { width: 1px; height: 28px; background: $gray-200; }
}

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.cell-with-icon { display: inline-flex; align-items: center; gap: 6px; color: $gray-700; .el-icon { color: $brand-primary; font-size: 13px; } }

.link-text {
  color: $gray-700; font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}
.month-cell {
  display: inline-flex; align-items: center; gap: 4px;
  font-size: 13px; color: $gray-700;
  background: $gray-50; padding: 2px 8px; border-radius: 4px;
  .el-icon { font-size: 12px; color: $gray-400; }
}
.usage-cell { display: flex; align-items: center; gap: 10px; }
.usage-pct { font-size: 13px; color: $gray-600; font-weight: 500; min-width: 40px; }

.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }
.money-soft { color: $gray-700; font-variant-numeric: tabular-nums; }
</style>
