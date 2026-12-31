<script setup>
import { computed, ref, watch } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import DateStrip from '../components/DateStrip.vue'
import DoctorCard from '../components/DoctorCard.vue'
import DoctorModal from '../components/DoctorModal.vue'
import ScheduleModal from '../components/ScheduleModal.vue'
import ConfirmModal from '../components/ConfirmModal.vue'
import { apiPost } from '../api/client'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'

const store = useClinicStore()

const selectedDept = ref('')
const selectedDate = ref('')
const searchQuery = ref('')

// Doctor modal
const doctorModalOpen = ref(false)
const editingDoctor = ref(null)

// Schedule modal
const scheduleModalOpen = ref(false)
const scheduleDoctor = ref(null)
const scheduleSlot = ref(null)

// Delete doctor confirm
const removeDoctorTarget = ref(null)
const removingDoctor = ref(false)
const removeDoctorError = ref('')

// Delete slot confirm
const deleteSlotTarget = ref(null)
const deleteSlotDoctor = ref(null)
const deletingSlot = ref(false)
const deleteSlotError = ref('')

watch(
  () => store.availableDates.value,
  (dates) => {
    if (!dates.includes(selectedDate.value)) {
      selectedDate.value = dates[0] || ''
    }
  },
  { immediate: true },
)

const totalSlots = computed(() => store.state.slots.length)
const availableSlots = computed(
  () => store.state.slots.filter((s) => s.availability !== '已约满').length,
)
const bookedSlots = computed(() => totalSlots.value - availableSlots.value)
const bookingRate = computed(() => {
  if (!totalSlots.value) return 0
  return Math.round((bookedSlots.value / totalSlots.value) * 100)
})

const deptNames = computed(() => store.departments.value.map((d) => d.name))

const filteredDoctors = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return store.state.doctors.filter((doc) => {
    if (selectedDept.value && doc.dept !== selectedDept.value) return false
    if (!q) return true
    return `${doc.did} ${doc.dname} ${doc.dept} ${doc.specialty}`.toLowerCase().includes(q)
  })
})

const filteredDoctorIds = computed(() => new Set(filteredDoctors.value.map((d) => d.did)))

const countsByDate = computed(() => {
  const map = {}
  for (const d of store.availableDates.value) {
    map[d] = { available: 0, total: 0 }
  }
  for (const s of store.state.slots) {
    if (!filteredDoctorIds.value.has(s.did)) continue
    const d = s.visit.slice(0, 10)
    if (!map[d]) map[d] = { available: 0, total: 0 }
    map[d].total += 1
    if (s.availability !== '已约满') map[d].available += 1
  }
  return map
})

function slotsForDoctor(did) {
  if (!selectedDate.value) return []
  return store.state.slots.filter(
    (s) => s.did === did && s.visit.startsWith(selectedDate.value),
  )
}

function openCreateDoctor() {
  editingDoctor.value = null
  doctorModalOpen.value = true
}

function openEditDoctor(doctor) {
  editingDoctor.value = doctor
  doctorModalOpen.value = true
}

function openAddSlot(doctor) {
  scheduleDoctor.value = doctor
  scheduleSlot.value = null
  scheduleModalOpen.value = true
}

function openEditSlot(slot, doctor) {
  scheduleDoctor.value = doctor
  scheduleSlot.value = slot
  scheduleModalOpen.value = true
}

function onScheduleSaved(dateStr) {
  if (dateStr) selectedDate.value = dateStr
}

function openRemoveDoctor(doctor) {
  removeDoctorError.value = ''
  removeDoctorTarget.value = doctor
}

async function confirmRemoveDoctor() {
  if (!removeDoctorTarget.value || removingDoctor.value) return
  removingDoctor.value = true
  removeDoctorError.value = ''
  try {
    const msg = await apiPost(
      'remove',
      { did: String(removeDoctorTarget.value.did) },
      store.state.token,
    )
    await store.refreshHome({ silent: true })
    showToast(msg, 'success')
    removeDoctorTarget.value = null
  } catch (err) {
    removeDoctorError.value = err.message
  } finally {
    removingDoctor.value = false
  }
}

function requestDeleteSlot(slot, doctor) {
  scheduleModalOpen.value = false
  deleteSlotError.value = ''
  deleteSlotTarget.value = slot
  deleteSlotDoctor.value = doctor
}

async function confirmDeleteSlot() {
  if (!deleteSlotTarget.value || deletingSlot.value) return
  deletingSlot.value = true
  deleteSlotError.value = ''
  try {
    const msg = await apiPost(
      'delete',
      { sid: String(deleteSlotTarget.value.sid) },
      store.state.token,
    )
    await store.refreshHome({ silent: true })
    showToast(msg, 'success')
    deleteSlotTarget.value = null
    deleteSlotDoctor.value = null
  } catch (err) {
    deleteSlotError.value = err.message
  } finally {
    deletingSlot.value = false
  }
}
</script>

<template>
  <div class="view-stack">
    <section class="page-head">
      <div>
        <h1 class="page-title">医生与排班管理</h1>
        <p class="page-subtitle">点击时间号源可调整或删除排班；如需批量新增医生请前往数据中心。</p>
      </div>
      <div class="head-actions">
        <button type="button" class="btn btn-secondary" @click="store.setActiveTab('datacenter')">
          <AppIcon name="spreadsheet" :size="15" />
          <span>数据中心</span>
        </button>
        <button type="button" class="btn btn-primary" @click="openCreateDoctor">
          <AppIcon name="plus" :size="15" />
          <span>新增医生</span>
        </button>
      </div>
    </section>

    <section class="kpi-grid" aria-label="门诊排班概览">
      <div class="kpi-card card">
        <span class="kpi-label">在岗医生</span>
        <span class="kpi-value tabular">{{ store.state.doctors.length }}</span>
        <span class="kpi-note tabular">覆盖 {{ store.departments.value.length }} 个科室</span>
      </div>
      <div class="kpi-card card">
        <span class="kpi-label">未来总号源</span>
        <span class="kpi-value tabular">{{ totalSlots }}</span>
        <span class="kpi-note tabular">{{ store.availableDates.value.length }} 个出诊日</span>
      </div>
      <div class="kpi-card card">
        <span class="kpi-label">可预约余号</span>
        <span class="kpi-value kpi-brand tabular">{{ availableSlots }}</span>
        <span class="kpi-note">等待患者挂号</span>
      </div>
      <div class="kpi-card card">
        <span class="kpi-label">已约满号源</span>
        <span class="kpi-value tabular">{{ bookedSlots }}</span>
        <span class="kpi-note tabular">当前预约率 {{ bookingRate }}%</span>
      </div>
    </section>

    <DateStrip
      :dates="store.availableDates.value"
      :selected="selectedDate"
      :counts-by-date="countsByDate"
      mode="admin"
      @update:selected="selectedDate = $event"
    />

    <section class="filter-bar">
      <div class="dept-chips" role="group" aria-label="科室筛选">
        <button
          type="button"
          class="dept-chip"
          :class="{ 'is-active': selectedDept === '' }"
          @click="selectedDept = ''"
        >
          <span>全部科室</span>
          <span class="chip-count tabular">{{ store.state.doctors.length }}</span>
        </button>
        <button
          v-for="dept in store.departments.value"
          :key="dept.name"
          type="button"
          class="dept-chip"
          :class="{ 'is-active': selectedDept === dept.name }"
          @click="selectedDept = dept.name"
        >
          <span>{{ dept.name }}</span>
          <span class="chip-count tabular">{{ dept.count }}</span>
        </button>
      </div>

      <div class="search-box input-group">
        <span class="input-prefix">
          <AppIcon name="search" :size="15" />
        </span>
        <input
          v-model="searchQuery"
          type="search"
          class="input has-prefix has-suffix search-input"
          placeholder="搜索医生编号、姓名或专长"
        />
        <button
          v-if="searchQuery"
          type="button"
          class="input-suffix-btn"
          aria-label="清空搜索"
          @click="searchQuery = ''"
        >
          <AppIcon name="x" :size="14" />
        </button>
      </div>
    </section>

    <section v-if="filteredDoctors.length" class="doctor-grid">
      <DoctorCard
        v-for="doc in filteredDoctors"
        :key="doc.did"
        :doctor="doc"
        :slots="slotsForDoctor(doc.did)"
        mode="admin"
        @select-slot="openEditSlot"
        @edit-doctor="openEditDoctor"
        @add-slot="openAddSlot"
        @remove-doctor="openRemoveDoctor"
      />
    </section>

    <div v-else class="card empty-state">
      <span class="empty-state-icon">
        <AppIcon name="stethoscope" :size="20" />
      </span>
      <h3 class="empty-state-title">
        {{ store.state.doctors.length ? '未找到匹配的医生' : '尚未录入医生档案' }}
      </h3>
      <p class="empty-state-desc">
        {{ store.state.doctors.length ? '请调整科室筛选或搜索关键词。' : '点击“新增医生”创建档案，或前往数据中心通过 .xls 模板批量导入。' }}
      </p>
      <button v-if="!store.state.doctors.length" type="button" class="btn btn-primary btn-sm" @click="openCreateDoctor">
        新增医生
      </button>
      <button
        v-else
        type="button"
        class="btn btn-secondary btn-sm"
        @click="selectedDept = ''; searchQuery = ''"
      >
        重置筛选
      </button>
    </div>

    <DoctorModal
      :open="doctorModalOpen"
      :doctor="editingDoctor"
      :departments="deptNames"
      @close="doctorModalOpen = false"
    />

    <ScheduleModal
      :open="scheduleModalOpen"
      :doctor="scheduleDoctor"
      :slot="scheduleSlot"
      :default-date="selectedDate"
      @close="scheduleModalOpen = false"
      @saved="onScheduleSaved"
      @request-delete="requestDeleteSlot"
    />

    <ConfirmModal
      :open="Boolean(removeDoctorTarget)"
      title="删除医生档案"
      description="仅可删除无关联排班记录的医生；如该医生仍有历史或未来排班，请先清理排班。"
      :details="
        removeDoctorTarget
          ? [
              { label: '医生 ID', value: removeDoctorTarget.did },
              { label: '姓名 / 科室', value: `${removeDoctorTarget.dname} · ${removeDoctorTarget.dept}` },
            ]
          : []
      "
      confirm-text="确认删除"
      danger
      :loading="removingDoctor"
      :error="removeDoctorError"
      @close="removeDoctorTarget = null"
      @confirm="confirmRemoveDoctor"
    />

    <ConfirmModal
      :open="Boolean(deleteSlotTarget)"
      title="删除出诊排班"
      description="仅可删除无预约历史的排班号源；删除后无法恢复。"
      :details="
        deleteSlotTarget
          ? [
              { label: '医生', value: `${deleteSlotDoctor?.dname || ''} (${deleteSlotTarget.did})` },
              { label: '出诊时间', value: deleteSlotTarget.visit },
              { label: '当前状态', value: deleteSlotTarget.availability },
            ]
          : []
      "
      confirm-text="确认删除"
      danger
      :loading="deletingSlot"
      :error="deleteSlotError"
      @close="deleteSlotTarget = null"
      @confirm="confirmDeleteSlot"
    />
  </div>
</template>

<style scoped>
.view-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.kpi-card {
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.kpi-label {
  font-size: 12.5px;
  color: var(--ink-muted);
}

.kpi-value {
  font-size: 26px;
  font-weight: 600;
  color: var(--ink-primary);
  line-height: 1.25;
}

.kpi-brand {
  color: var(--brand);
}

.kpi-note {
  font-size: 12px;
  color: var(--ink-secondary);
}

.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.dept-chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  flex: 1;
  min-width: 240px;
}

.dept-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  border: 1px solid var(--border-light);
  background: var(--bg-surface);
  color: var(--ink-secondary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background var(--t-fast) var(--ease), border-color var(--t-fast) var(--ease),
    color var(--t-fast) var(--ease);
}

.dept-chip:hover {
  border-color: var(--border-strong);
  color: var(--ink-primary);
}

.dept-chip.is-active {
  background: var(--brand);
  border-color: var(--brand);
  color: var(--ink-on-brand);
}

.chip-count {
  font-size: 11.5px;
  opacity: 0.72;
}

.search-box {
  width: 280px;
  flex-shrink: 0;
}

.search-input {
  min-height: 36px;
  font-size: 13.5px;
  border-radius: var(--radius-pill);
}

.doctor-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

@media (max-width: 880px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .doctor-grid {
    grid-template-columns: 1fr;
  }

  .search-box {
    width: 100%;
  }
}

@media (max-width: 480px) {
  .kpi-grid {
    grid-template-columns: 1fr 1fr;
    gap: 10px;
  }

  .kpi-value {
    font-size: 22px;
  }
}
</style>
