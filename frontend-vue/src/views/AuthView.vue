<script setup>
import { computed, reactive, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import {
  isValidPassword,
  isValidPatientId,
  isValidPhone,
  parseIdCard,
} from '../utils/validators'

const store = useClinicStore()
const mode = ref('patient') // 'patient' | 'register' | 'admin'
const showPassword = ref(false)
const submitting = ref(false)
const errorMsg = ref('')

const loginForm = reactive({
  pid: '',
  password: '',
})

const regForm = reactive({
  pid: '',
  card: '',
  pname: '',
  sex: 'M',
  phone: '',
  password: '',
})

const cardInfo = computed(() => parseIdCard(regForm.card))

function switchMode(next) {
  mode.value = next
  errorMsg.value = ''
  showPassword.value = false
}

async function handlePatientLogin() {
  if (submitting.value) return
  errorMsg.value = ''
  if (!isValidPatientId(loginForm.pid)) {
    errorMsg.value = '患者 ID 须为 10 位数字'
    return
  }
  if (!isValidPassword(loginForm.password)) {
    errorMsg.value = '请输入至少 4 位密码'
    return
  }
  submitting.value = true
  try {
    await store.loginUser(loginForm.pid, loginForm.password, false)
    showToast(`欢迎回来，${store.state.self?.pname || ''}`, 'success', 2600)
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    submitting.value = false
  }
}

async function handleAdminLogin() {
  if (submitting.value) return
  errorMsg.value = ''
  if (!loginForm.password) {
    errorMsg.value = '请输入院方管理员密码'
    return
  }
  submitting.value = true
  try {
    await store.loginUser('admin', loginForm.password, true)
    showToast('已进入院方管理工作台', 'success', 2600)
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    submitting.value = false
  }
}

async function handleRegister() {
  if (submitting.value) return
  errorMsg.value = ''
  if (!isValidPatientId(regForm.pid)) {
    errorMsg.value = '患者 ID 须为 10 位数字'
    return
  }
  if (!cardInfo.value.valid || !cardInfo.value.adultOk) {
    errorMsg.value = cardInfo.value.message || '请输入有效的 18 位身份 ID'
    return
  }
  if (!regForm.pname.trim() || regForm.pname.length > 20) {
    errorMsg.value = '姓名必填，最多 20 个字符'
    return
  }
  if (!isValidPhone(regForm.phone)) {
    errorMsg.value = '请输入有效的 11 位大陆手机号'
    return
  }
  if (!isValidPassword(regForm.password)) {
    errorMsg.value = '密码须为 4 至 128 位字符'
    return
  }

  submitting.value = true
  try {
    const msg = await store.registerPatient(regForm)
    loginForm.pid = regForm.pid.trim()
    loginForm.password = ''
    mode.value = 'patient'
    showToast(msg || '注册成功，请使用患者 ID 登录', 'success', 4200)
    regForm.card = ''
    regForm.pname = ''
    regForm.phone = ''
    regForm.password = ''
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <div class="auth-shell">
      <section class="auth-brand-panel" aria-label="飞马星球医院门诊服务说明">
        <div class="brand-grid-bg" aria-hidden="true" />
        <div class="brand-content">
          <div class="emblem-row">
            <span class="emblem-box">
              <AppIcon name="medical-cross" :size="18" :stroke-width="2.2" />
            </span>
            <span class="emblem-code">PEGASUS HOSPITAL · OUTPATIENT</span>
          </div>

          <div class="hero-copy">
            <h1 class="hero-title serif">飞马星球医院</h1>
            <p class="hero-subtitle">门诊预约挂号平台</p>
          </div>

          <div class="meta-strip">
            <div class="meta-item">
              <span class="meta-val tabular">30 min</span>
              <span class="meta-key">统一号源时长</span>
            </div>
            <div class="meta-divider" aria-hidden="true" />
            <div class="meta-item">
              <span class="meta-val tabular">UTC+8</span>
              <span class="meta-key">北京时间校验</span>
            </div>
            <div class="meta-divider" aria-hidden="true" />
            <div class="meta-item">
              <span class="meta-val">实时锁定</span>
              <span class="meta-key">防止重复抢号</span>
            </div>
          </div>

          <ol class="guide-list">
            <li>
              <span class="guide-idx mono">01</span>
              <span>实名建档注册，系统依据身份 ID 校验须年满 10 周岁。</span>
            </li>
            <li>
              <span class="guide-idx mono">02</span>
              <span>按科室、日期与专长筛选医生，同一时间段限约 1 个号源。</span>
            </li>
            <li>
              <span class="guide-idx mono">03</span>
              <span>距开诊至少提前 30 分钟可在线取消并实时释放号源。</span>
            </li>
            <li>
              <span class="guide-idx mono">04</span>
              <span>院方入口支持排班维护、XLS 批量导入与月度 PDF 报表导出。</span>
            </li>
          </ol>
        </div>

        <footer class="brand-footer">
          <span>鲲鹏计算 · MySQL / H2 双模式后端</span>
        </footer>
      </section>

      <section class="auth-form-panel card">
        <div class="segmented segmented-full" role="tablist" aria-label="登录与注册方式">
          <button
            type="button"
            role="tab"
            :aria-selected="mode === 'patient'"
            class="segmented-btn"
            :class="{ 'is-active': mode === 'patient' }"
            @click="switchMode('patient')"
          >
            患者登录
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="mode === 'register'"
            class="segmented-btn"
            :class="{ 'is-active': mode === 'register' }"
            @click="switchMode('register')"
          >
            新患者注册
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="mode === 'admin'"
            class="segmented-btn"
            :class="{ 'is-active': mode === 'admin' }"
            @click="switchMode('admin')"
          >
            院方管理
          </button>
        </div>

        <!-- Patient Login -->
        <form v-if="mode === 'patient'" class="auth-form" @submit.prevent="handlePatientLogin">
          <div class="form-heading">
            <h2>患者账号登录</h2>
            <p>使用注册时填写的 10 位患者 ID 登录门诊服务。</p>
          </div>

          <div class="field">
            <label class="field-label" for="login-pid">患者 ID</label>
            <input
              id="login-pid"
              v-model="loginForm.pid"
              type="text"
              inputmode="numeric"
              class="input mono"
              maxlength="10"
              placeholder="10 位数字，例如 1000000001"
              autocomplete="username"
              required
            />
          </div>

          <div class="field">
            <label class="field-label" for="login-pass">登录密码</label>
            <div class="input-group">
              <input
                id="login-pass"
                v-model="loginForm.password"
                :type="showPassword ? 'text' : 'password'"
                class="input has-suffix"
                placeholder="请输入密码（至少 4 位）"
                autocomplete="current-password"
                required
              />
              <button
                type="button"
                class="input-suffix-btn"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <AppIcon :name="showPassword ? 'eye-off' : 'eye'" :size="16" />
              </button>
            </div>
          </div>

          <div v-if="errorMsg" class="callout callout-danger" role="alert">
            <AppIcon name="alert-circle" :size="15" class="callout-icon" />
            <span>{{ errorMsg }}</span>
          </div>

          <button type="submit" class="btn btn-primary btn-lg btn-block" :disabled="submitting">
            <span v-if="submitting" class="spinner" aria-hidden="true" />
            进入预约服务
          </button>

          <p class="form-switch-hint">
            尚未建档？
            <button type="button" class="inline-link" @click="switchMode('register')">
              立即注册患者账号
            </button>
          </p>
        </form>

        <!-- Register -->
        <form v-else-if="mode === 'register'" class="auth-form" @submit.prevent="handleRegister">
          <div class="form-heading">
            <h2>患者实名注册</h2>
            <p>患者 ID 与身份 ID 注册后不可更改，请核对后提交。</p>
          </div>

          <div class="field">
            <label class="field-label" for="reg-pid">患者 ID</label>
            <input
              id="reg-pid"
              v-model="regForm.pid"
              type="text"
              inputmode="numeric"
              class="input mono"
              maxlength="10"
              placeholder="自定义 10 位数字，例如 1000000001"
              required
            />
          </div>

          <div class="field">
            <div class="field-header">
              <label class="field-label" for="reg-card">身份 ID</label>
              <span
                v-if="regForm.card"
                class="id-status tabular"
                :class="cardInfo.valid && cardInfo.adultOk ? 'is-ok' : 'is-bad'"
              >
                {{ cardInfo.message }}
              </span>
            </div>
            <input
              id="reg-card"
              v-model="regForm.card"
              type="text"
              inputmode="numeric"
              class="input mono"
              maxlength="18"
              placeholder="18 位数字，须年满 10 周岁"
              required
            />
          </div>

          <div class="form-row-2">
            <div class="field">
              <label class="field-label" for="reg-name">姓名</label>
              <input
                id="reg-name"
                v-model="regForm.pname"
                type="text"
                class="input"
                maxlength="20"
                placeholder="最多 20 字符"
                required
              />
            </div>

            <div class="field">
              <span class="field-label">性别</span>
              <div class="segmented segmented-full sex-seg" role="radiogroup" aria-label="性别">
                <button
                  type="button"
                  role="radio"
                  :aria-checked="regForm.sex === 'M'"
                  class="segmented-btn"
                  :class="{ 'is-active': regForm.sex === 'M' }"
                  @click="regForm.sex = 'M'"
                >
                  男 (M)
                </button>
                <button
                  type="button"
                  role="radio"
                  :aria-checked="regForm.sex === 'F'"
                  class="segmented-btn"
                  :class="{ 'is-active': regForm.sex === 'F' }"
                  @click="regForm.sex = 'F'"
                >
                  女 (F)
                </button>
              </div>
            </div>
          </div>

          <div class="form-row-2">
            <div class="field">
              <label class="field-label" for="reg-phone">手机号</label>
              <input
                id="reg-phone"
                v-model="regForm.phone"
                type="tel"
                inputmode="numeric"
                class="input mono"
                maxlength="11"
                placeholder="11 位手机号"
                required
              />
            </div>

            <div class="field">
              <label class="field-label" for="reg-pass">登录密码</label>
              <div class="input-group">
                <input
                  id="reg-pass"
                  v-model="regForm.password"
                  :type="showPassword ? 'text' : 'password'"
                  class="input has-suffix"
                  maxlength="128"
                  placeholder="4 至 128 位"
                  required
                />
                <button
                  type="button"
                  class="input-suffix-btn"
                  :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                  @click="showPassword = !showPassword"
                >
                  <AppIcon :name="showPassword ? 'eye-off' : 'eye'" :size="16" />
                </button>
              </div>
            </div>
          </div>

          <div v-if="errorMsg" class="callout callout-danger" role="alert">
            <AppIcon name="alert-circle" :size="15" class="callout-icon" />
            <span>{{ errorMsg }}</span>
          </div>

          <button type="submit" class="btn btn-primary btn-lg btn-block" :disabled="submitting">
            <span v-if="submitting" class="spinner" aria-hidden="true" />
            创建患者账号
          </button>
        </form>

        <!-- Admin Login -->
        <form v-else class="auth-form" @submit.prevent="handleAdminLogin">
          <div class="form-heading">
            <h2>院方管理登录</h2>
            <p>用于医生档案维护、排班发布、批量导入及报表导出。</p>
          </div>

          <div class="admin-account-box">
            <span class="admin-account-icon">
              <AppIcon name="shield" :size="16" />
            </span>
            <div class="admin-account-meta">
              <span class="admin-account-label">固定管理员账号</span>
              <span class="admin-account-id mono">admin</span>
            </div>
            <span class="badge badge-brand">院方权限</span>
          </div>

          <div class="field">
            <label class="field-label" for="admin-pass">管理员密码</label>
            <div class="input-group">
              <input
                id="admin-pass"
                v-model="loginForm.password"
                :type="showPassword ? 'text' : 'password'"
                class="input has-suffix"
                placeholder="请输入院方管理员密码"
                autocomplete="current-password"
                required
              />
              <button
                type="button"
                class="input-suffix-btn"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <AppIcon :name="showPassword ? 'eye-off' : 'eye'" :size="16" />
              </button>
            </div>
          </div>

          <div class="callout callout-neutral">
            <AppIcon name="info" :size="15" class="callout-icon" />
            <span>本地 H2 演示模式默认密码为 <code class="mono">demo2026</code>；RDS 模式请使用环境变量 <code class="mono">FM_ADMIN</code> 设定的密码。</span>
          </div>

          <div v-if="errorMsg" class="callout callout-danger" role="alert">
            <AppIcon name="alert-circle" :size="15" class="callout-icon" />
            <span>{{ errorMsg }}</span>
          </div>

          <button type="submit" class="btn btn-primary btn-lg btn-block" :disabled="submitting">
            <span v-if="submitting" class="spinner" aria-hidden="true" />
            登录管理工作台
          </button>
        </form>
      </section>
    </div>
  </main>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 28px 20px;
}

.auth-shell {
  width: min(1020px, 100%);
  display: grid;
  grid-template-columns: 1.08fr 1fr;
  gap: 20px;
  align-items: stretch;
}

.auth-brand-panel {
  position: relative;
  overflow: hidden;
  background: var(--brand-deep);
  color: var(--ink-on-brand);
  border-radius: 20px;
  padding: 36px 34px 26px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-height: 540px;
  box-shadow: var(--shadow-md);
}

.brand-grid-bg {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.045) 1px, transparent 1px);
  background-size: 36px 36px;
  mask-image: linear-gradient(155deg, rgba(0, 0, 0, 0.75) 0%, transparent 78%);
}

.brand-content {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 26px;
}

.emblem-row {
  display: flex;
  align-items: center;
  gap: 11px;
}

.emblem-box {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: rgba(246, 245, 241, 0.14);
  border: 1px solid rgba(246, 245, 241, 0.22);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: #F6F5F1;
}

.emblem-code {
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.14em;
  color: rgba(246, 245, 241, 0.72);
}

.hero-copy {
  margin-top: 8px;
}

.hero-title {
  font-size: 36px;
  font-weight: 600;
  letter-spacing: 0.04em;
  line-height: 1.25;
  color: #FAF9F6;
}

.hero-subtitle {
  margin-top: 6px;
  font-size: 16px;
  color: rgba(246, 245, 241, 0.78);
  letter-spacing: 0.08em;
}

.meta-strip {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 16px;
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.12);
}

.meta-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.meta-val {
  font-size: 15px;
  font-weight: 600;
  color: #FFFFFF;
}

.meta-key {
  font-size: 11.5px;
  color: rgba(246, 245, 241, 0.68);
}

.meta-divider {
  width: 1px;
  height: 28px;
  background: rgba(255, 255, 255, 0.16);
}

.guide-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 13px;
}

.guide-list li {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  font-size: 13.5px;
  line-height: 1.55;
  color: rgba(246, 245, 241, 0.85);
}

.guide-idx {
  font-size: 11.5px;
  font-weight: 600;
  color: rgba(246, 245, 241, 0.56);
  padding-top: 2px;
  flex-shrink: 0;
}

.brand-footer {
  position: relative;
  z-index: 1;
  margin-top: 28px;
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
  font-size: 12px;
  color: rgba(246, 245, 241, 0.58);
}

.auth-form-panel {
  padding: 28px 30px;
  display: flex;
  flex-direction: column;
  gap: 22px;
  box-shadow: var(--shadow-sm);
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 15px;
  flex: 1;
}

.form-heading h2 {
  font-size: 20px;
  font-weight: 600;
  color: var(--ink-primary);
}

.form-heading p {
  margin-top: 4px;
  font-size: 13px;
  color: var(--ink-secondary);
}

.form-row-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.sex-seg {
  height: 40px;
}

.id-status {
  font-size: 11.5px;
  font-weight: 500;
}

.id-status.is-ok {
  color: var(--brand);
}

.id-status.is-bad {
  color: var(--danger);
}

.admin-account-box {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: var(--radius-md);
  background: var(--bg-subtle);
  border: 1px solid var(--border-light);
}

.admin-account-icon {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  background: var(--brand-soft);
  color: var(--brand);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.admin-account-meta {
  flex: 1;
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.admin-account-label {
  font-size: 11.5px;
  color: var(--ink-muted);
}

.admin-account-id {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-primary);
}

.form-switch-hint {
  margin-top: 2px;
  text-align: center;
  font-size: 13px;
  color: var(--ink-secondary);
}

.inline-link {
  border: 0;
  background: transparent;
  color: var(--brand);
  font-weight: 500;
  cursor: pointer;
  padding: 0 2px;
  text-decoration: underline;
  text-underline-offset: 3px;
}

.inline-link:hover {
  color: var(--brand-hover);
}

@media (max-width: 860px) {
  .auth-shell {
    grid-template-columns: 1fr;
    max-width: 520px;
  }

  .auth-brand-panel {
    min-height: auto;
    padding: 26px 24px 20px;
  }

  .guide-list,
  .brand-footer {
    display: none;
  }

  .hero-title {
    font-size: 28px;
  }
}

@media (max-width: 480px) {
  .auth-page {
    padding: 16px 12px;
  }

  .auth-form-panel {
    padding: 20px 18px;
  }

  .form-row-2 {
    grid-template-columns: 1fr;
  }

  .meta-strip {
    gap: 10px;
    padding: 12px;
  }

  .meta-val {
    font-size: 13.5px;
  }
}
</style>
