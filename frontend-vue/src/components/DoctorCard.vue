<script setup>
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'
import { getTimePeriod } from '../utils/time'
import { getDeptColorStyle } from '../utils/validators'

const props = defineProps({
  doctor: { type: Object, required: true },
  slots: { type: Array, default: () => [] },
  mode: { type: String, default: 'patient' },
  bookedTimeSet: { type: Object, default: () => new Set() },
})

const emit = defineEmits(['select-slot', 'edit-doctor', 'add-slot', 'remove-doctor'])

const deptPalette = computed(() => getDeptColorStyle(props.doctor.dept))

const morningSlots = computed(() =>
  props.slots.filter((s) => getTimePeriod(s.visit) === 'morning'),
)

const afternoonSlots = computed(() =>
  props.slots.filter((s) => getTimePeriod(s.visit) === 'afternoon'),
)

const availableCount = computed(
  () => props.slots.filter((s) => s.availability !== '已约满').length,
)

const initial = computed(() => {
  const name = props.doctor.dname || '医'
  return name.slice(0, 1)
})

function isConflict(slot) {
  return (
    props.mode === 'patient' &&
    slot.availability !== '已约满' &&
    props.bookedTimeSet.has(slot.visit)
  )
}

function handleSlotClick(slot) {
  emit('select-slot', slot, props.doctor)
}
</script>

<template>
  <article class="doc-card card">
    <div class="doc-head">
      <div
        class="doc-avatar"
        :style="{
          background: deptPalette.bg,
          color: deptPalette.fg,
          borderColor: deptPalette.border,
        }"
        aria-hidden="true"
      >
        {{ initial }}
      </div>

      <div class="doc-info">
        <div class="doc-name-row">
          <h3 class="doc-name">{{ doctor.dname }}</h3>
          <span
            class="dept-tag"
            :style="{
              background: deptPalette.bg,
              color: deptPalette.fg,
              borderColor: deptPalette.border,
            }"
          >
            {{ doctor.dept }}
          </span>
        </div>
        <div class="doc-id mono">编号 {{ doctor.did }}</div>
      </div>

      <div class="doc-ratio tabular">
        <template v-if="slots.length === 0">
          <span class="ratio-pill ratio-empty">当日无排班</span>
        </template>
        <template v-else-if="availableCount === 0">
          <span class="ratio-pill ratio-full">已约满</span>
        </template>
        <template v-else>
          <span class="ratio-pill ratio-ok">{{ availableCount }}/{{ slots.length }} 可约</span>
        </template>
      </div>
    </div>

    <p class="doc-specialty">
      <span class="spec-label">擅长</span>
      <span>{{ doctor.specialty }}</span>
    </p>

    <div class="slot-matrix">
      <template v-if="slots.length">
        <div v-if="morningSlots.length" class="slot-group">
          <span class="slot-period">上午</span>
          <div class="slot-list">
            <button
              v-for="slot in morningSlots"
              :key="slot.sid"
              type="button"
              class="slot-chip tabular"
              :class="{
                'is-full': slot.availability === '已约满',
                'is-conflict': isConflict(slot),
                'is-admin': mode === 'admin',
              }"
              :disabled="mode === 'patient' && slot.availability === '已约满'"
              :title="
                mode === 'admin'
                  ? slot.availability === '已约满'
                    ? '已约满（含预约记录不可改删）'
                    : '点击修改或删除排班'
                  : isConflict(slot)
                    ? '您在同一时间段已有预约'
                    : slot.availability === '已约满'
                      ? '该号源已约满'
                      : `预约 ${slot.visit}`
              "
              @click="handleSlotClick(slot)"
            >
              <span v-if="mode === 'admin'" class="slot-dot" :class="slot.availability === '已约满' ? 'dot-full' : 'dot-ok'" />
              <span>{{ slot.visit.slice(11, 16) }}</span>
              <span v-if="mode === 'patient' && slot.availability === '已约满'" class="slot-tag">约满</span>
              <span v-else-if="isConflict(slot)" class="slot-tag tag-warn">已约</span>
            </button>
          </div>
        </div>

        <div v-if="afternoonSlots.length" class="slot-group">
          <span class="slot-period">下午</span>
          <div class="slot-list">
            <button
              v-for="slot in afternoonSlots"
              :key="slot.sid"
              type="button"
              class="slot-chip tabular"
              :class="{
                'is-full': slot.availability === '已约满',
                'is-conflict': isConflict(slot),
                'is-admin': mode === 'admin',
              }"
              :disabled="mode === 'patient' && slot.availability === '已约满'"
              :title="
                mode === 'admin'
                  ? slot.availability === '已约满'
                    ? '已约满（含预约记录不可改删）'
                    : '点击修改或删除排班'
                  : isConflict(slot)
                    ? '您在同一时间段已有预约'
                    : slot.availability === '已约满'
                      ? '该号源已约满'
                      : `预约 ${slot.visit}`
              "
              @click="handleSlotClick(slot)"
            >
              <span v-if="mode === 'admin'" class="slot-dot" :class="slot.availability === '已约满' ? 'dot-full' : 'dot-ok'" />
              <span>{{ slot.visit.slice(11, 16) }}</span>
              <span v-if="mode === 'patient' && slot.availability === '已约满'" class="slot-tag">约满</span>
              <span v-else-if="isConflict(slot)" class="slot-tag tag-warn">已约</span>
            </button>
          </div>
        </div>
      </template>

      <div v-else class="slot-empty">
        <AppIcon name="clock" :size="14" />
        <span>当日暂无出诊排班</span>
      </div>
    </div>

    <footer v-if="mode === 'admin'" class="doc-admin-foot">
      <div class="admin-foot-left">
        <button type="button" class="btn btn-secondary btn-sm" @click="emit('edit-doctor', doctor)">
          <AppIcon name="edit" :size="13" />
          <span>编辑资料</span>
        </button>
        <button type="button" class="btn btn-secondary btn-sm" @click="emit('add-slot', doctor)">
          <AppIcon name="plus" :size="13" />
          <span>添加排班</span>
        </button>
      </div>
      <button type="button" class="btn btn-danger-ghost btn-sm" @click="emit('remove-doctor', doctor)">
        <AppIcon name="trash" :size="13" />
        <span>删除</span>
      </button>
    </footer>
  </article>
</template>

<style scoped>
.doc-card {
  display: flex;
  flex-direction: column;
  padding: 20px;
  gap: 14px;
  transition: border-color var(--t-fast) var(--ease), box-shadow var(--t-fast) var(--ease);
}

.doc-card:hover {
  border-color: var(--border-strong);
  box-shadow: var(--shadow-sm);
}

.doc-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.doc-avatar {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  border: 1px solid transparent;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  font-weight: 600;
  flex-shrink: 0;
}

.doc-info {
  flex: 1;
  min-width: 0;
}

.doc-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.doc-name {
  font-size: 16px;
  font-weight: 600;
  color: var(--ink-primary);
  line-height: 1.3;
}

.dept-tag {
  font-size: 11.5px;
  font-weight: 500;
  padding: 1px 7px;
  border-radius: 5px;
  border: 1px solid transparent;
  line-height: 1.45;
}

.doc-id {
  margin-top: 2px;
  font-size: 12px;
  color: var(--ink-muted);
}

.doc-ratio {
  flex-shrink: 0;
}

.ratio-pill {
  display: inline-flex;
  align-items: center;
  font-size: 12px;
  font-weight: 500;
  padding: 2px 8px;
  border-radius: var(--radius-pill);
  border: 1px solid transparent;
}

.ratio-ok {
  background: var(--brand-soft);
  color: var(--brand);
  border-color: var(--brand-border);
}

.ratio-full,
.ratio-empty {
  background: var(--bg-sand-soft);
  color: var(--ink-muted);
  border-color: var(--border-light);
}

.doc-specialty {
  font-size: 13px;
  line-height: 1.55;
  color: var(--ink-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 40px;
}

.spec-label {
  display: inline-block;
  margin-right: 7px;
  font-size: 11.5px;
  font-weight: 500;
  color: var(--ink-muted);
  background: var(--bg-sand-soft);
  padding: 0 5px;
  border-radius: 4px;
}

.slot-matrix {
  border-top: 1px solid var(--border-light);
  padding-top: 13px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  flex: 1;
}

.slot-group {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.slot-period {
  font-size: 11.5px;
  font-weight: 500;
  color: var(--ink-muted);
  width: 30px;
  padding-top: 6px;
  flex-shrink: 0;
}

.slot-list {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  flex: 1;
}

.slot-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 11px;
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

.slot-chip:hover:not(:disabled) {
  background: var(--brand);
  border-color: var(--brand);
  color: var(--ink-on-brand);
}

.slot-chip.is-admin:hover {
  background: var(--brand-soft);
  border-color: var(--brand);
  color: var(--brand);
}

.slot-chip.is-full:not(.is-admin) {
  background: var(--bg-sand-soft);
  border-color: var(--border-light);
  color: var(--ink-muted);
  cursor: not-allowed;
}

.slot-chip.is-admin.is-full {
  background: var(--bg-subtle);
  border-color: var(--border-light);
  color: var(--ink-secondary);
}

.slot-chip.is-conflict {
  background: var(--warn-soft);
  border-color: var(--warn-border);
  color: var(--warn);
}

.slot-chip.is-conflict:hover {
  background: #FDEBD2;
  border-color: #EBC387;
  color: #7D480B;
}

.slot-tag {
  font-size: 11px;
  font-weight: 500;
  color: var(--ink-muted);
}

.slot-tag.tag-warn {
  color: var(--warn);
}

.slot-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
}

.dot-ok {
  background: var(--brand);
}

.dot-full {
  background: #A0A49E;
}

.slot-empty {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--ink-muted);
  padding: 6px 0;
}

.doc-admin-foot {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid var(--border-light);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.admin-foot-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
