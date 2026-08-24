<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><Key /></el-icon>
        </div>
        <div>
          <div class="page-header__title">权限菜单</div>
          <div class="page-header__desc">配置系统菜单权限与按钮权限标识</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="handleAdd()">
          <el-icon><Plus /></el-icon><span>新增权限</span>
        </el-button>
      </div>
    </div>

    <!-- 表格卡片 -->
    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">
          权限列表
          <span class="list-meta">共 {{ flatCount }} 条</span>
        </div>
      </div>

      <ResponsiveTable :data="tableData" :loading="loading" row-key="id" default-expand-all>
        <template #columns>
        <el-table-column prop="permName" label="权限名称" min-width="220">
          <template #default="{ row }">
            <div class="perm-cell" :style="{ paddingLeft: (row._depth || 0) * 18 + 'px' }">
              <div class="perm-icon" :class="row.type === 1 ? 'icon-menu' : 'icon-btn'">
                <el-icon><Menu v-if="row.type === 1" /><CirclePlus v-else /></el-icon>
              </div>
              <span class="perm-name">{{ row.permName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="permKey" label="权限标识" min-width="220">
          <template #default="{ row }"><span class="link-text">{{ row.permKey }}</span></template>
        </el-table-column>
        <el-table-column prop="type" label="类型" width="100" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.type === 1 ? 'status-processing' : 'status-approved'">
              <span class="status-dot" />
              {{ row.type === 1 ? '菜单' : '按钮' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="80" align="center">
          <template #default="{ row }"><span class="sort-num">{{ row.sort }}</span></template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleAdd(row)">新增子权限</el-button>
            <el-button type="primary" link @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" link @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <div class="perm-cell" :style="{ paddingLeft: (row._depth || 0) * 12 + 'px' }">
            <div class="perm-icon" :class="row.type === 1 ? 'icon-menu' : 'icon-btn'">
              <el-icon><Menu v-if="row.type === 1" /><CirclePlus v-else /></el-icon>
            </div>
            <span class="perm-name">{{ row.permName }}</span>
          </div>
          <span class="status-tag" :class="row.type === 1 ? 'status-processing' : 'status-approved'">
            <span class="status-dot" />
            {{ row.type === 1 ? '菜单' : '按钮' }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">权限标识</span>
            <span class="responsive-card__value link-text">{{ row.permKey }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">排序</span>
            <span class="responsive-card__value sort-num">{{ row.sort }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">创建时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="handleAdd(row)">新增子权限</el-button>
          <el-button type="primary" size="small" link @click="handleEdit(row)">编辑</el-button>
          <el-button type="danger" size="small" link @click="handleDelete(row)">删除</el-button>
        </template>
      </ResponsiveTable>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="上级权限" v-if="form.parentId">
          <el-input :value="parentPermName" disabled />
        </el-form-item>
        <el-form-item label="权限名称" prop="permName">
          <el-input v-model="form.permName" placeholder="请输入权限名称" />
        </el-form-item>
        <el-form-item label="权限标识" prop="permKey">
          <el-input v-model="form.permKey" placeholder="如：system:user:list" />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio :label="1">菜单</el-radio>
            <el-radio :label="2">按钮</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="form.sort" :min="0" :max="999" style="width: 100%" />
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
import { Key, InfoFilled, Menu, CirclePlus, Plus, Refresh } from '@element-plus/icons-vue'
import { getPermissionTree, addPermission, updatePermission, deletePermission } from '@/api/menu'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false), submitLoading = ref(false), dialogVisible = ref(false), dialogTitle = ref('新增权限')
const tableData = ref([]), parentPermName = ref(''), formRef = ref(null)
const form = reactive({ id: null, parentId: 0, permName: '', permKey: '', type: 1, sort: 0 })
const rules = {
  permName: [{ required: true, message: '请输入权限名称', trigger: 'blur' }],
  permKey: [{ required: true, message: '请输入权限标识', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }]
}
let isMounted = true

const decorateDepth = (list, depth = 0) => {
  for (const item of list) {
    item._depth = depth
    if (item.children?.length) decorateDepth(item.children, depth + 1)
  }
}

const flatCount = computed(() => {
  let count = 0
  const walk = (list) => { for (const item of list) { count++; if (item.children?.length) walk(item.children) } }
  walk(tableData.value)
  return count
})

const loadData = async () => {
  loading.value = true
  try {
    const res = await getPermissionTree()
    if (isMounted) {
      tableData.value = res.data || []
      decorateDepth(tableData.value)
    }
  } catch {
    if (isMounted) {
      tableData.value = [
        { id: 1, permName: '系统管理', permKey: 'system', type: 1, sort: 1, children: [{ id: 11, permName: '租户管理', permKey: 'system:tenant', type: 1, sort: 1 }] },
        { id: 2, permName: '企业管理', permKey: 'enterprise', type: 1, sort: 2 }
      ]
      decorateDepth(tableData.value)
    }
  } finally { if (isMounted) loading.value = false }
}

const handleAdd = (parent) => {
  dialogTitle.value = '新增权限'
  form.id = null
  form.parentId = parent?.id || 0
  form.permName = ''; form.permKey = ''; form.type = 1; form.sort = 0
  parentPermName.value = parent?.permName || ''
  dialogVisible.value = true
}
const handleEdit = (row) => { dialogTitle.value = '编辑权限'; Object.assign(form, row); dialogVisible.value = true }
const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    submitLoading.value = true
    form.id ? await updatePermission(form) : await addPermission(form)
    if (isMounted) { ElMessage.success('操作成功'); dialogVisible.value = false; loadData() }
  } catch {} finally { if (isMounted) submitLoading.value = false }
}
const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除该权限吗？', '提示', { type: 'warning' })
    await deletePermission(row.id)
    if (isMounted) { ElMessage.success('删除成功'); loadData() }
  } catch {}
}
onMounted(() => loadData())
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.list-meta { font-size: 12px; color: $gray-500; margin-left: 4px; }

.perm-cell { display: flex; align-items: center; gap: 8px; }
.perm-icon {
  width: 26px; height: 26px; border-radius: 6px;
  display: flex; align-items: center; justify-content: center;
  font-size: 13px; flex-shrink: 0;
  &.icon-menu {
    background: linear-gradient(135deg, rgba(91, 107, 245, 0.1) 0%, rgba(124, 58, 237, 0.1) 100%);
    color: $brand-primary;
  }
  &.icon-btn {
    background: rgba(16, 185, 129, 0.1);
    color: $brand-success;
  }
}
.perm-name { color: $gray-900; font-weight: 500; }

.link-text {
  color: $gray-700; font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 13px;
}

.sort-num {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-weight: 600; color: $gray-700;
}

.status-dot {
  width: 6px; height: 6px; border-radius: 50%;
  background: currentColor; margin-right: 6px; flex-shrink: 0;
}

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
</style>
