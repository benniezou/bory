<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CircleCheckFilled, Refresh, WarningFilled } from '@element-plus/icons-vue'
import { getInspScanDetail } from '@/api/eam/insp'
import {
  FORM_STYLE_OPTIONS,
  INSP_TASK_STATUS_OPTIONS,
  OBJECT_TYPE_OPTIONS,
  optionLabel,
  optionTagType,
  type InspRow
} from '@/types/eam/insp'
import InspTaskExecPanel from '../components/InspTaskExecPanel.vue'
import { detailArray, detailRecord, errorMessage, idText, notifyError } from '../shared'

const route = useRoute()
const router = useRouter()

const OBJECT_STATUS_LABELS: Record<string, string> = {
  ENABLED: '启用',
  DISABLED: '停用',
  RUNNING: '运行中',
  IDLE: '闲置',
  STOPPED: '停机',
  MAINTENANCE: '维修中',
  REPAIRING: '维修中',
  SCRAPPED: '已报废'
}

type TagTone = 'primary' | 'success' | 'info' | 'warning' | 'danger'

function queryText(value: unknown): string {
  if (Array.isArray(value)) {
    const first = value.find((item) => typeof item === 'string')
    return typeof first === 'string' ? first.trim() : ''
  }
  return typeof value === 'string' ? value.trim() : ''
}

const objectType = computed(() => queryText(route.query.objectType).toUpperCase())
const code = computed(() => queryText(route.query.code))
const scanKey = computed(() => `${objectType.value}\u0000${code.value}`)

const loading = ref(false)
const loadError = ref('')
const objectInfo = ref<InspRow>({})
const tasks = ref<InspRow[]>([])
const selectedTaskId = ref('')
let requestSeq = 0

function objectStatusLabel(status: unknown): string {
  const raw = status === null || status === undefined ? '' : String(status).trim()
  if (!raw) return '-'
  return OBJECT_STATUS_LABELS[raw.toUpperCase()] || raw
}

function objectStatusTone(status: unknown): TagTone {
  const value = String(status || '').toUpperCase()
  if (['ENABLED', 'RUNNING'].includes(value)) return 'success'
  if (['FAILED', 'DISABLED', 'SCRAPPED'].includes(value)) return 'danger'
  if (['MAINTENANCE', 'REPAIRING', 'STOPPED'].includes(value)) return 'warning'
  if (['IDLE', 'OFFLINE'].includes(value)) return 'info'
  return 'primary'
}

function displayText(value: unknown): string {
  if (value === null || value === undefined) return '-'
  const text = String(value).trim()
  return text ? text : '-'
}

const objectTypeLabel = computed(() =>
  optionLabel(OBJECT_TYPE_OPTIONS, String(objectInfo.value.objectType || objectType.value))
)

const objectFields = computed<{ label: string; value: string }[]>(() => {
  const info = objectInfo.value
  if (!info.id) return []
  const type = String(info.objectType || objectType.value).toUpperCase()
  if (type === 'EQUIPMENT') {
    return [
      { label: '设备分类', value: displayText(info.category) },
      { label: '设备型号', value: displayText(info.model) },
      { label: '所属车间', value: displayText(info.locationName) },
      { label: '所属产线', value: displayText(info.lineName) },
      { label: '责任人', value: displayText(info.responsiblePerson) }
    ]
  }
  return [
    { label: '地址', value: displayText(info.address) },
    { label: '负责人', value: displayText(info.managerName) }
  ]
})

async function syncTaskQuery(taskId?: string): Promise<void> {
  const nextQuery: Record<string, string> = {
    objectType: objectType.value,
    code: code.value
  }
  if (taskId) nextQuery.taskId = taskId
  const currentType = queryText(route.query.objectType).toUpperCase()
  const currentCode = queryText(route.query.code)
  const currentTaskId = queryText(route.query.taskId)
  if (
    currentType === nextQuery.objectType &&
    currentCode === nextQuery.code &&
    currentTaskId === (taskId || '')
  ) {
    return
  }
  await router.replace({ path: route.path, query: nextQuery })
}

async function fetchScan(options: { keepSelection?: boolean } = {}): Promise<void> {
  const seq = ++requestSeq
  loading.value = true
  loadError.value = ''
  try {
    const data = detailRecord(
      await getInspScanDetail({
        objectType: objectType.value,
        code: code.value
      })
    )
    if (seq !== requestSeq) return
    objectInfo.value = detailRecord(data.object)
    tasks.value = detailArray(data.tasks)
    if (options.keepSelection) {
      if (selectedTaskId.value && !tasks.value.some((task: InspRow) => idText(task.id) === selectedTaskId.value)) {
        selectedTaskId.value = ''
        await syncTaskQuery(undefined)
      }
      return
    }
    const initialTaskId = queryText(route.query.taskId)
    if (tasks.value.length === 1) {
      selectedTaskId.value = idText(tasks.value[0].id)
      if (initialTaskId && initialTaskId !== selectedTaskId.value) {
        await syncTaskQuery(selectedTaskId.value)
      }
      return
    }
    if (initialTaskId && tasks.value.some((task: InspRow) => idText(task.id) === initialTaskId)) {
      selectedTaskId.value = initialTaskId
      return
    }
    selectedTaskId.value = ''
    if (initialTaskId) {
      await syncTaskQuery(undefined)
    }
  } catch (error) {
    if (seq !== requestSeq) return
    if (options.keepSelection) {
      notifyError(error)
      return
    }
    objectInfo.value = {}
    tasks.value = []
    selectedTaskId.value = ''
    loadError.value = errorMessage(error)
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

async function loadInitial(): Promise<void> {
  selectedTaskId.value = ''
  if (!objectType.value || !code.value) {
    requestSeq += 1
    loading.value = false
    objectInfo.value = {}
    tasks.value = []
    loadError.value = '二维码参数不完整，请使用包含 objectType 与 code 参数的二维码重新扫码'
    return
  }
  if (!['EQUIPMENT', 'LOCATION'].includes(objectType.value)) {
    requestSeq += 1
    loading.value = false
    objectInfo.value = {}
    tasks.value = []
    loadError.value = `不支持的扫码对象类型：${objectType.value}`
    return
  }
  await fetchScan()
}

async function refreshCurrent(): Promise<void> {
  if (loading.value) return
  selectedTaskId.value = ''
  await syncTaskQuery(undefined)
  await fetchScan()
}

function chooseTask(task: InspRow): void {
  const id = idText(task.id)
  if (!id) return
  if (id === selectedTaskId.value) return
  selectedTaskId.value = id
  void syncTaskQuery(id)
}

async function onPanelChanged(): Promise<void> {
  await fetchScan({ keepSelection: true })
}

function goHome(): void {
  void router.push('/index')
}

onMounted(() => {
  void loadInitial()
})

watch(scanKey, () => {
  void loadInitial()
})
</script>

<template>
  <div class="insp-scan-page">
    <header class="scan-topbar">
      <div class="scan-topbar-inner">
        <div class="scan-title">扫码点检</div>
        <div class="scan-topbar-actions">
          <el-button
            v-if="!loading && !loadError"
            text
            size="small"
            :icon="Refresh"
            :loading="loading"
            @click="refreshCurrent"
          >
            刷新
          </el-button>
          <el-button text size="small" @click="goHome">返回首页</el-button>
        </div>
      </div>
    </header>

    <main class="scan-main">
      <section v-if="loading" class="state-block">
        <el-skeleton :rows="6" animated />
      </section>

      <section v-else-if="loadError" class="state-block state-center">
        <el-icon class="state-icon state-icon-error"><WarningFilled /></el-icon>
        <h2>无法加载扫码信息</h2>
        <p>{{ loadError }}</p>
        <div class="state-actions">
          <el-button type="primary" :icon="Refresh" @click="loadInitial">重新加载</el-button>
          <BzButton @click="goHome">返回首页</BzButton>
        </div>
      </section>

      <template v-else>
        <section v-if="objectInfo.id" class="form-section">
          <h2 class="section-title">{{ objectTypeLabel }}信息</h2>
          <div class="form-row">
            <div class="form-label">名称</div>
            <div class="form-control form-static form-static-strong">{{ displayText(objectInfo.name) }}</div>
          </div>
          <div class="form-row">
            <div class="form-label">编码</div>
            <div class="form-control form-static">
              {{ displayText(objectInfo.code) }}
              <span v-if="objectInfo.assetCode" class="static-extra">资产编码 {{ objectInfo.assetCode }}</span>
            </div>
          </div>
          <div class="form-row">
            <div class="form-label">状态</div>
            <div class="form-control form-static">
              <el-tag :type="objectStatusTone(objectInfo.status)" effect="light" size="small">
                {{ objectStatusLabel(objectInfo.status) }}
              </el-tag>
            </div>
          </div>
          <div v-for="field in objectFields" :key="field.label" class="form-row">
            <div class="form-label">{{ field.label }}</div>
            <div class="form-control form-static">{{ field.value }}</div>
          </div>
        </section>

        <section v-if="tasks.length === 0" class="state-block state-center">
          <el-icon class="state-icon state-icon-empty"><CircleCheckFilled /></el-icon>
          <h2>当前没有待执行的巡检任务</h2>
          <p>请确认任务已生成并指派给当前账号，或稍后刷新重试。</p>
          <div class="state-actions">
            <el-button type="primary" plain :icon="Refresh" @click="refreshCurrent">刷新任务</el-button>
          </div>
        </section>

        <template v-else>
          <section class="form-section">
            <h2 class="section-title">待执行任务</h2>
            <div class="task-pick-list">
              <button
                v-for="task in tasks"
                :key="task.id"
                type="button"
                class="task-pick"
                :class="{ 'task-pick-active': idText(task.id) === selectedTaskId }"
                @click="chooseTask(task)"
              >
                <div class="task-pick-head">
                  <span class="task-pick-code">{{ task.taskCode }}</span>
                  <el-tag size="small" :type="optionTagType(INSP_TASK_STATUS_OPTIONS, task.taskStatus)">
                    {{ optionLabel(INSP_TASK_STATUS_OPTIONS, task.taskStatus) }}
                  </el-tag>
                </div>
                <div class="task-pick-meta">
                  <span>标准：{{ task.templateName || '-' }}</span>
                  <span>计划：{{ task.planName || '-' }}</span>
                </div>
                <div class="task-pick-meta">
                  <span>执行时间：{{ task.scheduledAt || task.scheduledDate || '-' }}</span>
                  <span>截止：{{ task.dueAt || '-' }}</span>
                </div>
                <div class="task-pick-meta">
                  <span>表单样式：{{ optionLabel(FORM_STYLE_OPTIONS, task.formStyle || 'STANDARD') }}</span>
                  <span v-if="Number(task.isOverdue) === 1" class="overdue-text">
                    已逾期{{ task.overdueMinutes ? ` ${task.overdueMinutes} 分钟` : '' }}
                  </span>
                </div>
              </button>
            </div>
          </section>

          <section v-if="!selectedTaskId" class="state-block state-center state-soft">
            <h3>请选择一个任务</h3>
            <p>点击上方任务后，将带出对应的巡检项次。</p>
          </section>

          <section v-else class="form-section exec-section">
            <h2 class="section-title">任务执行</h2>
            <InspTaskExecPanel
              :task-id="selectedTaskId"
              source="task"
              @changed="onPanelChanged"
            />
            <div class="scan-tip">暂存仅校验格式并进入执行中；提交时严格校验必填项与异常项目照片，提交后即完成不可修改。</div>
          </section>
        </template>
      </template>
    </main>
  </div>
</template>

<style scoped lang="scss">
@use '@/assets/styles/tokens.scss' as t;

.insp-scan-page {
  min-height: 100vh;
  background: t.$surface;
  color: t.$text-1;
}

.scan-topbar {
  position: sticky;
  top: 0;
  z-index: 30;
  background: t.$surface;
  border-bottom: 1px solid t.$border-light;
}

.scan-topbar-inner {
  max-width: 1000px;
  margin: 0 auto;
  padding: 0 24px;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.scan-title {
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0.5px;
  color: t.$text-1;
}

.scan-topbar-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: none;
}

.scan-main {
  max-width: 1000px;
  margin: 0 auto;
  padding: 20px 24px 40px;
}

.form-section {
  margin-bottom: 28px;
}

.section-title {
  margin: 0 0 18px;
  font-size: 16px;
  font-weight: 500;
  line-height: 1.4;
  color: t.$text-2;
}

.form-row {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 18px;
}

.form-row:last-child {
  margin-bottom: 0;
}

.form-label {
  flex: none;
  width: 170px;
  padding-top: 5px;
  text-align: right;
  font-size: 14px;
  line-height: 1.5;
  color: t.$text-2;
  word-break: break-word;
}

.form-control {
  flex: 1;
  min-width: 0;
}

.form-static {
  padding-top: 5px;
  font-size: 14px;
  line-height: 1.5;
  color: t.$text-1;
  word-break: break-word;
}

.form-static-strong {
  font-weight: 600;
}

.static-extra {
  margin-left: 12px;
  font-size: 13px;
  color: t.$text-3;
}

.task-pick-list {
  display: grid;
  gap: 10px;
}

.task-pick {
  display: block;
  width: 100%;
  padding: 12px 14px;
  text-align: left;
  border: 1px solid t.$border;
  border-radius: t.$radius-card;
  background: t.$surface;
  color: t.$text-1;
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease;
}

.task-pick:hover {
  border-color: t.$accent-500;
}

.task-pick:focus-visible {
  outline: 2px solid t.$accent-500;
  outline-offset: 1px;
}

.task-pick-active {
  border-color: t.$accent-600;
  background: t.$accent-50;
}

.task-pick-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.task-pick-code {
  font-family: t.$font-mono;
  font-size: 13px;
  font-weight: 600;
  color: t.$code;
  word-break: break-all;
}

.task-pick-meta {
  margin-top: 6px;
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 4px 10px;
  font-size: 12px;
  color: t.$text-2;
}

.overdue-text {
  font-weight: 600;
  color: t.$danger;
}

.scan-tip {
  margin-top: 10px;
  font-size: 12px;
  line-height: 1.6;
  color: t.$text-3;
}

.state-block {
  padding: 24px 0;
}

.state-center {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 8px;
}

.state-soft {
  padding: 20px 0;
}

.state-center h2 {
  margin: 4px 0 0;
  font-size: 16px;
  color: t.$heading;
}

.state-center h3 {
  margin: 0;
  font-size: 15px;
  color: t.$heading;
}

.state-center p {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: t.$text-2;
}

.state-icon {
  font-size: 36px;
}

.state-icon-error {
  color: t.$danger;
}

.state-icon-empty {
  color: t.$success;
}

.state-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-top: 6px;
}

@media (max-width: 640px) {
  .scan-topbar-inner {
    padding: 0 12px;
  }

  .scan-main {
    padding: 16px 12px 32px;
  }

  .form-row {
    flex-direction: column;
    gap: 6px;
    margin-bottom: 16px;
  }

  .form-label {
    width: auto;
    padding-top: 0;
    text-align: left;
    font-size: 13px;
  }

  .form-control {
    width: 100%;
  }
}
</style>
