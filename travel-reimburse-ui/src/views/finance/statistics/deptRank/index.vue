<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon"><el-icon><Trophy /></el-icon></div>
        <div>
          <div class="page-header__title">部门费用排行</div>
          <div class="page-header__desc">按月份查看部门报销排行、预算使用率与告警</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" placeholder="选择月份"
          @change="loadData" style="width: 160px" />
      </div>
    </div>

    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          部门排行
          <span class="list-meta">共 {{ list.length }} 条</span>
        </div>
      </div>

      <ResponsiveTable :data="list" :loading="loading" @card-click="handleDrilldown">
        <template #columns>
        <el-table-column type="index" label="#" width="60" align="center">
          <template #default="{ $index }">
            <span class="rank-num" :class="['rank-1', 'rank-2', 'rank-3'][$index] || 'rank-other'">{{ $index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="deptName" label="部门名称" min-width="200">
          <template #default="{ row }">
            <div class="cell-with-icon">
              <el-icon><OfficeBuilding /></el-icon>
              <span>{{ row.deptName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="本月报销金额" min-width="160" align="right">
          <template #default="{ row }"><span class="money">¥{{ formatNumber(row.monthAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="本年累计" min-width="160" align="right">
          <template #default="{ row }">
            <span class="money-soft">¥{{ formatNumber(row.yearAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="预算占比" min-width="220">
          <template #default="{ row }">
            <template v-if="row.budgetUsageRate !== null && row.budgetUsageRate !== undefined">
              <div class="usage-cell">
                <el-progress :percentage="Math.min(Number(row.budgetUsageRate), 100).toFixed(1)"
                  :status="row.warning ? 'exception' : (Number(row.budgetUsageRate) > 60 ? 'warning' : 'success')" />
                <span class="usage-pct">{{ Number(row.budgetUsageRate).toFixed(1) }}%</span>
              </div>
            </template>
            <span v-else class="text-muted">未设预算</span>
          </template>
        </el-table-column>
        <el-table-column label="预警" min-width="120" align="center">
          <template #default="{ row }">
            <span v-if="row.warning" class="status-tag status-rejected">
              <span class="status-dot" />预算告急
            </span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row, index }">
          <div style="display: flex; align-items: center; gap: 8px; min-width: 0;">
            <span class="rank-num" :class="['rank-1', 'rank-2', 'rank-3'][index] || 'rank-other'">{{ index + 1 }}</span>
            <div class="cell-with-icon" style="min-width: 0;">
              <el-icon><OfficeBuilding /></el-icon>
              <span style="overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">{{ row.deptName }}</span>
            </div>
          </div>
          <span v-if="row.warning" class="status-tag status-rejected">
            <span class="status-dot" />预算告急
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">本月报销金额</span>
            <span class="responsive-card__value money">¥{{ formatNumber(row.monthAmount) }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">本年累计</span>
            <span class="responsive-card__value money-soft">¥{{ formatNumber(row.yearAmount) }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full" v-if="row.budgetUsageRate !== null && row.budgetUsageRate !== undefined">
            <span class="responsive-card__label">预算占比</span>
            <span class="responsive-card__value" style="display: flex; align-items: center; gap: 10px;">
              <el-progress style="flex: 1;" :percentage="Math.min(Number(row.budgetUsageRate), 100).toFixed(1)"
                :status="row.warning ? 'exception' : (Number(row.budgetUsageRate) > 60 ? 'warning' : 'success')" />
              <span class="usage-pct">{{ Number(row.budgetUsageRate).toFixed(1) }}%</span>
            </span>
          </div>
          <div class="responsive-card__row" v-else>
            <span class="responsive-card__label">预算占比</span>
            <span class="responsive-card__value text-muted">未设预算</span>
          </div>
        </template>
      </ResponsiveTable>
      <el-empty v-if="list.length === 0 && !loading" description="暂无统计数据" />
      <div class="table-hint">
        <el-icon><InfoFilled /></el-icon>
        <span>点击行可钻取查看该部门下员工的报销明细</span>
      </div>
    </div>

    <!-- 钻取 Dialog：部门→员工 -->
    <el-dialog v-model="drilldownVisible" :title="`${currentDeptName} · 员工报销明细`" width="900px">
      <el-table :data="drilldownList" v-loading="drilldownLoading" style="width: 100%">
        <el-table-column prop="empName" label="员工" min-width="120" />
        <el-table-column prop="deptName" label="部门" min-width="140" />
        <el-table-column label="本月笔数" prop="monthCount" width="100" align="center">
          <template #default="{ row }"><span class="link-text">{{ row.monthCount }}</span></template>
        </el-table-column>
        <el-table-column label="本月金额" min-width="140" align="right">
          <template #default="{ row }"><span class="money">¥{{ formatNumber(row.monthAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="预警" width="160" align="center">
          <template #default="{ row }">
            <span v-if="row.alertFlag === 'HIGH_AMOUNT'" class="status-tag status-rejected">
              <span class="status-dot" />高额预警
            </span>
            <span v-else-if="row.alertFlag === 'HIGH_FREQ'" class="status-tag status-processing">
              <span class="status-dot" />频次预警
            </span>
            <span v-else class="text-muted">正常</span>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { Trophy, OfficeBuilding, InfoFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getDeptRanking, getDeptDrilldown } from '@/api/statistics'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const month = ref(new Date().toISOString().slice(0, 7))
const loading = ref(false)
const list = ref([])

const drilldownVisible = ref(false)
const drilldownLoading = ref(false)
const drilldownList = ref([])
const currentDeptName = ref('')

const loadData = async () => {
  loading.value = true
  try {
    const res = await getDeptRanking({ month: month.value })
    if (res.code === 200) list.value = res.data.deptRanking || []
  } catch (e) { ElMessage.error('加载部门排行失败：' + (e.message || '网络异常')) }
  finally { loading.value = false }
}

const handleDrilldown = async (row) => {
  currentDeptName.value = row.deptName
  drilldownVisible.value = true
  drilldownLoading.value = true
  try {
    const res = await getDeptDrilldown({ deptId: row.deptId, month: month.value })
    if (res.code === 200) drilldownList.value = res.data.deptDrilldown || []
  } catch (e) { ElMessage.error('加载钻取数据失败：' + (e.message || '网络异常')) }
  finally { drilldownLoading.value = false }
}

const formatNumber = (v) => {
  if (v === null || v === undefined) return '0.00'
  return Number(v).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

watch(month, () => loadData())
onMounted(() => loadData())
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.rank-num {
  display: inline-flex; align-items: center; justify-content: center;
  width: 26px; height: 26px; border-radius: 50%;
  font-size: 12px; font-weight: 600;
  &.rank-1 { background: linear-gradient(135deg, #f59e0b, #ef4444); color: #fff; }
  &.rank-2 { background: linear-gradient(135deg, #94a3b8, #64748b); color: #fff; }
  &.rank-3 { background: linear-gradient(135deg, #d6a86c, #b08d57); color: #fff; }
  &.rank-other { background: $gray-100; color: $gray-600; }
}

.cell-with-icon { display: inline-flex; align-items: center; gap: 6px; color: $gray-700; .el-icon { color: $brand-primary; font-size: 13px; } }

.usage-cell { display: flex; align-items: center; gap: 10px; }
.usage-pct { font-size: 13px; color: $gray-600; font-weight: 500; min-width: 50px; }

.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }
.money-soft { color: $gray-700; font-variant-numeric: tabular-nums; }
.text-muted { color: $gray-400; }

.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}

.table-hint {
  padding: 12px 24px; font-size: 12px; color: $gray-500;
  display: flex; align-items: center; gap: 4px;
  background: $gray-50; border-top: 1px solid $gray-100;
  .el-icon { color: $brand-primary; }
}

.link-text { font-family: 'SF Mono', Menlo, Consolas, monospace; font-weight: 600; color: $gray-900; }
</style>
