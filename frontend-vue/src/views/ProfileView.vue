<script setup>
import { computed, reactive, ref, watch } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import ConfirmModal from '../components/ConfirmModal.vue'
import { apiPost } from '../api/client'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import {
  isValidPassword,
  isValidPhone,
  maskIdCard,
  parseIdCard,
} from '../utils/validators'

const store = useClinicStore()
const revealCard = ref(false)
const showPassword = ref(false)
const saving = ref(false)
const errorMsg = ref('')

const closeOpen = ref(false)
const closing = ref(false)
const closeError = ref('')

const form = reactive({
  pname: '',
  sex: 'M',
  phone: '',
  password: '',
})

watch(
  () => store.state.self,
  (self) => {
    if (!self) return
    form.pname = self.pname || ''
    form.sex = self.sex === 'F' ? 'F' : 'M'
    form.phone = self.phone || ''
    form.password = ''
  },
  { immediate: true },
)

const cardMeta = computed(() => parseIdCard(store.state.self?.card || ''))
const displayedCard = computed(() => {
  const card = store.state.self?.card || ''
  return revealCard.value ? card : maskIdCard(card)
})

const hasPending = computed(() => store.activeAppointmentCount.value > 0)

async function handleSave() {
  if (saving.value) return
  errorMsg.value = ''

  if (!form.pname.trim() || form.pname.length > 20) {
    errorMsg.value = '姓名必填，最多 20 个字符'
    return
  }
  if (!isValidPhone(form.phone)) {
    errorMsg.value = '请输入有效的 11 位手机号'
    return
  }
  if (form.password && !isValidPassword(form.password)) {
    errorMsg.value = '新密码须为 4 至 128 位字符'
    return
  }

  saving.value = true
  try {
    // 严格遵守 Hospital.java 约束：绝对不携带 pid 和 card 字段
    const msg = await apiPost(
      'profile',
      {
        pname: form.pname.trim(),
        sex: form.sex,
        phone: form.phone.trim(),
        password: form.password,
      },
      store.state.token,
    )
    await store.refreshHome({ silent: true })
    form.password = ''
    showToast(msg, 'success')
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    saving.value = false
  }
}

async function confirmClose() {
  if (closing.value) return
  closing.value = true
  closeError.value = ''
  try {
    const msg = await apiPost('close', {}, store.state.token)
    closeOpen.value = false
    store.clearSession('')
    showToast(msg, 'info', 4200)
  } catch (err) {
    closeError.value = err.message
  } finally {
    closing.value = false
  }
}
</script>

<template>
  <div class="view-stack">
    <section class="page-head">
      <div>
        <h1 class="page-title">个人资料</h1>
        <p class="page-subtitle">患者 ID 与身份 ID 由注册流程锁定，不可修改。</p>
      </div>
    </section>

    <div class="profile-grid">
      <!-- Read-only Identity Card -->
      <aside class="card identity-card">
        <div class="id-head">
          <div class="id-avatar">{{ (store.state.self?.pname || '患').slice(0, 1) }}</div>
          <div>
            <h2 class="id-name">{{ store.state.self?.pname }}</h2>
            <p class="id-role">门诊实名档案</p>
          </div>
        </div>

        <dl class="id-fields">
          <div class="id-item">
            <dt>患者 ID</dt>
            <dd class="mono">{{ store.state.self?.pid }}</dd>
          </div>

          <div class="id-item">
            <dt>身份 ID</dt>
            <dd class="card-reveal-row">
              <span class="mono">{{ displayedCard }}</span>
              <button
                type="button"
                class="tiny-toggle"
                :aria-label="revealCard ? '隐藏身份 ID' : '显示完整身份 ID'"
                @click="revealCard = !revealCard"
              >
                <AppIcon :name="revealCard ? 'eye-off' : 'eye'" :size="14" />
              </button>
            </dd>
          </div>

          <div v-if="cardMeta.valid" class="id-item">
            <dt>出生日期 / 年龄</dt>
            <dd class="tabular">{{ cardMeta.birthDate }} · {{ cardMeta.age }} 周岁</dd>
          </div>
        </dl>

        <div class="id-stats">
          <div class="id-stat-box">
            <span class="stat-num tabular">{{ store.state.history.length }}</span>
            <span class="stat-lbl">累计预约</span>
          </div>
          <div class="id-stat-box">
            <span class="stat-num tabular">{{ store.activeAppointmentCount.value }}</span>
            <span class="stat-lbl">当前待诊</span>
          </div>
        </div>
      </aside>

      <!-- Editable Form Card -->
      <section class="card edit-card">
        <div class="section-head">
          <h2>基本资料与安全</h2>
          <p>可更新姓名、性别、手机号及登录密码。</p>
        </div>

        <form class="edit-form" @submit.prevent="handleSave">
          <div class="form-row-2">
            <div class="field">
              <label class="field-label" for="prof-name">姓名</label>
              <input
                id="prof-name"
                v-model="form.pname"
                type="text"
                class="input"
                maxlength="20"
                required
              />
            </div>

            <div class="field">
              <span class="field-label">性别</span>
              <div class="segmented segmented-full sex-seg" role="radiogroup" aria-label="性别">
                <button
                  type="button"
                  role="radio"
                  :aria-checked="form.sex === 'M'"
                  class="segmented-btn"
                  :class="{ 'is-active': form.sex === 'M' }"
                  @click="form.sex = 'M'"
                >
                  男 (M)
                </button>
                <button
                  type="button"
                  role="radio"
                  :aria-checked="form.sex === 'F'"
                  class="segmented-btn"
                  :class="{ 'is-active': form.sex === 'F' }"
                  @click="form.sex = 'F'"
                >
                  女 (F)
                </button>
              </div>
            </div>
          </div>

          <div class="field">
            <label class="field-label" for="prof-phone">手机号</label>
            <input
              id="prof-phone"
              v-model="form.phone"
              type="tel"
              inputmode="numeric"
              class="input mono"
              maxlength="11"
              required
            />
          </div>

          <div class="field">
            <label class="field-label" for="prof-pass">新密码（留空则保留原密码）</label>
            <div class="input-group">
              <input
                id="prof-pass"
                v-model="form.password"
                :type="showPassword ? 'text' : 'password'"
                class="input has-suffix"
                maxlength="128"
                placeholder="不修改密码请留空"
                autocomplete="new-password"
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

          <div class="form-foot">
            <button type="submit" class="btn btn-primary" :disabled="saving">
              <span v-if="saving" class="spinner" aria-hidden="true" />
              保存资料修改
            </button>
          </div>
        </form>
      </section>
    </div>

    <!-- Danger Zone -->
    <section class="card danger-zone">
      <div class="danger-copy">
        <h3>注销患者账号</h3>
        <p>
          注销为停用账号，操作后将无法继续登录，且原身份 ID 不会释放用于重新注册；既往预约记录仍会保留。
        </p>
        <p v-if="hasPending" class="danger-warn">
          您当前尚有 {{ store.activeAppointmentCount.value }} 条待诊预约，请先前往
          <button type="button" class="inline-link" @click="store.setActiveTab('appointments')">
            我的预约
          </button>
          取消后再申请注销。
        </p>
      </div>

      <button
        type="button"
        class="btn btn-danger-outline"
        @click="closeError = ''; closeOpen = true"
      >
        注销账号
      </button>
    </section>

    <ConfirmModal
      :open="closeOpen"
      title="确认注销患者账号"
      description="停用后无法登录或使用原身份 ID 重新注册，请确认是否继续。"
      :details="[
        { label: '患者 ID', value: store.state.self?.pid || '' },
        { label: '姓名', value: store.state.self?.pname || '' },
      ]"
      confirm-text="确认注销"
      cancel-text="返回"
      danger
      :loading="closing"
      :error="closeError"
      @close="closeOpen = false"
      @confirm="confirmClose"
    />
  </div>
</template>

<style scoped>
.view-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.profile-grid {
  display: grid;
  grid-template-columns: 330px 1fr;
  gap: 18px;
  align-items: start;
}

.identity-card {
  padding: 22px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.id-head {
  display: flex;
  align-items: center;
  gap: 14px;
}

.id-avatar {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: var(--brand-soft);
  border: 1px solid var(--brand-border);
  color: var(--brand);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  font-weight: 600;
  flex-shrink: 0;
}

.id-name {
  font-size: 18px;
  font-weight: 600;
  color: var(--ink-primary);
}

.id-role {
  font-size: 12.5px;
  color: var(--ink-muted);
}

.id-fields {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 16px;
  border-top: 1px solid var(--border-light);
}

.id-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.id-item dt {
  font-size: 11.5px;
  color: var(--ink-muted);
}

.id-item dd {
  margin: 0;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--ink-primary);
}

.card-reveal-row {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.tiny-toggle {
  width: 24px;
  height: 24px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--ink-muted);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.tiny-toggle:hover {
  background: var(--bg-sand-soft);
  color: var(--ink-primary);
}

.id-stats {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  padding-top: 16px;
  border-top: 1px solid var(--border-light);
}

.id-stat-box {
  padding: 12px;
  border-radius: var(--radius-md);
  background: var(--bg-subtle);
  border: 1px solid var(--border-light);
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.stat-num {
  font-size: 20px;
  font-weight: 600;
  color: var(--ink-primary);
}

.stat-lbl {
  font-size: 12px;
  color: var(--ink-muted);
}

.edit-card {
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.section-head h2 {
  font-size: 17px;
  font-weight: 600;
  color: var(--ink-primary);
}

.section-head p {
  margin-top: 3px;
  font-size: 13px;
  color: var(--ink-secondary);
}

.edit-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-row-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.sex-seg {
  height: 40px;
}

.form-foot {
  padding-top: 4px;
  display: flex;
  justify-content: flex-end;
}

.danger-zone {
  padding: 20px 24px;
  border-color: var(--danger-border);
  background: #FFFCFC;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.danger-copy {
  flex: 1;
  min-width: 240px;
}

.danger-copy h3 {
  font-size: 15px;
  font-weight: 600;
  color: var(--danger);
}

.danger-copy p {
  margin-top: 4px;
  font-size: 13px;
  color: var(--ink-secondary);
}

.danger-warn {
  color: var(--warn) !important;
  margin-top: 6px !important;
}

.inline-link {
  border: 0;
  background: transparent;
  padding: 0;
  color: var(--brand);
  font-weight: 500;
  text-decoration: underline;
  text-underline-offset: 2px;
  cursor: pointer;
}

@media (max-width: 820px) {
  .profile-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 520px) {
  .form-row-2 {
    grid-template-columns: 1fr;
  }
}
</style>
