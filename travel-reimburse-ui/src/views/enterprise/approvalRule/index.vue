<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><SetUp /></el-icon>
        </div>
        <div>
          <div class="page-header__title">审批规则</div>
          <div class="page-header__desc">配置按金额范围自定义审批流程，支持小额免审</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd">
          <el-icon><Plus /></el-icon><span>新增规则</span>
        </el-button>
      </div>
    </div>

    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          审批规则列表
          <span class="list-meta">共 {{ tableData.length }} 条</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading" style="width: 100%">
        <template #columns>
        <el-table-column prop="ruleName" label="规则名称" min-width="180">
          <template #default="{ row }">
            <div class="rule-cell">
              <div class="rule-icon"><el-icon><SetUp /></el-icon></div>
              <span class="rule-name">{{ row.ruleName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="适用金额范围" min-width="240" align="center">
          <template #default="{ row }">
            <span class="amount-range">
              <span class="money">¥{{ row.minAmount?.toLocaleString() || 0 }}</span>
              <span class="range-sep">~</span>
              <span v-if="!row.maxAmount || row.maxAmount === 0" class="text-muted">不限</span>
              <span v-else class="money">¥{{ row.maxAmount?.toLocaleString() }}</span>
            </span>
          </template>
        </el-table-column>
        <el-table-column label="审批流程" min-width="280">
          <template #default="{ row }">
            <div class="flow-cell">
              <template v-if="row.needDeptAudit">
                <span class="flow-step">
                  <el-icon><User /></el-icon>
                  部门主管
                </span>
              </template>
              <template v-if="row.needDeptAudit && row.needFinanceAudit">
                <el-icon class="flow-arrow"><Right /></el-icon>
              </template>
              <template v-if="row.needFinanceAudit">
                <span class="flow-step">
                  <el-icon><Money /></el-icon>
                  财务
                </span>
              </template>
              <span v-if="!row.needDeptAudit && !row.needFinanceAudit" class="text-muted">无需审批</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="小额免审" width="120" align="center">
          <template #default="{ row }">
            <span v-if="row.freeAuditThreshold > 0" class="status-tag status-approved">
              <span class="status-dot" />
              ≤ ¥{{ row.freeAuditThreshold }}
            </span>
            <span v-else class="status-tag status-cancelled">
              <span class="status-dot" />
              关闭
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" link @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.ruleName }}</span>
          <span v-if="row.freeAuditThreshold > 0" class="status-tag status-approved">
            <span class="status-dot" />
            ≤ ¥{{ row.freeAuditThreshold }}
          </span>
          <span v-else class="status-tag status-cancelled">
            <span class="status-dot" />
            关闭
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">金额范围</span>
            <span class="responsive-card__value">
              <span class="money">¥{{ row.minAmount?.toLocaleString() || 0 }}</span>
              <span class="text-muted"> ~ </span>
              <span v-if="!row.maxAmount || row.maxAmount === 0" class="text-muted">不限</span>
              <span v-else class="money">¥{{ row.maxAmount?.toLocaleString() }}</span>
            </span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">审批流程</span>
            <span class="responsive-card__value">
              <span v-if="!row.needDeptAudit && !row.needFinanceAudit" class="text-muted">无需审批</span>
              <template v-else>
                <span v-if="row.needDeptAudit" class="flow-step-inline">部门主管</span>
                <el-icon v-if="row.needDeptAudit && row.needFinanceAudit" class="flow-arrow"><Right /></el-icon>
                <span v-if="row.needFinanceAudit" class="flow-step-inline">财务</span>
              </template>
            </span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">创建时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
          <el-button type="danger" size="small" link @click="handleDelete(row)">删除</el-button>
        </template>
      </ResponsiveTable>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="640px">
      <div class="dialog-form-wrapper">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
          <el-form-item label="规则名称" prop="ruleName">
            <el-input v-model="form.ruleName" placeholder="如：普通报销规则" />
          </el-form-item>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="最小金额" prop="minAmount">
                <el-input-number v-model="form.minAmount" :min="0" :precision="2" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="最大金额" prop="maxAmount">
                <el-input-number v-model="form.maxAmount" :min="0" :precision="2" placeholder="0 表示不限" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="审批流程">
            <div class="flow-picker">
              <el-checkbox v-model="form.needDeptAudit">
                <span class="flow-pick-item"><el-icon><User /></el-icon> 部门主管审批</span>
              </el-checkbox>
              <el-checkbox v-model="form.needFinanceAudit">
                <span class="flow-pick-item"><el-icon><Money /></el-icon> 财务审批</span>
              </el-checkbox>
            </div>
          </el-form-item>
          <el-form-item label="小额免审金额">
            <el-input-number v-model="form.freeAuditThreshold" :min="0" :precision="2" placeholder="超过此金额才需审批" style="width: 100%" />
          </el-form-item>
          <div class="warning-note">
            <el-icon><InfoFilled /></el-icon>
            填 0 表示不启用免审；小额免审仅对报销单生效
          </div>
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
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  SetUp, InfoFilled, User, Money, Right, Search, Refresh, RefreshLeft, Plus
} from '@element-plus/icons-vue'
import { getApprovalRuleList, saveApprovalRule, deleteApprovalRule } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('新增规则')
const tableData = ref([])
const formRef = ref(null)
let isMounted = true

const form = reactive({
  id: null, ruleName: '', minAmount: 0, maxAmount: 0,
  needDeptAudit: true, needFinanceAudit: true, freeAuditThreshold: 0, status: 1
})

const rules = {
  ruleName: [{ required: true, message: '请输入规则名称', trigger: 'blur' }],
  minAmount: [{ required: true, message: '请输入最小金额', trigger: 'blur' }],
  maxAmount: [{ required: true, message: '请输入最大金额', trigger: 'blur' }]
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getApprovalRuleList()
    if (isMounted) tableData.value = Array.isArray(res.data) ? res.data : []
  } catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleAdd = () => {
  dialogTitle.value = '新增规则'
  Object.assign(form, { id: null, ruleName: '', minAmount: 0, maxAmount: 0, needDeptAudit: true, needFinanceAudit: true, freeAuditThreshold: 0, status: 1 })
  dialogVisible.value = true
}

const handleEdit = (row) => {
  dialogTitle.value = '编辑规则'
  Object.assign(form, {
    id: row.id, ruleName: row.ruleName, minAmount: row.minAmount, maxAmount: row.maxAmount,
    needDeptAudit: row.needDeptAudit == null ? true : !!row.needDeptAudit,
    needFinanceAudit: row.needFinanceAudit == null ? true : !!row.needFinanceAudit,
    freeAuditThreshold: row.freeAuditThreshold || 0, status: row.status
  })
  dialogVisible.value = true
}

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    await saveApprovalRule({ ...form })
    if (isMounted) { ElMessage.success('操作成功'); dialogVisible.value = false; loadData() }
  } catch (error) { console.error(error) }
  finally { if (isMounted) submitLoading.value = false }
}

const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除该规则吗？', '提示', { type: 'warning' })
    await deleteApprovalRule(row.id)
    if (isMounted) { ElMessage.success('删除成功'); loadData() }
  } catch {}
}

onMounted(() => loadData())
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.rule-cell { display: flex; align-items: center; gap: 8px; }
.rule-icon {
  width: 28px; height: 28px; border-radius: 7px;
  background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
  color: $brand-primary;
  display: flex; align-items: center; justify-content: center;
  font-size: 14px; flex-shrink: 0;
}
.rule-name { color: $gray-900; font-weight: 500; }

.amount-range {
  display: inline-flex; align-items: center; gap: 6px;
  font-size: 13px; color: $gray-700;
  .range-sep { color: $gray-400; }
}
.text-muted { color: $gray-400; }

.flow-cell { display: flex; align-items: center; gap: 8px; }
.flow-step {
  display: inline-flex; align-items: center; gap: 4px;
  background: rgba(91, 107, 245, 0.08);
  color: $brand-primary;
  padding: 4px 10px; border-radius: 6px;
  font-size: 13px; font-weight: 500;
  .el-icon { font-size: 13px; }
}
.flow-arrow { color: $gray-400; font-size: 12px; }

.flow-step-inline {
  display: inline-block; padding: 2px 8px; border-radius: 4px;
  background: rgba(91, 107, 245, 0.08); color: $brand-primary;
  font-size: 12px; margin-right: 4px;
}

.flow-picker { display: flex; flex-direction: column; gap: 10px; }
.flow-pick-item { display: inline-flex; align-items: center; gap: 4px; }

.warning-note {
  background: rgba(91, 107, 245, 0.06);
  border: 1px solid rgba(91, 107, 245, 0.2);
  border-radius: 6px;
  padding: 10px 14px;
  display: flex; align-items: center; gap: 8px;
  font-size: 12px; color: $gray-600;
  margin-top: 4px;
  .el-icon { color: $brand-primary; font-size: 14px; }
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
  :deep(.el-row) {
    margin-left: -10px !important;
    margin-right: -10px !important;
    .el-col {
      padding-left: 10px !important;
      padding-right: 10px !important;
    }
  }
}

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}

.link-text { color: $gray-900; font-weight: 600; font-size: 14px; }
.money { color: $brand-primary; font-weight: 600; }
</style>
