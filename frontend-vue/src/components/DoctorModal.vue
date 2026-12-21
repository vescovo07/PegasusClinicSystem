<script setup>
import { computed, reactive, ref, watch } from 'vue'
import BaseModal from './BaseModal.vue'
import AppIcon from './AppIcon.vue'
import { apiPost } from '../api/client'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import { isValidDoctorId, isValidPassword } from '../utils/validators'

const props = defineProps({
  open: { type: Boolean, default: false },
  doctor: { type: Object, default: null },
  departments: { type: Array, default: () => [] },
})

const emit = defineEmits(['close', 'saved'])

const store = useClinicStore()
const isEdit = computed(() => Boolean(props.doctor?.did))

const form = reactive({
  did: '',
  dname: '',
  dept: '',
  specialty: '',
  password: '',
})

const showPassword = ref(false)
const submitting = ref(false)
const errorMsg = ref('')

watch(
  () => props.open,
  (val) => {
    if (!val) return
    errorMsg.value = ''
    showPassword.value = false
    if (props.doctor?.did) {
      form.did = props.doctor.did
      form.dname = props.doctor.dname
      form.dept = props.doctor.dept
      form.specialty = props.doctor.specialty
      form.password = ''
    } else {
      form.did = ''
      form.dname = ''
      form.dept = ''
      form.specialty = ''
      form.password = ''
    }
  },
)

const specialtyCount = computed(() => form.specialty.length)

async function handleSubmit() {
  if (submitting.value) return
  errorMsg.value = ''

  if (!isEdit.value && !isValidDoctorId(form.did)) {
    errorMsg.value = '医生 ID 须为 8 位数字'
    return
  }
  if (!form.dname.trim() || form.dname.length > 20) {
    errorMsg.value = '医生姓名必填，最多 20 个字符'
    return
  }
  if (!form.dept.trim() || form.dept.length > 30) {
    errorMsg.value = '科室必填，最多 30 个字符'
    return
  }
  if (!form.specialty.trim() || form.specialty.length > 200) {
    errorMsg.value = '专长描述必填，最多 200 个字符'
    return
  }
  if (!isEdit.value && !isValidPassword(form.password)) {
    errorMsg.value = '初始密码须为 4 至 128 位字符'
    return
  }
  if (isEdit.value && form.password && !isValidPassword(form.password)) {
    errorMsg.value = '新密码须为 4 至 128 位字符'
    return
  }

  submitting.value = true
  try {
    const action = isEdit.value ? 'edit' : 'create'
    const msg = await apiPost(
      action,
      {
        did: form.did.trim(),
        dname: form.dname.trim(),
        dept: form.dept.trim(),
        specialty: form.specialty.trim(),
        password: form.password,
      },
      store.state.token,
    )
    await store.refreshHome({ silent: true })
    showToast(msg, 'success')
    emit('saved')
    emit('close')
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <BaseModal
    :open="open"
    :title="isEdit ? '编辑医生档案' : '新增医生档案'"
    :subtitle="isEdit ? '修改基础资料不会影响已有历史预约记录' : '创建医生后可立即为其添加出诊排班'"
    width="500px"
    :error="errorMsg"
    :close-on-backdrop="!submitting"
    @close="emit('close')"
  >
    <form id="doctor-form" class="modal-form" @submit.prevent="handleSubmit">
      <div class="form-row-2">
        <div class="field">
          <label class="field-label" for="doc-did">医生 ID</label>
          <input
            id="doc-did"
            v-model="form.did"
            type="text"
            class="input mono"
            maxlength="8"
            placeholder="8 位数字"
            :readonly="isEdit"
            required
          />
        </div>

        <div class="field">
          <label class="field-label" for="doc-name">姓名</label>
          <input
            id="doc-name"
            v-model="form.dname"
            type="text"
            class="input"
            maxlength="20"
            placeholder="最多 20 字符"
            required
          />
        </div>
      </div>

      <div class="field">
        <label class="field-label" for="doc-dept">科室</label>
        <input
          id="doc-dept"
          v-model="form.dept"
          type="text"
          class="input"
          maxlength="30"
          list="pegasus-dept-options"
          placeholder="选择已有科室或输入新科室"
          required
        />
        <datalist id="pegasus-dept-options">
          <option v-for="d in departments" :key="d" :value="d" />
        </datalist>
      </div>

      <div class="field">
        <div class="field-header">
          <label class="field-label" for="doc-spec">专长描述</label>
          <span class="field-hint tabular">{{ specialtyCount }}/200</span>
        </div>
        <textarea
          id="doc-spec"
          v-model="form.specialty"
          class="textarea"
          maxlength="200"
          rows="3"
          placeholder="例如：高血压管理、心律失常与冠心病随访"
          required
        />
      </div>

      <div class="field">
        <label class="field-label" for="doc-pass">
          {{ isEdit ? '重置密码（留空则保留原密码）' : '初始密码' }}
        </label>
        <div class="input-group">
          <input
            id="doc-pass"
            v-model="form.password"
            :type="showPassword ? 'text' : 'password'"
            class="input has-suffix"
            maxlength="128"
            :placeholder="isEdit ? '不修改请留空' : '至少 4 位字符'"
            :required="!isEdit"
          />
          <button
            type="button"
            class="input-suffix-btn"
            :aria-label="showPassword ? '隐藏密码' : '显示密码'"
            @click="showPassword = !showPassword"
          >
            <AppIcon :name="showPassword ? 'eye-off' : 'eye'" :size="16" />
          </button>
        </div>
      </div>
    </form>

    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="emit('close')">
        取消
      </button>
      <button
        type="submit"
        form="doctor-form"
        class="btn btn-primary"
        :disabled="submitting"
      >
        <span v-if="submitting" class="spinner" aria-hidden="true" />
        {{ isEdit ? '保存更改' : '创建医生' }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.modal-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.form-row-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

@media (max-width: 520px) {
  .form-row-2 {
    grid-template-columns: 1fr;
  }
}
</style>
