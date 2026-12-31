<script setup>
import { computed, ref, watch } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import DateStrip from '../components/DateStrip.vue'
import DoctorCard from '../components/DoctorCard.vue'
import BookingModal from '../components/BookingModal.vue'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import { getGreeting } from '../utils/time'

const store = useClinicStore()

const selectedDept = ref('')
const selectedDate = ref('')
const searchQuery = ref('')

const bookingModalOpen = ref(false)
const bookingSlot = ref(null)
const bookingDoctor = ref(null)

watch(
  () => store.availableDates.value,
  (dates) => {
    if (!dates.includes(selectedDate.value)) {
      selectedDate.value = dates[0] || ''
    }
  },
  { immediate: true },
)

watch(
  () => store.departments.value,
  (depts) => {
    if (selectedDept.value && !depts.some((d) => d.name === selectedDept.value)) {
      selectedDept.value = ''
    }
  },
)

const totalAvailableSlots = computed(
  () => store.state.slots.filter((s) => s.availability !== '已约满').length,
)

const filteredDoctors = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  return store.state.doctors.filter((doc) => {
    if (selectedDept.value && doc.dept !== selectedDept.value) return false
    if (!q) return true
    return `${doc.dname} ${doc.dept} ${doc.specialty}`.toLowerCase().includes(q)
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

function handleSelectSlot(slot, doctor) {
  if (slot.availability === '已约满') {
    showToast('该号源已约满，请选择其他时间', 'info')
    return
  }
  if (store.patientBookedTimeSet.value.has(slot.visit)) {
    showToast('您在该时间段已有预约，同一时段仅可预约一个号源', 'info', 3800)
    return
  }
  bookingSlot.value = slot
  bookingDoctor.value = doctor
  bookingModalOpen.value = true
}

function resetFilters() {
  selectedDept.value = ''
  searchQuery.value = ''
}
</script>

<template>
  <div class="view-stack">
    <section class="page-head">
      <div>
        <h1 class="page-title">{{ store.state.self?.pname }}，{{ getGreeting() }}</h1>
        <p class="page-subtitle tabular">
          当前共 {{ store.state.doctors.length }} 位出诊医生，未来有 {{ totalAvailableSlots }} 个可约号源（每个号源 30 分钟）。
        </p>
      </div>
      <button
        type="button"
        class="btn btn-secondary btn-sm"
        @click="store.setActiveTab('appointments')"
      >
        <AppIcon name="file-text" :size="14" />
        <span class="tabular">我的预约（{{ store.activeAppointmentCount.value }}）</span>
      </button>
    </section>

    <DateStrip
      :dates="store.availableDates.value"
      :selected="selectedDate"
      :counts-by-date="countsByDate"
      mode="patient"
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
          placeholder="搜索医生姓名、专长或科室"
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
        :booked-time-set="store.patientBookedTimeSet.value"
        mode="patient"
        @select-slot="handleSelectSlot"
      />
    </section>

    <div v-else class="card empty-state">
      <span class="empty-state-icon">
        <AppIcon name="stethoscope" :size="20" />
      </span>
      <h3 class="empty-state-title">没有找到匹配的医生</h3>
      <p class="empty-state-desc">请尝试切换科室筛选条件，或更换医生姓名、专长关键词。</p>
      <button type="button" class="btn btn-secondary btn-sm" @click="resetFilters">
        重置筛选条件
      </button>
    </div>

    <BookingModal
      :open="bookingModalOpen"
      :slot="bookingSlot"
      :doctor="bookingDoctor"
      @close="bookingModalOpen = false"
    />
  </div>
</template>

<style scoped>
.view-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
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
  .doctor-grid {
    grid-template-columns: 1fr;
  }

  .search-box {
    width: 100%;
  }
}
</style>
