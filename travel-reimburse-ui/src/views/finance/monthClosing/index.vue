<template>
  <div class="page-container">
    <!-- 页面头部：标题 + 描述 + 主操作 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Lock /></el-icon>
        </div>
        <div>
          <div class="page-header__title">月度关账管理</div>
          <div class="page-header__desc">冻结当月报销数据，确保财务月度结账数据的稳定性</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <!-- 快捷关账卡片 -->
    <div class="quick-card">
      <div class="quick-left">
        <div class="quick-icon">
          <el-icon><Calendar /></el-icon>
        </div>
        <div>
          <div class="quick-title">快速关账 / 解账</div>
          <div class="quick-desc">选择月份后操作，前端会自动检查待付款清单</div>
        </div>
      </div>
      <div class="quick-right">
        <el-date-picker
          v-model="quickMonthPicker"
          type="month"
          placeholder="选择月份"
          value-format="YYYY-MM"
          format="YYYY 年 MM 月"
          style="width: 180px;"
        />
        <el-button type="primary" @click="openCloseDialog" :disabled="!quickMonthPicker || loading">
          <el-icon><Lock /></el-icon><span>手动关账</span>
        </el-button>
        <el-button type="warning" @click="openReopenDialog" :disabled="!quickMonthPicker || loading">
          <el-icon><Unlock /></el-icon><span>解账</span>
        </el-button>
      </div>
    </div>

    <!-- 历史关账列表 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="起始月份">
          <el-date-picker v-model="searchForm.startMonth" type="month" placeholder="起始月份"
            value-format="YYYY-MM" format="YYYY-MM" style="width: 160px" />
        </el-form-item>
        <el-form-item label="结束月份">
          <el-date-picker v-model="searchForm.endMonth" type="month" placeholder="结束月份"
            value-format="YYYY-MM" format="YYYY-MM" style="width: 160px" />
        </el-form-item>
        <el-form-item label="关账状态">
          <el-select v-model="searchForm.status" placeholder="全部" clearable style="width: 140px;">
            <el-option label="未关账" :value="0" />
            <el-option label="已关账" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">月度关账记录
          <span class="list-meta">共 {{ filteredList.length }} 条</span>
        </div>
        <div class="table-toolbar__actions">
          <span class="table-tip">默认显示最近 12 个月；只有关账 / 解账过的月份会在此出现</span>
        </div>
      </div>

      <ResponsiveTable :data="filteredList" :loading="loading">
        <template #columns>
        <el-table-column prop="closeMonth" label="关账月份" min-width="120" align="center">
          <template #default="{ row }">
            <span class="month-cell">
              <el-icon><Calendar /></el-icon>
              {{ row.closeMonth }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="关账状态" width="110" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.isClosed ? 'status-approved' : 'status-pending'">
              <span class="status-dot" />
              {{ row.isClosed ? '已关账' : '未关账' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="closedByName" label="关账人" min-width="100">
          <template #default="{ row }">
            <span v-if="row.closedByName">{{ row.closedByName }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="closedAt" label="关账时间" min-width="160">
          <template #default="{ row }">
            <span v-if="row.closedAt">{{ formatMonth(row.closedAt) }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="closedRemark" label="关账说明" min-width="140">
          <template #default="{ row }">
            <span v-if="row.closedRemark">{{ row.closedRemark }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="reopenedByName" label="解账人" min-width="100">
          <template #default="{ row }">
            <span v-if="row.reopenedByName">{{ row.reopenedByName }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="reopenedAt" label="解账时间" min-width="160">
          <template #default="{ row }">
            <span v-if="row.reopenedAt">{{ formatMonth(row.reopenedAt) }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="reopenRemark" label="解账原因" min-width="140">
          <template #default="{ row }">
            <span v-if="row.reopenRemark" class="text-danger">{{ row.reopenRemark }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="pendingPaymentCount" label="待付款单" width="110" align="center">
          <template #default="{ row }">
            <span v-if="row.pendingPaymentCount > 0" class="status-tag status-processing">
              <span class="status-dot" />
              {{ row.pendingPaymentCount }}
            </span>
            <span v-else class="text-muted">0</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleCheckPending(row)">查待付款</el-button>
            <el-button type="success" link @click="openCloseForMonth(row)" v-if="!row.isClosed">关账</el-button>
            <el-button type="warning" link @click="openReopenForMonth(row)" v-if="row.isClosed">解账</el-button>
            <el-button type="info" link @click="handleViewDetail(row)">详情</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="month-cell">
            <el-icon><Calendar /></el-icon>
            {{ row.closeMonth }}
          </span>
          <span class="status-tag" :class="row.isClosed ? 'status-approved' : 'status-pending'">
            <span class="status-dot" />
            {{ row.isClosed ? '已关账' : '未关账' }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">关账人</span>
            <span class="responsive-card__value">{{ row.closedByName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">关账时间</span>
            <span class="responsive-card__value">{{ row.closedAt ? formatMonth(row.closedAt) : '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">关账说明</span>
            <span class="responsive-card__value">{{ row.closedRemark || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">解账人</span>
            <span class="responsive-card__value">{{ row.reopenedByName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">解账时间</span>
            <span class="responsive-card__value">{{ row.reopenedAt ? formatMonth(row.reopenedAt) : '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">解账原因</span>
            <span class="responsive-card__value" :class="{ 'text-danger': row.reopenRemark }">{{ row.reopenRemark || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">待付款单</span>
            <span class="responsive-card__value">
              <span v-if="row.pendingPaymentCount > 0" class="status-tag status-processing">
                <span class="status-dot" />
                {{ row.pendingPaymentCount }}
              </span>
              <span v-else class="text-muted">0</span>
            </span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleCheckPending(row)">查待付款</el-button>
          <el-button v-if="!row.isClosed" type="success" size="small" link @click="openCloseForMonth(row)">关账</el-button>
          <el-button v-if="row.isClosed" type="warning" size="small" link @click="openReopenForMonth(row)">解账</el-button>
          <el-button type="info" size="small" link @click="handleViewDetail(row)">详情</el-button>
        </template>
      </ResponsiveTable>
    </div>

    <!-- 待付款清单弹窗 -->
    <el-dialog v-model="pendingDialogVisible" :title="`待付款清单 - ${pendingMonth}`" width="780px">
      <div v-loading="pendingLoading">
        <div class="pending-summary" v-if="pendingData.totalCount !== undefined">
          <div class="summary-item">
            <span class="summary-label">待付款单据数</span>
            <span class="summary-value" :class="{ danger: pendingData.totalCount > 0 }">
              {{ pendingData.totalCount }}
            </span>
          </div>
          <div class="summary-item">
            <span class="summary-label">待付款总金额</span>
            <span class="summary-value" :class="{ danger: pendingData.totalAmount > 0 }">
              ¥{{ Number(pendingData.totalAmount || 0).toLocaleString() }}
            </span>
          </div>
        </div>
        <el-table :data="pendingData.bills || []" size="small" v-if="pendingData.bills && pendingData.bills.length">
          <el-table-column prop="billNo" label="报销单号" min-width="170" />
          <el-table-column prop="empName" label="报销人" min-width="100" />
          <el-table-column prop="deptName" label="部门" min-width="120" />
          <el-table-column prop="totalAmount" label="金额" width="120" align="right">
            <template #default="{ row }">
              <span class="money">¥{{ Number(row.totalAmount || 0).toLocaleString() }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="statusName" label="状态" width="110" align="center" />
          <el-table-column prop="createTime" label="提交时间" min-width="150" />
        </el-table>
        <el-empty v-else description="本月无待付款单据，可以关账 ✓" />
      </div>
      <template #footer>
        <el-button @click="pendingDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 关账确认弹窗 -->
    <el-dialog v-model="closeDialogVisible" title="手动关账" width="520px">
      <el-form label-width="90px">
        <el-form-item label="关账月份">
          <el-input :model-value="targetMonth" disabled />
        </el-form-item>
        <el-form-item label="前置检查">
          <div class="precheck">
            <el-icon v-if="precheckLoading" class="loading-icon" color="#909399"><Loading /></el-icon>
            <span v-else-if="hasPending" class="text-danger">
              <el-icon><CircleClose /></el-icon>
              有 {{ pendingData.totalCount }} 条待付款单据，必须先处理
            </span>
            <span v-else class="text-success">
              <el-icon><CircleCheck /></el-icon>
              无待付款单据，可以关账
            </span>
          </div>
        </el-form-item>
        <el-form-item label="关账说明">
          <el-input v-model="closeForm.remark" type="textarea" :rows="3"
            placeholder="例如：7 月报销已全部清算完毕" />
        </el-form-item>
      </el-form>
      <div class="warning-note">
        <el-icon><Warning /></el-icon>
        关账后本月将无法再提交、修改、撤回或审批任何报销单
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="closeDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="submitting" :disabled="hasPending" @click="handleCloseSubmit">
            确认关账
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 解账弹窗 -->
    <el-dialog v-model="reopenDialogVisible" title="解账" width="520px">
      <el-form label-width="90px">
        <el-form-item label="解账月份">
          <el-input :model-value="targetMonth" disabled />
        </el-form-item>
        <el-form-item label="解账原因" required>
          <el-input v-model="reopenForm.remark" type="textarea" :rows="3"
            placeholder="请说明本次解账的原因（必填）" />
        </el-form-item>
      </el-form>
      <div class="warning-note danger">
        <el-icon><WarningFilled /></el-icon>
        解账会重新打开本月所有报销的提交、修改、撤回和审批操作，超出宽限期将不可操作
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="reopenDialogVisible = false">取消</el-button>
          <el-button type="warning" :loading="submitting" :disabled="!reopenForm.remark.trim()" @click="handleReopenSubmit">
            确认解账
          </el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { Lock, Unlock, Calendar, InfoFilled, Loading, CircleCheck, CircleClose, Warning, WarningFilled, Search, Refresh, RefreshLeft } from '@element-plus/icons-vue'
import {
  getClosingList, getClosingStatus, getPendingPayment,
  closeMonth, reopenMonth
} from '@/api/finance'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const pendingLoading = ref(false)
const precheckLoading = ref(false)
const submitting = ref(false)
let isMounted = true

const quickMonthPicker = ref('')
const searchForm = reactive({ startMonth: '', endMonth: '', status: null })

const tableData = ref([])

const closeDialogVisible = ref(false)
const reopenDialogVisible = ref(false)
const pendingDialogVisible = ref(false)
const targetMonth = ref('')
const pendingMonth = ref('')
const pendingData = ref({})
const closeForm = reactive({ remark: '' })
const reopenForm = reactive({ remark: '' })

const hasPending = computed(() => (pendingData.value.totalCount || 0) > 0)

const filteredList = computed(() => {
  if (searchForm.status === null) return tableData.value
  const want = searchForm.status === 1
  return tableData.value.filter(r => Boolean(r.isClosed) === want)
})

const formatMonth = (str) => {
  if (!str) return '—'
  const m = String(str).match(/^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}:\d{2})/)
  if (m) return `${m[1]}-${m[2]}-${m[3]} ${m[4]}`
  return String(str)
}

const loadData = async () => {
  loading.value = true
  try {
    const params = { page: 1, size: 200 }
    if (searchForm.startMonth) params.startMonth = searchForm.startMonth
    if (searchForm.endMonth) params.endMonth = searchForm.endMonth
    const res = await getClosingList(params)
    if (isMounted) {
      tableData.value = Array.isArray(res?.data) ? res.data : []
    }
  } catch {
    if (isMounted) tableData.value = []
  } finally {
    if (isMounted) loading.value = false
  }
}

const handleSearch = () => { loadData() }
const handleReset = () => {
  Object.assign(searchForm, { startMonth: '', endMonth: '', status: null })
  loadData()
}

const openCloseDialog = async () => {
  if (!quickMonthPicker.value) { ElMessage.warning('请先选择月份'); return }
  targetMonth.value = quickMonthPicker.value
  closeForm.remark = ''
  closeDialogVisible.value = true
  await runPrecheck()
}

const openCloseForMonth = async (row) => {
  targetMonth.value = row.closeMonth
  quickMonthPicker.value = row.closeMonth
  closeForm.remark = ''
  closeDialogVisible.value = true
  await runPrecheck()
}

const openReopenDialog = () => {
  if (!quickMonthPicker.value) { ElMessage.warning('请先选择月份'); return }
  targetMonth.value = quickMonthPicker.value
  reopenForm.remark = ''
  reopenDialogVisible.value = true
}

const openReopenForMonth = (row) => {
  targetMonth.value = row.closeMonth
  quickMonthPicker.value = row.closeMonth
  reopenForm.remark = ''
  reopenDialogVisible.value = true
}

const handleCheckPending = async (row) => {
  pendingMonth.value = row.closeMonth
  pendingDialogVisible.value = true
  pendingLoading.value = true
  try {
    const res = await getPendingPayment(row.closeMonth)
    if (isMounted) pendingData.value = res?.data || { totalCount: 0, totalAmount: 0, bills: [] }
  } catch {
    if (isMounted) pendingData.value = { totalCount: 0, totalAmount: 0, bills: [] }
  } finally {
    if (isMounted) pendingLoading.value = false
  }
}

const handleViewDetail = async (row) => {
  pendingMonth.value = row.closeMonth
  pendingDialogVisible.value = true
  pendingLoading.value = true
  try {
    const res = await getClosingStatus(row.closeMonth)
    if (isMounted) {
      const d = res?.data || {}
      pendingData.value = {
        totalCount: d.pendingPaymentCount || 0,
        totalAmount: 0,
        bills: [],
        detail: d
      }
    }
  } catch {
    if (isMounted) pendingData.value = { totalCount: 0, bills: [] }
  } finally {
    if (isMounted) pendingLoading.value = false
  }
}

const runPrecheck = async () => {
  if (!targetMonth.value) return
  precheckLoading.value = true
  try {
    const res = await getPendingPayment(targetMonth.value)
    if (isMounted) pendingData.value = res?.data || { totalCount: 0, totalAmount: 0, bills: [] }
  } catch {
    if (isMounted) pendingData.value = { totalCount: 0, totalAmount: 0, bills: [] }
  } finally {
    if (isMounted) precheckLoading.value = false
  }
}

const handleCloseSubmit = async () => {
  submitting.value = true
  try {
    await closeMonth({ closeMonth: targetMonth.value, remark: closeForm.remark })
    ElMessage.success(`已成功关账 ${targetMonth.value}`)
    closeDialogVisible.value = false
    loadData()
  } catch (e) {} finally {
    submitting.value = false
  }
}

const handleReopenSubmit = async () => {
  if (!reopenForm.remark.trim()) { ElMessage.warning('请填写解账原因'); return }
  submitting.value = true
  try {
    await reopenMonth({ closeMonth: targetMonth.value, remark: reopenForm.remark })
    ElMessage.success(`已成功解账 ${targetMonth.value}`)
    reopenDialogVisible.value = false
    loadData()
  } catch (e) {} finally {
    submitting.value = false
  }
}

onMounted(() => { loadData() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.quick-card {
  background: #fff;
  padding: 20px 24px;
  border-radius: $radius-md;
  margin-bottom: 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: $shadow-card;
  flex-wrap: wrap;
  gap: 16px;
}

.quick-left {
  display: flex;
  align-items: center;
  gap: 16px;
  .quick-icon {
    width: 48px;
    height: 48px;
    border-radius: 12px;
    background: linear-gradient(135deg, $brand-primary 0%, $brand-primary-2 100%);
    color: #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 22px;
    box-shadow: 0 4px 12px rgba(91, 107, 245, 0.25);
  }
  .quick-title { font-size: 16px; font-weight: 600; color: $gray-900; }
  .quick-desc { font-size: 13px; color: $gray-500; margin-top: 4px; }
}

.quick-right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;

  .el-date-editor { width: 180px; }
}

.list-meta {
  font-size: 12px;
  font-weight: 400;
  color: $gray-500;
  margin-left: 4px;
}

.table-tip { font-size: 12px; color: $gray-500; }

.month-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: $gray-700;
  background: $gray-50;
  padding: 2px 8px;
  border-radius: 4px;
  font-weight: 500;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  .el-icon { font-size: 12px; color: $gray-400; }
}
.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }
.text-muted { color: $gray-400; }
.text-success { color: $brand-success; }
.text-danger { color: $brand-danger; }

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  margin-right: 6px;
  flex-shrink: 0;
}

.precheck {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  padding-top: 4px;
  .el-icon { font-size: 16px; }
  .loading-icon { animation: spin 1s linear infinite; }
}

.warning-note {
  background: rgba(245, 158, 11, 0.08);
  border: 1px solid rgba(245, 158, 11, 0.2);
  border-radius: 6px;
  padding: 10px 14px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: $brand-warning;
  margin-top: 6px;
  .el-icon { font-size: 16px; }

  &.danger {
    background: rgba(239, 68, 68, 0.06);
    border-color: rgba(239, 68, 68, 0.2);
    color: $brand-danger;
  }
}

.pending-summary {
  display: flex;
  gap: 32px;
  padding: 16px 20px;
  background: $gray-50;
  border-radius: $radius-md;
  margin-bottom: 16px;

  .summary-item {
    display: flex;
    flex-direction: column;
    gap: 4px;
    .summary-label { font-size: 12px; color: $gray-500; }
    .summary-value { font-size: 20px; font-weight: 700; color: $gray-900; font-variant-numeric: tabular-nums; &.danger { color: $brand-danger; } }
  }
}

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }

@keyframes spin { from { transform: rotate(0deg); } to { transform: rotate(360deg); } }

// 响应式
.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}

.quick-card {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 14px; padding: 14px 14px;
    .quick-right { width: 100%; }
    .quick-right .el-date-editor { flex: 1; min-width: 0; }
    .quick-right .el-button { flex: 1; }
  }
  @media (max-width: 479px) {
    .quick-right .el-button { padding: 9px 10px; font-size: 12.5px; }
  }
}

.table-toolbar {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 6px;
  }
}

.pending-summary {
  @media (max-width: 479px) { gap: 16px; padding: 12px 14px; }
}
.summary-bar {
  @media (max-width: 767px) {
    gap: 12px; padding: 12px 14px;
    .summary-divider { display: none; }
    .summary-item { flex: 1 1 calc(50% - 12px); min-width: 110px; }
    .summary-icon { width: 32px; height: 32px; font-size: 16px; }
    .summary-value { font-size: 16px; }
  }
}
:deep(.el-descriptions) {
  @media (max-width: 991px) { .el-descriptions__label, .el-descriptions__content { padding: 10px 12px; } }
  @media (max-width: 767px) {
    .el-descriptions__label { width: 35% !important; min-width: 100px; }
  }
}
</style>
