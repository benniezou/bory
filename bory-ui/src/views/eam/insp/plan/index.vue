<script setup name="GadInspPlan" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  changeInspPlanStatus,
  createInspPlan,
  deleteInspPlan,
  generateInspDuePlans,
  generateInspPlanTasks,
  getInspPlan,
  getInspTemplate,
  listInspGenerationLogs,
  listInspPlans,
  replaceInspPlanObjects,
  replaceInspPlanSchedules,
  updateInspPlan
} from '@/api/eam/insp'
import {
  DOMAIN_OPTIONS,
  INTERVAL_UNIT_OPTIONS,
  MONTH_DAY_OPTIONS,
  OVERDUE_POLICY_OPTIONS,
  PLAN_PERIOD_OPTIONS,
  PLAN_STATUS_OPTIONS,
  PLAN_USAGE_OPTIONS,
  WEEKDAY_OPTIONS,
  optionLabel,
  optionTagType,
  type InspPayload,
  type InspRow,
  type InspStandardDetail
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import { detailArray, detailRecord, notifyError } from '../shared'
import InspRemoteSelect from '../components/InspRemoteSelect.vue'

const PERM = {
  list: 'eam:insp:plan:list',
  edit: 'eam:insp:plan:edit',
  generate: 'eam:insp:plan:generate'
} as const

function can(code: string): boolean {
  return checkPermi([code])
}

function todayText(): string {
  const now = new Date()
  const y = now.getFullYear()
  const m = String(now.getMonth() + 1).padStart(2, '0')
  const d = String(now.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function textOrNull(value: unknown): string | null {
  const text = String(value ?? '').trim()
  return text === '' ? null : text
}

function parseJsonIntArray(value: unknown): number[] {
  if (Array.isArray(value)) {
    return value.map((v) => Number(v)).filter((v) => Number.isFinite(v))
  }
  if (typeof value === 'string' && value.trim()) {
    try {
      const parsed = JSON.parse(value)
      if (Array.isArray(parsed)) {
        return parsed.map((v) => Number(v)).filter((v) => Number.isFinite(v))
      }
    } catch {
      return []
    }
  }
  return []
}

function normalizeTimeText(value: unknown): string {
  const raw = String(value ?? '').trim()
  if (!raw) return '09:00'
  const match = raw.match(/^(\d{1,2}):(\d{2})/)
  if (!match) return '09:00'
  return `${match[1].padStart(2, '0')}:${match[2]}`
}

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  businessDomain: '',
  itemUsage: '',
  status: '',
  keyword: ''
})

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listInspPlans(query)
    rows.value = page.rows
    total.value = page.total
  } catch (error) {
    rows.value = []
    total.value = 0
    notifyError(error)
  } finally {
    loading.value = false
  }
}

function search(): void {
  query.pageNum = 1
  void load()
}

function resetQuery(): void {
  Object.assign(query, {
    pageNum: 1,
    businessDomain: '',
    itemUsage: '',
    status: '',
    keyword: ''
  })
  void load()
}

function changePage(page: number): void {
  query.pageNum = page
  void load()
}

function changeSize(size: number): void {
  query.pageSize = size
  query.pageNum = 1
  void load()
}

// ---------------------------------------------------------------- 编辑

interface EditableObject {
  key: string
  objectType: string
  objectId: string
  assigneeId: string
  snapshotLabel: string
  effectiveFrom: string
  effectiveTo: string
}

interface EditableSchedule {
  scheduleType: string
  intervalValue: number
  intervalUnit: string
  weekdays: number[]
  monthDays: number[]
  executionTime: string
  graceMinutes: number
  effectiveFrom: string
  effectiveTo: string
}

let keySeq = 0
function nextKey(): string {
  keySeq += 1
  return `po-${Date.now()}-${keySeq}`
}

const drawerVisible = ref(false)
const drawerLoading = ref(false)
const saving = ref(false)
const isEdit = ref(false)
const editingId = ref<string | number | null>(null)
const formRef = ref()
const form = reactive<Record<string, any>>({
  planCode: '',
  planName: '',
  templateId: '',
  templateName: '',
  businessDomain: '',
  itemUsage: '',
  startDate: todayText(),
  endDate: '',
  defaultAssigneeId: '',
  overduePolicy: 'KEEP_OPEN',
  generationEnabled: 1,
  description: '',
  status: 'DRAFT'
})
const standardObjectType = ref('')
const templateFallbackLabel = ref('')
const editableObjects = ref<EditableObject[]>([])
const schedule = reactive<EditableSchedule>({
  scheduleType: 'DAILY',
  intervalValue: 1,
  intervalUnit: 'HOUR',
  weekdays: [],
  monthDays: [],
  executionTime: '09:00',
  graceMinutes: 120,
  effectiveFrom: '',
  effectiveTo: ''
})

const rules = {
  planName: [{ required: true, message: '请输入计划名称', trigger: 'blur' }]
}

const isActivePlan = computed(() => isEdit.value && form.status === 'ACTIVE')
const isClosedPlan = computed(() => isEdit.value && form.status === 'CLOSED')
const detailLoadingSeq = ref(0)

const objectSelectKind = computed<'SITE' | 'EQUIPMENT' | ''>(() => {
  if (standardObjectType.value === 'LOCATION') return 'SITE'
  if (standardObjectType.value === 'EQUIPMENT') return 'EQUIPMENT'
  return ''
})

const objectTypeLabel = computed(() => {
  if (standardObjectType.value === 'LOCATION') return '地点'
  if (standardObjectType.value === 'EQUIPMENT') return '设备'
  return ''
})

const intervalMax = computed(() => (schedule.intervalUnit === 'HOUR' ? 168 : 365))

function defaultSchedule(): EditableSchedule {
  return {
    scheduleType: 'DAILY',
    intervalValue: 1,
    intervalUnit: 'HOUR',
    weekdays: [],
    monthDays: [],
    executionTime: '09:00',
    graceMinutes: 120,
    effectiveFrom: '',
    effectiveTo: ''
  }
}

function resetEditor(): void {
  form.planCode = ''
  form.planName = ''
  form.templateId = ''
  form.templateName = ''
  form.businessDomain = ''
  form.itemUsage = ''
  form.startDate = todayText()
  form.endDate = ''
  form.defaultAssigneeId = ''
  form.overduePolicy = 'KEEP_OPEN'
  form.generationEnabled = 1
  form.description = ''
  form.status = 'DRAFT'
  standardObjectType.value = ''
  templateFallbackLabel.value = ''
  editableObjects.value = []
  Object.assign(schedule, defaultSchedule())
}

async function loadStandardMeta(templateId: string | number): Promise<void> {
  standardObjectType.value = ''
  form.templateName = ''
  templateFallbackLabel.value = ''
  if (templateId === null || templateId === undefined || templateId === '') return
  try {
    const detail = (await getInspTemplate(templateId)) as unknown as InspStandardDetail
    const template = detailRecord(detail.template)
    standardObjectType.value = String(detail.objectType || '')
    form.templateName = String(template.templateName ?? '')
    templateFallbackLabel.value = form.templateName
      ? `${String(template.templateCode ?? '')} - ${form.templateName}`.trim()
      : String(template.templateName ?? '')
  } catch {
    standardObjectType.value = ''
  }
}

async function onTemplateChange(value: unknown): Promise<void> {
  form.templateId = value === null || value === undefined ? '' : String(value)
  const previousType = standardObjectType.value
  await loadStandardMeta(form.templateId)
  if (previousType && standardObjectType.value && previousType !== standardObjectType.value) {
    editableObjects.value = []
    ElMessage.info('巡检标准对象类型已变化，已清空原巡检对象')
  }
}

function addObjectRow(): void {
  if (!objectSelectKind.value) {
    ElMessage.warning('请先选择巡检标准')
    return
  }
  editableObjects.value.push({
    key: nextKey(),
    objectType: standardObjectType.value,
    objectId: '',
    assigneeId: '',
    snapshotLabel: '',
    effectiveFrom: '',
    effectiveTo: ''
  })
}

function removeObjectRow(index: number): void {
  editableObjects.value.splice(index, 1)
}

function objectLabel(obj: EditableObject): string {
  return obj.snapshotLabel || ''
}

async function openCreate(): Promise<void> {
  resetEditor()
  isEdit.value = false
  editingId.value = null
  drawerVisible.value = true
  formRef.value?.clearValidate?.()
}

async function openEdit(row: InspRow): Promise<void> {
  resetEditor()
  isEdit.value = true
  editingId.value = row.id
  drawerVisible.value = true
  drawerLoading.value = true
  const seq = ++detailLoadingSeq.value
  try {
    const detail = (await getInspPlan(row.id)) as unknown as {
      plan: InspRow
      objects: InspRow[]
      schedules: InspRow[]
    }
    if (seq !== detailLoadingSeq.value) return
    const plan = detailRecord(detail.plan)
    form.planCode = String(plan.planCode ?? '')
    form.planName = String(plan.planName ?? '')
    form.templateId = plan.templateId ? String(plan.templateId) : ''
    form.businessDomain = String(plan.businessDomain ?? '')
    form.itemUsage = String(plan.itemUsage ?? '')
    form.startDate = String(plan.startDate ?? todayText())
    form.endDate = String(plan.endDate ?? '')
    form.defaultAssigneeId = plan.defaultAssigneeId ? String(plan.defaultAssigneeId) : ''
    form.overduePolicy = String(plan.overduePolicy || 'KEEP_OPEN')
    form.generationEnabled = Number(plan.generationEnabled ?? 1) === 0 ? 0 : 1
    form.description = String(plan.description ?? '')
    form.status = String(plan.status || 'DRAFT')
    await loadStandardMeta(form.templateId)
    if (seq !== detailLoadingSeq.value) return
    editableObjects.value = detailArray(detail.objects).map((obj) => ({
      key: nextKey(),
      objectType: String(obj.objectType ?? ''),
      objectId: obj.objectId === null || obj.objectId === undefined ? '' : String(obj.objectId),
      assigneeId: obj.assigneeId ? String(obj.assigneeId) : '',
      snapshotLabel: [String(obj.objectCodeSnapshot ?? ''), String(obj.objectNameSnapshot ?? '')]
        .filter((part) => part !== '')
        .join(' - '),
      effectiveFrom: String(obj.effectiveFrom ?? ''),
      effectiveTo: String(obj.effectiveTo ?? '')
    }))
    const firstSchedule = detailArray(detail.schedules)[0]
    Object.assign(schedule, defaultSchedule())
    if (firstSchedule) {
      schedule.scheduleType = String(firstSchedule.scheduleType || 'DAILY')
      schedule.intervalValue = Number(firstSchedule.intervalValue ?? 1) || 1
      schedule.intervalUnit = String(firstSchedule.intervalUnit || 'HOUR')
      schedule.weekdays = parseJsonIntArray(firstSchedule.weekdays)
      schedule.monthDays = parseJsonIntArray(firstSchedule.monthDays)
      schedule.executionTime = normalizeTimeText(firstSchedule.executionTime)
      schedule.graceMinutes = Number(firstSchedule.graceMinutes ?? 120) || 120
      schedule.effectiveFrom = String(firstSchedule.effectiveFrom ?? '')
      schedule.effectiveTo = String(firstSchedule.effectiveTo ?? '')
    }
  } catch (error) {
    drawerVisible.value = false
    notifyError(error)
  } finally {
    if (seq === detailLoadingSeq.value) drawerLoading.value = false
  }
}

function validateSchedule(): string | null {
  if (!schedule.scheduleType) return '请选择周期类型'
  if (!PLAN_PERIOD_OPTIONS.some((opt) => opt.value === schedule.scheduleType)) {
    return '请选择有效的周期类型'
  }
  if (schedule.scheduleType === 'INTERVAL') {
    const value = Number(schedule.intervalValue)
    if (!Number.isFinite(value) || value <= 0) return '间隔值必须大于 0'
    if (schedule.intervalUnit === 'HOUR' && value > 168) return '小时间隔不能超过 168 小时'
    if (schedule.intervalUnit === 'DAY' && value > 365) return '天间隔不能超过 365 天'
  }
  if (schedule.scheduleType === 'WEEKLY' && schedule.weekdays.length === 0) return '每周周期必须选择星期'
  if (schedule.scheduleType === 'MONTHLY' && schedule.monthDays.length === 0) return '每月周期必须选择日期'
  if (!schedule.executionTime) return '请选择执行时间'
  const grace = Number(schedule.graceMinutes)
  if (!Number.isFinite(grace) || grace < 1 || grace > 10080) return '最晚完成时限应在 1~10080 分钟之间'
  if (schedule.effectiveFrom && schedule.effectiveTo && schedule.effectiveTo < schedule.effectiveFrom) {
    return '规则失效日期不能早于生效日期'
  }
  if (form.endDate && schedule.effectiveFrom && schedule.effectiveFrom > form.endDate) {
    return '规则生效日期不能晚于计划结束日期'
  }
  return null
}

function validateObjects(): string | null {
  if (!standardObjectType.value) return null
  const seen = new Set<string>()
  for (let i = 0; i < editableObjects.value.length; i += 1) {
    const obj = editableObjects.value[i]
    if (!obj.objectId) return `第 ${i + 1} 个巡检对象未选择`
    const key = `${obj.objectType}:${obj.objectId}`
    if (seen.has(key)) return `第 ${i + 1} 个巡检对象重复`
    seen.add(key)
  }
  return null
}

function buildObjectPayload(): InspPayload[] {
  return editableObjects.value
    .filter((obj: EditableObject) => obj.objectId)
    .map((obj: EditableObject) => ({
      objectType: obj.objectType || standardObjectType.value,
      objectId: obj.objectId,
      assigneeId: textOrNull(obj.assigneeId),
      effectiveFrom: textOrNull(obj.effectiveFrom),
      effectiveTo: textOrNull(obj.effectiveTo)
    }))
}

function buildSchedulePayload(): InspPayload {
  const row: InspPayload = {
    scheduleType: schedule.scheduleType,
    executionTime: schedule.executionTime,
    graceMinutes: Number(schedule.graceMinutes) || 120,
    timezone: 'Asia/Shanghai',
    effectiveFrom: textOrNull(schedule.effectiveFrom),
    effectiveTo: textOrNull(schedule.effectiveTo),
    enabled: 1
  }
  if (schedule.scheduleType === 'INTERVAL') {
    row.intervalValue = Number(schedule.intervalValue)
    row.intervalUnit = schedule.intervalUnit || 'HOUR'
  }
  if (schedule.scheduleType === 'WEEKLY') {
    row.weekdays = JSON.stringify([...new Set<number>(schedule.weekdays)].sort((a: number, b: number) => a - b))
  }
  if (schedule.scheduleType === 'MONTHLY') {
    row.monthDays = JSON.stringify([...new Set<number>(schedule.monthDays)].sort((a: number, b: number) => a - b))
  }
  return row
}

async function save(): Promise<void> {
  if (!String(form.planName || '').trim()) {
    ElMessage.warning('请输入计划名称')
    return
  }
  if (form.startDate && form.endDate && form.endDate < form.startDate) {
    ElMessage.warning('结束日期不能早于开始日期')
    return
  }
  if (!isActivePlan.value) {
    const objectError = validateObjects()
    if (objectError) {
      ElMessage.warning(objectError)
      return
    }
    const scheduleError = validateSchedule()
    if (scheduleError) {
      ElMessage.warning(scheduleError)
      return
    }
  }
  saving.value = true
  try {
    let planId: string | number | null = editingId.value
    if (isActivePlan.value) {
      const activePayload = {
        planName: form.planName.trim(),
        endDate: textOrNull(form.endDate),
        description: String(form.description ?? '').trim()
      }
      await updateInspPlan(planId as string | number, activePayload)
      ElMessage.success('巡检计划已保存')
      drawerVisible.value = false
      await load()
      return
    }
    const basePayload = {
      planCode: textOrNull(form.planCode),
      planName: form.planName.trim(),
      templateId: textOrNull(form.templateId),
      businessDomain: textOrNull(form.businessDomain),
      startDate: textOrNull(form.startDate),
      endDate: textOrNull(form.endDate),
      defaultAssigneeId: textOrNull(form.defaultAssigneeId),
      overduePolicy: form.overduePolicy || 'KEEP_OPEN',
      generationEnabled: form.generationEnabled ? 1 : 0,
      description: textOrNull(form.description)
    }
    let createdNew = false
    if (isEdit.value && editingId.value !== null) {
      await updateInspPlan(editingId.value, basePayload)
    } else {
      const created = await createInspPlan(basePayload)
      planId = created as unknown as string | number
      editingId.value = planId
      isEdit.value = true
      createdNew = true
    }
    if (planId === null || planId === undefined || planId === '') {
      throw new Error('巡检计划保存后未返回主键')
    }
    await replaceInspPlanObjects(planId, buildObjectPayload())
    await replaceInspPlanSchedules(planId, [buildSchedulePayload()])
    ElMessage.success(createdNew ? '巡检计划已创建' : '巡检计划已保存')
    drawerVisible.value = false
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    saving.value = false
  }
}

// ---------------------------------------------------------------- 状态与删除

async function changeStatus(row: InspRow, targetStatus: string): Promise<void> {
  const label = optionLabel(PLAN_STATUS_OPTIONS, targetStatus)
  let reason: string | undefined
  try {
    if (targetStatus === 'CLOSED') {
      const result = await ElMessageBox.prompt(`确认关闭巡检计划「${row.planName}」？可填写关闭原因。`, '关闭确认', {
        type: 'warning',
        inputPlaceholder: '关闭原因（可选）',
        inputValidator: () => true
      })
      reason = String(result.value || '').trim() || undefined
    } else {
      await ElMessageBox.confirm(`确认将巡检计划「${row.planName}」变更为「${label}」？`, '状态变更确认', {
        type: 'warning'
      })
    }
  } catch {
    return
  }
  try {
    await changeInspPlanStatus(row.id, { targetStatus, reason })
    ElMessage.success(`已${label}`)
    await load()
  } catch (error) {
    notifyError(error)
  }
}

async function removeRow(row: InspRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除巡检计划「${row.planName}」？仅草稿状态且无关联任务时可删除。`, '删除确认', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await deleteInspPlan(row.id)
    ElMessage.success('巡检计划已删除')
    await load()
  } catch (error) {
    notifyError(error)
  }
}

// ---------------------------------------------------------------- 生成任务与日志

const generateVisible = ref(false)
const generating = ref(false)
const generateRow = ref<InspRow>({})
const generateForm = reactive<Record<string, any>>({
  startDate: todayText(),
  endDate: todayText()
})
const generateResult = ref<InspRow | null>(null)

function openGenerate(row: InspRow): void {
  generateRow.value = row
  generateForm.startDate = todayText()
  generateForm.endDate = todayText()
  generateResult.value = null
  generateVisible.value = true
}

async function runGeneratePlan(): Promise<void> {
  if (!generateRow.value.id) return
  if (generateForm.startDate && generateForm.endDate && generateForm.endDate < generateForm.startDate) {
    ElMessage.warning('结束日期不能早于开始日期')
    return
  }
  generating.value = true
  try {
    const result = await generateInspPlanTasks(generateRow.value.id, {
      startDate: textOrNull(generateForm.startDate),
      endDate: textOrNull(generateForm.endDate)
    })
    generateResult.value = detailRecord(result)
    ElMessage.success('任务生成已完成')
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    generating.value = false
  }
}

async function runGenerateDue(): Promise<void> {
  try {
    await ElMessageBox.confirm('确认立即执行当天到期计划的任务生成？', '到期生成确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    const result = detailRecord(await generateInspDuePlans())
    ElMessage.success(
      `生成完成：计划 ${String(result.planCount ?? 0)} 个，成功 ${String(result.success ?? 0)}，跳过 ${String(result.skipped ?? 0)}，失败 ${String(result.failed ?? 0)}`
    )
    await load()
  } catch (error) {
    notifyError(error)
  }
}

const logsVisible = ref(false)
const logsLoading = ref(false)
const logsRows = ref<InspRow[]>([])
const logsTotal = ref(0)
const logsQuery = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  planId: '',
  status: '',
  date: ''
})

async function loadLogs(): Promise<void> {
  logsLoading.value = true
  try {
    const page = await listInspGenerationLogs(logsQuery)
    logsRows.value = page.rows
    logsTotal.value = page.total
  } catch (error) {
    logsRows.value = []
    logsTotal.value = 0
    notifyError(error)
  } finally {
    logsLoading.value = false
  }
}

function openLogs(row?: InspRow): void {
  logsQuery.pageNum = 1
  logsQuery.planId = row?.id ? String(row.id) : ''
  logsQuery.status = ''
  logsQuery.date = ''
  logsVisible.value = true
  void loadLogs()
}

function changeLogsPage(page: number): void {
  logsQuery.pageNum = page
  void loadLogs()
}

watch(
  () => schedule.intervalUnit,
  () => {
    if (schedule.intervalValue > intervalMax.value) {
      schedule.intervalValue = intervalMax.value
    }
  }
)

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="insp-page">
    <el-card shadow="never" class="toolbar-card">
      <div class="toolbar">
        <div class="filters">
          <el-input v-model="query.keyword" clearable placeholder="计划编号 / 名称" style="width: 200px" @keyup.enter="search" />
          <el-select v-model="query.businessDomain" clearable placeholder="业务域" style="width: 120px">
            <el-option v-for="opt in DOMAIN_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-select v-model="query.itemUsage" clearable placeholder="用途" style="width: 120px">
            <el-option v-for="opt in PLAN_USAGE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-select v-model="query.status" clearable placeholder="状态" style="width: 110px">
            <el-option v-for="opt in PLAN_STATUS_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <BzButton variant="primary" @click="search">查询</BzButton>
          <BzButton @click="resetQuery">重置</BzButton>
        </div>
        <div class="actions">
          <BzButton v-if="can(PERM.edit)" variant="primary" @click="openCreate">新增计划</BzButton>
          <el-button v-if="can(PERM.generate)" plain @click="runGenerateDue">到期批量生成</el-button>
          <el-button plain @click="openLogs()">生成日志</el-button>
        </div>
      </div>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table v-loading="loading" :data="rows" border stripe size="small" empty-text="暂无巡检计划">
        <el-table-column prop="planCode" label="计划编号" width="150" />
        <el-table-column prop="planName" label="计划名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="templateName" label="巡检标准" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.templateName || '-' }}</template>
        </el-table-column>
        <el-table-column label="业务域" width="90">
          <template #default="{ row }">{{ optionLabel(DOMAIN_OPTIONS, row.businessDomain) }}</template>
        </el-table-column>
        <el-table-column prop="objectCount" label="对象数" width="72" align="center" />
        <el-table-column prop="scheduleSummary" label="周期规则" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.scheduleSummary || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="optionTagType(PLAN_STATUS_OPTIONS, row.status)">
              {{ optionLabel(PLAN_STATUS_OPTIONS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="endDate" label="结束日期" width="112">
          <template #default="{ row }">{{ row.endDate || '长期' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button v-if="can(PERM.edit) && row.status !== 'CLOSED'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="can(PERM.edit) && ['DRAFT', 'SUSPENDED'].includes(row.status)"
              link
              type="success"
              @click="changeStatus(row, 'ACTIVE')"
            >
              启用
            </el-button>
            <el-button
              v-if="can(PERM.edit) && row.status === 'ACTIVE'"
              link
              type="warning"
              @click="changeStatus(row, 'SUSPENDED')"
            >
              停用
            </el-button>
            <el-button
              v-if="can(PERM.edit) && row.status !== 'CLOSED'"
              link
              type="danger"
              @click="changeStatus(row, 'CLOSED')"
            >
              关闭
            </el-button>
            <el-button
              v-if="can(PERM.edit) && row.status === 'DRAFT'"
              link
              type="danger"
              @click="removeRow(row)"
            >
              删除
            </el-button>
            <el-button
              v-if="can(PERM.generate) && row.status === 'ACTIVE'"
              link
              type="primary"
              @click="openGenerate(row)"
            >
              生成
            </el-button>
            <el-button link type="info" @click="openLogs(row)">日志</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          :current-page="query.pageNum"
          :page-size="query.pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="changePage"
          @size-change="changeSize"
        />
      </div>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="isEdit ? '编辑巡检计划' : '新增巡检计划'" size="920px" destroy-on-close>
      <div v-loading="drawerLoading" class="drawer-body">
        <el-alert
          v-if="isActivePlan"
          type="info"
          :closable="false"
          show-icon
          title="启用中的计划仅可修改名称、结束日期与备注；对象与周期规则请先停用后再调整。"
          class="notice"
        />
        <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" size="small">
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="计划编号">
                <el-input :model-value="form.planCode || '保存后自动生成'" disabled />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="计划名称" prop="planName">
                <el-input v-model="form.planName" maxlength="128" placeholder="请输入计划名称" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="巡检标准">
                <InspRemoteSelect
                  :model-value="form.templateId"
                  kind="TEMPLATE"
                  :params="{ status: 'ACTIVE' }"
                  :disabled="isActivePlan || isClosedPlan"
                  :fallback-label="templateFallbackLabel"
                  placeholder="请选择已启用的巡检标准"
                  @update:model-value="onTemplateChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="对象类型">
                <el-input :model-value="objectTypeLabel || '由标准决定'" disabled />
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="状态">
                <el-tag :type="optionTagType(PLAN_STATUS_OPTIONS, form.status)">
                  {{ optionLabel(PLAN_STATUS_OPTIONS, form.status) }}
                </el-tag>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="默认执行人">
                <GadRefInput
                  v-model="form.defaultAssigneeId"
                  kind="user"
                  :disabled="isActivePlan || isClosedPlan"
                  clearable
                  placeholder="可选，未单独指定对象执行人时使用"
                />
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="开始日期">
                <el-date-picker
                  v-model="form.startDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="开始日期"
                  :disabled="isActivePlan || isClosedPlan"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="结束日期">
                <el-date-picker
                  v-model="form.endDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="长期有效"
                  :disabled="isClosedPlan"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="逾期策略">
                <el-select v-model="form.overduePolicy" :disabled="isActivePlan || isClosedPlan" style="width: 100%">
                  <el-option v-for="opt in OVERDUE_POLICY_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="备注">
                <el-input v-model="form.description" maxlength="500" placeholder="可选" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>

        <div class="section-block">
          <div class="section-header">
            <div class="section-title">巡检对象（{{ editableObjects.length }}）</div>
            <el-button
              v-if="!isActivePlan && !isClosedPlan"
              size="small"
              type="primary"
              plain
              :disabled="!objectSelectKind"
              @click="addObjectRow"
            >
              添加{{ objectTypeLabel || '对象' }}
            </el-button>
          </div>
          <el-alert
            v-if="!standardObjectType"
            type="warning"
            :closable="false"
            show-icon
            title="请先选择巡检标准，系统将按标准的对象类型配置巡检对象。"
            class="notice"
          />
          <el-empty
            v-else-if="editableObjects.length === 0"
            :description="`暂未配置${objectTypeLabel}，可先保存草稿，启用前至少配置 1 个对象`"
            :image-size="54"
          />
          <div v-for="(obj, index) in editableObjects" :key="obj.key" class="object-row">
            <div class="object-main">
              <InspRemoteSelect
                v-model="obj.objectId"
                :kind="objectSelectKind || 'SITE'"
                :disabled="isActivePlan || isClosedPlan"
                :fallback-label="objectLabel(obj)"
                :placeholder="`请选择${objectTypeLabel}`"
              />
            </div>
            <div class="object-assignee">
              <GadRefInput
                v-model="obj.assigneeId"
                kind="user"
                :disabled="isActivePlan || isClosedPlan"
                clearable
                placeholder="主执行人（可空，默认执行人兜底）"
              />
            </div>
            <el-button
              v-if="!isActivePlan && !isClosedPlan"
              link
              type="danger"
              @click="removeObjectRow(index)"
            >
              移除
            </el-button>
          </div>
          <div v-if="editableObjects.length > 0" class="section-hint">
            每个对象可指定 1 名主执行人；未指定时使用默认执行人。对象执行人优先于默认执行人。
          </div>
        </div>

        <div class="section-block">
          <div class="section-header">
            <div class="section-title">周期规则</div>
            <span class="section-hint-inline">一条计划仅配置一条启用中的周期规则</span>
          </div>
          <el-form label-width="110px" size="small" :disabled="isActivePlan || isClosedPlan">
            <el-row :gutter="12">
              <el-col :span="12">
                <el-form-item label="周期类型">
                  <el-select v-model="schedule.scheduleType" style="width: 100%">
                    <el-option v-for="opt in PLAN_PERIOD_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="执行时间">
                  <el-time-picker
                    v-model="schedule.executionTime"
                    value-format="HH:mm"
                    format="HH:mm"
                    :clearable="false"
                    placeholder="HH:mm"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
              <el-col v-if="schedule.scheduleType === 'INTERVAL'" :span="24">
                <el-form-item label="间隔设置">
                  <div class="inline-fields">
                    <span class="inline-text">每</span>
                    <el-input-number v-model="schedule.intervalValue" :min="1" :max="intervalMax" style="width: 120px" />
                    <el-select v-model="schedule.intervalUnit" style="width: 100px">
                      <el-option v-for="opt in INTERVAL_UNIT_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
                    </el-select>
                    <span class="inline-text">执行一次</span>
                  </div>
                  <div class="field-hint">
                    固定间隔自「生效日期 + 执行时间」起每 {{ schedule.intervalValue }} {{ optionLabel(INTERVAL_UNIT_OPTIONS, schedule.intervalUnit) }}触发，不随后续调整漂移。
                  </div>
                </el-form-item>
              </el-col>
              <el-col v-if="schedule.scheduleType === 'WEEKLY'" :span="24">
                <el-form-item label="每周执行日">
                  <el-checkbox-group v-model="schedule.weekdays">
                    <el-checkbox v-for="day in WEEKDAY_OPTIONS" :key="day.value" :value="day.value">
                      {{ day.label }}
                    </el-checkbox>
                  </el-checkbox-group>
                </el-form-item>
              </el-col>
              <el-col v-if="schedule.scheduleType === 'MONTHLY'" :span="24">
                <el-form-item label="每月执行日">
                  <el-select v-model="schedule.monthDays" multiple collapse-tags collapse-tags-tooltip placeholder="选择每月日期" style="width: 100%">
                    <el-option v-for="day in MONTH_DAY_OPTIONS" :key="day.value" :label="day.label" :value="day.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="最晚完成时限">
                  <el-input-number v-model="schedule.graceMinutes" :min="1" :max="10080" :step="10" style="width: 140px" />
                  <span class="inline-text">分钟（执行时间后）</span>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="规则生效日期">
                  <el-date-picker
                    v-model="schedule.effectiveFrom"
                    type="date"
                    value-format="YYYY-MM-DD"
                    placeholder="默认计划开始日期"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="规则失效日期">
                  <el-date-picker
                    v-model="schedule.effectiveTo"
                    type="date"
                    value-format="YYYY-MM-DD"
                    placeholder="可选"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
          <div class="section-hint">
            任务仅在到达执行时刻后生成，当天漏生成可补生成，不跨天补生成；停用期间不补生成。
          </div>
        </div>
      </div>
      <template #footer>
        <div class="drawer-footer">
          <BzButton @click="drawerVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="saving" :disabled="isClosedPlan" @click="save">保存</BzButton>
        </div>
      </template>
    </el-drawer>

    <el-dialog v-model="generateVisible" title="生成任务" width="480px" destroy-on-close>
      <el-form label-width="90px" size="small">
        <el-form-item label="计划">
          <span class="inline-text">{{ generateRow.planCode }} - {{ generateRow.planName }}</span>
        </el-form-item>
        <el-form-item label="开始日期">
          <el-date-picker v-model="generateForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束日期">
          <el-date-picker v-model="generateForm.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <div v-if="generateResult" class="generate-result">
        成功 {{ generateResult.success ?? 0 }}，跳过 {{ generateResult.skipped ?? 0 }}，失败 {{ generateResult.failed ?? 0 }}
        <ul v-if="Array.isArray(generateResult.errors) && generateResult.errors.length > 0" class="error-list">
          <li v-for="(err, idx) in generateResult.errors" :key="idx">{{ err }}</li>
        </ul>
      </div>
      <template #footer>
        <BzButton @click="generateVisible = false">关闭</BzButton>
        <BzButton variant="primary" :loading="generating" @click="runGeneratePlan">立即生成</BzButton>
      </template>
    </el-dialog>

    <el-dialog v-model="logsVisible" title="任务生成日志" width="960px" destroy-on-close>
      <div class="logs-filter">
        <el-input v-model="logsQuery.planId" clearable placeholder="计划ID" style="width: 160px" @keyup.enter="loadLogs" />
        <el-select v-model="logsQuery.status" clearable placeholder="生成状态" style="width: 130px">
          <el-option label="成功" value="SUCCESS" />
          <el-option label="跳过" value="SKIPPED" />
          <el-option label="失败" value="FAILED" />
        </el-select>
        <el-date-picker v-model="logsQuery.date" type="date" value-format="YYYY-MM-DD" placeholder="计划日期" style="width: 150px" />
        <BzButton variant="primary" @click="logsQuery.pageNum = 1; loadLogs()">查询</BzButton>
      </div>
      <el-table v-loading="logsLoading" :data="logsRows" border stripe size="small" empty-text="暂无生成日志">
        <el-table-column prop="scheduledDate" label="计划日期" width="110" />
        <el-table-column prop="executionSlot" label="槽位" width="80" />
        <el-table-column prop="generationStatus" label="状态" width="90" />
        <el-table-column prop="generationKey" label="幂等键" min-width="200" show-overflow-tooltip />
        <el-table-column prop="errorMessage" label="失败原因" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.errorMessage || '-' }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="生成时间" width="160" show-overflow-tooltip />
      </el-table>
      <div class="pager">
        <el-pagination
          :current-page="logsQuery.pageNum"
          :page-size="logsQuery.pageSize"
          :total="logsTotal"
          layout="total, prev, pager, next"
          @current-change="changeLogsPage"
        />
      </div>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
@use '@/assets/styles/tokens.scss' as t;

.insp-page {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
}

.filters {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.pager {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
}

.drawer-body {
  padding-right: 4px;
}

.notice {
  margin-bottom: 10px;
}

.section-block {
  border-top: 1px solid t.$border-light;
  padding-top: 12px;
  margin-top: 8px;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.section-title {
  font-size: t.$font-base;
  font-weight: 600;
  color: t.$heading;
}

.section-hint {
  margin-top: 6px;
  font-size: t.$font-xs;
  color: t.$text-3;
  line-height: 1.5;
}

.section-hint-inline {
  font-size: t.$font-xs;
  color: t.$text-3;
}

.object-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.object-main {
  flex: 1 1 46%;
  min-width: 0;
}

.object-assignee {
  flex: 1 1 40%;
  min-width: 0;
}

.inline-fields {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.inline-text {
  font-size: t.$font-sm;
  color: t.$text-2;
}

.field-hint {
  margin-top: 4px;
  font-size: t.$font-xs;
  color: t.$text-3;
  line-height: 1.5;
  width: 100%;
}

.generate-result {
  margin-top: 8px;
  font-size: t.$font-sm;
  color: t.$text-2;
}

.error-list {
  margin: 6px 0 0;
  padding-left: 18px;
  color: t.$danger;
  font-size: t.$font-xs;
}

.logs-filter {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
