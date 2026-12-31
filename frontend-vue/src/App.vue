<script setup>
import { computed, onMounted } from 'vue'
import AppHeader from './components/AppHeader.vue'
import ToastContainer from './components/ToastContainer.vue'
import AuthView from './views/AuthView.vue'
import BookingView from './views/BookingView.vue'
import AppointmentsView from './views/AppointmentsView.vue'
import ProfileView from './views/ProfileView.vue'
import AdminWorkbenchView from './views/AdminWorkbenchView.vue'
import DataCenterView from './views/DataCenterView.vue'
import { useClinicStore } from './composables/useClinicStore'

const store = useClinicStore()

onMounted(() => {
  store.restoreSession()
})

const currentView = computed(() => {
  if (store.state.isAdmin) {
    return store.state.activeTab === 'datacenter' ? DataCenterView : AdminWorkbenchView
  }
  if (store.state.activeTab === 'appointments') return AppointmentsView
  if (store.state.activeTab === 'profile') return ProfileView
  return BookingView
})
</script>

<template>
  <div v-if="!store.state.initialized" class="boot-screen">
    <div class="boot-inner">
      <span class="spinner" aria-hidden="true" />
      <span>正在连接门诊服务…</span>
    </div>
  </div>

  <AuthView v-else-if="!store.state.token" />

  <div v-else class="app-shell">
    <AppHeader />
    <main class="container app-main">
      <Transition name="fade" mode="out-in">
        <component :is="currentView" :key="`${store.state.isAdmin}-${store.state.activeTab}`" />
      </Transition>
    </main>
    <footer class="container app-footer">
      <span>飞马星球医院 · 门诊预约挂号微系统</span>
      <span class="tabular">所有时间以北京时间 (UTC+8) 为准 · 单次号源 30 分钟</span>
    </footer>
  </div>

  <ToastContainer />
</template>

<style scoped>
.boot-screen {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--ink-secondary);
}

.boot-inner {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
}

.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.app-main {
  flex: 1;
  padding: 24px 0 44px;
}

.app-footer {
  padding: 16px 0 28px;
  border-top: 1px solid var(--border-light);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--ink-muted);
}
</style>
