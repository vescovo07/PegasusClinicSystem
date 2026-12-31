<script setup>
import { computed, ref, watch } from 'vue'
import BaseModal from './BaseModal.vue'
import AppIcon from './AppIcon.vue'
import { apiPost } from '../api/client'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import {
  generateHalfHourTimes,
  getBeijingDateOffset,
  isPastBeijingSlot,
} from '../utils/time'

const props = defineProps({
  open: { type: Boolean, default: false },
  doctor: { type: Object, default: null },
  slot: { type: Object, default: null },
  defaultDate: { type: String, default: '' },
})

const emit = defineEmits(['close', 'saved', 'request-delete'])

const store = useClinicStore()
const isEdit = computed(() => Boolean(props.slot?.sid))

const STANDARD_MORNING = ['08:00', '08:30', '09:00', '09:30', '10:00', '10:30', '11:00', '11:30']
const STANDARD_AFTERNOON = ['13:00', '13:30', '14:00', '14:30', '15:00', '15:30', '16:00', '16:30', '17:00', '17:30']
const ALL_TIMES = generateHalfHourTimes(0, 23)
const EXTRA_TIMES = ALL_TIMES.filter(
  (t) => !STANDARD_MORNING.includes(t) && !STANDARD_AFTERNOON.includes(t),
)

const selectedDate = ref('')
const selectedTime = ref('09:00')
const selectedTimes = ref([])
const showExtra = ref(false)
const submitting = ref(false)
const errorMsg = ref('')

const todayStr = computed(() => getBeijingDateOffset(0))

watch(
  () => props.open,
  (val) => {
    if (!val) return
    errorMsg.value = ''
    showExtra.value = false
    if (props.slot?.sid) {
      const [d, t] = props.slot.visit.split(' ')
      selectedDate.value = d
      selectedTime.value = t
      selectedTimes.value = [t]
      if (EXTRA_TIMES.includes(t)) showExtra.value = true
    } else {
      const fallbackDate =
        props.defaultDate && props.defaultDate >= todayStr.value
          ? props.defaultDate
          : getBeijingDateOffset(1)
      selectedDate.value = fallbackDate
      selectedTime.value = '09:00'
      selectedTimes.value = []
    }
  },
)

const existingTimeSet = computed(() => {
  const set = new Set()
  if (!props.doctor?.did || !selectedDate.value) return set
  for (const s of store.state.slots) {
    if (
      s.did === props.doctor.did &&
      s.visit.startsWith(selectedDate.value) &&
      (!isEdit.value || String(s.sid) !== String(props.slot?.sid))
    ) {
      set.add(s.visit.slice(11, 16))
    }
  }
  return set
})

function isDisabledTime(t) {
  if (!selectedDate.value) return true
  if (isPastBeijingSlot(selectedDate.value, t)) return true
  if (!isEdit.value && existingTimeSet.value.has(t)) return true
  if (isEdit.value && existingTimeSet.value.has(t)) return true
  return false
}

function toggleTime(t) {
  if (isDisabledTime(t)) return
  if (isEdit.value) {
    selectedTime.value = t
    return
  }
  const idx = selectedTimes.value.indexOf(t)
  if (idx === -1) selectedTimes.value.push(t)
  else selectedTimes.value.splice(idx, 1)
}

function applyPreset(times) {
  if (isEdit.value) return
  const next = new Set(selectedTimes.value)
  for (const t of times) {
    if (!isDisabledTime(t)) next.add(t)
  }
  selectedTimes.value = Array.from(next).sort()
}

function clearSelection() {
  selectedTimes.value = []
}

async function handleSave() {
  if (submitting.value || !props.doctor) return
  errorMsg.value = ''

  if (!selectedDate.value) {
    errorMsg.value = '请选择出诊日期'
    return
  }

  submitting.value = true
  try {
    if (isEdit.value) {
      const visit = `${selectedDate.value} ${selectedTime.value}`
      if (isPastBeijingSlot(selectedDate.value, selectedTime.value)) {
        errorMsg.value = '请选择未来的时段'
        return
      }
      const msg = await apiPost(
        'change',
        {
          sid: String(props.slot.sid),
          visit,
        },
        store.state.token,
      )
      await store.refreshHome({ silent: true })
      showToast(msg, 'success')
      emit('saved', selectedDate.value)
      emit('close')
    } else {
      const sorted = [...selectedTimes.value].sort()
      if (!sorted.length) {
        errorMsg.value = '请至少选择一个出诊时段'
        return
      }
      let okCount = 0
      const failures = []
      for (const t of sorted) {
        try {
          await apiPost(
            'add',
            { did: String(props.doctor.did), visit: `${selectedDate.value} ${t}` },
            store.state.token,
          )
          okCount += 1
        } catch (err) {
          failures.push(`${t}：${err.message}`)
        }
      }
      await store.refreshHome({ silent: true })
      if (okCount > 0 && failures.length === 0) {
        showToast(`已添加 ${okCount} 个排班号源`, 'success')
        emit('saved', selectedDate.value)
        emit('close')
      } else if (okCount > 0) {
        showToast(`成功添加 ${okCount} 个，${failures.length} 个未写入`, 'info')
        errorMsg.value = failures[0]
        selectedTimes.value = []
        emit('saved', selectedDate.value)
      } else {
        errorMsg.value = failures[0] || '添加排班失败'
      }
    }
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    submitting.value = false
  }
}

watch(selectedDate, () => {
  if (!isEdit.value) {
    selectedTimes.value = selectedTimes.value.filter((t) => !isDisabledTime(t))
  }
})
</script>

<template>
  <BaseModal
    :open="open"
    :title="isEdit ? '调整出诊排班' : '添加出诊排班'"
    :subtitle="doctor ? `${doctor.dept} · ${doctor.dname}（${doctor.did}）` : ''"
    width="560px"
    :error="errorMsg"
    :close-on-backdrop="!submitting"
    @close="emit('close')"
  >
    <div v-if="isEdit && slot?.availability === '已约满'" class="callout callout-warn">
      <AppIcon name="alert-circle" :size="15" class="callout-icon" />
      <span>该号源当前已有预约记录；包含历史预约的排班受服务端保护，无法修改或删除。</span>
    </div>

    <div class="field">
      <label class="field-label" for="sched-date">出诊日期（北京时间）</label>
      <input
        id="sched-date"
        v-model="selectedDate"
        type="date"
        class="input tabular"
        :min="todayStr"
      />
    </div>

    <div v-if="!isEdit" class="preset-bar">
      <span class="preset-label">快捷选择</span>
      <button type="button" class="btn btn-secondary btn-sm" @click="applyPreset(['08:30', '09:00', '10:30'])">
        上午常规 (3)
      </button>
      <button type="button" class="btn btn-secondary btn-sm" @click="applyPreset(['14:00', '15:30'])">
        下午常规 (2)
      </button>
      <button
        v-if="selectedTimes.length"
        type="button"
        class="btn btn-ghost btn-sm"
        @click="clearSelection"
      >
        清空 ({{ selectedTimes.length }})
      </button>
    </div>

    <div class="time-section">
      <div class="time-group-title">上午时段（30 分钟/号源）</div>
      <div class="time-grid">
        <button
          v-for="t in STANDARD_MORNING"
          :key="t"
          type="button"
          class="time-cell tabular"
          :class="{
            'is-selected': isEdit ? selectedTime === t : selectedTimes.includes(t),
            'is-existing': existingTimeSet.has(t),
          }"
          :disabled="isDisabledTime(t)"
          @click="toggleTime(t)"
        >
          {{ t }}
        </button>
      </div>
    </div>

    <div class="time-section">
      <div class="time-group-title">下午时段</div>
      <div class="time-grid">
        <button
          v-for="t in STANDARD_AFTERNOON"
          :key="t"
          type="button"
          class="time-cell tabular"
          :class="{
            'is-selected': isEdit ? selectedTime === t : selectedTimes.includes(t),
            'is-existing': existingTimeSet.has(t),
          }"
          :disabled="isDisabledTime(t)"
          @click="toggleTime(t)"
        >
          {{ t }}
        </button>
      </div>
    </div>

    <div class="extra-toggle-row">
      <button type="button" class="btn btn-ghost btn-sm" @click="showExtra = !showExtra">
        <AppIcon :name="showExtra ? 'chevron-left' : 'chevron-right'" :size="14" />
        <span>{{ showExtra ? '收起其他整点/半点' : '展开其他整点/半点（早间 / 晚间）' }}</span>
      </button>
      <span class="time-legend">
        <i class="legend-dot dot-sel" />已选
        <i class="legend-dot dot-exist" />已有排班
      </span>
    </div>

    <div v-if="showExtra" class="time-grid extra-grid">
      <button
        v-for="t in EXTRA_TIMES"
        :key="t"
        type="button"
        class="time-cell tabular"
        :class="{
          'is-selected': isEdit ? selectedTime === t : selectedTimes.includes(t),
          'is-existing': existingTimeSet.has(t),
        }"
        :disabled="isDisabledTime(t)"
        @click="toggleTime(t)"
      >
        {{ t }}
      </button>
    </div>

    <template #footer>
      <button
        v-if="isEdit"
        type="button"
        class="btn btn-danger-ghost footer-left"
        :disabled="submitting"
        @click="emit('request-delete', slot, doctor)"
      >
        <AppIcon name="trash" :size="14" />
        <span>删除排班</span>
      </button>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="emit('close')">
        取消
      </button>
      <button type="button" class="btn btn-primary" :disabled="submitting" @click="handleSave">
        <span v-if="submitting" class="spinner" aria-hidden="true" />
        <template v-if="isEdit">保存调整</template>
        <template v-else>添加排班<span v-if="selectedTimes.length">（{{ selectedTimes.length }}）</span></template>
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.preset-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.preset-label {
  font-size: 12px;
  color: var(--ink-muted);
  margin-right: 2px;
}

.time-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.time-group-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-secondary);
}

.time-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(74px, 1fr));
  gap: 7px;
}

.time-cell {
  min-height: 36px;
  border-radius: var(--radius-xs);
  border: 1px solid var(--border-strong);
  background: var(--bg-surface);
  color: var(--ink-primary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background var(--t-fast) var(--ease), border-color var(--t-fast) var(--ease),
    color var(--t-fast) var(--ease);
}

.time-cell:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
  background: var(--brand-soft);
}

.time-cell.is-selected {
  background: var(--brand);
  border-color: var(--brand);
  color: var(--ink-on-brand);
}

.time-cell.is-selected:hover:not(:disabled) {
  background: var(--brand-hover);
  color: var(--ink-on-brand);
}

.time-cell:disabled {
  background: var(--bg-sand-soft);
  border-color: var(--border-light);
  color: #B0B4AE;
  cursor: not-allowed;
}

.time-cell.is-existing:disabled {
  text-decoration: line-through;
  background: #F4F2EC;
}

.extra-toggle-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.time-legend {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 11.5px;
  color: var(--ink-muted);
}

.legend-dot {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 3px;
  margin-right: -4px;
}

.dot-sel {
  background: var(--brand);
}

.dot-exist {
  background: var(--bg-sand);
  border: 1px solid var(--border-strong);
}

.extra-grid {
  padding-top: 2px;
}

.footer-left {
  margin-right: auto;
}
</style>
