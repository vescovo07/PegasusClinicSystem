import { reactive, computed } from 'vue'
import { apiPost, setAuthErrorHandler } from '../api/client'
import { showToast } from './useToast'

const SESSION_TOKEN_KEY = 'pegasus_clinic_token'
const SESSION_ADMIN_KEY = 'pegasus_clinic_admin'

const state = reactive({
  token: '',
  isAdmin: false,
  activeTab: 'booking',
  loading: false,
  initialized: false,
  doctors: [],
  slots: [],
  self: null,
  history: [],
})

function persistSession(token, isAdmin) {
  try {
    if (token) {
      sessionStorage.setItem(SESSION_TOKEN_KEY, token)
      sessionStorage.setItem(SESSION_ADMIN_KEY, isAdmin ? '1' : '0')
    } else {
      sessionStorage.removeItem(SESSION_TOKEN_KEY)
      sessionStorage.removeItem(SESSION_ADMIN_KEY)
    }
  } catch {
    // Ignore storage restriction errors
  }
}

export function clearSession(reason = '') {
  state.token = ''
  state.isAdmin = false
  state.activeTab = 'booking'
  state.doctors = []
  state.slots = []
  state.self = null
  state.history = []
  persistSession('', false)
  if (reason) {
    showToast(reason, 'info')
  }
}

setAuthErrorHandler((msg) => {
  if (state.token) {
    clearSession(msg || '登录状态已过期，请重新登录')
  }
})

export async function refreshHome({ silent = false } = {}) {
  if (!state.token) return
  if (!silent) state.loading = true
  try {
    const data = await apiPost('home', {}, state.token)
    state.doctors = Array.isArray(data.doctors) ? data.doctors : []
    state.slots = Array.isArray(data.slots) ? data.slots : []
    state.self = data.self || null
    state.history = Array.isArray(data.history) ? data.history : []
  } finally {
    if (!silent) state.loading = false
  }
}

export async function restoreSession() {
  let savedToken = ''
  let savedAdmin = false
  try {
    savedToken = sessionStorage.getItem(SESSION_TOKEN_KEY) || ''
    savedAdmin = sessionStorage.getItem(SESSION_ADMIN_KEY) === '1'
  } catch {
    savedToken = ''
  }

  if (savedToken) {
    state.token = savedToken
    state.isAdmin = savedAdmin
    state.activeTab = savedAdmin ? 'workbench' : 'booking'
    try {
      await refreshHome()
    } catch {
      clearSession('')
    }
  }
  state.initialized = true
}

export async function loginUser(pid, password, asAdmin = false) {
  const token = await apiPost('login', {
    pid: asAdmin ? 'admin' : String(pid || '').trim(),
    password: String(password || ''),
  })
  state.token = token
  state.isAdmin = Boolean(asAdmin)
  state.activeTab = asAdmin ? 'workbench' : 'booking'
  persistSession(token, asAdmin)
  await refreshHome()
}

export async function registerPatient(form) {
  return apiPost('register', {
    pid: form.pid.trim(),
    card: form.card.trim(),
    pname: form.pname.trim(),
    phone: form.phone.trim(),
    sex: form.sex,
    password: form.password,
  })
}

export async function logoutUser() {
  const token = state.token
  try {
    if (token) {
      await apiPost('logout', {}, token)
    }
  } catch {
    // Clear local session regardless
  } finally {
    clearSession('')
  }
}

export function setActiveTab(tab) {
  state.activeTab = tab
}

const departments = computed(() => {
  const counts = new Map()
  for (const doc of state.doctors) {
    counts.set(doc.dept, (counts.get(doc.dept) || 0) + 1)
  }
  return Array.from(counts.entries())
    .map(([name, count]) => ({ name, count }))
    .sort((a, b) => a.name.localeCompare(b.name, 'zh-CN'))
})

const availableDates = computed(() => {
  const set = new Set()
  for (const s of state.slots) {
    if (s.visit && s.visit.length >= 10) {
      set.add(s.visit.slice(0, 10))
    }
  }
  return Array.from(set).sort()
})

const patientBookedTimeSet = computed(() => {
  const set = new Set()
  for (const r of state.history) {
    if (r.state === '已预约' && r.visit) {
      set.add(r.visit)
    }
  }
  return set
})

const activeAppointmentCount = computed(() =>
  state.history.reduce((sum, r) => sum + (r.state === '已预约' ? 1 : 0), 0),
)

export function useClinicStore() {
  return {
    state,
    departments,
    availableDates,
    patientBookedTimeSet,
    activeAppointmentCount,
    restoreSession,
    refreshHome,
    loginUser,
    registerPatient,
    logoutUser,
    clearSession,
    setActiveTab,
  }
}
