<script setup>
import AppIcon from './AppIcon.vue'
import { useToast } from '../composables/useToast'

const { toasts, dismissToast } = useToast()

function iconFor(type) {
  if (type === 'success') return 'check'
  if (type === 'error') return 'alert-circle'
  return 'info'
}
</script>

<template>
  <Teleport to="body">
    <div class="toast-region" aria-live="polite" aria-atomic="true">
      <TransitionGroup name="toast">
        <div
          v-for="item in toasts"
          :key="item.id"
          class="toast-item"
          :class="`toast-${item.type}`"
          role="status"
        >
          <span class="toast-icon">
            <AppIcon :name="iconFor(item.type)" :size="15" :stroke-width="2" />
          </span>
          <span class="toast-message">{{ item.message }}</span>
          <button
            type="button"
            class="toast-close"
            aria-label="关闭提示"
            @click="dismissToast(item.id)"
          >
            <AppIcon name="x" :size="14" />
          </button>
        </div>
      </TransitionGroup>
    </div>
  </Teleport>
</template>

<style scoped>
.toast-region {
  position: fixed;
  bottom: 24px;
  left: 50%;
  transform: translateX(-50%);
  z-index: var(--z-toast);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  pointer-events: none;
  max-width: min(460px, calc(100vw - 24px));
  width: 100%;
}

.toast-item {
  pointer-events: auto;
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 10px 12px 10px 13px;
  border-radius: var(--radius-md);
  background: #1C2421;
  color: #F6F5F1;
  box-shadow: var(--shadow-lg);
  border: 1px solid rgba(255, 255, 255, 0.08);
  font-size: 13.5px;
  line-height: 1.4;
  max-width: 100%;
}

.toast-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  flex-shrink: 0;
  background: rgba(255, 255, 255, 0.12);
}

.toast-success .toast-icon {
  background: rgba(74, 179, 138, 0.22);
  color: #8CE2BF;
}

.toast-error {
  background: #3A1916;
  border-color: rgba(254, 205, 202, 0.22);
}

.toast-error .toast-icon {
  background: rgba(248, 113, 113, 0.2);
  color: #FCA5A5;
}

.toast-message {
  word-break: break-word;
}

.toast-close {
  margin-left: 4px;
  border: 0;
  background: transparent;
  color: rgba(246, 245, 241, 0.65);
  width: 22px;
  height: 22px;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  flex-shrink: 0;
}

.toast-close:hover {
  background: rgba(255, 255, 255, 0.12);
  color: #FFFFFF;
}
</style>
