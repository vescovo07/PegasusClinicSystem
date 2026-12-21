<script setup>
import { computed, ref } from 'vue'
import AppIcon from './AppIcon.vue'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'

const store = useClinicStore()
const refreshing = ref(false)

const navItems = computed(() => {
  if (store.state.isAdmin) {
    return [
      { key: 'workbench', label: '医生与排班' },
      { key: 'datacenter', label: '数据中心' },
    ]
  }
  return [
    { key: 'booking', label: '预约挂号' },
    {
      key: 'appointments',
      label: '我的预约',
      badge: store.activeAppointmentCount.value,
    },
    { key: 'profile', label: '个人资料' },
  ]
})

const userLabel = computed(() => {
  if (store.state.isAdmin) return '院方管理员'
  return store.state.self?.pname || '患者'
})

const userSub = computed(() => {
  if (store.state.isAdmin) return 'admin'
  const pid = store.state.self?.pid || ''
  return pid.length === 10 ? `${pid.slice(0, 3)}···${pid.slice(-3)}` : pid
})

async function handleRefresh() {
  if (refreshing.value) return
  refreshing.value = true
  try {
    await store.refreshHome({ silent: true })
    showToast('数据已同步', 'success', 1800)
  } catch (err) {
    showToast(err.message, 'error')
  } finally {
    refreshing.value = false
  }
}

async function handleLogout() {
  await store.logoutUser()
  showToast('已安全退出', 'info', 2200)
}
</script>

<template>
  <header class="app-header">
    <div class="container header-inner">
      <div class="brand-group">
        <span class="brand-mark" aria-hidden="true">
          <AppIcon name="medical-cross" :size="15" :stroke-width="2.2" />
        </span>
        <div class="brand-text">
          <span class="brand-name">飞马星球医院</span>
          <span class="brand-role">{{ store.state.isAdmin ? '院方管理台' : '门诊预约' }}</span>
        </div>
      </div>

      <nav class="header-nav" aria-label="主导航">
        <button
          v-for="item in navItems"
          :key="item.key"
          type="button"
          class="nav-item"
          :class="{ 'is-active': store.state.activeTab === item.key }"
          @click="store.setActiveTab(item.key)"
        >
          <span>{{ item.label }}</span>
          <span v-if="item.badge" class="nav-badge tabular">{{ item.badge }}</span>
        </button>
      </nav>

      <div class="header-actions">
        <button
          type="button"
          class="btn btn-ghost btn-sm icon-only"
          title="同步最新号源"
          aria-label="同步最新号源"
          :disabled="refreshing"
          @click="handleRefresh"
        >
          <AppIcon name="refresh" :size="15" :class="{ spinning: refreshing }" />
        </button>

        <div class="user-chip">
          <span class="user-avatar">
            <AppIcon :name="store.state.isAdmin ? 'shield' : 'user'" :size="14" />
          </span>
          <div class="user-meta">
            <span class="user-name">{{ userLabel }}</span>
            <span class="user-id mono">{{ userSub }}</span>
          </div>
        </div>

        <button type="button" class="btn btn-ghost btn-sm logout-btn" @click="handleLogout">
          <AppIcon name="log-out" :size="14" />
          <span class="logout-label">退出</span>
        </button>
      </div>
    </div>
  </header>
</template>

<style scoped>
.app-header {
  position: sticky;
  top: 0;
  z-index: var(--z-header);
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--border-light);
}

.header-inner {
  min-height: var(--header-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
}

.brand-group {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.brand-mark {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: var(--brand);
  color: var(--ink-on-brand);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.brand-text {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.brand-name {
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0.01em;
  color: var(--ink-primary);
}

.brand-role {
  font-size: 12px;
  color: var(--ink-muted);
  padding: 1px 7px;
  border-radius: var(--radius-pill);
  background: var(--bg-sand-soft);
  border: 1px solid var(--border-light);
}

.header-nav {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border-radius: var(--radius-sm);
  background: var(--bg-sand-soft);
  border: 1px solid var(--border-light);
}

.nav-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 14px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--ink-secondary);
  font-size: 13.5px;
  font-weight: 500;
  cursor: pointer;
  white-space: nowrap;
  transition: background var(--t-fast) var(--ease), color var(--t-fast) var(--ease),
    box-shadow var(--t-fast) var(--ease);
}

.nav-item:hover {
  color: var(--ink-primary);
}

.nav-item.is-active {
  background: var(--bg-surface);
  color: var(--brand);
  box-shadow: var(--shadow-xs);
}

.nav-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: var(--radius-pill);
  background: var(--brand);
  color: var(--ink-on-brand);
  font-size: 11px;
  font-weight: 600;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.icon-only {
  width: 32px;
  padding: 0;
}

.spinning {
  animation: spin 0.7s linear infinite;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 5px;
  border-radius: var(--radius-pill);
  background: var(--bg-subtle);
  border: 1px solid var(--border-light);
}

.user-avatar {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--brand-soft);
  color: var(--brand);
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.user-name {
  font-size: 12.5px;
  font-weight: 500;
  color: var(--ink-primary);
}

.user-id {
  font-size: 10.5px;
  color: var(--ink-muted);
}

.logout-btn {
  color: var(--ink-secondary);
}

@media (max-width: 900px) {
  .brand-role,
  .user-meta {
    display: none;
  }

  .user-chip {
    padding: 3px;
  }
}

@media (max-width: 640px) {
  .header-inner {
    flex-wrap: wrap;
    padding: 10px 0;
    gap: 10px;
  }

  .header-nav {
    order: 3;
    width: 100%;
    display: flex;
  }

  .nav-item {
    flex: 1;
    justify-content: center;
    padding: 7px 8px;
    font-size: 13px;
  }

  .logout-label {
    display: none;
  }

  .logout-btn {
    width: 32px;
    padding: 0;
  }
}
</style>
