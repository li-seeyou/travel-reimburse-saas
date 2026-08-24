<template>
  <div class="login-page">
    <!-- 动态背景层 -->
    <div class="bg-gradient"></div>
    <div class="bg-blob blob-1"></div>
    <div class="bg-blob blob-2"></div>
    <div class="bg-blob blob-3"></div>

    <!-- 粒子层 -->
    <canvas ref="particleCanvas" class="particle-canvas"></canvas>

    <!-- 光线拖尾层 -->
    <div class="light-streaks">
      <div class="streak streak-1"></div>
      <div class="streak streak-2"></div>
      <div class="streak streak-3"></div>
    </div>

    <!-- 主容器：左品牌区 + 右登录卡片 -->
    <div class="login-layout">
      <!-- 左侧品牌展示（桌面端） -->
      <div class="brand-pane">
        <div class="brand-inner">
          <div class="brand-logo-wrap">
            <div class="brand-logo">
                <div class="logo-glow"></div>
                <svg width="36" height="36" viewBox="0 0 36 36" fill="none">
                  <path d="M18 3L32 10V26L18 33L4 26V10L18 3Z" fill="rgba(255,255,255,0.2)" stroke="rgba(255,255,255,0.6)" stroke-width="1.5"/>
                  <path d="M18 10L26 14.5V23.5L18 28L10 23.5V14.5L18 10Z" fill="rgba(255,255,255,0.4)"/>
                  <path d="M14 18L18 20.5L22 18L18 15.5L14 18Z" fill="white"/>
                </svg>
                <span class="brand-name">云途智报</span>
              </div>
          </div>

          <div class="brand-hero">
            <h1 class="hero-title">让差旅报销<br><span class="hero-highlight">更简单高效</span></h1>
            <p class="hero-desc">企业差旅报销 SaaS 一站式管控平台，覆盖申请-审批-报销-付款全链路数字化管理。</p>
          </div>

          <div class="brand-features">
            <div v-for="feat in features" :key="feat.label" class="feat-card">
              <div class="feat-icon" :style="{ background: feat.bg }">
                <el-icon :style="{ color: feat.color }"><component :is="feat.icon" /></el-icon>
              </div>
              <div class="feat-text">
                <strong>{{ feat.title }}</strong>
                <span>{{ feat.label }}</span>
              </div>
            </div>
          </div>
        </div>

        <div class="brand-footer">
          <span>© {{ new Date().getFullYear() }} 云途智报 · 企业差旅报销 SaaS</span>
        </div>
      </div>

      <!-- 右侧登录卡片 -->
      <div class="login-pane">
        <div class="login-card">
          <div class="card-body">
            <div class="card-logo">
              <svg width="28" height="28" viewBox="0 0 36 36" fill="none">
                <path d="M18 3L32 10V26L18 33L4 26V10L18 3Z" fill="rgba(102,126,234,0.15)" stroke="#667eea" stroke-width="1.5"/>
                <path d="M18 10L26 14.5V23.5L18 28L10 23.5V14.5L18 10Z" fill="rgba(102,126,234,0.3)"/>
                <path d="M14 18L18 20.5L22 18L18 15.5L14 18Z" fill="#667eea"/>
              </svg>
              <span class="card-logo-text">云途智报</span>
            </div>

            <h2 class="card-title">欢迎回来</h2>
            <p class="card-subtitle">登录您的账户以继续使用</p>

            <el-form
              ref="loginFormRef"
              :model="loginForm"
              :rules="loginRules"
              class="login-form"
              @submit.prevent="handleLogin"
            >
              <!-- 手机号 -->
              <div class="form-field" :class="{ 'is-focused': focusedField === 'phone', 'is-filled': loginForm.phone }">
                <label class="field-label">手机号</label>
                <div class="field-input-wrap">
                  <el-icon class="field-pre-icon"><Phone /></el-icon>
                  <input
                    v-model="loginForm.phone"
                    class="field-input"
                    type="tel"
                    placeholder="请输入手机号"
                    maxlength="11"
                    autocomplete="tel"
                    @focus="focusedField = 'phone'"
                    @blur="focusedField = ''"
                  />
                </div>
              </div>

              <!-- 验证码登录 -->
              <template v-if="loginType === 'code'">
                <div class="form-field" :class="{ 'is-focused': focusedField === 'code', 'is-filled': loginForm.code }">
                  <label class="field-label">验证码</label>
                  <div class="field-input-wrap">
                    <el-icon class="field-pre-icon"><Key /></el-icon>
                    <input
                      v-model="loginForm.code"
                      class="field-input"
                      type="text"
                      placeholder="请输入验证码"
                      maxlength="6"
                      autocomplete="one-time-code"
                      @focus="focusedField = 'code'"
                      @blur="focusedField = ''"
                    />
                    <button
                      type="button"
                      class="code-btn"
                      :class="{ 'is-counting': codeTimer > 0 }"
                      :disabled="codeTimer > 0 || !validatePhone(loginForm.phone)"
                      @click="sendCode"
                    >
                      {{ codeTimer > 0 ? `${codeTimer}s` : '获取验证码' }}
                    </button>
                  </div>
                </div>
              </template>

              <!-- 密码登录 -->
              <template v-else>
                <div class="form-field" :class="{ 'is-focused': focusedField === 'password', 'is-filled': loginForm.password }">
                  <label class="field-label">密码</label>
                  <div class="field-input-wrap">
                    <el-icon class="field-pre-icon"><Lock /></el-icon>
                    <input
                      v-model="loginForm.password"
                      class="field-input"
                      :type="showPassword ? 'text' : 'password'"
                      placeholder="请输入密码"
                      autocomplete="current-password"
                      @focus="focusedField = 'password'"
                      @blur="focusedField = ''"
                    />
                    <button type="button" class="eye-btn" @click="showPassword = !showPassword">
                      <el-icon>
                        <View v-if="showPassword" />
                        <Hide v-else />
                      </el-icon>
                    </button>
                  </div>
                </div>
              </template>

              <!-- 切换登录方式 -->
              <div class="form-options">
                <button type="button" class="switch-btn" @click="toggleLoginType">
                  <el-icon><Switch /></el-icon>
                  <span>{{ loginType === 'code' ? '密码登录' : '验证码登录' }}</span>
                </button>
              </div>

              <!-- 登录按钮 -->
              <button type="submit" class="login-submit-btn" :class="{ 'is-loading': loading }" :disabled="loading">
                <span v-if="!loading" class="btn-text">登 录</span>
                <span v-else class="btn-loading">
                  <span class="dot"></span>
                  <span class="dot"></span>
                  <span class="dot"></span>
                </span>
              </button>
            </el-form>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { sendCode as sendCodeApi } from '@/api/user'
import { validatePhone } from '@/utils'
import {
  Phone, Lock, Key, View, Hide, Switch,
  Coin, Document, Lightning, TrendCharts, Check
} from '@element-plus/icons-vue'

const router = useRouter()
const userStore = useUserStore()

const loginFormRef = ref(null)
const loading = ref(false)
const loginType = ref('password')
const codeTimer = ref(0)
const showPassword = ref(false)
const focusedField = ref('')
const particleCanvas = ref(null)
let animationFrameId = null

const loginForm = reactive({
  phone: '',
  password: '',
  code: ''
})

const loginRules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { validator: (rule, value, callback) => {
      if (!validatePhone(value)) {
        callback(new Error('请输入正确的手机号'))
      } else {
        callback()
      }
    }, trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于6位', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { len: 6, message: '验证码为6位数字', trigger: 'blur' }
  ]
}

const features = [
  { icon: 'TrendCharts', title: '智能分析', label: '多维数据报表，洞察费用趋势', bg: 'rgba(102,126,234,0.12)', color: '#667eea' },
  { icon: 'Lightning',   title: '高效审批', label: '移动审批流程，秒批不等待', bg: 'rgba(79,172,254,0.12)',  color: '#4facfe' },
  { icon: 'Coin',        title: '精准预算', label: '部门预算管控，超支预警提醒', bg: 'rgba(250,112,154,0.12)', color: '#fa709a' },
  { icon: 'Check',       title: '合规透明', label: '全流程线上化，财务合规透明', bg: 'rgba(103,194,58,0.12)',  color: '#67c23a' },
]

// 粒子动画
let particles = []
const PARTICLE_COUNT = 60

function initParticles(canvas) {
  const ctx = canvas.getContext('2d')
  canvas.width = window.innerWidth
  canvas.height = window.innerHeight
  particles = []
  for (let i = 0; i < PARTICLE_COUNT; i++) {
    particles.push({
      x: Math.random() * canvas.width,
      y: Math.random() * canvas.height,
      r: Math.random() * 1.5 + 0.5,
      speed: Math.random() * 0.4 + 0.1,
      opacity: Math.random() * 0.5 + 0.15,
      drift: (Math.random() - 0.5) * 0.2
    })
  }
}

function drawParticles() {
  const canvas = particleCanvas.value
  if (!canvas) return
  const ctx = canvas.getContext('2d')
  ctx.clearRect(0, 0, canvas.width, canvas.height)
  particles.forEach(p => {
    p.y -= p.speed
    p.x += p.drift
    if (p.y < -10) {
      p.y = canvas.height + 10
      p.x = Math.random() * canvas.width
    }
    if (p.x < -10) p.x = canvas.width + 10
    if (p.x > canvas.width + 10) p.x = -10
    ctx.beginPath()
    ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2)
    ctx.fillStyle = `rgba(165,180,252,${p.opacity})`
    ctx.fill()
  })
  animationFrameId = requestAnimationFrame(drawParticles)
}

onMounted(() => {
  if (particleCanvas.value) {
    initParticles(particleCanvas.value)
    drawParticles()
    window.addEventListener('resize', () => {
      if (particleCanvas.value) {
        particleCanvas.value.width = window.innerWidth
        particleCanvas.value.height = window.innerHeight
      }
    })
  }
})

onUnmounted(() => {
  if (animationFrameId) cancelAnimationFrame(animationFrameId)
})

const toggleLoginType = () => {
  loginType.value = loginType.value === 'code' ? 'password' : 'code'
  loginFormRef.value?.clearValidate()
}

const sendCode = async () => {
  if (!validatePhone(loginForm.phone)) {
    ElMessage.warning('请输入正确的手机号')
    return
  }
  try {
    await sendCodeApi(loginForm.phone)
    ElMessage.success('验证码已发送')
    codeTimer.value = 60
    const timer = setInterval(() => {
      codeTimer.value--
      if (codeTimer.value <= 0) clearInterval(timer)
    }, 1000)
  } catch (error) {
    console.error(error)
  }
}

const handleLogin = async () => {
  try {
    await loginFormRef.value.validate()
    loading.value = true
    const data = loginType.value === 'code'
      ? { phone: loginForm.phone, code: loginForm.code }
      : { phone: loginForm.phone, password: loginForm.password }
    const result = await userStore.login(data)
    ElMessage.success('登录成功')
    await router.push('/')
  } catch (error) {
    console.error('登录失败:', error)
  } finally {
    loading.value = false
  }
}
</script>

<style lang="scss" scoped>
// ── 页面背景 ──
.login-page {
  position: relative;
  width: 100%;
  min-height: 100vh;
  overflow: hidden;
  background: #0f0c29;
}

// 渐变底色
.bg-gradient {
  position: fixed; inset: 0;
  background: linear-gradient(135deg, #0f0c29 0%, #302b63 50%, #24243e 100%);
  z-index: 0;
}

// 三块动态浮球（参考 dribbble 高端登录页做法）
@mixin blob($size, $blur, $x, $y, $duration, $delay, $color) {
  content: '';
  position: absolute;
  width: $size; height: $size;
  background: radial-gradient(circle, $color, transparent 70%);
  border-radius: 50%;
  filter: blur($blur);
  top: $y; left: $x;
  animation: float $duration infinite alternate;
  animation-delay: $delay;
  pointer-events: none;
}
.bg-blob { position: fixed; z-index: 2; }
.blob-1 { @include blob(600px, 80px, -10%,  -10%, 12s, 0s,   rgba(102,126,234,0.35)); }
.blob-2 { @include blob(500px, 70px,  60%,  60%, 10s, 2s,   rgba(118,75,162,0.3));  }
.blob-3 { @include blob(450px, 60px,  80%, -5%,  14s, 1s,   rgba(79,172,254,0.2));  }

@keyframes float {
  from { transform: translate(0, 0) scale(1); }
  to   { transform: translate(40px, 30px) scale(1.08); }
}

// ── 粒子画布层 ──
.particle-canvas {
  position: fixed; inset: 0;
  z-index: 3;
  pointer-events: none;
  opacity: 0.7;
}

// ── 光线拖尾 ──
.light-streaks {
  position: fixed; inset: 0;
  z-index: 4;
  pointer-events: none;
  overflow: hidden;
}

.streak {
  position: absolute;
  width: 500px;
  height: 1px;
  top: 50%;
  left: 50%;
  background: linear-gradient(90deg, transparent, rgba(165,180,252,0.4), transparent);
  opacity: 0;
  transform-origin: left center;

  &-1 {
    transform: translate(-50%, -50%) rotate(25deg);
    animation: streakMove 8s linear infinite;
  }
  &-2 {
    width: 400px;
    transform: translate(-50%, -50%) rotate(-35deg);
    animation: streakMove 12s linear infinite;
    animation-delay: -4s;
  }
  &-3 {
    width: 600px;
    transform: translate(-50%, -50%) rotate(60deg);
    animation: streakMove 15s linear infinite;
    animation-delay: -8s;
  }
}

@keyframes streakMove {
  0%   { opacity: 0; transform: translateX(-100%) rotate(var(--angle, 25deg)); }
  10%  { opacity: 0.6; }
  90%  { opacity: 0.6; }
  100% { opacity: 0; transform: translateX(100vw) rotate(var(--angle, 25deg)); }
}

// ── Logo 呼吸光晕 ──
.brand-logo {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  position: relative;
}
.logo-glow {
  position: absolute;
  width: 52px; height: 52px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(102,126,234,0.5), transparent 70%);
  top: 50%; left: 0;
  transform: translateY(-50%);
  animation: logoGlow 3s ease-in-out infinite;
  pointer-events: none;
  z-index: -1;
}
@keyframes logoGlow {
  0%, 100% { transform: translateY(-50%) scale(1);   opacity: 0.4; }
  50%       { transform: translateY(-50%) scale(1.4); opacity: 0.8; }
}

// ── 主布局 ──
.login-layout {
  position: relative;
  z-index: 2;
  display: flex;
  min-height: 100vh;
}

// ── 左侧品牌区 ──
.brand-pane {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 60px 60px 40px;
  background: linear-gradient(135deg, rgba(102,126,234,0.15), rgba(118,75,162,0.08));
  backdrop-filter: blur(1px);
  border-right: 1px solid rgba(255,255,255,0.06);
  overflow: hidden;
}

.brand-inner {
  max-width: 480px;
}

.brand-logo-wrap { margin-bottom: 48px; }

.brand-hero { margin-bottom: 44px; }
.hero-title {
  font-size: 40px;
  font-weight: 800;
  color: #fff;
  line-height: 1.25;
  margin-bottom: 20px;
  letter-spacing: -0.5px;
}
.hero-highlight {
  background: linear-gradient(90deg, #4facfe, #667eea);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}
.hero-desc {
  font-size: 15px;
  color: rgba(255,255,255,0.55);
  line-height: 1.75;
  max-width: 380px;
}

.brand-features {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}
.feat-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  background: rgba(255,255,255,0.06);
  border: 1px solid rgba(255,255,255,0.08);
  border-radius: 12px;
  backdrop-filter: blur(8px);
  transition: background 0.25s, transform 0.25s;
  &:hover {
    background: rgba(255,255,255,0.1);
    transform: translateY(-2px);
  }
}
.feat-icon {
  width: 36px; height: 36px;
  border-radius: 9px;
  display: flex; align-items: center; justify-content: center; flex-shrink: 0;
  .el-icon { font-size: 18px; }
}
.feat-text {
  display: flex; flex-direction: column; gap: 1px;
  strong { font-size: 13px; font-weight: 600; color: rgba(255,255,255,0.9); }
  span   { font-size: 11px; color: rgba(255,255,255,0.45); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
}

.brand-footer {
  margin-top: auto;
  padding-top: 32px;
  font-size: 12px;
  color: rgba(255,255,255,0.25);
}

// ── 右侧登录面板 ──
.login-pane {
  width: 480px;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 32px;
  flex-shrink: 0;
}

.login-card {
  width: 100%;
  max-width: 400px;
  background: rgba(255,255,255,0.06);
  border: 1px solid rgba(255,255,255,0.1);
  border-radius: 24px;
  backdrop-filter: blur(24px);
  box-shadow: 0 24px 60px rgba(0,0,0,0.35), 0 0 0 1px rgba(255,255,255,0.05) inset;
  overflow: hidden;
}


.card-body {
  padding: 36px 36px 40px;
}

.card-logo {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 28px;
}
.card-logo-text {
  font-size: 16px;
  font-weight: 700;
  color: rgba(255,255,255,0.85);
  letter-spacing: 1px;
}

.card-title {
  font-size: 26px;
  font-weight: 700;
  color: #fff;
  margin-bottom: 6px;
  letter-spacing: -0.3px;
}
.card-subtitle {
  font-size: 13px;
  color: rgba(255,255,255,0.45);
  margin-bottom: 32px;
}

// ── 表单字段 ──
.login-form { display: flex; flex-direction: column; gap: 20px; }

.form-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  .field-label {
    font-size: 13px;
    font-weight: 500;
    color: rgba(255,255,255,0.6);
    transition: color 0.2s;
  }
  &.is-focused .field-label { color: rgba(255,255,255,0.9); }
}

.field-input-wrap {
  position: relative;
  display: flex;
  align-items: center;
}

.field-pre-icon {
  position: absolute;
  left: 14px;
  font-size: 16px;
  color: rgba(255,255,255,0.3);
  z-index: 1;
  pointer-events: none;
  transition: color 0.2s;
}
.form-field.is-focused .field-pre-icon { color: rgba(255,255,255,0.7); }

.field-input {
  width: 100%;
  height: 50px;
  background: rgba(255,255,255,0.07);
  border: 1px solid rgba(255,255,255,0.1);
  border-radius: 12px;
  padding: 0 14px 0 42px;
  font-size: 15px;
  color: #fff;
  outline: none;
  transition: background 0.2s, border-color 0.2s, box-shadow 0.2s;
  box-sizing: border-box;

  &::placeholder { color: rgba(255,255,255,0.25); }
  &:focus {
    background: rgba(255,255,255,0.1);
    border-color: rgba(102,126,234,0.6);
    box-shadow: 0 0 0 3px rgba(102,126,234,0.15);
  }
}

// 验证码按钮
.code-btn {
  position: absolute;
  right: 6px;
  height: 38px;
  padding: 0 14px;
  background: rgba(102,126,234,0.25);
  border: 1px solid rgba(102,126,234,0.35);
  border-radius: 8px;
  font-size: 12px;
  color: #a5b4fc;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.2s;
  &:hover:not(:disabled) { background: rgba(102,126,234,0.4); color: #fff; }
  &:disabled { opacity: 0.5; cursor: not-allowed; }
  &.is-counting { background: rgba(255,255,255,0.06); border-color: rgba(255,255,255,0.08); color: rgba(255,255,255,0.35); }
}

// 密码眼睛按钮
.eye-btn {
  position: absolute;
  right: 12px;
  background: transparent;
  border: none;
  cursor: pointer;
  color: rgba(255,255,255,0.35);
  display: flex; align-items: center;
  transition: color 0.2s;
  padding: 4px;
  &:hover { color: rgba(255,255,255,0.7); }
  .el-icon { font-size: 16px; }
}

// 切换登录方式
.form-options { display: flex; justify-content: flex-end; }
.switch-btn {
  display: flex; align-items: center; gap: 5px;
  background: transparent;
  border: none;
  cursor: pointer;
  font-size: 13px;
  color: rgba(255,255,255,0.45);
  transition: color 0.2s;
  padding: 4px 0;
  &:hover { color: rgba(102,126,234,0.9); }
  .el-icon { font-size: 13px; }
}

// ── 登录主按钮 ──
.login-submit-btn {
  width: 100%;
  height: 52px;
  background: linear-gradient(135deg, #667eea, #764ba2);
  border: none;
  border-radius: 12px;
  font-size: 16px;
  font-weight: 600;
  color: #fff;
  letter-spacing: 4px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: transform 0.2s, box-shadow 0.2s, opacity 0.2s;
  box-shadow: 0 8px 24px rgba(102,126,234,0.35);

  &::before {
    content: '';
    position: absolute; inset: 0;
    background: linear-gradient(135deg, rgba(255,255,255,0.15), transparent);
    opacity: 0;
    transition: opacity 0.2s;
  }

  &:hover:not(:disabled) {
    transform: translateY(-2px);
    box-shadow: 0 12px 32px rgba(102,126,234,0.45);
    &::before { opacity: 1; }
  }
  &:active:not(:disabled) { transform: translateY(0); }
  &:disabled { opacity: 0.6; cursor: not-allowed; }

  &.is-loading .btn-text,
  &.is-loading .btn-loading { display: none; }
}

// loading 点点动画
.btn-loading {
  display: flex; justify-content: center; align-items: center; gap: 6px;
  height: 100%;
}
.dot {
  width: 6px; height: 6px;
  background: #fff;
  border-radius: 50%;
  animation: bounce 1.2s infinite alternate;
  &:nth-child(2) { animation-delay: 0.2s; }
  &:nth-child(3) { animation-delay: 0.4s; }
}
@keyframes bounce {
  from { transform: translateY(0); opacity: 0.6; }
  to   { transform: translateY(-6px); opacity: 1; }
}

// ── 响应式 ──
@media (max-width: 900px) {
  .brand-pane { display: none; }
  .login-pane { width: 100%; }
  .login-card {
    max-width: 420px;
    background: rgba(255,255,255,0.08);
  }
  // 移动端输入框加深一点背景
  .field-input { background: rgba(255,255,255,0.1); }
}

// 超小屏（手机竖屏）
@media (max-width: 479px) {
  .login-container { padding: 16px; }
  .login-card {
    padding: 24px 22px !important;
    max-width: 100%;
  }
  .login-title { font-size: 22px !important; }
  .login-subtitle { font-size: 13px !important; margin-bottom: 22px !important; }
  .field-label { font-size: 12.5px; margin-bottom: 6px; }
  .field-input { font-size: 14px; height: 42px; }
  .login-btn {
    height: 46px !important;
    font-size: 15px !important;
    margin-top: 22px !important;
  }
  .login-options { flex-direction: column; gap: 10px; align-items: stretch; }
  .captcha-btn {
    padding: 0 10px !important;
    font-size: 12px !important;
  }
  .login-footer { font-size: 11px; margin-top: 22px; }
  .lang-switch { top: 12px; right: 12px; }
  .logo-badge { width: 48px !important; height: 48px !important; }
}
</style>
