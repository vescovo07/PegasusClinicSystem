import { reactive, readonly } from 'vue'

const state = reactive({
  items: [],
})

let nextId = 1

export function dismissToast(id) {
  const idx = state.items.findIndex((t) => t.id === id)
  if (idx !== -1) {
    clearTimeout(state.items[idx].timer)
    state.items.splice(idx, 1)
  }
}

export function showToast(message, type = 'info', duration = 3600) {
  if (!message) return
  const id = nextId++
  const timer = setTimeout(() => dismissToast(id), duration)
  state.items.push({ id, message: String(message), type, timer })
  if (state.items.length > 4) {
    const oldest = state.items[0]
    if (oldest) dismissToast(oldest.id)
  }
}

export function useToast() {
  return {
    toasts: readonly(state.items),
    showToast,
    dismissToast,
  }
}
