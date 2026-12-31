<script setup>
import { watch, onUnmounted } from 'vue'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, default: '' },
  subtitle: { type: String, default: '' },
  width: { type: String, default: '480px' },
  error: { type: String, default: '' },
  closeOnBackdrop: { type: Boolean, default: true },
})

const emit = defineEmits(['close'])

function handleKeydown(e) {
  if (e.key === 'Escape' && props.open) {
    emit('close')
  }
}

function syncBodyLock(active) {
  if (active) {
    document.body.classList.add('modal-open')
    window.addEventListener('keydown', handleKeydown)
  } else {
    document.body.classList.remove('modal-open')
    window.removeEventListener('keydown', handleKeydown)
  }
}

watch(
  () => props.open,
  (val) => syncBodyLock(val),
  { immediate: true },
)

onUnmounted(() => {
  syncBodyLock(false)
})

function onBackdropClick() {
  if (props.closeOnBackdrop) {
    emit('close')
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="modal">
      <div
        v-if="open"
        class="modal-backdrop"
        role="dialog"
        aria-modal="true"
        :aria-label="title"
        @mousedown.self="onBackdropClick"
      >
        <div class="modal-panel" :style="{ maxWidth: width }">
          <header class="modal-head">
            <div class="modal-titles">
              <slot name="title">
                <h2 class="modal-title">{{ title }}</h2>
              </slot>
              <p v-if="subtitle" class="modal-subtitle">{{ subtitle }}</p>
            </div>
            <button
              type="button"
              class="modal-close"
              aria-label="关闭窗口"
              @click="emit('close')"
            >
              <AppIcon name="x" :size="18" />
            </button>
          </header>

          <div class="modal-body">
            <slot />
            <div v-if="error" class="callout callout-danger modal-error" role="alert">
              <AppIcon name="alert-circle" :size="16" class="callout-icon" />
              <span>{{ error }}</span>
            </div>
          </div>

          <footer v-if="$slots.footer" class="modal-foot">
            <slot name="footer" />
          </footer>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: var(--z-modal);
  background: rgba(20, 26, 23, 0.46);
  backdrop-filter: blur(2px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  overflow-y: auto;
}

.modal-panel {
  width: 100%;
  background: var(--bg-surface);
  border: 1px solid var(--border-light);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  max-height: calc(100vh - 40px);
  display: flex;
  flex-direction: column;
}

.modal-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 20px 22px 16px;
  border-bottom: 1px solid var(--border-light);
}

.modal-titles {
  min-width: 0;
}

.modal-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--ink-primary);
  line-height: 1.35;
}

.modal-subtitle {
  margin-top: 3px;
  font-size: 13px;
  color: var(--ink-secondary);
}

.modal-close {
  width: 30px;
  height: 30px;
  border: 0;
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--ink-muted);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  flex-shrink: 0;
  transition: background var(--t-fast) var(--ease), color var(--t-fast) var(--ease);
}

.modal-close:hover {
  background: var(--bg-sand-soft);
  color: var(--ink-primary);
}

.modal-body {
  padding: 18px 22px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.modal-error {
  margin-top: 2px;
}

.modal-foot {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  padding: 14px 22px;
  background: var(--bg-subtle);
  border-top: 1px solid var(--border-light);
}

@media (max-width: 640px) {
  .modal-backdrop {
    padding: 12px;
    align-items: flex-end;
  }

  .modal-panel {
    max-height: calc(100vh - 24px);
    border-radius: 16px 16px 12px 12px;
  }

  .modal-head {
    padding: 16px 18px 14px;
  }

  .modal-body {
    padding: 16px 18px;
  }

  .modal-foot {
    padding: 12px 18px;
  }
}
</style>
