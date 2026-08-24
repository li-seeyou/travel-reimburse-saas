<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><OfficeBuilding /></el-icon>
        </div>
        <div>
          <div class="page-header__title">部门管理</div>
          <div class="page-header__desc">维护企业组织架构与部门层级关系</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd(null)">
          <el-icon><Plus /></el-icon><span>新增部门</span>
        </el-button>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="部门名称">
          <el-input v-model="searchForm.deptName" placeholder="请输入部门名称" clearable style="width: 220px" @keyup.enter="loadData" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="全部" clearable style="width: 140px">
            <el-option label="正常" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadData"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 表格卡片 -->
    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          部门组织架构
          <span class="list-meta">共 {{ totalCount }} 个部门</span>
        </div>
      </div>

      <ResponsiveTable :data="filteredTableData" :loading="loading" row-key="id" default-expand-all style="width: 100%">
        <template #columns>
        <el-table-column prop="deptName" label="部门名称" min-width="200">
          <template #default="{ row }">
            <div class="dept-cell">
              <div class="dept-cell-icon"><el-icon><OfficeBuilding /></el-icon></div>
              <span class="dept-cell-name">{{ row.deptName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="deptManagerName" label="部门主管" min-width="120">
          <template #default="{ row }">
            <span v-if="row.deptManagerName">{{ row.deptManagerName }}</span>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-cancelled'">
              <span class="status-dot" />
              {{ row.status === 1 ? '正常' : '停用' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleAdd(row)">新增子部门</el-button>
            <el-button type="primary" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" link @click="handleDelete(row)" :disabled="row.children?.length > 0">删除</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.deptName }}</span>
          <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-cancelled'">
            <span class="status-dot" />
            {{ row.status === 1 ? '正常' : '停用' }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row">
            <span class="responsive-card__label">部门主管</span>
            <span class="responsive-card__value">{{ row.deptManagerName || '—' }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">创建时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">子部门</span>
            <span class="responsive-card__value">{{ row.children?.length > 0 ? `${row.children.length} 个子部门` : '无' }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleAdd(row)">新增子部门</el-button>
          <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
          <el-button type="danger" size="small" link @click="handleDelete(row)" :disabled="row.children?.length > 0">删除</el-button>
        </template>
      </ResponsiveTable>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="500px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="上级部门" v-if="form.parentId">
          <el-input :value="parentDeptName" disabled />
        </el-form-item>
        <el-form-item label="部门名称" prop="deptName">
          <el-input v-model="form.deptName" placeholder="请输入部门名称" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">正常</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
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
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { OfficeBuilding, Search, Refresh, RefreshLeft, Plus } from '@element-plus/icons-vue'
import { getDepartmentTree, addDepartment, updateDepartment, deleteDepartment } from '@/api/enterprise'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const submitLoading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('新增部门')
const tableData = ref([])
const formRef = ref(null)
const parentDeptName = ref('')
let isMounted = true

const searchForm = reactive({ deptName: '', status: null })
const form = reactive({ id: null, parentId: 0, deptName: '', sort: 0, status: 1 })
const rules = { deptName: [{ required: true, message: '请输入部门名称', trigger: 'blur' }] }

const totalCount = computed(() => {
  const count = (list) => list.reduce((sum, item) => sum + 1 + (item.children?.length ? count(item.children) : 0), 0)
  return count(tableData.value)
})

// 客户端关键字/状态过滤
const filteredTableData = computed(() => {
  const filterNode = (node) => {
    const matchName = !searchForm.deptName || (node.deptName || '').includes(searchForm.deptName)
    const matchStatus = searchForm.status === null || searchForm.status === undefined || Number(node.status) === Number(searchForm.status)
    const children = (node.children || []).map(filterNode).filter(Boolean)
    if (matchName && matchStatus) return { ...node, children }
    if (children.length) return { ...node, children }
    return null
  }
  return tableData.value.map(filterNode).filter(Boolean)
})

const loadData = async () => {
  loading.value = true
  try {
    const res = await getDepartmentTree()
    if (isMounted) tableData.value = res.data || []
  } catch (error) { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const handleReset = () => { searchForm.deptName = ''; searchForm.status = null }

const handleAdd = (parent) => {
  dialogTitle.value = '新增部门'
  form.id = null; form.parentId = parent?.id || 0
  form.deptName = ''; form.sort = 0; form.status = 1
  parentDeptName.value = parent?.deptName || ''
  dialogVisible.value = true
}
const handleEdit = (row) => { dialogTitle.value = '编辑部门'; Object.assign(form, row); dialogVisible.value = true }

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    form.id ? await updateDepartment(form) : await addDepartment(form)
    if (isMounted) { ElMessage.success('操作成功'); dialogVisible.value = false; loadData() }
  } catch (error) { console.error(error) }
  finally { if (isMounted) submitLoading.value = false }
}

const handleDelete = async (row) => {
  try { await ElMessageBox.confirm('确定要删除该部门吗？', '提示', { type: 'warning' }); await deleteDepartment(row.id); if (isMounted) { ElMessage.success('删除成功'); loadData() } } catch {}
}

onMounted(() => loadData())
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.dept-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  .dept-cell-icon {
    width: 24px; height: 24px; border-radius: 6px;
    background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
    color: $brand-primary;
    display: flex; align-items: center; justify-content: center;
    font-size: 13px;
    flex-shrink: 0;
  }
  .dept-cell-name { color: $gray-900; font-weight: 500; }
}
.text-muted { color: $gray-400; }
.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}
.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }
.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }

.page-header {
  @media (max-width: 767px) {
    flex-direction: column; align-items: stretch; gap: 12px; padding: 16px 16px;
    .page-header__actions { justify-content: flex-end; flex-wrap: wrap; }
  }
}

.link-text { color: $gray-900; font-weight: 500; font-family: 'SF Mono', Menlo, Consolas, monospace; font-size: 14px; }
</style>
