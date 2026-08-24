<template>
  <div class="page-container">
    <!-- 页面头部：标题 + 描述 + 主操作 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Document /></el-icon>
        </div>
        <div>
          <div class="page-header__title">报销申请</div>
          <div class="page-header__desc">管理我的差旅报销单据，跟踪审批进度与付款状态</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="handleRefresh">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd">
          <el-icon><Plus /></el-icon><span>新建报销单</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="单据编号">
          <el-input v-model="searchForm.billNo" placeholder="请输入单据编号" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item label="报销状态">
          <el-select v-model="searchForm.status" placeholder="请选择状态" clearable style="width: 160px">
            <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="报销月份">
          <el-date-picker v-model="searchForm.closeMonth" type="month" placeholder="选择月份" value-format="YYYY-MM" style="width: 160px" />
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
          报销单列表
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
        <div class="table-toolbar__actions">
          <el-button v-if="selectedRows.length > 0" type="danger" plain @click="handleBatchDelete">
            <el-icon><Delete /></el-icon><span>批量删除（{{ selectedRows.length }}）</span>
          </el-button>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading" @selection-change="handleSelectionChange">
        <template #columns>
        <el-table-column type="selection" width="50" />
        <el-table-column prop="billNo" label="单据编号" min-width="180">
          <template #default="{ row }">
            <span class="link-text">{{ row.billNo }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="报销金额" min-width="120" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="120" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="billStatusClass(row.status)">
              <span class="status-dot" />
              {{ getStatusLabel('bill', row.status) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="closeMonth" label="报销月份" min-width="140" align="center">
          <template #default="{ row }">
            <span class="month-cell">
              <el-icon><Calendar /></el-icon>
              {{ row.closeMonth }}
            </span>
            <span v-if="isMonthClosed(row.closeMonth)" class="status-tag status-rejected" style="margin-left:6px" title="该月已关账，禁止操作">已关账</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
        <el-table-column prop="createTime" label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">详情</el-button>
            <el-button type="primary" link @click="handleEdit(row)" v-if="row.status === 0 || row.status === 4"
              :disabled="isMonthClosed(row.closeMonth)">编辑</el-button>
            <el-button type="success" link @click="handleSubmit(row)" v-if="row.status === 0"
              :disabled="isMonthClosed(row.closeMonth)">提交</el-button>
            <el-button type="warning" link @click="handleWithdraw(row)" v-if="[1, 3].includes(row.status)"
              :disabled="isMonthClosed(row.closeMonth)">撤回</el-button>
            <el-button type="danger" link @click="handleCancel(row)" v-if="row.status === 0"
              :disabled="isMonthClosed(row.closeMonth)">作废</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.billNo }}</span>
          <span class="status-tag" :class="billStatusClass(row.status)">
            <span class="status-dot" />
            {{ getStatusLabel('bill', row.status) }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">报销金额</span>
            <span class="responsive-card__value money">¥{{ row.totalAmount?.toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">报销月份</span>
            <span class="responsive-card__value">{{ row.closeMonth }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">备注</span>
            <span class="responsive-card__value">{{ row.remark || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">创建时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleView(row)">详情</el-button>
          <el-button v-if="(row.status === 0 || row.status === 4) && !isMonthClosed(row.closeMonth)" type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
          <el-button v-if="row.status === 0 && !isMonthClosed(row.closeMonth)" type="success" size="small" link @click="handleSubmit(row)">提交</el-button>
          <el-button v-if="[1,3].includes(row.status) && !isMonthClosed(row.closeMonth)" type="warning" size="small" link @click="handleWithdraw(row)">撤回</el-button>
          <el-button v-if="row.status === 0 && !isMonthClosed(row.closeMonth)" type="danger" size="small" link @click="handleCancel(row)">作废</el-button>
        </template>
      </ResponsiveTable>

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="880px" class="form-dialog">
      <div class="dialog-form-wrapper">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" label-position="right">
          <div class="form-section">
            <div class="form-section__label">单据信息</div>
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="关联出差单" prop="travelId">
                  <el-select v-model="form.travelId" placeholder="请选择出差单" clearable style="width: 100%">
                    <el-option v-for="travel in travelList" :key="travel.id" :label="`${travel.travelAddr || ''}（${travel.travelStart || ''} ~ ${travel.travelEnd || ''}）`" :value="travel.id" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="报销月份" prop="closeMonth">
                  <el-date-picker
                    v-model="form.closeMonth"
                    type="month"
                    placeholder="选择月份（当月或前6个月内）"
                    value-format="YYYY-MM"
                    style="width: 100%"
                    :disabled-date="disabledCloseMonth" />
                </el-form-item>
                <div v-if="closingKeyForForm" class="closing-warning">
                  <el-icon><Warning /></el-icon>该月份已关账，提交、修改、撤回都将被后端拒绝
                </div>
              </el-col>
            </el-row>
          </div>

          <!-- 费用明细：作为独立区块，标签在上、表格在下 -->
          <div class="form-section">
            <div class="form-section__label form-section__label--with-action">
              <span>费用明细</span>
              <span class="form-section__meta">共 {{ form.items.length }} 笔</span>
            </div>
            <template v-if="form.items.length">
              <el-table :data="form.items" border size="default">
                <el-table-column label="费用类型" width="200">
                  <template #default="{ $index }">
                    <el-select v-model="form.items[$index].costType" placeholder="请选择" style="width: 100%">
                      <el-option label="交通费" :value="1" /><el-option label="住宿费" :value="2" /><el-option label="餐饮费" :value="3" />
                      <el-option label="出差补贴" :value="4" /><el-option label="业务招待费" :value="5" />
                    </el-select>
                  </template>
                </el-table-column>
                <el-table-column label="金额" width="180">
                  <template #default="{ $index }">
                    <el-input-number v-model="form.items[$index].amount" :min="0" :precision="2" size="default" style="width: 100%" />
                  </template>
                </el-table-column>
                <el-table-column label="发票" min-width="240" align="center">
                  <template #default="{ $index }">
                    <template v-if="form.items[$index].invoiceId">
                      <el-button type="primary" link size="small" @click="handlePreviewInvoice($index)">查看</el-button>
                    </template>
                    <el-upload
                      v-else
                      :show-file-list="false"
                      :before-upload="(file) => handleInvoiceUpload(file, $index)"
                      accept=".jpg,.jpeg,.png,.pdf"
                    >
                      <el-button type="primary" link size="small">上传发票</el-button>
                    </el-upload>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="100" align="center">
                  <template #default="{ $index }"><el-button type="danger" link size="small" @click="handleRemoveItem($index)">删除</el-button></template>
                </el-table-column>
              </el-table>
            </template>
            <div v-else class="empty-items">
              <el-icon><DocumentAdd /></el-icon>
              <p>暂无费用明细，请点击下方添加</p>
            </div>
            <el-button type="primary" link @click="handleAddItem" class="add-item-btn">
              <el-icon><Plus /></el-icon> 添加费用
            </el-button>
          </div>

          <div class="form-section">
            <div class="form-section__label">汇总</div>
            <el-form-item label="总金额" class="form-item-compact">
              <span class="money" style="font-size: 24px;">¥{{ totalAmount }}</span>
            </el-form-item>
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="报销备注说明（可选）" maxlength="200" show-word-limit />
            </el-form-item>
          </div>
        </el-form>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button @click="handleSaveDraft" :disabled="closingKeyForForm">保存草稿</el-button>
          <el-button type="primary" @click="handleSubmitForm" :loading="submitLoading" :disabled="closingKeyForForm">提交报销</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="viewDialogVisible" title="报销单详情" width="800px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="单据编号">{{ viewData.billNo }}</el-descriptions-item>
        <el-descriptions-item label="报销金额"><span class="money">¥{{ viewData.totalAmount }}</span></el-descriptions-item>
        <el-descriptions-item label="报销月份">{{ viewData.closeMonth }}</el-descriptions-item>
        <el-descriptions-item label="单据状态"><el-tag :type="getStatusColor('bill', viewData.status)">{{ getStatusLabel('bill', viewData.status) }}</el-tag></el-descriptions-item>
        <el-descriptions-item label="创建时间" :span="2">{{ formatDateTime(viewData.createTime, 'YYYY年MM月DD日 HH:mm') }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ viewData.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="viewItems.length" style="margin-top:16px">
        <h4 style="margin-bottom:8px">费用明细</h4>
        <el-table :data="viewItems" border size="small">
          <el-table-column prop="costTypeName" label="费用类型" width="120" />
          <el-table-column prop="amount" label="金额" width="120" align="right">
            <template #default="{ row }"><span class="money">¥{{ row.amount }}</span></template>
          </el-table-column>
          <el-table-column label="发票" min-width="200">
            <template #default="{ row }">
              <img v-if="row.invoiceFileUrl" :src="'/api/expense-core-service/invoice/preview/' + row.invoiceFileUrl" style="max-width:180px;max-height:120px;cursor:pointer;border-radius:4px" @click="invoicePreviewUrl = '/api/expense-core-service/invoice/preview/' + row.invoiceFileUrl; invoicePreviewVisible = true" />
              <span v-else style="color:#999">无</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer><el-button @click="viewDialogVisible = false">关闭</el-button></template>
    </el-dialog>

    <el-dialog v-model="invoicePreviewVisible" title="发票预览" width="600px">
      <div style="text-align:center">
        <img :src="invoicePreviewUrl" style="max-width:100%; max-height:500px" />
      </div>
      <template #footer><el-button @click="invoicePreviewVisible = false">关闭</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, Calendar, Search, Refresh, RefreshLeft, Delete, Plus, Warning, DocumentAdd } from '@element-plus/icons-vue'
import { getExpenseBillList, getExpenseBillById, addExpenseBill, updateExpenseBill, submitExpenseBill, addAndSubmitExpenseBill, withdrawExpenseBill, cancelExpenseBill, getTravelList, uploadInvoice } from '@/api/expense'
import { getStatusLabel, getStatusColor, formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'
import { useMonthClosingStore } from '@/store/monthClosing'
import { useUserStore } from '@/store/user'

const loading = ref(false), submitLoading = ref(false), dialogVisible = ref(false), viewDialogVisible = ref(false)
const dialogTitle = ref('新建报销单'), tableData = ref([]), travelList = ref([]), formRef = ref(null), viewData = ref({})
let isMounted = true

// ⚠️ form 必须在所有 computed/watch 之前声明，否则 closingKeyForForm/watch 会触发 TDZ (Cannot access 'form' before initialization)
const form = reactive({ id: null, travelId: null, closeMonth: '', remark: '', items: [{ costType: null, amount: 0 }] })

const userStore = useUserStore()
const closingStore = useMonthClosingStore()
// 把整个 cache 包装成 computed，让模板中 isMonthClosed(...) 调用建立依赖
const closingCache = computed(() => closingStore.cache)
const currentTenantId = computed(() => userStore.tenantId ?? 1)
const isMonthClosed = (m) => {
  if (!m) return false
  void closingCache.value
  void currentTenantId.value
  return Boolean(closingCache.value[`${currentTenantId.value}:${m}`])
}
const closingKeyForForm = computed(() => {
  void closingCache.value
  void currentTenantId.value
  return Boolean(closingCache.value[`${currentTenantId.value}:${form.closeMonth}`])
})
async function refreshClosingForMonths(rows) {
  const months = [...new Set(rows.map(r => r.closeMonth).filter(Boolean))]
  await Promise.all(months.map(m => closingStore.check(m, userStore.tenantId ?? 1)))
}
watch(tableData, (rows) => { if (rows && rows.length) refreshClosingForMonths(rows) })
watch(() => form.closeMonth, (m) => { if (m) closingStore.check(m, userStore.tenantId ?? 1) })

const searchForm = reactive({ billNo: '', status: null, closeMonth: '' })
const pagination = reactive({ page: 1, size: 10, total: 0 })
// 报销月份限制：当月 + 前 6 个月（不允许选未来月，也不允许选超过 6 个月的历史月份）
const disabledCloseMonth = (time) => {
  const now = new Date()
  const minMonth = new Date(now.getFullYear(), now.getMonth() - 5, 1)
  const maxMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0) // 当月最后一天
  return time.getTime() < minMonth.getTime() || time.getTime() > maxMonth.getTime()
}
// ⚠️ form 已在上面声明（避开 closingKeyForForm/watch 的 TDZ）
const rules = { travelId: [{ required: true, message: '请选择出差单', trigger: 'change' }], closeMonth: [{ required: true, message: '请选择报销月份', trigger: 'change' }] }
const totalAmount = computed(() => form.items.reduce((sum, item) => sum + (item.amount || 0), 0).toFixed(2))

const loadData = async () => {
  loading.value = true
  try { 
    const res = await getExpenseBillList({ ...searchForm, page: pagination.page, size: pagination.size })
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 10
    }
  }
  catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const loadTravels = async () => {
  try {
    const res = await getTravelList({ status: 2 })
    if (isMounted) {
      const records = Array.isArray(res.data) ? res.data : (res.data?.data || [])
      travelList.value = records
    }
  } catch { if (isMounted) travelList.value = [] }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { Object.assign(searchForm, { billNo: '', status: null, closeMonth: '' }); loadData() }
const handleRefresh = () => { loadData() }
const selectedRows = ref([])
const handleSelectionChange = (rows) => { selectedRows.value = rows }
const handleBatchDelete = async () => {
  if (selectedRows.value.length === 0) return
  try {
    await ElMessageBox.confirm(`确定要删除选中的 ${selectedRows.value.length} 条报销单吗？`, '批量删除', { type: 'warning' })
    ElMessage.success('已提交删除请求（接口未实现）')
  } catch {}
}
// 报销单状态枚举（与后端 BillStatusEnum 保持一致）
// 0=待提交  1=一级审批中  2=二级审批中  3=待付款  4=已驳回  5=已作废  6=已付款
// 筛选时一级/二级审批合并为"审批中"：传 status=1，后端查询 status IN (1,2)
const statusOptions = [
  { value: 0, label: '待提交' },
  { value: 1, label: '审批中' },
  { value: 3, label: '待付款' },
  { value: 4, label: '已驳回' },
  { value: 5, label: '已作废' },
  { value: 6, label: '已付款' }
]
// 报销单状态 → 新的克制冷调 tag 配色
const billStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'         // 待提交
  if (s === 1 || s === 2) return 'status-processing' // 审批中
  if (s === 3) return 'status-pending-paid'   // 待付款
  if (s === 4) return 'status-rejected'       // 已驳回
  if (s === 5) return 'status-cancelled'      // 已作废
  if (s === 6) return 'status-paid'           // 已付款
  return 'status-pending'
}
const handleAdd = () => {
  dialogTitle.value = '新建报销单'
  // 报销月份默认取当月（YYYY-MM）
  const now = new Date()
  const defaultMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
  Object.assign(form, { id: null, travelId: null, closeMonth: defaultMonth, remark: '', items: [{ costType: null, amount: 0 }] })
  loadTravels(); dialogVisible.value = true
}
const handleEdit = (row) => { dialogTitle.value = '编辑报销单'; Object.assign(form, row); loadTravels(); dialogVisible.value = true }
const viewItems = ref([])
const handleView = async (row) => {
  if (!row || !row.id) {
    ElMessage.warning('单据信息不完整，无法查看详情')
    return
  }
  try {
    const res = await getExpenseBillById(row.id)
    const detail = res?.data || {}
    viewData.value = { ...row, ...detail }
    viewItems.value = detail.items || []
    viewDialogVisible.value = true
  } catch (e) {
    ElMessage.error('加载报销单详情失败：' + (e?.message || '请稍后重试'))
  }
}
const invoicePreviewUrl = ref('')
const invoicePreviewVisible = ref(false)
const handleInvoiceUpload = async (file, index) => {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('invoiceCode', 'AUTO')
  formData.append('invoiceNo', 'AUTO-' + Date.now())
  formData.append('totalPrice', String(form.items[index].amount || 0))
  try {
    const res = await uploadInvoice(formData)
    if (res.code === 200 && res.data?.invoiceId) {
      form.items[index].invoiceId = res.data.invoiceId
      form.items[index].invoiceFileUrl = res.data.fileUrl
      ElMessage.success('发票上传成功')
    }
  } catch { ElMessage.error('发票上传失败') }
  return false
}
const handlePreviewInvoice = (index) => {
  const url = form.items[index].invoiceFileUrl
  if (url) {
    invoicePreviewUrl.value = '/api/expense-core-service/invoice/preview/' + url
    invoicePreviewVisible.value = true
  }
}
const handleAddItem = () => form.items.push({ costType: null, amount: 0, invoiceId: null, invoiceFileUrl: '' })
const handleRemoveItem = (index) => { if (form.items.length > 1) form.items.splice(index, 1) }

const handleSaveDraft = async () => { try { await formRef.value.validate(); submitLoading.value = true; form.id ? await updateExpenseBill(form) : await addExpenseBill(form); if (isMounted) { ElMessage.success('保存草稿成功'); dialogVisible.value = false; loadData() } } catch { } finally { submitLoading.value = false } }
const handleSubmitForm = async () => { try { await formRef.value.validate(); submitLoading.value = true; if (form.id) { await updateExpenseBill(form); await submitExpenseBill(form.id) } else { await addAndSubmitExpenseBill(form) } if (isMounted) { ElMessage.success('提交成功'); dialogVisible.value = false; loadData() } } catch { } finally { if (isMounted) submitLoading.value = false } }
const handleSubmit = async (row) => { try { await ElMessageBox.confirm('提交后将进入审批流程，确定要提交吗？', '提示', { type: 'warning' }); await submitExpenseBill(row.id); if (isMounted) { ElMessage.success('提交成功'); loadData() } } catch {} }
const handleWithdraw = async (row) => { try { await ElMessageBox.confirm('确定要撤回该报销单吗？', '提示', { type: 'warning' }); await withdrawExpenseBill(row.id); if (isMounted) { ElMessage.success('撤回成功'); loadData() } } catch {} }
const handleCancel = async (row) => { try { await ElMessageBox.confirm('确定要作废该报销单吗？', '提示', { type: 'warning' }); await cancelExpenseBill(row.id); if (isMounted) { ElMessage.success('作废成功'); loadData() } } catch {} }

onMounted(() => { loadData(); loadTravels() })
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.search-form { background: #fff; padding: 18px 20px 8px; border-radius: 10px; margin-bottom: 16px; box-shadow: $shadow-card; }
.table-container { background: #fff; border-radius: 10px; box-shadow: $shadow-card; overflow: hidden; }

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

// 状态点（用于 status-tag 前的小圆点）
.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  margin-right: 6px;
  flex-shrink: 0;
}

// 月份单元格（柔和灰底）
.month-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: $gray-700;
  background: $gray-50;
  padding: 2px 8px;
  border-radius: 4px;
  .el-icon { font-size: 12px; color: $gray-400; }
}

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }
.closing-warning {
  color: $brand-danger;
  font-size: 12px;
  margin-top: 8px;
  background: rgba(239, 68, 68, 0.08);
  border: 1px solid rgba(239, 68, 68, 0.2);
  border-radius: 6px;
  padding: 6px 10px;
}

// 费用明细：独立区块布局（标签在上，表格在下，间距清晰）
.form-section {
  margin-bottom: 22px;

  &__label {
    font-size: 14px;
    font-weight: 500;
    color: $gray-700;
    padding-bottom: 10px;
    border-bottom: 1px solid $gray-100;
    margin-bottom: 12px;
    display: flex;
    align-items: center;
    &::before {
      content: '';
      display: inline-block;
      width: 3px;
      height: 14px;
      border-radius: 2px;
      background: linear-gradient(180deg, $brand-primary, $brand-primary-2);
      margin-right: 8px;
    }
  }
  // 带右侧动作的 label（标题 + meta 计数）
  &__label--with-action {
    justify-content: space-between;
    &::before { display: none; }   // 自身已渐变条；用单独的 span 装饰
    &::after {
      content: '';
      display: inline-block;
      width: 3px;
      height: 14px;
      border-radius: 2px;
      background: linear-gradient(180deg, $brand-primary, $brand-primary-2);
      margin-right: 8px;
      order: -1;
    }
  }
  &__meta {
    font-size: 12px;
    font-weight: 400;
    color: $gray-500;
    border-bottom: none;
    padding-bottom: 0;
  }

  .el-table {
    border-radius: 8px;
    overflow: hidden;
    border: 1px solid $gray-200;
    th.el-table__cell {
      background: $gray-50 !important;
      font-weight: 500;
      font-size: 13px;
    }
    .el-input-number {
      width: 100%;
    }
    .el-input-number .el-input__wrapper {
      padding-left: 8px !important;
      padding-right: 8px !important;
    }
  }

  .add-item-btn {
    margin-top: 10px;
    color: $brand-primary;
    font-weight: 500;
    &:hover { color: $brand-primary-2; }
    .el-icon { font-size: 14px; }
  }
}

// 费用明细空状态：未添加任何条目时的友好提示
.empty-items {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 32px 24px;
  background: $gray-50;
  border: 1px dashed $gray-200;
  border-radius: 8px;
  color: $gray-500;
  font-size: 13px;
  .el-icon {
    font-size: 32px;
    color: $gray-300;
    margin-bottom: 8px;
  }
  p { margin: 0; }
}

// 弹窗内表单样式
.dialog-form-wrapper {
  padding: 4px 0;

  :deep(.el-form-item) {
    margin-bottom: 20px;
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

  // 总金额紧凑样式
  .form-item-compact {
    margin-bottom: 16px;
  }

  // el-row gutter 优化
  :deep(.el-row) {
    margin-left: -8px !important;
    margin-right: -8px !important;
    .el-col {
      padding-left: 8px !important;
      padding-right: 8px !important;
    }
  }
}

// 弹窗本体美化（统一 header / body / footer 边距）
:deep(.form-dialog) {
  .el-dialog__header {
    padding: 18px 24px;
    margin: 0;
    border-bottom: 1px solid $gray-100;
  }
  .el-dialog__title {
    font-size: 16px;
    font-weight: 600;
    color: $gray-900;
  }
  .el-dialog__body {
    padding: 24px 24px 8px;
  }
  .el-dialog__footer {
    padding: 12px 24px 18px;
    border-top: 1px solid $gray-100;
  }
}

// 弹窗内部行高微调
:deep(.el-dialog .el-form-item__label) {
  color: $gray-700;
  font-weight: 500;
  white-space: nowrap;  // 防止"关联出差单"等长 label 被强制换行
}

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}
</style>
