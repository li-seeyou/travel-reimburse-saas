<template>
  <div class="page-container">
    <!-- 页面头部：标题 + 描述 + 主操作 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Money /></el-icon>
        </div>
        <div>
          <div class="page-header__title">财务付款台账</div>
          <div class="page-header__desc">管理向员工付款的流水，跟踪银企直连处理状态</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" :disabled="selectedRows.length === 0" @click="handleBatchPay">
          <el-icon><Money /></el-icon><span>批量提交银行（{{ selectedRows.length }}）</span>
        </el-button>
      </div>
    </div>

    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="付款流水号"><el-input v-model="searchForm.paymentNo" placeholder="请输入流水号" clearable style="width: 200px" /></el-form-item>
        <el-form-item label="单据编号"><el-input v-model="searchForm.billNo" placeholder="请输入单据编号" clearable style="width: 200px" /></el-form-item>
        <el-form-item label="付款状态">
          <el-select v-model="searchForm.payStatus" placeholder="请选择状态" clearable style="width: 160px;">
            <el-option label="待提交" :value="0" />
            <el-option label="银行处理中" :value="3" />
            <el-option label="付款成功" :value="1" />
            <el-option label="付款失败" :value="2" />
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
        <div class="table-toolbar__title">
          财务付款台账
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
        <div class="table-toolbar__actions">
          <el-button v-if="selectedRows.length > 0" type="danger" plain @click="handleCancelSelected">
            <el-icon><Delete /></el-icon><span>批量撤销</span>
          </el-button>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading" @selection-change="handleSelectionChange">
        <template #columns>
        <el-table-column type="selection" width="50" :selectable="row => row.payStatus === 0" />
        <el-table-column prop="paymentNo" label="付款流水号" min-width="200">
          <template #default="{ row }">
            <span class="link-text">{{ row.paymentNo }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="billNo" label="报销单编号" min-width="180" />
        <el-table-column prop="payeeName" label="收款人" min-width="100" />
        <el-table-column prop="payAmount" label="付款金额" min-width="120" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.payAmount?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="bankSerialNo" label="银行流水号" min-width="200">
          <template #default="{ row }">
            <span v-if="row.bankSerialNo" class="bank-serial">{{ row.bankSerialNo }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="payStatus" label="付款状态" width="120" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="payStatusClass(row.payStatus)">
              <span class="status-dot" />
              {{ getPayStatusLabel(row.payStatus) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="payTime" label="付款时间" min-width="180">
          <template #default="{ row }">
            {{ row.payTime ? formatDateTime(row.payTime, 'YYYY-MM-DD HH:mm') : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">查看</el-button>
            <el-button type="success" link @click="handleSubmit(row)" v-if="row.payStatus === 0">提交银行</el-button>
            <el-button type="warning" link @click="handleRetry(row)" v-if="row.payStatus === 2">重试</el-button>
            <el-button type="danger" link @click="handleCancel(row)" v-if="row.payStatus === 0">撤销</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.paymentNo }}</span>
          <span class="status-tag" :class="payStatusClass(row.payStatus)">
            <span class="status-dot" />
            {{ getPayStatusLabel(row.payStatus) }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">付款金额</span>
            <span class="responsive-card__value money">¥{{ row.payAmount?.toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">收款人</span>
            <span class="responsive-card__value">{{ row.payeeName }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">报销单号</span>
            <span class="responsive-card__value">{{ row.billNo }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">银行流水号</span>
            <span class="responsive-card__value">{{ row.bankSerialNo || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">付款时间</span>
            <span class="responsive-card__value">{{ row.payTime ? formatDateTime(row.payTime, 'YYYY-MM-DD HH:mm') : '—' }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleView(row)">查看</el-button>
          <el-button v-if="row.payStatus === 0" type="success" size="small" link @click="handleSubmit(row)">提交银行</el-button>
          <el-button v-if="row.payStatus === 2" type="warning" size="small" link @click="handleRetry(row)">重试</el-button>
          <el-button v-if="row.payStatus === 0" type="danger" size="small" link @click="handleCancel(row)">撤销</el-button>
        </template>
      </ResponsiveTable>

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </div>

    <!-- 提交银行弹窗 -->
    <el-dialog v-model="payDialogVisible" title="提交银行" width="560px">
      <div class="dialog-form-wrapper">
        <div v-if="submitStep === 'form'" class="submit-form">
          <div class="submit-tip">
            <el-icon color="#409eff"><InfoFilled /></el-icon>
            提交后将由银行异步处理，请确认以下信息无误
          </div>
          <el-form label-width="100px">
            <el-form-item label="单据编号"><el-input :model-value="currentRow?.billNo" disabled /></el-form-item>
            <el-form-item label="收款人"><el-input :model-value="currentRow?.payeeName" disabled /></el-form-item>
            <el-form-item label="付款金额">
              <span class="money" style="font-size: 22px; font-weight: 700;">¥{{ currentRow?.payAmount?.toLocaleString() }}</span>
            </el-form-item>
            <el-form-item label="付款银行卡" required>
              <el-select v-model="payForm.cardId" placeholder="请选择付款银行卡" filterable style="width: 100%;">
                <el-option
                  v-for="card in bankCardOptions"
                  :key="card.id"
                  :label="`${card.cardName}（${card.cardNoMasked}）余额 ¥${Number(card.balance || 0).toLocaleString()}`"
                  :value="card.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="备注"><el-input v-model="payForm.remark" type="textarea" :rows="3" placeholder="选填" /></el-form-item>
          </el-form>
        </div>

        <!-- 提交中状态 -->
        <div v-else-if="submitStep === 'loading'" class="submit-loading">
          <el-icon class="loading-icon" :size="48" color="#409eff"><Loading /></el-icon>
          <div class="loading-title">正在提交到银行...</div>
          <div class="loading-desc">银行系统处理中，请稍候（通常 2-3 秒）</div>
          <div class="bank-serial-display">
            <div class="label">银行受理流水号</div>
            <div class="serial">{{ submittedBankSerial || '生成中...' }}</div>
          </div>
        </div>

        <!-- 提交成功 -->
        <div v-else-if="submitStep === 'success'" class="submit-result success">
          <el-icon :size="56" color="#67c23a"><CircleCheck /></el-icon>
          <div class="result-title">已提交银行处理</div>
          <div class="result-desc">银行正在处理中，预计 2-3 秒完成，请注意状态变化</div>
          <div class="bank-serial-display">
            <div class="label">银行流水号</div>
            <div class="serial">{{ submittedBankSerial || '—' }}</div>
          </div>
          <div class="result-tip">页面将自动刷新状态，或您可以关闭此窗口稍后查看</div>
        </div>

        <!-- 提交失败 -->
        <div v-else-if="submitStep === 'error'" class="submit-result error">
          <el-icon :size="56" color="#f56c6c"><CircleClose /></el-icon>
          <div class="result-title">提交失败</div>
          <div class="result-desc">{{ submitError }}</div>
        </div>
      </div>
      <template #footer>
        <div v-if="submitStep === 'form'">
          <el-button @click="payDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="submitLoading" @click="handlePaySubmit">确认提交银行</el-button>
        </div>
        <div v-else>
          <el-button type="primary" @click="closeSubmitDialog">确定</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 查看详情弹窗 -->
    <el-dialog v-model="viewDialogVisible" title="付款详情" width="620px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="付款流水号">{{ viewData.paymentNo }}</el-descriptions-item>
        <el-descriptions-item label="银行流水号">{{ viewData.bankSerialNo || '—' }}</el-descriptions-item>
        <el-descriptions-item label="报销单编号">{{ viewData.billNo }}</el-descriptions-item>
        <el-descriptions-item label="收款人">{{ viewData.payeeName }}</el-descriptions-item>
        <el-descriptions-item label="付款金额"><span class="money">¥{{ viewData.payAmount }}</span></el-descriptions-item>
        <el-descriptions-item label="付款状态">
          <span class="status-tag" :class="payStatusClass(viewData.payStatus)">
            <span class="status-dot" />
            {{ getPayStatusLabel(viewData.payStatus) }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="失败原因" v-if="viewData.payStatus === 2" :span="2">
          <span class="text-danger">{{ viewData.failReason }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="付款时间">{{ viewData.payTime ? formatDateTime(viewData.payTime, 'YYYY-MM-DD HH:mm') : '—' }}</el-descriptions-item>
        <el-descriptions-item label="回调时间">{{ viewData.callbackTime ? formatDateTime(viewData.callbackTime, 'YYYY-MM-DD HH:mm') : '—' }}</el-descriptions-item>
        <el-descriptions-item label="操作财务">{{ viewData.financeEmpName }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatDateTime(viewData.createTime, 'YYYY-MM-DD HH:mm') }}</el-descriptions-item>
      </el-descriptions>
      <template #footer><el-button @click="viewDialogVisible = false">关闭</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Money, Search, Refresh, RefreshLeft, Delete, InfoFilled } from '@element-plus/icons-vue'
import { getPaymentList, submitToBank, retryPayment, cancelPayment, listEnabledBankCards } from '@/api/finance'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const submitLoading = ref(false)
const payDialogVisible = ref(false)
const viewDialogVisible = ref(false)
const tableData = ref([])
const selectedRows = ref([])
const currentRow = ref({})
const viewData = ref({})
const bankCardOptions = ref([])
const payFormRef = ref(null)
let isMounted = true

const searchForm = reactive({ paymentNo: '', billNo: '', payStatus: null })
const pagination = reactive({ page: 1, size: 10, total: 0 })
const payForm = reactive({ cardId: null, remark: '' })

// 提交弹窗步骤：form → loading → success / error
const submitStep = ref('form')
const submittedBankSerial = ref('')
const submitError = ref('')
// 是否走"重试"接口（true=retryPayment / false=submitToBank）
const retryMode = ref(false)
let submitTimer = null

const statusMap = {
  0: { label: '待提交', type: 'info' },
  3: { label: '银行处理中', type: 'warning' },
  1: { label: '付款成功', type: 'success' },
  2: { label: '付款失败', type: 'danger' }
}
const getPayStatusLabel = (status) => statusMap[status]?.label || '未知'
const getPayStatusType = (status) => statusMap[status]?.type || 'info'

// 付款状态 → 新的克制冷调 tag 配色
const payStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'         // 待提交
  if (s === 3) return 'status-processing'      // 银行处理中
  if (s === 1) return 'status-paid'            // 付款成功
  if (s === 2) return 'status-rejected'        // 付款失败
  return 'status-pending'
}

const loadBankCards = async () => {
  try {
    const res = await listEnabledBankCards()
    if (isMounted) bankCardOptions.value = Array.isArray(res.data) ? res.data : (Array.isArray(res) ? res : [])
  } catch { if (isMounted) bankCardOptions.value = [] }
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getPaymentList({ ...searchForm, page: pagination.page, size: pagination.size })
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 10
    }
  } catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { Object.assign(searchForm, { paymentNo: '', billNo: '', payStatus: null }); loadData() }
const handleSelectionChange = (rows) => { selectedRows.value = rows }
const handleView = (row) => { viewData.value = row; viewDialogVisible.value = true }
const handleSubmit = (row) => {
  currentRow.value = row; payForm.cardId = null; payForm.remark = ''
  submitStep.value = 'form'; submittedBankSerial.value = ''; submitError.value = ''
  payDialogVisible.value = true
}

const handlePaySubmit = async () => {
  if (!payForm.cardId) { ElMessage.warning('请选择付款银行卡'); return }
  submitLoading.value = true
  submitStep.value = 'loading'
  try {
    // 根据 retryMode 决定走"提交银行"还是"重试"
    const res = retryMode.value
      ? await retryPayment(currentRow.value.id, payForm.cardId)
      : await submitToBank(currentRow.value.id, payForm.cardId)
    // 注意：submitToBank/retryPayment 经 request.js 解包后拿到的仍是完整 Result 包装
    // { code, message, data: 'BN...' }，需取 .data 才是真正的银行流水号
    submittedBankSerial.value = res?.data ?? res ?? ''
    submitStep.value = 'success'
    loadData()
    // 10秒后自动关闭弹窗
    submitTimer = setTimeout(() => { if (isMounted) { payDialogVisible.value = false; submitStep.value = 'form'; retryMode.value = false } }, 10000)
  } catch (e) {
    submitStep.value = 'error'
    submitError.value = e?.message || e?.msg || (retryMode.value ? '重试失败，请稍后再试' : '提交失败，请重试')
  } finally {
    submitLoading.value = false
  }
}

const closeSubmitDialog = () => {
  payDialogVisible.value = false
  submitStep.value = 'form'
  retryMode.value = false
  if (submitTimer) clearTimeout(submitTimer)
}

const handleRetry = async (row) => {
  await ElMessageBox.confirm(
    '该付款之前已失败，重新提交银行需要选择一张企业付款卡。继续吗？',
    '重试付款',
    { type: 'warning' }
  )
  // 重试也复用支付表单弹窗（form → loading → success/error）
  currentRow.value = row
  payForm.cardId = null
  payForm.remark = ''
  submitStep.value = 'form'
  submittedBankSerial.value = ''
  submitError.value = ''
  retryMode.value = true  // 标记走重试接口
  payDialogVisible.value = true
}

const handleCancel = async (row) => {
  await ElMessageBox.confirm('确定要撤销该付款吗？', '撤销', { type: 'warning' })
  try {
    await cancelPayment(row.id)
    ElMessage.success('已撤销')
    loadData()
  } catch {}
}

// 批量提交（仅提交待提交的记录）
const handleBatchPay = async () => {
  const pending = selectedRows.value.filter(r => r.payStatus === 0)
  if (pending.length === 0) { ElMessage.warning('请选择状态为「待提交」的记录'); return }
  await ElMessageBox.confirm(`确定要提交选中的 ${pending.length} 条记录到银行吗？`, '批量提交', { type: 'warning' })
  let success = 0, fail = 0
  for (const row of pending) {
    try {
      // 批量提交默认用第一张卡
      const cardId = bankCardOptions.value[0]?.id
      if (!cardId) { fail++; continue }
      await submitToBank(row.id, cardId)
      success++
    } catch { fail++ }
  }
  selectedRows.value = []
  ElMessage.info(`提交完成：成功 ${success} 条${fail > 0 ? '，失败 ' + fail + ' 条' : ''}`)
  loadData()
}

// 批量撤销
const handleCancelSelected = async () => {
  const pending = selectedRows.value.filter(r => r.payStatus === 0)
  if (pending.length === 0) { ElMessage.warning('请选择状态为「待提交」的记录'); return }
  await ElMessageBox.confirm(`确定要撤销选中的 ${pending.length} 条记录吗？`, '批量撤销', { type: 'warning' })
  let success = 0, fail = 0
  for (const row of pending) {
    try { await cancelPayment(row.id); success++ } catch { fail++ }
  }
  selectedRows.value = []
  ElMessage.info(`撤销完成：成功 ${success} 条${fail > 0 ? '，失败 ' + fail + ' 条' : ''}`)
  loadData()
}

onMounted(() => { loadData(); loadBankCards() })
onBeforeUnmount(() => { isMounted = false; if (submitTimer) clearTimeout(submitTimer) })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }


// 列表 meta（共 N 条）
.list-meta {
  font-size: 12px;
  font-weight: 400;
  color: $gray-500;
  margin-left: 4px;
}

// 单据编号（深色加粗，可点击）
.link-text {
  color: $gray-900;
  font-weight: 500;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
  cursor: pointer;
  transition: color 0.18s;
  &:hover { color: $brand-primary; }
}

// 状态点
.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  margin-right: 6px;
  flex-shrink: 0;
}

.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }
.bank-serial { font-family: 'SF Mono', Menlo, Consolas, monospace; color: $brand-primary; font-size: 12px; }
.text-danger { color: $brand-danger; }
.text-muted { color: $gray-400; }

// 弹窗内表单样式
.dialog-form-wrapper {
  :deep(.el-form-item) {
    margin-bottom: 18px;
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

.submit-form { .submit-tip { background: rgba(91, 107, 245, 0.06); border: 1px solid rgba(91, 107, 245, 0.2); border-radius: 6px; padding: 10px 14px; font-size: 13px; color: $brand-primary; display: flex; align-items: center; gap: 8px; margin-bottom: 18px; } }
.submit-loading { text-align: center; padding: 20px 0; .loading-icon { animation: spin 1s linear infinite; color: $brand-primary; } .loading-title { font-size: 18px; font-weight: 600; margin: 16px 0 8px; } .loading-desc { color: $gray-500; font-size: 13px; margin-bottom: 20px; } }
.submit-result { text-align: center; padding: 10px 0; .result-title { font-size: 20px; font-weight: 700; margin: 14px 0 8px; } .result-desc { color: $gray-700; font-size: 14px; margin-bottom: 16px; } .result-tip { color: $gray-500; font-size: 12px; } }
.submit-result.success .result-title { color: $brand-success; }
.submit-result.error .result-title { color: $brand-danger; }

.bank-serial-display { background: $gray-50; border-radius: 8px; padding: 14px; display: inline-block; min-width: 260px; margin: 10px auto 0; text-align: center;
  .label { font-size: 12px; color: $gray-500; margin-bottom: 4px; }
  .serial { font-family: 'SF Mono', Menlo, Consolas, monospace; font-size: 16px; color: $brand-primary; font-weight: 600; letter-spacing: 1px; }
}

@keyframes spin { from { transform: rotate(0deg); } to { transform: rotate(360deg); } }

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}
</style>
