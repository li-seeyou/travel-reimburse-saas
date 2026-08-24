<template>
  <div class="page-container">
    <!-- 页面头部：标题 + 描述 + 主操作 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Position /></el-icon>
        </div>
        <div>
          <div class="page-header__title">出差申请</div>
          <div class="page-header__desc">提交差旅出差申请单，跟踪审批状态与出发安排</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd">
          <el-icon><Plus /></el-icon><span>新增出差申请</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="出差地点">
          <el-input v-model="searchForm.travelAddr" placeholder="请输入出差地点" clearable style="width: 220px" />
        </el-form-item>
        <el-form-item label="申请状态">
          <el-select v-model="searchForm.status" placeholder="请选择状态" clearable style="width: 160px">
            <el-option label="草稿" :value="0" />
            <el-option label="审批中" :value="1" />
            <el-option label="已通过" :value="2" />
            <el-option label="已驳回" :value="3" />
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
          出差申请记录
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
      </div>

      <el-table :data="tableData" v-loading="loading" style="width: 100%">
        <el-table-column prop="travelAddr" label="出差地点" min-width="150" />
        <el-table-column label="出差时间" min-width="220">
          <template #default="{ row }">{{ row.travelStart }} 至 {{ row.travelEnd }}</template>
        </el-table-column>
        <el-table-column prop="travelReason" label="出差事由" min-width="200" show-overflow-tooltip />
        <el-table-column prop="estimateAmount" label="预估费用" min-width="120" align="right">
          <template #default="{ row }"><span class="money">¥{{ row.estimateAmount }}</span></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="travelStatusClass(row.status)">
              <span class="status-dot" />
              {{ getStatusLabel('travel', row.status) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="申请时间" min-width="180">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">查看</el-button>
            <el-button type="primary" link @click="handleEdit(row)" v-if="row.status === 0">编辑</el-button>
            <el-button type="success" link @click="handleSubmit(row)" v-if="row.status === 0">提交</el-button>
            <el-button type="warning" link @click="handleWithdraw(row)" v-if="row.status === 1">撤回</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <el-pagination v-model:current-page="pagination.page" v-model:page-size="pagination.size"
          :total="pagination.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="560px" class="form-dialog" @close="handleDialogClose">
      <div class="dialog-form-wrapper">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="88px" label-position="right">
          <div class="form-section">
            <div class="form-section__label">行程信息</div>
            <el-form-item label="出差地点" prop="travelAddr">
              <el-input v-model="form.travelAddr" placeholder="请输入出差地点（例如：上海）" maxlength="50" show-word-limit />
            </el-form-item>
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="开始日期" prop="travelStart">
                  <el-date-picker v-model="form.travelStart" type="date" placeholder="选择开始日期（不可选未来）" value-format="YYYY-MM-DD" style="width: 100%" :disabled-date="disabledFutureDate" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="结束日期" prop="travelEnd">
                  <el-date-picker v-model="form.travelEnd" type="date" placeholder="选择结束日期（不可选未来）" value-format="YYYY-MM-DD" style="width: 100%" :disabled-date="disabledFutureDate" />
                </el-form-item>
              </el-col>
            </el-row>
          </div>

          <div class="form-section">
            <div class="form-section__label">申请说明</div>
            <el-form-item label="出差事由" prop="travelReason">
              <el-input v-model="form.travelReason" type="textarea" :rows="3" placeholder="请简要说明本次出差的目的与背景" maxlength="200" show-word-limit />
            </el-form-item>
            <el-form-item label="预估费用" prop="estimateAmount">
              <el-input-number v-model="form.estimateAmount" :min="0" :precision="2" :step="100" controls-position="right" />
              <span class="form-item-hint">单位：元</span>
            </el-form-item>
          </div>
        </el-form>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button @click="handleSaveDraft">保存草稿</el-button>
          <el-button type="primary" @click="handleSubmitForm" :loading="submitLoading">提交申请</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="viewDialogVisible" title="出差详情" width="700px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="出差地点">{{ viewData.travelAddr }}</el-descriptions-item>
        <el-descriptions-item label="申请状态">
          <span class="status-tag" :class="travelStatusClass(viewData.status)">
            <span class="status-dot" />
            {{ getStatusLabel('travel', viewData.status) }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="开始日期">{{ viewData.travelStart }}</el-descriptions-item>
        <el-descriptions-item label="结束日期">{{ viewData.travelEnd }}</el-descriptions-item>
        <el-descriptions-item label="预估费用"><span class="money">¥{{ viewData.estimateAmount }}</span></el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ formatDateTime(viewData.createTime, 'YYYY-MM-DD HH:mm') }}</el-descriptions-item>
        <el-descriptions-item label="出差事由" :span="2">{{ viewData.travelReason }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="viewDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Position, Search, Refresh, RefreshLeft, Plus } from '@element-plus/icons-vue'
import { getTravelList, addTravel, updateTravel, submitTravel, withdrawTravel } from '@/api/expense'
import { getStatusLabel, formatDateTime } from '@/utils'

const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const viewDialogVisible = ref(false)
const dialogTitle = ref('新增出差申请')
const tableData = ref([])
const formRef = ref(null)
let isMounted = true
const route = useRoute()

const searchForm = reactive({ travelAddr: '', status: null })
const pagination = reactive({ page: 1, size: 10, total: 0 })
const viewData = ref({})

const form = reactive({ id: null, travelAddr: '', travelStart: '', travelEnd: '', travelReason: '', estimateAmount: 0 })

// 日期限制：不可选未来日期（出差的开始/结束日期）
const disabledFutureDate = (time) => time.getTime() > Date.now()

const rules = {
  travelAddr: [{ required: true, message: '请输入出差地点', trigger: 'blur' }],
  travelStart: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  travelEnd: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
  travelReason: [{ required: true, message: '请输入出差事由', trigger: 'blur' }]
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getTravelList({ ...searchForm, page: pagination.page, size: pagination.size })
    if (isMounted) {
      tableData.value = Array.isArray(res.data) ? res.data : []
      pagination.total = res.total || 0
      pagination.page = res.current || 1
      pagination.size = res.size || 10
    }
  } catch (error) { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleSearch = () => { pagination.page = 1; loadData() }
const handleReset = () => { Object.assign(searchForm, { travelAddr: '', status: null }); loadData() }

const handleAdd = () => {
  dialogTitle.value = '新增出差申请'
  Object.assign(form, { id: null, travelAddr: '', travelStart: '', travelEnd: '', travelReason: '', estimateAmount: 0 })
  dialogVisible.value = true
}

const handleEdit = (row) => {
  dialogTitle.value = '编辑出差申请'
  Object.assign(form, row)
  dialogVisible.value = true
}

const handleView = (row) => { viewData.value = row; viewDialogVisible.value = true }

// 出差申请状态 → 新的克制冷调 tag 配色
const travelStatusClass = (status) => {
  const s = Number(status)
  if (s === 0) return 'status-pending'         // 草稿
  if (s === 1) return 'status-processing'      // 审批中
  if (s === 2) return 'status-approved'        // 已通过
  if (s === 3) return 'status-rejected'        // 已驳回
  return 'status-pending'
}

const handleSaveDraft = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    form.id ? await updateTravel(form) : await addTravel(form)
    if (isMounted) { ElMessage.success('保存草稿成功'); dialogVisible.value = false; loadData() }
  } catch (error) { console.error(error) }
  finally { if (isMounted) submitLoading.value = false }
}

const handleSubmitForm = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    if (form.id) {
      await updateTravel(form)
      await submitTravel(form.id)
    } else {
      const res = await addTravel(form)
      await submitTravel(res.data)
    }
    if (isMounted) { ElMessage.success('提交成功'); dialogVisible.value = false; loadData() }
  } catch (error) { console.error(error) }
  finally { if (isMounted) submitLoading.value = false }
}

const handleSubmit = async (row) => {
  try { await ElMessageBox.confirm('确定要提交该出差申请吗？', '提示', { type: 'warning' }); await submitTravel(row.id); if (isMounted) { ElMessage.success('提交成功'); loadData() } } catch {}
}

const handleWithdraw = async (row) => {
  try { await ElMessageBox.confirm('确定要撤回该申请吗？', '提示', { type: 'warning' }); await withdrawTravel(row.id); if (isMounted) { ElMessage.success('撤回成功'); loadData() } } catch {}
}

const handleDialogClose = () => formRef.value?.resetFields()

watch(() => route.query, (query) => {
  if (query.action === 'add') handleAdd()
}, { immediate: true })

onMounted(() => { loadData() })
onBeforeUnmount(() => { isMounted = false })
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

// 状态点（用于 status-tag 前的小圆点）
.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  margin-right: 6px;
  flex-shrink: 0;
}

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }

// 弹窗内表单样式
.dialog-form-wrapper {
  :deep(.el-form-item) {
    margin-bottom: 20px;
  }
  :deep(.el-form-item__label) {
    color: $gray-700;
    font-weight: 500;
    padding-bottom: 8px !important;
  }
  :deep(.el-form-item__content) {
    line-height: 36px;
    font-size: 14px;
  }
  :deep(.el-row) {
    margin-left: -8px !important;
    margin-right: -8px !important;
    .el-col {
      padding-left: 8px !important;
      padding-right: 8px !important;
    }
  }
}

// ── 弹出表单分区（行程信息 / 申请说明） ──
// 用细线分割区块，让多个字段的对话框也能清晰分组
.form-section {
  & + .form-section {
    margin-top: 24px;
    padding-top: 20px;
    border-top: 1px dashed $gray-200;
  }
  &__label {
    display: flex;
    align-items: center;
    font-size: 13px;
    font-weight: 600;
    color: $gray-700;
    margin-bottom: 16px;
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
}

// 字段后面的灰色提示语
.form-item-hint {
  margin-left: 12px;
  color: $gray-500;
  font-size: 12px;
}

// 让对话框本体更宽一些的留白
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
</style>
