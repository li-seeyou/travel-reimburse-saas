<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><OfficeBuilding /></el-icon>
        </div>
        <div>
          <div class="page-header__title">租户管理</div>
          <div class="page-header__desc">管理企业租户基本信息、关账与限流配置</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd">
          <el-icon><Plus /></el-icon><span>新增租户</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="企业名称">
          <el-input v-model="searchForm.companyName" placeholder="请输入企业名称" clearable style="width: 220px" @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="请选择状态" clearable style="width: 140px">
            <el-option label="正常" :value="1" />
            <el-option label="冻结" :value="0" />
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
          租户列表
          <span class="list-meta">共 {{ pagination.total }} 条</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading">
        <template #columns>
        <el-table-column prop="companyName" label="企业名称" min-width="200">
          <template #default="{ row }">
            <div class="tenant-cell">
              <div class="tenant-icon"><el-icon><OfficeBuilding /></el-icon></div>
              <span class="tenant-name">{{ row.companyName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="creditCode" label="统一社会信用代码" min-width="200">
          <template #default="{ row }">
            <span class="link-text">{{ row.creditCode || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="contactName" label="联系人" min-width="100" />
        <el-table-column prop="contactPhone" label="联系电话" min-width="140" />
        <el-table-column label="业务配置" min-width="220" align="center">
          <template #default="{ row }">
            <span class="config-pill">
              <el-icon><Calendar /></el-icon> 截止日 {{ row.closeDay }}号
            </span>
            <span class="config-pill">
              <el-icon><Clock /></el-icon> 审批 {{ row.auditDay }}天
            </span>
            <span class="config-pill">
              <el-icon><Histogram /></el-icon> {{ row.limitQps }} QPS
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-rejected'">
              <span class="status-dot" />
              {{ row.status === 1 ? '正常' : '冻结' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="success" link @click="handleEnable(row)" v-if="row.status === 0">启用</el-button>
            <el-button type="warning" link @click="handleFreeze(row)" v-else>冻结</el-button>
            <el-button type="danger" link @click="handleDelete(row)">注销</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <div class="tenant-cell">
            <div class="tenant-icon"><el-icon><OfficeBuilding /></el-icon></div>
            <span class="tenant-name">{{ row.companyName }}</span>
          </div>
          <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-rejected'">
            <span class="status-dot" />
            {{ row.status === 1 ? '正常' : '冻结' }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">统一社会信用代码</span>
            <span class="responsive-card__value link-text">{{ row.creditCode || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">联系人</span>
            <span class="responsive-card__value">{{ row.contactName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">联系电话</span>
            <span class="responsive-card__value">{{ row.contactPhone || '—' }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">业务配置</span>
            <span class="responsive-card__value" style="display: flex; flex-wrap: wrap; gap: 4px;">
              <span class="config-pill"><el-icon><Calendar /></el-icon> 截止日 {{ row.closeDay }}号</span>
              <span class="config-pill"><el-icon><Clock /></el-icon> 审批 {{ row.auditDay }}天</span>
              <span class="config-pill"><el-icon><Histogram /></el-icon> {{ row.limitQps }} QPS</span>
            </span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">创建时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
          <el-button v-if="row.status === 0" type="success" size="small" link @click="handleEnable(row)">启用</el-button>
          <el-button v-else type="warning" size="small" link @click="handleFreeze(row)">冻结</el-button>
          <el-button type="danger" size="small" link @click="handleDelete(row)">注销</el-button>
        </template>
      </ResponsiveTable>

      <div class="table-pagination">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData"
          @current-change="loadData"
        />
      </div>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="640px" @close="handleDialogClose">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="140px">
        <el-form-item label="企业名称" prop="companyName">
          <el-input v-model="form.companyName" placeholder="请输入企业名称" />
        </el-form-item>
        <el-form-item label="统一社会信用代码" prop="creditCode">
          <el-input v-model="form.creditCode" placeholder="请输入统一社会信用代码" />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="企业联系人" prop="contactName">
              <el-input v-model="form.contactName" placeholder="请输入联系人姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="contactPhone">
              <el-input v-model="form.contactPhone" placeholder="请输入联系电话" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="报销截止日" prop="closeDay">
              <el-input-number v-model="form.closeDay" :min="1" :max="28" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="审批有效天数" prop="auditDay">
              <el-input-number v-model="form.auditDay" :min="1" :max="30" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="接口限流QPS" prop="limitQps">
              <el-input-number v-model="form.limitQps" :min="100" :max="10000" :step="100" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio :label="1">正常</el-radio>
                <el-radio :label="0">冻结</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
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
import { OfficeBuilding, Calendar, Clock, Histogram, Search, Refresh, RefreshLeft, Plus } from '@element-plus/icons-vue'
import { getTenantList, addTenant, updateTenant, deleteTenant, enableTenant, freezeTenant } from '@/api/tenant'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('新增租户')
const tableData = ref([])
const formRef = ref(null)
let isMounted = true

const searchForm = reactive({ companyName: '', status: null })
const pagination = reactive({ page: 1, size: 10, total: 0 })

const form = reactive({
  id: null, tenantId: null,
  companyName: '', creditCode: '',
  contactName: '', contactPhone: '',
  closeDay: 30, auditDay: 7, limitQps: 200,
  status: 1
})

const rules = {
  companyName: [{ required: true, message: '请输入企业名称', trigger: 'blur' }],
  contactName: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
  contactPhone: [{ required: true, message: '请输入联系电话', trigger: 'blur' }]
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getTenantList({ ...searchForm, page: pagination.page, size: pagination.size })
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
const handleReset = () => { searchForm.companyName = ''; searchForm.status = null; loadData() }
const handleAdd = () => {
  dialogTitle.value = '新增租户'
  Object.assign(form, { id: null, tenantId: null, companyName: '', creditCode: '', contactName: '', contactPhone: '', closeDay: 30, auditDay: 7, limitQps: 200, status: 1 })
  dialogVisible.value = true
}
const handleEdit = (row) => { dialogTitle.value = '编辑租户'; Object.assign(form, row); dialogVisible.value = true }
const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    form.id ? await updateTenant(form) : await addTenant(form)
    if (isMounted) { ElMessage.success('操作成功'); dialogVisible.value = false; loadData() }
  } catch {} finally { if (isMounted) submitLoading.value = false }
}
const handleDialogClose = () => formRef.value?.resetFields()
const handleEnable = async (row) => {
  try { await ElMessageBox.confirm('确定要启用该租户吗？', '提示', { type: 'warning' }); await enableTenant(row.id); if (isMounted) { ElMessage.success('启用成功'); loadData() } } catch {}
}
const handleFreeze = async (row) => {
  try { await ElMessageBox.confirm('确定要冻结该租户吗？', '提示', { type: 'warning' }); await freezeTenant(row.id); if (isMounted) { ElMessage.success('冻结成功'); loadData() } } catch {}
}
const handleDelete = async (row) => {
  try { await ElMessageBox.confirm('确定要注销该租户吗？注销后不可恢复！', '危险操作', { type: 'error' }); await deleteTenant(row.id); if (isMounted) { ElMessage.success('注销成功'); loadData() } } catch {}
}

onMounted(() => loadData())
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.tenant-cell { display: flex; align-items: center; gap: 10px; }
.tenant-icon {
  width: 32px; height: 32px; border-radius: 8px;
  background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
  color: $brand-primary;
  display: flex; align-items: center; justify-content: center;
  font-size: 15px; flex-shrink: 0;
}
.tenant-name { color: $gray-900; font-weight: 500; }

.link-text {
  color: $gray-700; font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}

.config-pill {
  display: inline-flex; align-items: center; gap: 4px;
  background: $gray-50; color: $gray-700;
  padding: 2px 8px; border-radius: 4px;
  font-size: 12px; margin-right: 4px;
  .el-icon { font-size: 12px; color: $brand-primary; }
}

.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
</style>
