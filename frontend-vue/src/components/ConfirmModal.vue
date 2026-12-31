<script setup>
import BaseModal from './BaseModal.vue'

defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, required: true },
  description: { type: String, default: '' },
  details: { type: Array, default: () => [] },
  confirmText: { type: String, default: '确认' },
  cancelText: { type: String, default: '取消' },
  danger: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
})

const emit = defineEmits(['close', 'confirm'])
</script>

<template>
  <BaseModal
    :open="open"
    :title="title"
    :error="error"
    width="440px"
    :close-on-backdrop="!loading"
    @close="emit('close')"
  >
    <p v-if="description" class="confirm-desc">{{ description }}</p>

    <dl v-if="details.length" class="confirm-details">
      <div v-for="item in details" :key="item.label" class="confirm-row">
        <dt>{{ item.label }}</dt>
        <dd class="tabular">{{ item.value }}</dd>
      </div>
    </dl>

    <slot />

    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="loading" @click="emit('close')">
        {{ cancelText }}
      </button>
      <button
        type="button"
        class="btn"
        :class="danger ? 'btn-danger' : 'btn-primary'"
        :disabled="loading"
        @click="emit('confirm')"
      >
        <span v-if="loading" class="spinner" aria-hidden="true" />
        {{ confirmText }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.confirm-desc {
  font-size: 14px;
  line-height: 1.6;
  color: var(--ink-secondary);
}

.confirm-details {
  margin: 0;
  padding: 12px 14px;
  border-radius: var(--radius-sm);
  background: var(--bg-subtle);
  border: 1px solid var(--border-light);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.confirm-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
}

.confirm-row dt {
  color: var(--ink-muted);
  flex-shrink: 0;
}

.confirm-row dd {
  margin: 0;
  color: var(--ink-primary);
  font-weight: 500;
  text-align: right;
  word-break: break-all;
}
</style>
