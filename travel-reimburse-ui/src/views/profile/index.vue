<template>
  <div class="page-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="page-header__left">
        <div class="page-header__icon"><el-icon><UserFilled /></el-icon></div>
        <div>
          <div class="page-header__title">个人中心</div>
          <div class="page-header__desc">查看与维护个人信息、登录密码等账户设置</div>
        </div>
      </div>
      <div class="page-header__actions">
        <el-button @click="handleRefresh">
          <el-icon><Refresh /></el-icon><span>刷新</span>
        </el-button>
      </div>
    </div>

    <!-- 用户概览 -->
    <div class="profile-overview">
      <div class="overview-left">
        <div class="avatar-wrap">
          <div class="avatar-circle">{{ userInfo?.empName?.charAt(0) || 'U' }}</div>
          <div class="avatar-badge"><el-icon><Check /></el-icon></div>
        </div>
        <div class="user-info">
          <div class="user-name">{{ userInfo?.empName || '未登录' }}</div>
          <div class="user-tags">
            <span class="role-tag">
              <el-icon><User /></el-icon>{{ userInfo?.roleName || '普通用户' }}
            </span>
            <span class="tenant-tag">
              <el-icon><OfficeBuilding /></el-icon>{{ userInfo?.tenantName || '平台用户' }}
            </span>
          </div>
        </div>
      </div>
      <div class="overview-right">
        <div class="stat-item">
          <div class="stat-value">{{ userInfo?.phone?.slice(-4) || '****' }}</div>
          <div class="stat-label">手机尾号</div>
        </div>
        <div class="stat-divider"></div>
        <div class="stat-item">
          <div class="stat-value text-success" v-if="userInfo?.status === 1">在职</div>
          <div class="stat-value text-muted" v-else>—</div>
          <div class="stat-label">账户状态</div>
        </div>
      </div>
    </div>

    <!-- 设置 Tabs -->
    <div class="settings-card">
      <el-tabs v-model="activeTab" class="settings-tabs">
        <!-- 基本信息 -->
        <el-tab-pane label="基本信息" name="info">
          <div class="tab-pane-content">
            <div class="section-header">
              <el-icon><Document /></el-icon>
              <span class="section-title">个人信息</span>
            </div>
            <el-form :model="profileForm" label-width="100px" class="profile-form">
              <el-row :gutter="24">
                <el-col :span="12">
                  <el-form-item label="姓名">
                    <el-input v-model="profileForm.empName" placeholder="请输入姓名" maxlength="20" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="手机号">
                    <el-input v-model="profileForm.phone" placeholder="请输入手机号" maxlength="11" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="银行卡号">
                    <el-input v-model="profileForm.bankCardNo" placeholder="请输入银行卡号" maxlength="19" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="开户银行">
                    <el-input v-model="profileForm.bankName" placeholder="请输入开户银行" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="角色">
                    <span class="info-pill"><el-icon><User /></el-icon>{{ userInfo?.roleName || '-' }}</span>
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="所属企业">
                    <span class="info-pill"><el-icon><OfficeBuilding /></el-icon>{{ userInfo?.tenantName || '平台用户' }}</span>
                  </el-form-item>
                </el-col>
              </el-row>
              <el-form-item>
                <el-button type="primary" :loading="profileLoading" @click="handleSaveProfile">
                  <el-icon><Check /></el-icon><span>保存修改</span>
                </el-button>
                <el-button @click="handleResetProfile">
                  <el-icon><RefreshLeft /></el-icon><span>重置</span>
                </el-button>
              </el-form-item>
            </el-form>
          </div>
        </el-tab-pane>

        <!-- 修改密码 -->
        <el-tab-pane label="修改密码" name="password">
          <div class="tab-pane-content">
            <div class="section-header">
              <el-icon><Lock /></el-icon>
              <span class="section-title">修改密码</span>
            </div>
            <div class="warning-note">
              <el-icon><InfoFilled /></el-icon>
              为保障账户安全，请定期更换密码；修改成功后需重新登录
            </div>
            <el-form
              ref="formRef"
              :model="passwordForm"
              :rules="rules"
              label-width="110px"
              class="password-form"
              status-icon
            >
              <el-form-item label="当前密码" prop="oldPassword">
                <el-input
                  v-model="passwordForm.oldPassword"
                  type="password"
                  placeholder="请输入当前密码"
                  show-password
                >
                  <template #prefix><el-icon><Key /></el-icon></template>
                </el-input>
              </el-form-item>

              <el-form-item label="新密码" prop="newPassword">
                <el-input
                  v-model="passwordForm.newPassword"
                  type="password"
                  placeholder="请输入新密码（至少6位）"
                  show-password
                >
                  <template #prefix><el-icon><Lock /></el-icon></template>
                </el-input>
                <div class="password-strength" v-if="passwordForm.newPassword">
                  <span class="strength-label">密码强度：</span>
                  <el-progress
                    :percentage="passwordStrength"
                    :color="strengthColor"
                    :show-text="false"
                    class="strength-bar"
                  />
                  <span class="strength-text" :style="{ color: strengthColor }">{{ strengthText }}</span>
                </div>
              </el-form-item>

              <el-form-item label="确认密码" prop="confirmPassword">
                <el-input
                  v-model="passwordForm.confirmPassword"
                  type="password"
                  placeholder="请再次输入新密码"
                  show-password
                >
                  <template #prefix><el-icon><Unlock /></el-icon></template>
                </el-input>
              </el-form-item>

              <el-form-item>
                <el-button type="primary" :loading="loading" @click="handleSubmit">
                  <el-icon v-if="!loading"><Check /></el-icon><span>确认修改</span>
                </el-button>
                <el-button @click="handleResetPassword">
                  <el-icon><RefreshRight /></el-icon><span>重置</span>
                </el-button>
              </el-form-item>
            </el-form>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { changePassword, updateProfile } from '@/api/user'
import {
  UserFilled, Refresh, RefreshLeft, Check, User, OfficeBuilding,
  Document, InfoFilled, Lock, Key, Unlock, RefreshRight
} from '@element-plus/icons-vue'

const userStore = useUserStore()
const userInfo = computed(() => userStore.userInfo)

const activeTab = ref('info')
const formRef = ref(null)
const loading = ref(false)
const profileLoading = ref(false)

const profileForm = reactive({
  empName: '',
  phone: '',
  bankCardNo: '',
  bankName: ''
})

const originalProfile = { empName: '', phone: '', bankCardNo: '', bankName: '' }

onMounted(async () => {
  if (!userStore.userInfo) {
    await userStore.getUserInfo()
  }
  syncProfileFromStore()
})

const syncProfileFromStore = () => {
  const info = userStore.userInfo
  if (info) {
    profileForm.empName = info.empName || ''
    profileForm.phone = info.phone || ''
    profileForm.bankCardNo = info.bankCardNo || ''
    profileForm.bankName = info.bankName || ''
    Object.assign(originalProfile, profileForm)
  }
}

const handleRefresh = async () => {
  await userStore.getUserInfo()
  syncProfileFromStore()
  ElMessage.success('已刷新')
}

const handleSaveProfile = async () => {
  profileLoading.value = true
  try {
    await updateProfile({
      empName: profileForm.empName,
      phone: profileForm.phone,
      bankCardNo: profileForm.bankCardNo,
      bankName: profileForm.bankName
    })
    ElMessage.success('个人信息已更新')
    await userStore.getUserInfo()
    syncProfileFromStore()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    profileLoading.value = false
  }
}

const handleResetProfile = () => {
  Object.assign(profileForm, originalProfile)
}

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const passwordStrength = computed(() => {
  const pwd = passwordForm.newPassword
  if (!pwd) return 0
  let s = 0
  if (pwd.length >= 6) s += 25
  if (pwd.length >= 8) s += 15
  if (/[a-z]/.test(pwd) && /[A-Z]/.test(pwd)) s += 20
  if (/\d/.test(pwd)) s += 20
  if (/[!@#$%^&*(),.?":{}|<>]/.test(pwd)) s += 20
  return Math.min(s, 100)
})

const strengthColor = computed(() => {
  const s = passwordStrength.value
  if (s < 30) return '#ef4444'
  if (s < 60) return '#f59e0b'
  if (s < 80) return '#10b981'
  return '#5b6bf5'
})

const strengthText = computed(() => {
  const s = passwordStrength.value
  if (s < 30) return '弱'
  if (s < 60) return '中等'
  if (s < 80) return '良好'
  return '强'
})

const validateConfirmPassword = (rule, value, callback) => {
  if (value !== passwordForm.newPassword) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于6位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' }
  ]
}

const handleSubmit = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    loading.value = true
    await changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功！请使用新密码重新登录')
    handleResetPassword()
    setTimeout(() => { userStore.logout() }, 1500)
  } catch (error) {
    if (error?.message) ElMessage.error(error.message || '修改密码失败，请检查当前密码是否正确')
  } finally {
    loading.value = false
  }
}

const handleResetPassword = () => {
  formRef.value?.resetFields()
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
}
</script>

<style lang="scss" scoped>
@use '@/styles/variables.scss' as *;

.page-container { padding: 0; }

// 用户概览卡
.profile-overview {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 24px 28px;
  margin-bottom: 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}
.overview-left {
  display: flex; align-items: center; gap: 20px; min-width: 0;
}
.avatar-wrap { position: relative; flex-shrink: 0; }
.avatar-circle {
  width: 72px; height: 72px; border-radius: 50%;
  background: linear-gradient(135deg, $brand-primary 0%, $brand-primary-2 100%);
  color: #fff; font-size: 28px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 4px 12px rgba(91, 107, 245, 0.25);
}
.avatar-badge {
  position: absolute; bottom: 0; right: 0;
  width: 22px; height: 22px; border-radius: 50%;
  background: $brand-success; color: #fff;
  display: flex; align-items: center; justify-content: center;
  border: 2px solid #fff; font-size: 12px;
}
.user-info { min-width: 0; }
.user-name { font-size: 20px; font-weight: 600; color: $gray-900; line-height: 1.4; }
.user-tags { display: flex; align-items: center; gap: 8px; margin-top: 8px; flex-wrap: wrap; }
.role-tag, .tenant-tag {
  display: inline-flex; align-items: center; gap: 4px;
  padding: 3px 10px; border-radius: 4px;
  font-size: 12px; font-weight: 500;
  .el-icon { font-size: 12px; }
}
.role-tag { background: rgba(91, 107, 245, 0.1); color: $brand-primary; }
.tenant-tag { background: rgba(245, 158, 11, 0.1); color: $brand-warning; }

.overview-right {
  display: flex; align-items: center; gap: 24px;
  padding-left: 24px; border-left: 1px solid $gray-200;
}
.stat-item { text-align: center; }
.stat-value {
  font-size: 20px; font-weight: 700; color: $gray-900;
  line-height: 1.2;
}
.stat-label { font-size: 12px; color: $gray-500; margin-top: 4px; }
.stat-divider { width: 1px; height: 32px; background: $gray-200; }

// 设置 Tabs 卡
.settings-card {
  background: #fff;
  border-radius: $radius-md;
  box-shadow: $shadow-card;
  padding: 0 24px 8px;
}
.settings-tabs {
  :deep(.el-tabs__header) { margin: 0; }
  :deep(.el-tabs__nav-wrap::after) { height: 1px; background: $gray-100; }
  :deep(.el-tabs__item) {
    height: 52px; line-height: 52px; font-size: 15px; font-weight: 500;
    color: $gray-600;
    &.is-active { color: $brand-primary; font-weight: 600; }
  }
  :deep(.el-tabs__active-bar) {
    height: 3px; border-radius: 3px;
    background: linear-gradient(90deg, $brand-primary, $brand-primary-2);
  }
  :deep(.el-tabs__content) { padding: 0; }
}

.tab-pane-content { padding: 24px 0 12px; }

.section-header {
  display: flex; align-items: center; gap: 8px;
  margin-bottom: 20px;
  padding-bottom: 14px;
  border-bottom: 1px solid $gray-100;
  &::before {
    content: ''; width: 3px; height: 16px;
    background: linear-gradient(180deg, $brand-primary, $brand-primary-2);
    border-radius: 2px;
  }
  .el-icon { color: $brand-primary; font-size: 16px; }
}
.section-title { font-size: 15px; font-weight: 600; color: $gray-900; }

.info-pill {
  display: inline-flex; align-items: center; gap: 4px;
  padding: 4px 12px; border-radius: 4px;
  background: $gray-50; color: $gray-700;
  font-size: 13px; font-weight: 500;
  .el-icon { color: $brand-primary; font-size: 12px; }
}

.profile-form {
  :deep(.el-form-item__label) { color: $gray-700; font-weight: 500; }
}

.warning-note {
  display: flex; align-items: center; gap: 6px;
  background: rgba(245, 158, 11, 0.08);
  border: 1px solid rgba(245, 158, 11, 0.2);
  color: $brand-warning;
  border-radius: $radius-sm;
  padding: 10px 14px;
  font-size: 13px;
  margin-bottom: 20px;
  .el-icon { font-size: 14px; }
}

.password-form {
  max-width: 560px;
  :deep(.el-form-item__label) { color: $gray-700; font-weight: 500; }
  :deep(.el-input__wrapper) { padding: 4px 11px; }
}
.password-strength {
  display: flex; align-items: center; gap: 10px; margin-top: 6px;
}
.strength-label { font-size: 12px; color: $gray-500; }
.strength-bar { width: 140px; }
.strength-text { font-size: 12px; font-weight: 600; }

.text-muted { color: $gray-400; }
.text-success { color: $brand-success; }

@media (max-width: 768px) {
  .profile-overview { flex-direction: column; align-items: flex-start; }
  .overview-right { padding-left: 0; border-left: none; border-top: 1px solid $gray-200; padding-top: 16px; width: 100%; }
}
</style>
