<template>
  <div class="page-container">
    <!-- 页面头部：标题 + 描述 + 主操作 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon">
          <el-icon><CreditCard /></el-icon>
        </div>
        <div>
          <div class="page-header__title">企业银行账户</div>
          <div class="page-header__desc">维护企业付款银行卡账户，配置银企直连付款能力</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="loadData">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
        <el-button type="primary" @click="openDialog()">
          <el-icon><Plus /></el-icon><span>新增银行卡</span>
        </el-button>
      </div>
    </div>

    <div class="search-form">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="卡名">
          <el-input v-model="searchForm.cardName" placeholder="卡名/银行" clearable style="width: 200px;" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="全部" clearable style="width: 120px;">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadData"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="reset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="table-container">
      <div class="table-toolbar">
        <div class="table-toolbar__title">银行账户列表
          <span class="list-meta">共 {{ tableData.length }} 张</span>
        </div>
      </div>
      <ResponsiveTable :data="tableData" :loading="loading" style="width: 100%">
        <template #columns>
        <el-table-column prop="cardNo" label="卡号" min-width="200">
          <template #default="{ row }">
            <span class="mono">{{ row.cardNoMasked }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="cardName" label="卡名" min-width="180" />
        <el-table-column prop="bankName" label="银行" width="130">
          <template #default="{ row }">
            <span class="bank-pill">{{ row.bankName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="accountHolder" label="持卡主体" min-width="160" />
        <el-table-column prop="balance" label="当前余额" width="160" align="right">
          <template #default="{ row }">
            <span class="money">¥{{ Number(row.balance || 0).toLocaleString() }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="90" align="center">
          <template #default="{ row }">
            <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-cancelled'">
              <span class="status-dot" />
              {{ row.status === 1 ? '启用' : '停用' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="openDialog(row)">编辑</el-button>
            <el-button type="danger" link size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        </template>

        <template #card-header="{ row }">
          <span class="link-text">{{ row.cardName }}</span>
          <span class="status-tag" :class="row.status === 1 ? 'status-approved' : 'status-cancelled'">
            <span class="status-dot" />
            {{ row.status === 1 ? '启用' : '停用' }}
          </span>
        </template>

        <template #card-body="{ row }">
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">卡号</span>
            <span class="responsive-card__value mono">{{ row.cardNoMasked }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">银行</span>
            <span class="responsive-card__value">{{ row.bankName }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">持卡主体</span>
            <span class="responsive-card__value">{{ row.accountHolder }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">当前余额</span>
            <span class="responsive-card__value money">¥{{ Number(row.balance || 0).toLocaleString() }}</span>
          </div>
          <div class="responsive-card__row">
            <span class="responsive-card__label">创建时间</span>
            <span class="responsive-card__value">{{ formatDateTime(row.createTime, 'YYYY-MM-DD HH:mm') }}</span>
          </div>
          <div class="responsive-card__row responsive-card__full">
            <span class="responsive-card__label">备注</span>
            <span class="responsive-card__value">{{ row.remark || '—' }}</span>
          </div>
        </template>

        <template #card-actions="{ row }">
          <el-button type="primary" size="small" link @click="openDialog(row)">编辑</el-button>
          <el-button type="danger" size="small" link @click="remove(row)">删除</el-button>
        </template>
      </ResponsiveTable>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑银行卡' : '新增银行卡'" width="540px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="卡号" prop="cardNo">
          <el-input v-model="form.cardNo" placeholder="如 6222021234567890123" maxlength="30" />
        </el-form-item>
        <el-form-item label="卡名" prop="cardName">
          <el-input v-model="form.cardName" placeholder="如 基本户-工行XXX支行" />
        </el-form-item>
        <el-form-item label="银行名称" prop="bankName">
          <el-select v-model="form.bankName" filterable allow-create default-first-option
            placeholder="选择或输入银行名称" style="width: 100%;">
            <el-option v-for="b in bankOptions" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
        <el-form-item label="持卡主体" prop="accountHolder">
          <el-input v-model="form.accountHolder" placeholder="公司全称" />
        </el-form-item>
        <el-form-item v-if="!form.id" label="初始余额" prop="balance">
          <el-input-number v-model="form.balance" :min="0" :precision="2" :step="100" style="width: 100%;" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="save">保存</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CreditCard, Search, Refresh, RefreshLeft, Plus } from '@element-plus/icons-vue'
import { getBankCardPage, createBankCard, updateBankCard, deleteBankCard } from '@/api/finance'
import { formatDateTime } from '@/utils'
import ResponsiveTable from '@/components/ResponsiveTable.vue'

const loading = ref(false)
const saving = ref(false)
let isMounted = true
const tableData = ref([])
const dialogVisible = ref(false)
const formRef = ref(null)
const searchForm = reactive({ cardName: '', status: null })
const form = reactive({ id: null, cardNo: '', cardName: '', bankName: '', accountHolder: '', balance: 0, status: 1, remark: '' })
const rules = {
  cardNo: [{ required: true, message: '请输入卡号', trigger: 'blur' }],
  cardName: [{ required: true, message: '请输入卡名', trigger: 'blur' }],
  bankName: [{ required: true, message: '请选择或输入银行', trigger: 'change' }],
  accountHolder: [{ required: true, message: '请输入持卡主体', trigger: 'blur' }]
}
const bankOptions = ['工商银行', '农业银行', '中国银行', '建设银行', '交通银行', '招商银行', '浦发银行', '民生银行', '兴业银行', '光大银行', '平安银行', '其他']

const loadData = async () => {
  loading.value = true
  try {
    const params = { ...searchForm }
    if (!params.status && params.status !== 0) delete params.status
    const res = await getBankCardPage({ ...params, page: 1, size: 100 })
    if (isMounted) tableData.value = Array.isArray(res.data) ? res.data : (Array.isArray(res) ? res : [])
  } catch { if (isMounted) tableData.value = [] }
  finally { if (isMounted) loading.value = false }
}

const reset = () => { Object.assign(searchForm, { cardName: '', status: null }); loadData() }

const openDialog = (row) => {
  if (row) {
    Object.assign(form, { ...row })
  } else {
    Object.assign(form, { id: null, cardNo: '', cardName: '', bankName: '', accountHolder: '', balance: 0, status: 1, remark: '' })
  }
  dialogVisible.value = true
}

const save = async () => {
  try { await formRef.value.validate() } catch { return }
  saving.value = true
  try {
    if (form.id) {
      await updateBankCard(form)
      ElMessage.success('更新成功')
    } else {
      await createBankCard(form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } catch {} finally { saving.value = false }
}

const toggleStatus = async (row) => {
  try {
    await updateBankCard({ ...row, status: row.status === 1 ? 0 : 1 })
    ElMessage.success('状态已更新')
    loadData()
  } catch {}
}

const remove = async (row) => {
  await ElMessageBox.confirm(`确定删除「${row.cardName}」吗？`, '提示', { type: 'warning' })
  try {
    await deleteBankCard(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch {}
}

onMounted(() => loadData())
onBeforeUnmount(() => { isMounted = false })
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

.list-meta {
  font-size: 12px;
  font-weight: 400;
  color: $gray-500;
  margin-left: 4px;
}

.mono {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: $gray-700;
}

.money { color: $brand-danger; font-weight: 600; font-variant-numeric: tabular-nums; }

.bank-pill {
  display: inline-block;
  font-size: 12px;
  color: $brand-primary;
  background: rgba(91, 107, 245, 0.08);
  padding: 2px 10px;
  border-radius: 4px;
  font-weight: 500;
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  margin-right: 6px;
  flex-shrink: 0;
}

.dialog-footer { display: flex; justify-content: flex-end; gap: 12px; }
</style>
