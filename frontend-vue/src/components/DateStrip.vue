<script setup>
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'
import { formatDateMeta } from '../utils/time'

const props = defineProps({
  dates: { type: Array, default: () => [] },
  selected: { type: String, default: '' },
  countsByDate: { type: Object, default: () => ({}) },
  mode: { type: String, default: 'patient' },
})

const emit = defineEmits(['update:selected'])

const items = computed(() =>
  props.dates.map((dateStr) => {
    const meta = formatDateMeta(dateStr)
    const countInfo = props.countsByDate[dateStr] || { available: 0, total: 0 }
    return {
      dateStr,
      ...meta,
      available: countInfo.available,
      total: countInfo.total,
    }
  }),
)
</script>

<template>
  <section class="date-strip-wrap" aria-label="出诊日期选择">
    <div class="strip-label-row">
      <div class="strip-label">
        <AppIcon name="calendar" :size="14" />
        <span>出诊日期</span>
      </div>
      <span class="strip-tz">北京时间 (UTC+8)</span>
    </div>

    <div v-if="items.length" class="date-strip" role="tablist">
      <button
        v-for="item in items"
        :key="item.dateStr"
        type="button"
        role="tab"
        :aria-selected="selected === item.dateStr"
        class="date-pill"
        :class="{
          'is-active': selected === item.dateStr,
          'is-full': mode === 'patient' && item.available === 0,
        }"
        @click="emit('update:selected', item.dateStr)"
      >
        <div class="date-pill-top">
          <span class="date-week">{{ item.weekday }}</span>
          <span v-if="item.relative" class="date-rel">{{ item.relative }}</span>
        </div>
        <div class="date-day tabular">{{ item.shortDate }}</div>
        <div class="date-count tabular">
          <template v-if="mode === 'admin'">{{ item.available }}/{{ item.total }} 余号</template>
          <template v-else-if="item.available > 0">{{ item.available }} 个可约</template>
          <template v-else>已约满</template>
        </div>
      </button>
    </div>

    <div v-else class="date-empty">
      <span>当前暂无未来出诊排班</span>
      <span v-if="mode === 'admin'" class="date-empty-sub">请在下方医生卡片中点击“添加排班”发布号源。</span>
    </div>
  </section>
</template>

<style scoped>
.date-strip-wrap {
  background: var(--bg-surface);
  border: 1px solid var(--border-light);
  border-radius: var(--radius-lg);
  padding: 14px 16px 16px;
}

.strip-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.strip-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ink-secondary);
}

.strip-tz {
  font-size: 11.5px;
  color: var(--ink-muted);
}

.date-strip {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 2px;
  scrollbar-width: thin;
}

.date-pill {
  flex: 1 0 112px;
  max-width: 156px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  border: 1px solid var(--border-light);
  background: var(--bg-subtle);
  color: var(--ink-primary);
  text-align: left;
  cursor: pointer;
  transition: border-color var(--t-fast) var(--ease), background var(--t-fast) var(--ease),
    color var(--t-fast) var(--ease), box-shadow var(--t-fast) var(--ease);
}

.date-pill:hover {
  border-color: var(--brand-border);
  background: var(--bg-surface);
}

.date-pill.is-active {
  background: var(--brand);
  border-color: var(--brand);
  color: var(--ink-on-brand);
  box-shadow: var(--shadow-sm);
}

.date-pill.is-full:not(.is-active) {
  opacity: 0.68;
}

.date-pill-top {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.date-week {
  font-size: 11.5px;
  color: var(--ink-muted);
}

.date-pill.is-active .date-week {
  color: rgba(248, 247, 244, 0.78);
}

.date-rel {
  font-size: 10.5px;
  font-weight: 500;
  padding: 0 5px;
  border-radius: 4px;
  background: var(--brand-soft);
  color: var(--brand);
}

.date-pill.is-active .date-rel {
  background: rgba(255, 255, 255, 0.16);
  color: #FFFFFF;
}

.date-day {
  font-size: 15px;
  font-weight: 600;
  margin-top: 1px;
}

.date-count {
  font-size: 11.5px;
  color: var(--ink-secondary);
}

.date-pill.is-active .date-count {
  color: rgba(248, 247, 244, 0.85);
}

.date-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 4px;
  padding: 16px;
  border-radius: var(--radius-md);
  background: var(--bg-subtle);
  border: 1px dashed var(--border-strong);
  color: var(--ink-secondary);
  font-size: 13px;
}

.date-empty-sub {
  font-size: 12px;
  color: var(--ink-muted);
}
</style>
