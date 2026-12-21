<script setup>
import { computed, ref, watch } from 'vue'
import BaseModal from './BaseModal.vue'
import AppIcon from './AppIcon.vue'
import { apiPost } from '../api/client'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import { formatDateMeta, formatTimeRange } from '../utils/time'

const props = defineProps({
  open: { type: Boolean, default: false },
  slot: { type: Object, default: null },
  doctor: { type: Object, default: null },
})

const emit = defineEmits(['close', 'booked'])

const store = useClinicStore()
const submitting = ref(false)
const errorMsg = ref('')

watch(
  () => props.open,
  (val) => {
    if (val) errorMsg.value = ''
  },
)

const dateMeta = computed(() =>
  props.slot?.visit ? formatDateMeta(props.slot.visit.slice(0, 10)) : null,
)

const timeRange = computed(() =>
  props.slot?.visit ? formatTimeRange(props.slot.visit) : '',
)

async function handleConfirm() {
  if (!props.slot || submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    const msg = await apiPost(
      'book',
      {
        sid: String(props.slot.sid),
        did: String(props.slot.did),
        visit: String(props.slot.visit),
      },
      store.state.token,
    )
    await store.refreshHome({ silent: true })
    showToast(msg, 'success', 4500)
    emit('booked', msg)
    emit('close')
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <BaseModal
    :open="open"
    width="460px"
    :error="errorMsg"
    :close-on-backdrop="!submitting"
    @close="emit('close')"
  >
    <template #title>
      <div class="slip-head">
        <span class="slip-kicker">PEGASUS OUTPATIENT SLIP</span>
        <h2 class="slip-title serif">门诊预约确认单</h2>
      </div>
    </template>

    <div v-if="slot && doctor" class="slip-body">
      <div class="slip-time-band">
        <div class="slip-date">{{ dateMeta?.fullLabel }}</div>
        <div class="slip-range tabular">{{ timeRange }}</div>
        <div class="slip-tz">北京时间 · 单次号源 30 分钟</div>
      </div>

      <dl class="slip-grid">
        <div class="slip-row">
          <dt>就诊科室</dt>
          <dd>{{ doctor.dept }}</dd>
        </div>
        <div class="slip-row">
          <dt>接诊医生</dt>
          <dd>
            <span>{{ doctor.dname }}</span>
            <span class="doc-code mono">{{ doctor.did }}</span>
          </dd>
        </div>
        <div class="slip-row">
          <dt>就诊患者</dt>
          <dd>
            <span>{{ store.state.self?.pname }}</span>
            <span class="doc-code mono">{{ store.state.self?.pid }}</span>
          </dd>
        </div>
      </dl>

      <div class="callout callout-neutral">
        <AppIcon name="info" :size="15" class="callout-icon" />
        <span>开诊前不足 30 分钟将无法在线取消。同一患者在同一时间段内仅可预约一个号源。</span>
      </div>
    </div>

    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="emit('close')">
        暂不预约
      </button>
      <button type="button" class="btn btn-primary" :disabled="submitting" @click="handleConfirm">
        <span v-if="submitting" class="spinner" aria-hidden="true" />
        确认挂号
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.slip-head {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.slip-kicker {
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 0.14em;
  color: var(--brand);
}

.slip-title {
  font-size: 20px;
  font-weight: 600;
  color: var(--ink-primary);
}

.slip-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.slip-time-band {
  padding: 16px;
  border-radius: var(--radius-md);
  background: var(--brand-soft);
  border: 1px solid var(--brand-border);
  text-align: center;
}

.slip-date {
  font-size: 13px;
  font-weight: 500;
  color: var(--brand);
}

.slip-range {
  margin: 4px 0 2px;
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.01em;
  color: var(--ink-primary);
}

.slip-tz {
  font-size: 11.5px;
  color: var(--ink-secondary);
}

.slip-grid {
  margin: 0;
  border: 1px dashed var(--border-strong);
  border-radius: var(--radius-md);
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  background: var(--bg-subtle);
}

.slip-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  font-size: 13.5px;
}

.slip-row dt {
  color: var(--ink-muted);
}

.slip-row dd {
  margin: 0;
  display: inline-flex;
  align-items: baseline;
  gap: 8px;
  font-weight: 500;
  color: var(--ink-primary);
}

.doc-code {
  font-size: 12px;
  font-weight: 400;
  color: var(--ink-muted);
}
</style>
