<script setup>
import { computed, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import ConfirmModal from '../components/ConfirmModal.vue'
import { apiPost } from '../api/client'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import { formatDateMeta, formatTimeRange, isCancelable } from '../utils/time'
import { getStateBadgeClass } from '../utils/validators'

const store = useClinicStore()
const statusFilter = ref('ALL')
const copiedAid = ref('')

const cancelTarget = ref(null)
const canceling = ref(false)
const cancelError = ref('')

const tabs = computed(() => {
  const all = store.state.history
  return [
    { key: 'ALL', label: '全部', count: all.length },
    { key: '已预约', label: '待诊', count: all.filter((r) => r.state === '已预约').length },
    { key: '已完成', label: '已完成', count: all.filter((r) => r.state === '已完成').length },
    { key: '已取消', label: '已取消', count: all.filter((r) => r.state === '已取消').length },
  ]
})

const filteredRecords = computed(() => {
  if (statusFilter.value === 'ALL') return store.state.history
  return store.state.history.filter((r) => r.state === statusFilter.value)
})

function stateAccentClass(state) {
  if (state === '已预约') return 'accent-active'
  if (state === '已完成') return 'accent-done'
  return 'accent-canceled'
}

async function copyAid(aid) {
  try {
    await navigator.clipboard.writeText(String(aid))
    copiedAid.value = String(aid)
    showToast('已复制预约号', 'success', 1800)
    setTimeout(() => {
      if (copiedAid.value === String(aid)) copiedAid.value = ''
    }, 1800)
  } catch {
    showToast('当前环境不支持自动复制', 'info')
  }
}

function openCancel(record) {
  cancelError.value = ''
  cancelTarget.value = record
}

async function confirmCancel() {
  if (!cancelTarget.value || canceling.value) return
  canceling.value = true
  cancelError.value = ''
  try {
    const msg = await apiPost(
      'cancel',
      { aid: String(cancelTarget.value.aid) },
      store.state.token,
    )
    await store.refreshHome({ silent: true })
    showToast(msg, 'success')
    cancelTarget.value = null
  } catch (err) {
    cancelError.value = err.message
  } finally {
    canceling.value = false
  }
}
</script>

<template>
  <div class="view-stack">
    <section class="page-head">
      <div>
        <h1 class="page-title">我的预约</h1>
        <p class="page-subtitle">已结束的待诊记录会在服务请求时按北京时间自动更新为“已完成”。</p>
      </div>
      <div class="segmented" role="tablist" aria-label="预约状态筛选">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          role="tab"
          :aria-selected="statusFilter === tab.key"
          class="segmented-btn"
          :class="{ 'is-active': statusFilter === tab.key }"
          @click="statusFilter = tab.key"
        >
          <span>{{ tab.label }}</span>
          <span class="tab-count tabular">{{ tab.count }}</span>
        </button>
      </div>
    </section>

    <section v-if="filteredRecords.length" class="record-list">
      <article
        v-for="record in filteredRecords"
        :key="record.aid"
        class="record-card card"
        :class="stateAccentClass(record.state)"
      >
        <div class="record-main">
          <div class="record-time-row">
            <span class="record-date tabular">
              {{ formatDateMeta(record.visit.slice(0, 10)).fullLabel }}
            </span>
            <span class="record-range tabular">{{ formatTimeRange(record.visit) }}</span>
          </div>

          <div class="record-doc-row">
            <span class="record-doc">{{ record.dname }} 医生</span>
            <span class="record-dept">{{ record.dept }}</span>
          </div>

          <div class="record-aid-row">
            <span class="aid-label">预约号</span>
            <span class="aid-value mono">{{ record.aid }}</span>
            <button
              type="button"
              class="copy-btn"
              :title="copiedAid === String(record.aid) ? '已复制' : '复制预约号'"
              @click="copyAid(record.aid)"
            >
              <AppIcon :name="copiedAid === String(record.aid) ? 'check' : 'copy'" :size="13" />
              <span>{{ copiedAid === String(record.aid) ? '已复制' : '复制' }}</span>
            </button>
          </div>
        </div>

        <div class="record-side">
          <span class="badge" :class="getStateBadgeClass(record.state)">{{ record.state }}</span>

          <template v-if="record.state === '已预约'">
            <button
              v-if="isCancelable(record.visit)"
              type="button"
              class="btn btn-danger-outline btn-sm"
              @click="openCancel(record)"
            >
              取消预约
            </button>
            <span v-else class="cancel-locked">距开诊不足 30 分钟，不可取消</span>
          </template>
        </div>
      </article>
    </section>

    <div v-else class="card empty-state">
      <span class="empty-state-icon">
        <AppIcon name="calendar" :size="20" />
      </span>
      <h3 class="empty-state-title">
        {{ statusFilter === 'ALL' ? '暂无预约记录' : `暂无“${statusFilter}”记录` }}
      </h3>
      <p class="empty-state-desc">
        {{ statusFilter === 'ALL' ? '选择科室和出诊时间即可在线预约半小时门诊号源。' : '切换其他状态标签可查看历史预约。' }}
      </p>
      <button
        v-if="statusFilter === 'ALL'"
        type="button"
        class="btn btn-primary btn-sm"
        @click="store.setActiveTab('booking')"
      >
        前往预约挂号
      </button>
      <button
        v-else
        type="button"
        class="btn btn-secondary btn-sm"
        @click="statusFilter = 'ALL'"
      >
        查看全部记录
      </button>
    </div>

    <ConfirmModal
      :open="Boolean(cancelTarget)"
      title="取消门诊预约"
      description="取消后该号源将立即释放供其他患者预约，预约记录状态更新为“已取消”。"
      :details="
        cancelTarget
          ? [
              { label: '预约号', value: cancelTarget.aid },
              { label: '就诊时间', value: `${cancelTarget.visit.slice(0, 10)} ${formatTimeRange(cancelTarget.visit)}` },
              { label: '医生科室', value: `${cancelTarget.dname} · ${cancelTarget.dept}` },
            ]
          : []
      "
      confirm-text="确认取消"
      cancel-text="保留预约"
      danger
      :loading="canceling"
      :error="cancelError"
      @close="cancelTarget = null"
      @confirm="confirmCancel"
    />
  </div>
</template>

<style scoped>
.view-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.tab-count {
  font-size: 11.5px;
  color: var(--ink-muted);
}

.record-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.record-card {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 18px 20px 18px 24px;
  overflow: hidden;
}

.record-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: var(--border-strong);
}

.record-card.accent-active::before {
  background: var(--brand);
}

.record-card.accent-done::before {
  background: #64748B;
}

.record-card.accent-canceled::before {
  background: #D0CCC1;
}

.record-main {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.record-time-row {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 10px;
}

.record-date {
  font-size: 14px;
  font-weight: 500;
  color: var(--ink-secondary);
}

.record-range {
  font-size: 16.5px;
  font-weight: 600;
  color: var(--ink-primary);
}

.record-doc-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.record-doc {
  font-size: 14.5px;
  font-weight: 500;
  color: var(--ink-primary);
}

.record-dept {
  font-size: 12px;
  padding: 1px 7px;
  border-radius: 5px;
  background: var(--bg-sand-soft);
  color: var(--ink-secondary);
  border: 1px solid var(--border-light);
}

.record-aid-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--ink-muted);
}

.aid-value {
  color: var(--ink-secondary);
}

.copy-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 7px;
  border: 1px solid var(--border-light);
  border-radius: 5px;
  background: var(--bg-subtle);
  color: var(--ink-secondary);
  font-size: 11.5px;
  cursor: pointer;
  transition: background var(--t-fast) var(--ease), color var(--t-fast) var(--ease);
}

.copy-btn:hover {
  background: var(--bg-sand-soft);
  color: var(--ink-primary);
}

.record-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
  flex-shrink: 0;
}

.cancel-locked {
  font-size: 12px;
  color: var(--warn);
}

@media (max-width: 640px) {
  .record-card {
    flex-direction: column;
    align-items: flex-start;
    padding: 16px 16px 16px 20px;
  }

  .record-side {
    width: 100%;
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
    padding-top: 10px;
    border-top: 1px solid var(--border-light);
  }
}
</style>
