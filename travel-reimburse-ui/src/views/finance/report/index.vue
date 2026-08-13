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
          <div class="page-header__desc">按月份导出部门费用、发票台账与员工报销报表</div>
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
          <el-select v-model="searchForm.reportType" placeholder="请选择报表类型" style="width: 200px" @change="loadData">
            <el-option label="部门费用报表" value="dept" />
            <el-option label="发票台账" value="invoice" />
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
          <el-tag :type="searchForm.reportType === 'dept' ? '' : (searchForm.reportType === 'invoice' ? 'success' : 'warning')" effect="light">
            {{ reportTitle }}
          </el-tag>
        </div>
      </div>

      <el-table v-if="searchForm.reportType === 'dept'" :data="tableData" v-loading="loading" style="width: 100%">
        <el-table-column prop="deptName" label="部门名称" min-width="180">
          <template #default="{ row }">
            <div class="cell-with-icon">
              <el-icon><OfficeBuilding /></el-icon>
              <span>{{ row.deptName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="budgetTotal" label="月度预算" min-width="140" align="right">
          <template #default="{ row }"><span class="money-soft">¥{{ row.budgetTotal?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="usedAmount" label="已使用" min-width="140" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.usedAmount?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="billCount" label="报销单数" min-width="100" align="center">
          <template #default="{ row }"><span class="link-text">{{ row.billCount }}</span></template>
        </el-table-column>
        <el-table-column label="使用率" min-width="200">
          <template #default="{ row }">
            <div class="usage-cell">
              <el-progress :percentage="row.budgetTotal > 0 ? Math.round((row.usedAmount / row.budgetTotal) * 100) : 0" :stroke-width="10" />
              <span class="usage-pct">{{ row.budgetTotal > 0 ? Math.round((row.usedAmount / row.budgetTotal) * 100) : 0 }}%</span>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <el-table v-else-if="searchForm.reportType === 'invoice'" :data="tableData" v-loading="loading" style="width: 100%">
        <el-table-column prop="invoiceCode" label="发票代码" min-width="160">
          <template #default="{ row }"><span class="link-text">{{ row.invoiceCode }}</span></template>
        </el-table-column>
        <el-table-column prop="invoiceNo" label="发票号码" min-width="160">
          <template #default="{ row }"><span class="link-text">{{ row.invoiceNo }}</span></template>
        </el-table-column>
        <el-table-column prop="invoiceDate" label="开票日期" min-width="140" align="center">
          <template #default="{ row }">
            <span class="month-cell"><el-icon><Calendar /></el-icon>{{ row.invoiceDate }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="totalPrice" label="发票金额" min-width="140" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.totalPrice?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="empName" label="员工姓名" min-width="120" />
        <el-table-column prop="billNo" label="报销单号" min-width="180">
          <template #default="{ row }"><span class="link-text">{{ row.billNo }}</span></template>
        </el-table-column>
      </el-table>

      <el-table v-else :data="tableData" v-loading="loading" style="width: 100%">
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
          <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { DataAnalysis, Download, Search, Refresh, RefreshLeft, Document, Money, Calendar, OfficeBuilding } from '@element-plus/icons-vue'
import { exportDeptReport, exportInvoiceReport, exportEmployeeReport } from '@/api/finance'

const loading = ref(false), exporting = ref(false), tableData = ref([])
const searchForm = reactive({ reportType: 'dept', month: '' })
const pagination = reactive({ page: 1, size: 10, total: 0 })
const reportTitle = computed(() => ({ dept: '部门费用报表', invoice: '发票台账', employee: '员工报销台账' }[searchForm.reportType] || '报表'))
const totalAmount = computed(() => tableData.value.reduce((sum, item) => sum + (item.usedAmount || item.totalPrice || item.totalAmount || 0), 0))
let isMounted = true

const loadData = async () => {
  loading.value = true
  try {
    tableData.value = []
    pagination.total = 0
  } catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { searchForm.month = ''; loadData() }

const handleExport = async () => {
  try {
    exporting.value = true
    const params = { month: searchForm.month || undefined }
    let blob, filename
    if (searchForm.reportType === 'dept') {
      const res = await exportDeptReport(params)
      blob = res instanceof Blob ? res : new Blob([res], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
      filename = '部门费用报表_' + (searchForm.month || new Date().toISOString().slice(0, 7)) + '.xlsx'
    } else if (searchForm.reportType === 'invoice') {
      const res = await exportInvoiceReport(params)
      blob = res instanceof Blob ? res : new Blob([res], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
      filename = '发票台账_' + (searchForm.month || new Date().toISOString().slice(0, 7)) + '.xlsx'
    } else {
      const res = await exportEmployeeReport(params)
      blob = res instanceof Blob ? res : new Blob([res], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
      filename = '员工报销台账_' + (searchForm.month || '全部') + '.xlsx'
    }
    if (!isMounted) return
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url; link.download = filename; link.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch { ElMessage.error('导出失败，请重试') }
  finally { exporting.value = false }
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
