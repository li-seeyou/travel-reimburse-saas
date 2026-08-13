<template>
  <div class="operation-timeline">
    <div class="timeline-title">
      <el-icon><Clock /></el-icon>
      <span>操作记录</span>
      <el-tag v-if="nodes && nodes.length" size="small" type="info" effect="plain" style="margin-left:8px">
        共 {{ nodes.length }} 条
      </el-tag>
    </div>

    <el-empty v-if="!nodes || nodes.length === 0" description="暂无操作记录" :image-size="80" />

    <el-timeline v-else>
      <el-timeline-item
        v-for="node in nodes"
        :key="node.nodeId"
        :type="getType(node)"
        :timestamp="formatDateTime(node.occurTime, 'YYYY-MM-DD HH:mm:ss')"
        placement="top"
        :hollow="node.act === 'SUBMIT'"
        size="normal"
      >
        <div class="op-head">
          <span class="op-action" :class="`op-${node.act}`">
            <el-icon class="op-icon"><component :is="getIcon(node)" /></el-icon>
            {{ node.actName }}
          </span>
          <span class="op-operator">{{ node.operatorName }}（{{ node.operatorRoleName || operatorRoleLabel(node.operatorRole) }}）</span>
          <span v-if="isPay(node) && node.amount" class="op-amount">¥{{ formatMoney(node.amount) }}</span>
        </div>
        <div v-if="node.comment" class="op-comment">{{ node.comment }}</div>
        <div v-if="isPay(node) && node.channel" class="op-channel">渠道：{{ node.channel }}</div>
        <div v-if="isPay(node) && node.payStatus" class="op-pay-status">
          <el-tag :type="payStatusType(node.payStatus)" size="small">{{ payStatusLabel(node.payStatus) }}</el-tag>
        </div>
      </el-timeline-item>
    </el-timeline>
  </div>
</template>

<script setup>
import { Clock, Document, CircleCheck, CircleClose, Money, Upload, Edit } from '@element-plus/icons-vue'
import { formatDateTime, formatMoney } from '@/utils'

defineProps({
  nodes: {
    type: Array,
    default: () => []
  }
})

const roleNameMap = {
  EMPLOYEE: '申请人',
  DEPT_MANAGER: '部门主管',
  FINANCE: '财务',
  ENTERPRISE_ADMIN: '企业管理员',
  PLATFORM_ADMIN: '平台管理员'
}
function operatorRoleLabel(role) {
  if (!role) return ''
  return roleNameMap[role] || role
}

function isPay(node) {
  return node.act === 'PAY' || node.source === 'P'
}

function getIcon(node) {
  switch (node.act) {
    case 'AGREE': return CircleCheck
    case 'REJECT': return CircleClose
    case 'PAY': return Money
    case 'WITHDRAW': return Upload
    case 'MODIFY': return Edit
    case 'SUBMIT':
    default: return Document
  }
}

function getType(node) {
  if (node.act === 'AGREE') return 'success'
  if (node.act === 'REJECT') return 'danger'
  if (node.act === 'PAY') {
    if (node.payStatus === 'FAILED') return 'danger'
    if (node.payStatus === 'SUCCESS') return 'success'
    return 'warning'
  }
  return 'primary'
}

function payStatusLabel(status) {
  return {
    SUCCESS: '付款成功',
    FAILED: '付款失败',
    PENDING: '待付款',
    PROCESSING: '付款处理中'
  }[status] || status
}

function payStatusType(status) {
  return {
    SUCCESS: 'success',
    FAILED: 'danger',
    PENDING: 'warning',
    PROCESSING: 'info'
  }[status] || 'info'
}
</script>

<style lang="scss" scoped>
.operation-timeline {
  background: #fff;
  padding: 20px 24px;
  border-radius: 6px;
}

.timeline-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 600;
  margin-bottom: 20px;
  padding-bottom: 12px;
  border-bottom: 1px solid #ebeef5;
  color: #303133;
}

.op-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 14px;
  line-height: 1.6;
}

.op-action {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-weight: 600;

  &.op-SUBMIT { color: #909399; }
  &.op-AGREE { color: #67c23a; }
  &.op-REJECT { color: #f56c6c; }
  &.op-PAY { color: #e6a23c; }
  &.op-WITHDRAW { color: #909399; }
  &.op-MODIFY { color: #909399; }
}

.op-icon {
  font-size: 14px;
}

.op-operator {
  color: #606266;
}

.op-amount {
  color: #f56c6c;
  font-weight: 600;
  font-size: 15px;
}

.op-comment {
  margin-top: 6px;
  padding: 6px 10px;
  background: #f5f7fa;
  border-left: 3px solid #c0c4cc;
  color: #606266;
  font-size: 13px;
  border-radius: 0 4px 4px 0;
  white-space: pre-wrap;
  word-break: break-word;
}

.op-channel {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}

.op-pay-status {
  margin-top: 4px;
}
</style>