<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { apiDownload, apiPost } from '../api/client'
import { useClinicStore } from '../composables/useClinicStore'
import { showToast } from '../composables/useToast'
import { getBeijingNow, shiftMonth } from '../utils/time'
import { getStateBadgeClass } from '../utils/validators'

const store = useClinicStore()

// Import state
const fileInput = ref(null)
const selectedFile = ref(null)
const isDragging = ref(false)
const importing = ref(false)
const importFeedback = ref(null) // { type: 'success' | 'error', text: string }
const downloadingSample = ref(false)

// Monthly report state
const month = ref(getBeijingNow().month)
const records = ref([])
const loadingPreview = ref(false)
const previewError = ref('')
const exportingType = ref('')
const recordStateFilter = ref('ALL')
const recordQuery = ref('')

async function loadPreview() {
  if (!month.value) return
  loadingPreview.value = true
  previewError.value = ''
  try {
    const data = await apiPost('preview', { month: month.value }, store.state.token)
    records.value = Array.isArray(data) ? data : []
  } catch (err) {
    previewError.value = err.message
    records.value = []
  } finally {
    loadingPreview.value = false
  }
}

onMounted(loadPreview)
watch(month, loadPreview)

function stepMonth(delta) {
  month.value = shiftMonth(month.value, delta)
}

function validateAndPickFile(file) {
  importFeedback.value = null
  if (!file) {
    selectedFile.value = null
    return
  }
  if (!file.name.toLowerCase().endsWith('.xls')) {
    selectedFile.value = null
    importFeedback.value = { type: 'error', text: '请选择 Excel 97–2003 格式的 .xls 文件' }
    return
  }
  if (file.size > 2_000_000) {
    selectedFile.value = null
    importFeedback.value = { type: 'error', text: '文件超过 2 MB 上限，请精简后重试' }
    return
  }
  selectedFile.value = file
}

function onFileChange(e) {
  const file = e.target.files?.[0]
  validateAndPickFile(file)
}

function onDrop(e) {
  isDragging.value = false
  const file = e.dataTransfer?.files?.[0]
  validateAndPickFile(file)
}

function clearFile() {
  selectedFile.value = null
  importFeedback.value = null
  if (fileInput.value) fileInput.value.value = ''
}

function formatSize(bytes) {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(2)} MB`
}

async function handleDownloadSample() {
  if (downloadingSample.value) return
  downloadingSample.value = true
  try {
    await apiDownload('sample', {}, 'sample.xls', store.state.token)
    showToast('已下载动态模板 sample.xls', 'success')
  } catch (err) {
    showToast(err.message, 'error')
  } finally {
    downloadingSample.value = false
  }
}

async function handleImport() {
  if (!selectedFile.value || importing.value) return
  importing.value = true
  importFeedback.value = null
  try {
    const base64 = await new Promise((resolve, reject) => {
      const reader = new FileReader()
      reader.onload = () => {
        const result = String(reader.result || '')
        const idx = result.indexOf(',')
        resolve(idx >= 0 ? result.slice(idx + 1) : result)
      }
      reader.onerror = () => reject(new Error('读取文件失败'))
      reader.readAsDataURL(selectedFile.value)
    })
    const msg = await apiPost('import', { file: base64 }, store.state.token)
    importFeedback.value = { type: 'success', text: msg }
    showToast(msg, 'success', 4500)
    selectedFile.value = null
    if (fileInput.value) fileInput.value.value = ''
    await store.refreshHome({ silent: true })
  } catch (err) {
    importFeedback.value = { type: 'error', text: err.message }
  } finally {
    importing.value = false
  }
}

async function handleExport(type) {
  if (exportingType.value || !month.value) return
  exportingType.value = type
  const filename = `FM-${month.value}.${type}`
  try {
    await apiDownload(type, { month: month.value }, filename, store.state.token)
    showToast(`已生成 ${filename}`, 'success')
  } catch (err) {
    showToast(err.message, 'error')
  } finally {
    exportingType.value = ''
  }
}

const monthlyStats = computed(() => {
  let active = 0
  let done = 0
  let canceled = 0
  for (const r of records.value) {
    if (r.state === '已预约') active += 1
    else if (r.state === '已完成') done += 1
    else if (r.state === '已取消') canceled += 1
  }
  return { total: records.value.length, active, done, canceled }
})

const deptBreakdown = computed(() => {
  const map = new Map()
  for (const r of records.value) {
    const key = r.dept || '未分组'
    if (!map.has(key)) map.set(key, { name: key, total: 0, active: 0, done: 0, canceled: 0 })
    const item = map.get(key)
    item.total += 1
    if (r.state === '已预约') item.active += 1
    else if (r.state === '已完成') item.done += 1
    else if (r.state === '已取消') item.canceled += 1
  }
  return Array.from(map.values()).sort((a, b) => b.total - a.total || a.name.localeCompare(b.name, 'zh-CN'))
})

const doctorBreakdown = computed(() => {
  const map = new Map()
  for (const r of records.value) {
    const key = r.did || r.dname
    if (!map.has(key)) {
      map.set(key, {
        did: r.did,
        dname: r.dname,
        dept: r.dept,
        total: 0,
        active: 0,
        done: 0,
        canceled: 0,
      })
    }
    const item = map.get(key)
    item.total += 1
    if (r.state === '已预约') item.active += 1
    else if (r.state === '已完成') item.done += 1
    else if (r.state === '已取消') item.canceled += 1
  }
  return Array.from(map.values()).sort((a, b) => b.done - a.done || b.total - a.total)
})

const maxDeptTotal = computed(() => Math.max(1, ...deptBreakdown.value.map((d) => d.total)))
const maxDocTotal = computed(() => Math.max(1, ...doctorBreakdown.value.map((d) => d.total)))

const filteredRecords = computed(() => {
  const q = recordQuery.value.trim().toLowerCase()
  return records.value.filter((r) => {
    if (recordStateFilter.value !== 'ALL' && r.state !== recordStateFilter.value) return false
    if (!q) return true
    return `${r.aid} ${r.pid} ${r.did} ${r.dname} ${r.dept} ${r.visit}`.toLowerCase().includes(q)
  })
})
</script>

<template>
  <div class="view-stack">
    <section class="page-head">
      <div>
        <h1 class="page-title">数据中心</h1>
        <p class="page-subtitle">支持批量导入新医生与排班，按出诊月份统计工作量并导出 XLS / PDF 报表。</p>
      </div>
    </section>

    <!-- Batch Import -->
    <section class="card import-panel">
      <div class="import-info">
        <h2 class="panel-title">批量导入医生与排班</h2>
        <p class="panel-desc">
          仅用于批量新增医生；每行代表一个出诊号源，同一批次内相同医生 ID 的资料必须完全一致。
        </p>

        <ul class="rule-list">
          <li>文件格式：Excel 97–2003（<code class="mono">.xls</code>），大小不超过 2 MB，数据行 1–500 行。</li>
          <li>列顺序：<code class="mono">医生ID / 姓名 / 科室 / 专长 / 密码 / 出诊时间</code>。</li>
          <li>原子校验：任一行格式或日期错误将回滚整批，不会写入脏数据。</li>
        </ul>

        <button
          type="button"
          class="btn btn-secondary"
          :disabled="downloadingSample"
          @click="handleDownloadSample"
        >
          <span v-if="downloadingSample" class="spinner" aria-hidden="true" />
          <AppIcon v-else name="download" :size="15" />
          <span>下载动态模板 (sample.xls)</span>
        </button>
      </div>

      <div class="import-drop-col">
        <div
          class="drop-zone"
          :class="{ 'is-dragging': isDragging, 'has-file': Boolean(selectedFile) }"
          @dragover.prevent="isDragging = true"
          @dragleave.prevent="isDragging = false"
          @drop.prevent="onDrop"
          @click="!selectedFile && fileInput?.click()"
        >
          <input
            ref="fileInput"
            type="file"
            accept=".xls"
            class="sr-only"
            @change="onFileChange"
          />

          <template v-if="selectedFile">
            <span class="drop-icon is-ready">
              <AppIcon name="spreadsheet" :size="20" />
            </span>
            <div class="file-name">{{ selectedFile.name }}</div>
            <div class="file-meta tabular">{{ formatSize(selectedFile.size) }} · 就绪等待导入</div>
            <div class="file-actions" @click.stop>
              <button type="button" class="btn btn-ghost btn-sm" :disabled="importing" @click="clearFile">
                移除重选
              </button>
              <button type="button" class="btn btn-primary btn-sm" :disabled="importing" @click="handleImport">
                <span v-if="importing" class="spinner" aria-hidden="true" />
                <AppIcon v-else name="upload" :size="14" />
                <span>开始导入</span>
              </button>
            </div>
          </template>

          <template v-else>
            <span class="drop-icon">
              <AppIcon name="upload" :size="20" />
            </span>
            <div class="drop-title">拖拽 .xls 文件至此，或点击选择文件</div>
            <div class="drop-hint">仅支持 Excel 97–2003 (.xls) · ≤ 2 MB</div>
          </template>
        </div>

        <div
          v-if="importFeedback"
          class="callout"
          :class="importFeedback.type === 'success' ? 'callout-brand' : 'callout-danger'"
          role="status"
        >
          <AppIcon
            :name="importFeedback.type === 'success' ? 'check' : 'alert-circle'"
            :size="15"
            class="callout-icon"
          />
          <span>{{ importFeedback.text }}</span>
        </div>
      </div>
    </section>

    <!-- Monthly Analytics & Export -->
    <section class="card report-panel">
      <header class="report-head">
        <div>
          <h2 class="panel-title">月度门诊统计与导出</h2>
          <p class="panel-desc">按出诊月份统计预约分布，医生工作量按“已完成”单数排序。</p>
        </div>

        <div class="report-controls">
          <div class="month-stepper">
            <button
              type="button"
              class="step-btn"
              aria-label="上一个月"
              @click="stepMonth(-1)"
            >
              <AppIcon name="chevron-left" :size="16" />
            </button>
            <input v-model="month" type="month" class="month-input tabular" aria-label="选择统计月份" />
            <button
              type="button"
              class="step-btn"
              aria-label="下一个月"
              @click="stepMonth(1)"
            >
              <AppIcon name="chevron-right" :size="16" />
            </button>
          </div>

          <button
            type="button"
            class="btn btn-secondary"
            :disabled="exportingType !== ''"
            @click="handleExport('xls')"
          >
            <span v-if="exportingType === 'xls'" class="spinner" aria-hidden="true" />
            <AppIcon v-else name="spreadsheet" :size="15" />
            <span>导出 XLS</span>
          </button>

          <button
            type="button"
            class="btn btn-primary"
            :disabled="exportingType !== ''"
            @click="handleExport('pdf')"
          >
            <span v-if="exportingType === 'pdf'" class="spinner" aria-hidden="true" />
            <AppIcon v-else name="file-text" :size="15" />
            <span>生成 PDF 月报</span>
          </button>
        </div>
      </header>

      <div v-if="previewError" class="callout callout-danger">
        <AppIcon name="alert-circle" :size="15" class="callout-icon" />
        <span>{{ previewError }}</span>
      </div>

      <div class="stat-grid">
        <div class="stat-tile">
          <span class="stat-label">本月总预约</span>
          <span class="stat-val tabular">{{ monthlyStats.total }}</span>
        </div>
        <div class="stat-tile">
          <span class="stat-label">待诊中</span>
          <span class="stat-val stat-brand tabular">{{ monthlyStats.active }}</span>
        </div>
        <div class="stat-tile">
          <span class="stat-label">已完成</span>
          <span class="stat-val tabular">{{ monthlyStats.done }}</span>
        </div>
        <div class="stat-tile">
          <span class="stat-label">已取消</span>
          <span class="stat-val stat-muted tabular">{{ monthlyStats.canceled }}</span>
        </div>
      </div>

      <!-- Live breakdown bars -->
      <div v-if="records.length" class="breakdown-grid">
        <div class="breakdown-card">
          <div class="breakdown-head">
            <h3>各科室预约量</h3>
            <span class="breakdown-sub tabular">{{ deptBreakdown.length }} 个科室</span>
          </div>
          <div class="bar-list">
            <div v-for="item in deptBreakdown" :key="item.name" class="bar-row">
              <div class="bar-meta">
                <span class="bar-name">{{ item.name }}</span>
                <span class="bar-nums tabular">
                  {{ item.total }}
                  <small>完 {{ item.done }} / 待 {{ item.active }} / 退 {{ item.canceled }}</small>
                </span>
              </div>
              <div class="bar-track">
                <div
                  class="bar-fill fill-done"
                  :style="{ width: `${(item.done / maxDeptTotal) * 100}%` }"
                />
                <div
                  class="bar-fill fill-active"
                  :style="{ width: `${(item.active / maxDeptTotal) * 100}%` }"
                />
                <div
                  class="bar-fill fill-canceled"
                  :style="{ width: `${(item.canceled / maxDeptTotal) * 100}%` }"
                />
              </div>
            </div>
          </div>
        </div>

        <div class="breakdown-card">
          <div class="breakdown-head">
            <h3>医生工作量</h3>
            <span class="breakdown-sub tabular">{{ doctorBreakdown.length }} 位医生</span>
          </div>
          <div class="bar-list">
            <div v-for="item in doctorBreakdown" :key="item.did" class="bar-row">
              <div class="bar-meta">
                <span class="bar-name">
                  {{ item.dname }}
                  <small class="bar-dept">{{ item.dept }}</small>
                </span>
                <span class="bar-nums tabular">
                  {{ item.total }}
                  <small>已完成 {{ item.done }}</small>
                </span>
              </div>
              <div class="bar-track">
                <div
                  class="bar-fill fill-done"
                  :style="{ width: `${(item.done / maxDocTotal) * 100}%` }"
                />
                <div
                  class="bar-fill fill-active"
                  :style="{ width: `${(item.active / maxDocTotal) * 100}%` }"
                />
                <div
                  class="bar-fill fill-canceled"
                  :style="{ width: `${(item.canceled / maxDocTotal) * 100}%` }"
                />
              </div>
            </div>
          </div>
        </div>
      </div>

      <div v-if="records.length" class="legend-row">
        <span class="legend-item"><i class="lg-dot fill-done" />已完成</span>
        <span class="legend-item"><i class="lg-dot fill-active" />待诊（已预约）</span>
        <span class="legend-item"><i class="lg-dot fill-canceled" />已取消</span>
      </div>

      <!-- Detail Table -->
      <div class="table-toolbar">
        <div class="segmented">
          <button
            v-for="opt in [
              { key: 'ALL', label: '全部' },
              { key: '已预约', label: '待诊' },
              { key: '已完成', label: '已完成' },
              { key: '已取消', label: '已取消' },
            ]"
            :key="opt.key"
            type="button"
            class="segmented-btn"
            :class="{ 'is-active': recordStateFilter === opt.key }"
            @click="recordStateFilter = opt.key"
          >
            {{ opt.label }}
          </button>
        </div>

        <div class="input-group table-search">
          <span class="input-prefix">
            <AppIcon name="search" :size="14" />
          </span>
          <input
            v-model="recordQuery"
            type="search"
            class="input has-prefix search-input-sm"
            placeholder="筛选预约号、患者ID、医生"
          />
        </div>
      </div>

      <div v-if="loadingPreview" class="empty-state">
        <span class="spinner" aria-hidden="true" />
        <span>正在加载 {{ month }} 门诊记录…</span>
      </div>

      <div v-else-if="filteredRecords.length" class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>预约号</th>
              <th>患者 ID</th>
              <th>医生</th>
              <th>科室</th>
              <th>出诊时间</th>
              <th>状态</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in filteredRecords" :key="r.aid">
              <td class="mono">{{ r.aid }}</td>
              <td class="mono">{{ r.pid }}</td>
              <td>{{ r.dname }}</td>
              <td>{{ r.dept }}</td>
              <td class="tabular">{{ r.visit }}</td>
              <td>
                <span class="badge" :class="getStateBadgeClass(r.state)">{{ r.state }}</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-else class="empty-state empty-compact">
        <span class="empty-state-icon">
          <AppIcon name="file-text" :size="18" />
        </span>
        <h3 class="empty-state-title">{{ records.length ? '无匹配筛选条件的记录' : `${month} 暂无门诊预约记录` }}</h3>
        <p class="empty-state-desc">可切换其他月份查看历史数据，或点击上方导出空报表模板。</p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.view-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.panel-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--ink-primary);
}

.panel-desc {
  margin-top: 3px;
  font-size: 13px;
  color: var(--ink-secondary);
}

/* Import Panel */
.import-panel {
  padding: 22px 24px;
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  gap: 24px;
  align-items: center;
}

.import-info {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
}

.rule-list {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  color: var(--ink-secondary);
}

.import-drop-col {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.drop-zone {
  min-height: 172px;
  border: 1.5px dashed var(--border-strong);
  border-radius: var(--radius-md);
  background: var(--bg-subtle);
  padding: 22px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: 6px;
  cursor: pointer;
  transition: border-color var(--t-fast) var(--ease), background var(--t-fast) var(--ease);
}

.drop-zone:hover:not(.has-file),
.drop-zone.is-dragging {
  border-color: var(--brand);
  background: var(--brand-soft);
}

.drop-zone.has-file {
  border-style: solid;
  border-color: var(--brand-border);
  background: #F6FAF8;
  cursor: default;
}

.drop-icon {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background: var(--bg-sand-soft);
  color: var(--ink-secondary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 4px;
}

.drop-icon.is-ready {
  background: var(--brand-soft);
  color: var(--brand);
}

.drop-title,
.file-name {
  font-size: 14px;
  font-weight: 500;
  color: var(--ink-primary);
  word-break: break-all;
}

.drop-hint,
.file-meta {
  font-size: 12px;
  color: var(--ink-muted);
}

.file-actions {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
}

/* Report Panel */
.report-panel {
  padding: 22px 24px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.report-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.report-controls {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.month-stepper {
  display: inline-flex;
  align-items: center;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-sm);
  background: var(--bg-surface);
  overflow: hidden;
  height: 36px;
}

.step-btn {
  width: 30px;
  height: 100%;
  border: 0;
  background: transparent;
  color: var(--ink-secondary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.step-btn:hover {
  background: var(--bg-sand-soft);
  color: var(--ink-primary);
}

.month-input {
  border: 0;
  background: transparent;
  height: 100%;
  padding: 0 6px;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--ink-primary);
  outline: none;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat-tile {
  padding: 13px 16px;
  border-radius: var(--radius-md);
  background: var(--bg-subtle);
  border: 1px solid var(--border-light);
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.stat-label {
  font-size: 12px;
  color: var(--ink-muted);
}

.stat-val {
  font-size: 22px;
  font-weight: 600;
  color: var(--ink-primary);
}

.stat-brand {
  color: var(--brand);
}

.stat-muted {
  color: var(--ink-secondary);
}

/* Breakdown Bars */
.breakdown-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.breakdown-card {
  padding: 16px;
  border-radius: var(--radius-md);
  border: 1px solid var(--border-light);
  background: var(--bg-subtle);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.breakdown-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.breakdown-head h3 {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink-primary);
}

.breakdown-sub {
  font-size: 12px;
  color: var(--ink-muted);
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 11px;
}

.bar-row {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.bar-meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  font-size: 13px;
}

.bar-name {
  font-weight: 500;
  color: var(--ink-primary);
}

.bar-dept {
  margin-left: 6px;
  font-size: 11.5px;
  font-weight: 400;
  color: var(--ink-muted);
}

.bar-nums {
  font-weight: 600;
  color: var(--ink-primary);
  display: inline-flex;
  align-items: baseline;
  gap: 7px;
}

.bar-nums small {
  font-size: 11px;
  font-weight: 400;
  color: var(--ink-muted);
}

.bar-track {
  height: 7px;
  border-radius: var(--radius-pill);
  background: var(--bg-sand);
  overflow: hidden;
  display: flex;
}

.bar-fill {
  height: 100%;
  transition: width 300ms var(--ease);
}

.fill-done {
  background: #475569;
}

.fill-active {
  background: var(--brand);
}

.fill-canceled {
  background: #CFCBC0;
}

.legend-row {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--ink-secondary);
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.lg-dot {
  width: 10px;
  height: 6px;
  border-radius: 3px;
  display: inline-block;
}

.table-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.table-search {
  width: 240px;
}

.search-input-sm {
  min-height: 34px;
  font-size: 13px;
}

.empty-compact {
  padding: 32px 16px;
  border: 1px dashed var(--border-light);
  border-radius: var(--radius-md);
}

@media (max-width: 860px) {
  .import-panel,
  .breakdown-grid {
    grid-template-columns: 1fr;
  }

  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 540px) {
  .import-panel,
  .report-panel {
    padding: 18px 16px;
  }

  .table-search {
    width: 100%;
  }
}
</style>
