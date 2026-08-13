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
            <el-option label="待提交" :value="0" /><el-option label="审批中" :value="1" /><el-option label="已通过" :value="2" />
            <el-option label="已驳回" :value="3" /><el-option label="已作废" :value="4" /><el-option label="已付款" :value="5" />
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

      <el-table :data="tableData" v-loading="loading" @selection-change="handleSelectionChange" style="width: 100%">
        <el-table-column type="selection" width="50" />
        <el-table-column prop="billNo" label="单据编号" min-width="180">
          <template #default="{ row }">
            <span class="link-text">{{ row.billNo }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="报销金额" min-width="120" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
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
            <el-button type="primary" link @click="handleEdit(row)" v-if="row.status === 0"
              :disabled="isMonthClosed(row.closeMonth)">编辑</el-button>
            <el-button type="success" link @click="handleSubmit(row)" v-if="row.status === 0"
              :disabled="isMonthClosed(row.closeMonth)">提交</el-button>
            <el-button type="warning" link @click="handleWithdraw(row)" v-if="[1, 3].includes(row.status)"
              :disabled="isMonthClosed(row.closeMonth)">撤回</el-button>
            <el-button type="danger" link @click="handleCancel(row)" v-if="row.status === 0"
              :disabled="isMonthClosed(row.closeMonth)">作废</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="900px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="关联出差单" prop="travelId">
              <el-select v-model="form.travelId" placeholder="请选择出差单">
                <el-option v-for="travel in travelList" :key="travel.id" :label="travel.travelAddr" :value="travel.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报销月份" prop="closeMonth">
              <el-date-picker v-model="form.closeMonth" type="month" placeholder="选择月份" value-format="YYYY-MM" style="width: 100%" />
              <div v-if="closingKeyForForm" class="closing-warning">
                该月份已关账，提交、修改、撤回都将被后端拒绝
              </div>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="费用明细">
          <el-table :data="form.items" border size="small">
            <el-table-column label="费用类型" width="150">
              <template #default="{ $index }">
                <el-form-item :prop="`items.${$index}.costType`" :rules="{ required: true, message: '请选择', trigger: 'change' }">
                  <el-select v-model="form.items[$index].costType" placeholder="请选择">
                    <el-option label="交通费" :value="1" /><el-option label="住宿费" :value="2" /><el-option label="餐饮费" :value="3" />
                    <el-option label="出差补贴" :value="4" /><el-option label="业务招待费" :value="5" />
                  </el-select>
                </el-form-item>
              </template>
            </el-table-column>
            <el-table-column label="金额" width="150">
              <template #default="{ $index }">
                <el-form-item :prop="`items.${$index}.amount`" :rules="{ required: true, message: '请输入', trigger: 'blur' }">
                  <el-input-number v-model="form.items[$index].amount" :min="0" :precision="2" size="small" />
                </el-form-item>
              </template>
            </el-table-column>
            <el-table-column label="发票" width="200" align="center">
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
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ $index }"><el-button type="danger" link @click="handleRemoveItem($index)">删除</el-button></template>
            </el-table-column>
          </el-table>
          <el-button type="primary" link @click="handleAddItem" style="margin-top: 10px;"><el-icon><Plus /></el-icon> 添加费用</el-button>
        </el-form-item>
        <el-form-item label="总金额"><span class="money" style="font-size: 24px;">¥{{ totalAmount }}</span></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" placeholder="报销备注说明" /></el-form-item>
      </el-form>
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
import { Document, Calendar, Search, Refresh, RefreshLeft, Delete } from '@element-plus/icons-vue'
import { getExpenseBillList, getExpenseBillById, addExpenseBill, updateExpenseBill, submitExpenseBill, addAndSubmitExpenseBill, withdrawExpenseBill, cancelExpenseBill, getTravelList, uploadInvoice } from '@/api/expense'
import { getStatusLabel, formatDateTime } from '@/utils'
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
// 报销单状态 → 新的克制冷调 tag 配色
const billStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'         // 待提交
  if (s === 1 || s === 2) return 'status-processing' // 一级/二级审批中
  if (s === 3) return 'status-rejected'        // 已驳回
  if (s === 4) return 'status-cancelled'       // 已作废
  if (s === 5) return 'status-paid'            // 已付款
  return 'status-pending'
}
const handleAdd = () => { dialogTitle.value = '新建报销单'; Object.assign(form, { id: null, travelId: null, closeMonth: '', remark: '', items: [{ costType: null, amount: 0 }] }); loadTravels(); dialogVisible.value = true }
const handleEdit = (row) => { dialogTitle.value = '编辑报销单'; Object.assign(form, row); loadTravels(); dialogVisible.value = true }
const viewItems = ref([])
const handleView = async (row) => {
  viewData.value = row
  viewItems.value = []
  viewDialogVisible.value = true
  try {
    const res = await getExpenseBillById(row.id)
    if (res.data?.items) viewItems.value = res.data.items
  } catch {}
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

.search-form { background: #fff; padding: 18px 20px 4px; border-radius: 10px; margin-bottom: 16px; box-shadow: $shadow-card; }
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
  margin-top: 6px;
  background: rgba(239, 68, 68, 0.08);
  border: 1px solid rgba(239, 68, 68, 0.2);
  border-radius: 6px;
  padding: 6px 10px;
}

// 弹窗内部行高微调
:deep(.el-dialog .el-form-item__label) {
  color: $gray-700;
  font-weight: 500;
}
</style>
