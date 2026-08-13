<template>
  <el-dialog v-model="visible" title="审批历史" width="900px" @close="handleClose">
    <el-tabs v-model="activeTab">
      <!-- 出差申请历史 -->
      <el-tab-pane label="出差申请" name="travel">
        <el-table :data="travelData" border stripe v-loading="travelLoading" max-height="400">
          <el-table-column prop="billNo" label="申请编号" min-width="160" />
          <el-table-column prop="travelAddr" label="出差地点" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">{{ row.travelAddr || '-' }}</template>
          </el-table-column>
          <el-table-column prop="empName" label="申请人" min-width="100" />
          <el-table-column prop="totalAmount" label="预估费用" min-width="120" align="right">
            <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
          </el-table-column>
          <el-table-column prop="auditResult" label="审批结果" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="row.auditResult === 1 ? 'success' : 'danger'" size="small">
                {{ row.auditResult === 1 ? '同意' : '驳回' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="auditOpinion" label="审批意见" min-width="160" show-overflow-tooltip />
          <el-table-column prop="auditTime" label="审批时间" min-width="170">
            <template #default="{ row }">{{ formatDateTime(row.auditTime, 'YYYY-MM-DD HH:mm') }}</template>
          </el-table-column>
        </el-table>
        <div class="pagination">
          <el-pagination
            v-model:current-page="travelPagination.page"
            v-model:page-size="travelPagination.size"
            :total="travelPagination.total"
            :page-sizes="[5, 10, 20]"
            layout="total, prev, pager, next"
            @current-change="loadTravelData"
            @size-change="loadTravelData"
          />
        </div>
      </el-tab-pane>

      <!-- 报销申请历史 -->
      <el-tab-pane label="报销申请" name="bill">
        <el-table :data="billData" border stripe v-loading="billLoading" max-height="400">
          <el-table-column prop="billNo" label="报销单号" min-width="160" />
          <el-table-column prop="empName" label="申请人" min-width="100" />
          <el-table-column prop="totalAmount" label="报销金额" min-width="120" align="right">
            <template #default="{ row }"><span class="money">¥{{ row.totalAmount?.toLocaleString() }}</span></template>
          </el-table-column>
          <el-table-column prop="auditResult" label="审批结果" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="row.auditResult === 1 ? 'success' : 'danger'" size="small">
                {{ row.auditResult === 1 ? '同意' : '驳回' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="auditOpinion" label="审批意见" min-width="160" show-overflow-tooltip />
          <el-table-column prop="auditTime" label="审批时间" min-width="170">
            <template #default="{ row }">{{ formatDateTime(row.auditTime, 'YYYY-MM-DD HH:mm') }}</template>
          </el-table-column>
        </el-table>
        <div class="pagination">
          <el-pagination
            v-model:current-page="billPagination.page"
            v-model:page-size="billPagination.size"
            :total="billPagination.total"
            :page-sizes="[5, 10, 20]"
            layout="total, prev, pager, next"
            @current-change="loadBillData"
            @size-change="loadBillData"
          />
        </div>
      </el-tab-pane>
    </el-tabs>
    <template #footer>
      <el-button @click="handleClose">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { getAuditedList } from '@/api/audit'
import { formatDateTime } from '@/utils'

const props = defineProps({
  modelValue: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const visible = ref(false)
const activeTab = ref('travel')
const travelLoading = ref(false)
const billLoading = ref(false)
let isMounted = true

const travelData = ref([])
const billData = ref([])
const travelPagination = ref({ page: 1, size: 5, total: 0 })
const billPagination = ref({ page: 1, size: 5, total: 0 })

watch(() => props.modelValue, (val) => {
  visible.value = val
  if (val) {
    isMounted = true
    loadTravelData()
  }
})

watch(visible, (val) => {
  emit('update:modelValue', val)
})

const loadTravelData = async () => {
  travelLoading.value = true
  try {
    const res = await getAuditedList({ bizType: 2, page: travelPagination.value.page, size: travelPagination.value.size })
    if (isMounted) {
      travelData.value = Array.isArray(res.data) ? res.data : []
      travelPagination.value.total = res.total || 0
      travelPagination.value.page = res.current || 1
      travelPagination.value.size = res.size || 5
    }
  } catch { if (isMounted) travelData.value = [] }
  finally { if (isMounted) travelLoading.value = false }
}

const loadBillData = async () => {
  billLoading.value = true
  try {
    const res = await getAuditedList({ bizType: 1, page: billPagination.value.page, size: billPagination.value.size })
    if (isMounted) {
      billData.value = Array.isArray(res.data) ? res.data : []
      billPagination.value.total = res.total || 0
      billPagination.value.page = res.current || 1
      billPagination.value.size = res.size || 5
    }
  } catch { if (isMounted) billData.value = [] }
  finally { if (isMounted) billLoading.value = false }
}

watch(activeTab, (tab) => {
  if (tab === 'travel') loadTravelData()
  else if (tab === 'bill') loadBillData()
})

const handleClose = () => {
  isMounted = false
  visible.value = false
}
</script>

<style lang="scss" scoped>
.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
.money { color: #f56c6c; font-weight: 600; }
</style>
