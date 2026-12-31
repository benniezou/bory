<script setup name="GadEamMaintTask" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  acceptMaintTask,
  addMaintLabor,
  addMaintMaterial,
  cancelMaintTask,
  completeMaintTask,
  createMaintManualTask,
  deleteMaintLabor,
  deleteMaintMaterial,
  getInspItem,
  getMaintTask,
  linkMaintAcceptanceInspection,
  listMaintTasks,
  refreshMaintOverdue,
  saveMaintTaskItem,
  startMaintTask
} from '@/api/eam/insp'
import {
  DATA_TYPE_OPTIONS,
  ISSUE_STATUS_OPTIONS,
  LEVEL_OPTIONS,
  MAINT_TYPE_OPTIONS,
  OPERATION_TYPE_OPTIONS,
  RESULT_STATUS_OPTIONS,
  TASK_STATUS_OPTIONS,
  optionLabel,
  optionTagType,
  type InspRow
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import { readFieldConfig, type FieldConfigDraft } from '../../insp/config'
import { detailArray, detailRecord, flagText, notifyError } from '../../insp/shared'

const RECORD_RESULT_OPTIONS = [
  { label: '合格', value: 'PASS', tagType: 'success' },
  { label: '不合格', value: 'FAIL', tagType: 'danger' },
  { label: '有条件通过', value: 'CONDITIONAL', tagType: 'warning' }
]

const LABOR_ROLE_OPTIONS = [
  { label: '执行人', value: 'EXECUTOR' },
  { label: '协助人', value: 'ASSISTANT' },
  { label: '负责人', value: 'SUPERVISOR' }
]

const FILE_ROLE_OPTIONS = [
  { label: '维保前', value: 'BEFORE' },
  { label: '维保后', value: 'AFTER' },
  { label: '其他', value: 'OTHER' }
]

const PERM = {
  list: 'eam:maint:list',
  query: 'eam:maint:query',
  execute: 'eam:maint:execute',
  accept: 'eam:maint:accept'
} as const

function can(code: string): boolean {
  return checkPermi([code])
}

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  taskStatus: '',
  equipmentId: '',
  planId: '',
  assignedUserId: '',
  isOverdue: '',
  keyword: ''
})

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listMaintTasks(query)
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
    taskStatus: '',
    equipmentId: '',
    planId: '',
    assignedUserId: '',
    isOverdue: '',
    keyword: ''
  })
  void load()
}

async function refreshOverdue(): Promise<void> {
  try {
    const count = await refreshMaintOverdue()
    ElMessage.success(`已刷新逾期工单：${String(count ?? 0)} 条`)
    await load()
  } catch (error) {
    notifyError(error)
  }
}

// ---------------------------------------------------------------- 手动创建工单
const manualVisible = ref(false)
const manualSaving = ref(false)
const manualForm = reactive<Record<string, any>>({})

function resetManualForm(): void {
  Object.assign(manualForm, {
    planId: '',
    standardId: '',
    equipmentId: '',
    maintenanceType: 'ROUTINE',
    assignedUserId: '',
    assignedUserName: '',
    plannedStartAt: '',
    plannedFinishAt: '',
    requireShutdown: 0,
    remark: ''
  })
}

function openManual(): void {
  resetManualForm()
  manualVisible.value = true
}

async function saveManual(): Promise<void> {
  if (!manualForm.equipmentId) {
    ElMessage.warning('请输入设备ID')
    return
  }
  if (!manualForm.standardId && !manualForm.planId) {
    ElMessage.warning('请输入保养标准ID或保养计划ID')
    return
  }
  manualSaving.value = true
  try {
    const payload: Record<string, any> = {
      planId: manualForm.planId || null,
      standardId: manualForm.standardId || null,
      equipmentId: manualForm.equipmentId,
      maintenanceType: manualForm.maintenanceType,
      assignedUserId: manualForm.assignedUserId || null,
      assignedUserName: manualForm.assignedUserName || null,
      plannedStartAt: manualForm.plannedStartAt || null,
      plannedFinishAt: manualForm.plannedFinishAt || null,
      requireShutdown: manualForm.requireShutdown,
      remark: manualForm.remark || null
    }
    const id = await createMaintManualTask(payload)
    ElMessage.success('保养工单已创建')
    manualVisible.value = false
    await load()
    await openDetail({ id })
  } catch (error) {
    notifyError(error)
  } finally {
    manualSaving.value = false
  }
}

// ---------------------------------------------------------------- 工单详情
const detailVisible = ref(false)
const detailLoading = ref(false)
const detailTask = ref<InspRow>({})
const resultForms = ref<InspRow[]>([])
const detailMaterials = ref<InspRow[]>([])
const detailLabors = ref<InspRow[]>([])
const detailFiles = ref<InspRow[]>([])
const taskRecord = ref<InspRow | null>(null)
const detailTab = ref('items')
const savingItemId = ref('')

interface ResultOption {
  label: string
  value: string
}

interface ParsedResult {
  input: string | number | null
  values: string[]
  display: string
}

function textOf(value: unknown): string {
  if (value === null || value === undefined) return ''
  return String(value).trim()
}

function parseStoredRaw(raw: unknown): unknown {
  if (raw === null || raw === undefined) return ''
  if (typeof raw !== 'string') return raw
  const text = raw.trim()
  if (!text) return ''
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

function primitiveText(value: unknown): string {
  if (value === null || value === undefined) return ''
  if (typeof value === 'string') return value
  if (typeof value === 'number' || typeof value === 'boolean' || typeof value === 'bigint') return String(value)
  try {
    return JSON.stringify(value)
  } catch {
    return String(value)
  }
}

function parseStoredResult(raw: unknown, dataType: string): ParsedResult {
  const type = String(dataType || 'TEXT').toUpperCase()
  const parsed = parseStoredRaw(raw)
  if (parsed === '' || parsed === null || parsed === undefined) {
    return { input: type === 'NUMBER' ? null : '', values: [], display: '' }
  }
  if (type === 'MULTI_SELECT') {
    let values: string[] = []
    if (Array.isArray(parsed)) {
      values = parsed.map((item: unknown) => primitiveText(item).trim()).filter((item: string) => item !== '')
    } else if (parsed && typeof parsed === 'object') {
      const nested = (parsed as Record<string, unknown>).values ?? (parsed as Record<string, unknown>).value
      if (Array.isArray(nested)) {
        values = nested.map((item: unknown) => primitiveText(item).trim()).filter((item: string) => item !== '')
      } else if (nested !== null && nested !== undefined) {
        const single = primitiveText(nested).trim()
        if (single) values = [single]
      }
    } else {
      const single = primitiveText(parsed).trim()
      if (single) values = [single]
    }
    return { input: '', values, display: values.join('、') || primitiveText(raw) }
  }
  let scalar: unknown = parsed
  if (scalar && typeof scalar === 'object' && !Array.isArray(scalar)) {
    const obj = scalar as Record<string, unknown>
    if (obj.value !== undefined && obj.value !== null) scalar = obj.value
    else if (obj.numericValue !== undefined && obj.numericValue !== null) scalar = obj.numericValue
    else return { input: type === 'NUMBER' ? null : '', values: [], display: primitiveText(raw) }
  }
  if (Array.isArray(scalar)) scalar = scalar.length > 0 ? scalar[0] : ''
  const display = primitiveText(scalar)
  if (type === 'NUMBER') {
    const numeric = Number(scalar)
    return {
      input: display !== '' && Number.isFinite(numeric) ? numeric : null,
      values: [],
      display
    }
  }
  if (type === 'BOOLEAN') {
    const normalized = display.toLowerCase()
    const flag = normalized === 'true' ? 'true' : normalized === 'false' ? 'false' : ''
    return { input: flag, values: [], display: flag || display }
  }
  return { input: display, values: [], display }
}

function cfgNumber(raw: unknown): number | undefined {
  const text = textOf(raw)
  if (!text) return undefined
  const parsed = Number(text)
  return Number.isFinite(parsed) ? parsed : undefined
}

function cfgOptionalInteger(raw: unknown): number | undefined {
  const text = textOf(raw)
  if (!text || !/^\d+$/.test(text)) return undefined
  return Number(text)
}

function cfgRows(raw: unknown): number {
  const rows = cfgOptionalInteger(raw)
  return rows && rows > 0 ? rows : 2
}

function dateDisabled(row: InspRow): (date: Date) => boolean {
  const cfg = (row.fieldCfg as FieldConfigDraft | undefined) || undefined
  const minDate = textOf(cfg?.minDate).slice(0, 10)
  const maxDate = textOf(cfg?.maxDate).slice(0, 10)
  return (date: Date) => {
    if (!minDate && !maxDate) return false
    const month = String(date.getMonth() + 1).padStart(2, '0')
    const day = String(date.getDate()).padStart(2, '0')
    const key = `${String(date.getFullYear())}-${month}-${day}`
    if (minDate && key < minDate) return true
    if (maxDate && key > maxDate) return true
    return false
  }
}

function optionPairs(rawOptions: InspRow[]): ResultOption[] {
  const result: ResultOption[] = []
  rawOptions.forEach((option: InspRow) => {
    if (textOf(option.status || 'ACTIVE').toUpperCase() === 'INACTIVE') return
    const value = textOf(option.optionValue || option.optionCode)
    if (!value) return
    result.push({ label: textOf(option.optionLabel) || value, value })
  })
  return result
}

function mergeResultOptions(base: ResultOption[], values: string[]): ResultOption[] {
  const result = base.slice()
  values.forEach((value: string) => {
    const normalized = String(value ?? '').trim()
    if (!normalized) return
    if (!result.some((option: ResultOption) => option.value === normalized)) {
      result.push({ label: normalized, value: normalized })
    }
  })
  return result
}

function buildResultForms(items: InspRow[], configs: Record<string, InspRow>): void {
  resultForms.value = items.map((item: InspRow) => {
    const itemId = textOf(item.itemId)
    const config = configs[itemId] || {}
    const itemConfig = detailRecord(config.item)
    const dataType = String(item.dataTypeSnapshot || itemConfig.dataType || 'TEXT').toUpperCase()
    const fieldCfg = readFieldConfig(itemConfig.fieldConfig ?? item.fieldConfigSnapshot)
    const parsed = parseStoredResult(item.executionResult, dataType)
    const picked = dataType === 'MULTI_SELECT'
      ? parsed.values
      : [parsed.input === null || parsed.input === undefined ? '' : String(parsed.input)].filter((value: string) => value !== '')
    let display = parsed.display
    if (dataType === 'BOOLEAN') {
      if (display === 'true') display = fieldCfg.trueLabel || '是'
      else if (display === 'false') display = fieldCfg.falseLabel || '否'
    }
    return {
      id: item.id,
      itemCode: item.itemCodeSnapshot,
      itemName: item.itemNameSnapshot,
      dataType,
      dataTypeLabel: optionLabel(DATA_TYPE_OPTIONS, dataType),
      collectionStrategy: item.collectionStrategySnapshot,
      operationType: item.operationType,
      operationDescription: item.operationDescriptionSnapshot,
      acceptanceCriteria: item.acceptanceCriteriaSnapshot,
      isRequired: item.isRequired,
      requirePhoto: item.requirePhoto,
      itemStatus: item.itemStatus,
      resultStatus: item.resultStatus || 'PASS',
      fieldCfg,
      resultOptions: mergeResultOptions(optionPairs(detailArray(config.options)), picked),
      executionResultInput: parsed.input,
      executionResultValues: parsed.values,
      executionResultText: display,
      actualMinutes: item.actualMinutes ?? '',
      remark: item.remark || '',
      fileIdsText: ''
    }
  })
}

async function loadItemConfigs(items: InspRow[]): Promise<Record<string, InspRow>> {
  const ids = new Set<string>()
  items.forEach((item: InspRow) => {
    if (String(item.collectionStrategySnapshot || '').toUpperCase() === 'READ_ONLY') return
    const itemId = textOf(item.itemId)
    if (itemId) ids.add(itemId)
  })
  const entries = await Promise.all(
    Array.from(ids).map(async (itemId: string): Promise<[string, InspRow]> => {
      try {
        return [itemId, detailRecord(await getInspItem(itemId))]
      } catch {
        return [itemId, {}]
      }
    })
  )
  const result: Record<string, InspRow> = {}
  entries.forEach(([itemId, config]: [string, InspRow]) => {
    result[itemId] = config
  })
  return result
}

async function openDetail(row: InspRow): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detailTask.value = { ...row }
  resultForms.value = []
  detailMaterials.value = []
  detailLabors.value = []
  detailFiles.value = []
  taskRecord.value = null
  detailTab.value = 'items'
  try {
    const detail = detailRecord(await getMaintTask(row.id))
    detailTask.value = detailRecord(detail.task)
    const items = Array.isArray(detail.items) ? (detail.items as InspRow[]) : []
    detailMaterials.value = Array.isArray(detail.materials) ? (detail.materials as InspRow[]) : []
    detailLabors.value = Array.isArray(detail.labors) ? (detail.labors as InspRow[]) : []
    detailFiles.value = Array.isArray(detail.files) ? (detail.files as InspRow[]) : []
    const rec = detailRecord(detail.record)
    taskRecord.value = Object.keys(rec).length > 0 ? rec : null
    buildResultForms(items, await loadItemConfigs(items))
    resetMaterialForm()
    resetLaborForm()
  } catch (error) {
    notifyError(error)
  } finally {
    detailLoading.value = false
  }
}

async function reloadDetail(): Promise<void> {
  if (!detailTask.value.id) return
  await openDetail(detailTask.value)
}

function buildExecutionResult(form: InspRow): string | undefined {
  const dataType = String(form.dataType || 'TEXT').toUpperCase()
  if (dataType === 'BOOLEAN') {
    const raw = String(form.executionResultInput ?? '').trim().toLowerCase()
    if (!raw) return undefined
    if (raw !== 'true' && raw !== 'false') throw new Error('布尔类型请选择是或否')
    return raw
  }
  if (dataType === 'NUMBER') {
    const raw = form.executionResultInput
    if (raw === null || raw === undefined || raw === '') return undefined
    const value = Number(raw)
    if (!Number.isFinite(value)) throw new Error('数值类型请输入合法数字')
    const cfg = (form.fieldCfg as FieldConfigDraft | undefined) || undefined
    const min = cfgNumber(cfg?.min)
    const max = cfgNumber(cfg?.max)
    if (min !== undefined && value < min) throw new Error(`数值不能小于 ${min}`)
    if (max !== undefined && value > max) throw new Error(`数值不能大于 ${max}`)
    return JSON.stringify(value)
  }
  if (dataType === 'MULTI_SELECT') {
    const source = Array.isArray(form.executionResultValues) ? form.executionResultValues : []
    const values = Array.from(
      new Set(
        source
          .map((item: unknown) => String(item ?? '').trim())
          .filter((item: string) => item !== '')
      )
    )
    if (values.length === 0) return undefined
    return JSON.stringify(values)
  }
  const text = String(form.executionResultInput ?? '').trim()
  if (!text) return undefined
  if (dataType === 'TEXT') {
    const cfg = (form.fieldCfg as FieldConfigDraft | undefined) || undefined
    const minLength = cfgOptionalInteger(cfg?.minLength)
    const maxLength = cfgOptionalInteger(cfg?.maxLength)
    if (minLength !== undefined && text.length < minLength) throw new Error(`文本长度不能少于 ${minLength}`)
    if (maxLength !== undefined && text.length > maxLength) throw new Error(`文本长度不能超过 ${maxLength}`)
  }
  if (dataType === 'DATE' && !/^\d{4}-\d{2}-\d{2}$/.test(text)) {
    throw new Error('日期格式应为 YYYY-MM-DD')
  }
  if (dataType === 'DATETIME' && !/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(text)) {
    throw new Error('时间格式应为 YYYY-MM-DD HH:mm:ss')
  }
  return JSON.stringify(text)
}

function parseFileIds(text: unknown): string[] {
  return String(text || '')
    .split(/[,，\s]+/)
    .map((s) => s.trim())
    .filter(Boolean)
}

const ITEM_STATUS_LABELS: Record<string, string> = {
  PENDING: '待执行',
  COMPLETED: '已完成',
  FAILED: '异常',
  NOT_APPLICABLE: '不适用'
}

async function saveItem(form: InspRow): Promise<void> {
  let executionResult: string | undefined
  try {
    executionResult = buildExecutionResult(form)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : String(error))
    return
  }
  const payload: Record<string, any> = {
    resultStatus: form.resultStatus,
    executionResult,
    actualMinutes: form.actualMinutes === '' || form.actualMinutes === null ? undefined : Number(form.actualMinutes),
    remark: form.remark || undefined
  }
  const fileIds = parseFileIds(form.fileIdsText)
  if (fileIds.length > 0) payload.fileIds = fileIds
  savingItemId.value = String(form.id)
  try {
    await saveMaintTaskItem(detailTask.value.id, form.id, payload)
    ElMessage.success('项目结果已保存')
    await reloadDetail()
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    savingItemId.value = ''
  }
}

// ---------------------------------------------------------------- 物料/人工
const materialForm = reactive<Record<string, any>>({})
const laborForm = reactive<Record<string, any>>({})

function resetMaterialForm(): void {
  Object.assign(materialForm, {
    materialId: '',
    materialCode: '',
    materialName: '',
    specification: '',
    warehouseId: '',
    quantity: 1,
    unit: '',
    unitCost: null,
    issueStatus: 'PENDING',
    inventoryTransactionId: '',
    maintenanceTaskItemId: '',
    remark: ''
  })
}

function resetLaborForm(): void {
  Object.assign(laborForm, {
    employeeId: '',
    employeeName: '',
    laborRole: 'EXECUTOR',
    laborMinutes: 0,
    hourlyRate: null,
    workStartAt: '',
    workEndAt: '',
    remark: ''
  })
}

async function submitMaterial(): Promise<void> {
  if (!materialForm.materialId) {
    ElMessage.warning('请输入物料ID')
    return
  }
  if (!materialForm.quantity || Number(materialForm.quantity) <= 0) {
    ElMessage.warning('数量必须大于0')
    return
  }
  if (!materialForm.unit) {
    ElMessage.warning('请输入单位')
    return
  }
  if (materialForm.issueStatus === 'ISSUED' && !materialForm.inventoryTransactionId) {
    ElMessage.warning('已发料必须关联库存流水ID')
    return
  }
  try {
    await addMaintMaterial(detailTask.value.id, {
      materialId: materialForm.materialId,
      materialCode: materialForm.materialCode || null,
      materialName: materialForm.materialName || null,
      specification: materialForm.specification || null,
      warehouseId: materialForm.warehouseId || null,
      quantity: Number(materialForm.quantity),
      unit: materialForm.unit,
      unitCost: materialForm.unitCost === '' || materialForm.unitCost === null ? null : Number(materialForm.unitCost),
      issueStatus: materialForm.issueStatus,
      inventoryTransactionId: materialForm.inventoryTransactionId || null,
      maintenanceTaskItemId: materialForm.maintenanceTaskItemId || null,
      remark: materialForm.remark || null
    })
    ElMessage.success('物料已登记')
    await reloadDetail()
  } catch (error) {
    notifyError(error)
  }
}

async function removeMaterial(row: InspRow): Promise<void> {
  try {
    await ElMessageBox.confirm('确认删除该物料记录？', '提示', { type: 'warning' })
    await deleteMaintMaterial(detailTask.value.id, row.id)
    ElMessage.success('删除成功')
    await reloadDetail()
  } catch (error) {
    if (error !== 'cancel') notifyError(error)
  }
}

async function submitLabor(): Promise<void> {
  if (!laborForm.employeeId || !laborForm.employeeName) {
    ElMessage.warning('请输入员工ID和姓名')
    return
  }
  try {
    await addMaintLabor(detailTask.value.id, {
      employeeId: laborForm.employeeId,
      employeeName: laborForm.employeeName,
      laborRole: laborForm.laborRole,
      laborMinutes: laborForm.laborMinutes === '' || laborForm.laborMinutes === null ? 0 : Number(laborForm.laborMinutes),
      hourlyRate: laborForm.hourlyRate === '' || laborForm.hourlyRate === null ? null : Number(laborForm.hourlyRate),
      workStartAt: laborForm.workStartAt || null,
      workEndAt: laborForm.workEndAt || null,
      remark: laborForm.remark || null
    })
    ElMessage.success('人工已登记')
    await reloadDetail()
  } catch (error) {
    notifyError(error)
  }
}

async function removeLabor(row: InspRow): Promise<void> {
  try {
    await ElMessageBox.confirm('确认删除该人工记录？', '提示', { type: 'warning' })
    await deleteMaintLabor(detailTask.value.id, row.id)
    ElMessage.success('删除成功')
    await reloadDetail()
  } catch (error) {
    if (error !== 'cancel') notifyError(error)
  }
}

// ---------------------------------------------------------------- 动作/完工/验收
async function start(): Promise<void> {
  try {
    await startMaintTask(detailTask.value.id)
    ElMessage.success('工单已开始')
    await reloadDetail()
    await load()
  } catch (error) {
    notifyError(error)
  }
}

async function linkInspection(): Promise<void> {
  try {
    const result = await ElMessageBox.prompt('请输入验收检查任务ID', '关联验收检查', {
      inputPlaceholder: '巡检任务ID',
      confirmButtonText: '确定',
      cancelButtonText: '取消'
    })
    if (!result.value) return
    await linkMaintAcceptanceInspection(detailTask.value.id, result.value.trim())
    ElMessage.success('已关联验收检查任务')
    await reloadDetail()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') notifyError(error)
  }
}

const completeVisible = ref(false)
const completing = ref(false)
const completeForm = reactive<Record<string, any>>({})

function openComplete(): void {
  Object.assign(completeForm, {
    workSummary: detailTask.value.workSummary || '',
    findings: '',
    followUpRequired: 0,
    resultStatus: 'PASS',
    actualRunHours: null,
    actualProductionQty: null,
    downtimeMinutes: 0,
    fileIdsText: '',
    fileRole: 'AFTER',
    followUpTitle: '',
    followUpDescription: '',
    level: 'LOW',
    responsibleUserName: '',
    reviewerUserId: '',
    reviewerUserName: ''
  })
  completeVisible.value = true
}

async function submitComplete(): Promise<void> {
  const followUp = Number(completeForm.followUpRequired) === 1 ? 1 : 0
  if (followUp === 1 && !String(completeForm.findings || '').trim() && !String(completeForm.followUpDescription || '').trim()) {
    ElMessage.warning('需后续整改时必须填写保养发现或整改说明')
    return
  }
  completing.value = true
  try {
    const fileIds = parseFileIds(completeForm.fileIdsText)
    const payload: Record<string, any> = {
      workSummary: completeForm.workSummary || null,
      findings: completeForm.findings || null,
      followUpRequired: followUp,
      resultStatus: completeForm.resultStatus,
      actualRunHours: completeForm.actualRunHours === '' || completeForm.actualRunHours === null ? undefined : Number(completeForm.actualRunHours),
      actualProductionQty: completeForm.actualProductionQty === '' || completeForm.actualProductionQty === null ? undefined : Number(completeForm.actualProductionQty),
      downtimeMinutes: completeForm.downtimeMinutes === '' || completeForm.downtimeMinutes === null ? undefined : Number(completeForm.downtimeMinutes),
      fileIds: fileIds.length > 0 ? fileIds : undefined,
      fileRole: completeForm.fileRole || undefined
    }
    if (followUp === 1) {
      payload.followUpTitle = completeForm.followUpTitle || null
      payload.followUpDescription = completeForm.followUpDescription || null
      payload.level = completeForm.level
      payload.responsibleUserName = completeForm.responsibleUserName || undefined
      payload.reviewerUserId = completeForm.reviewerUserId || null
      payload.reviewerUserName = completeForm.reviewerUserName || null
    }
    await completeMaintTask(detailTask.value.id, payload)
    ElMessage.success('完工提交成功')
    completeVisible.value = false
    await reloadDetail()
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    completing.value = false
  }
}

async function accept(): Promise<void> {
  try {
    await ElMessageBox.confirm('确认验收通过该保养工单？', '验收确认', { type: 'warning' })
    await acceptMaintTask(detailTask.value.id)
    ElMessage.success('验收成功')
    await reloadDetail()
    await load()
  } catch (error) {
    if (error !== 'cancel') notifyError(error)
  }
}

async function cancelTask(): Promise<void> {
  try {
    const result = await ElMessageBox.prompt('请输入取消原因', '取消工单', {
      inputPlaceholder: '取消原因',
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputValidator: (value: string) => (String(value || '').trim() ? true : '取消原因不能为空')
    })
    await cancelMaintTask(detailTask.value.id, result.value.trim())
    ElMessage.success('工单已取消')
    await reloadDetail()
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') notifyError(error)
  }
}

onMounted(load)
</script>

<template>
  <div class="app-container">
    <el-form :inline="true" class="query-form">
      <el-form-item label="状态">
        <el-select v-model="query.taskStatus" clearable placeholder="全部" style="width: 130px">
          <el-option v-for="o in TASK_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="设备ID">
        <el-input v-model="query.equipmentId" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="计划ID">
        <el-input v-model="query.planId" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="执行人ID">
        <el-input v-model="query.assignedUserId" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="逾期">
        <el-select v-model="query.isOverdue" clearable placeholder="全部" style="width: 100px">
          <el-option label="否" :value="0" />
          <el-option label="是" :value="1" />
        </el-select>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" clearable placeholder="工单号/设备" style="width: 170px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" @click="search">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
        <el-button v-if="can(PERM.execute)" type="success" @click="openManual">手动创建工单</el-button>
        <BzButton v-if="can(PERM.list)" @click="refreshOverdue">刷新逾期</BzButton>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="taskCode" label="保养工单号" width="180" />
      <el-table-column prop="equipmentCodeSnapshot" label="设备编码" width="140" />
      <el-table-column prop="equipmentNameSnapshot" label="设备名称" min-width="160" />
      <el-table-column label="保养类型" width="110">
        <template #default="{ row }">{{ optionLabel(MAINT_TYPE_OPTIONS, row.maintenanceType) }}</template>
      </el-table-column>
      <el-table-column prop="triggerSource" label="触发来源" width="110" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="optionTagType(TASK_STATUS_OPTIONS, row.taskStatus)">
            {{ optionLabel(TASK_STATUS_OPTIONS, row.taskStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="assignedUserNameSnapshot" label="执行人" width="110" />
      <el-table-column prop="plannedStartAt" label="计划开始" width="160" />
      <el-table-column prop="plannedFinishAt" label="计划完成" width="160" />
      <el-table-column label="逾期" width="70">
        <template #default="{ row }">
          <el-tag v-if="row.isOverdue === 1" type="danger">是</el-tag>
          <span v-else>否</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button v-if="can(PERM.query)" link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button v-else link type="primary" @click="openDetail(row)">查看</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      v-model:current-page="query.pageNum"
      v-model:page-size="query.pageSize"
      :total="total"
      layout="total, sizes, prev, pager, next"
      @current-change="load"
      @size-change="search"
    />

    <!-- 手动创建 -->
    <el-dialog v-model="manualVisible" title="手动创建保养工单" width="720px">
      <el-form label-width="120px">
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="保养计划ID"><el-input v-model="manualForm.planId" placeholder="可选" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="保养标准ID"><el-input v-model="manualForm.standardId" placeholder="未选计划时必填" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="设备ID"><el-input v-model="manualForm.equipmentId" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="保养类型">
              <el-select v-model="manualForm.maintenanceType" style="width: 100%">
                <el-option v-for="o in MAINT_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="执行人ID"><el-input v-model="manualForm.assignedUserId" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="执行人姓名"><el-input v-model="manualForm.assignedUserName" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="计划开始"><el-date-picker v-model="manualForm.plannedStartAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="计划完成"><el-date-picker v-model="manualForm.plannedFinishAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="要求停机"><el-select v-model="manualForm.requireShutdown" style="width: 100%"><el-option label="否" :value="0" /><el-option label="是" :value="1" /></el-select></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="备注"><el-input v-model="manualForm.remark" type="textarea" :rows="2" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="manualVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="manualSaving" @click="saveManual">创建</BzButton>
      </template>
    </el-dialog>

    <!-- 工单详情 -->
    <el-dialog v-model="detailVisible" title="保养工单详情" width="1180px" top="4vh">
      <div v-loading="detailLoading">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="工单号">{{ detailTask.taskCode }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="optionTagType(TASK_STATUS_OPTIONS, detailTask.taskStatus)">
              {{ optionLabel(TASK_STATUS_OPTIONS, detailTask.taskStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="保养类型">{{ optionLabel(MAINT_TYPE_OPTIONS, detailTask.maintenanceType) }}</el-descriptions-item>
          <el-descriptions-item label="设备">{{ detailTask.equipmentCodeSnapshot }} {{ detailTask.equipmentNameSnapshot }}</el-descriptions-item>
          <el-descriptions-item label="执行人">{{ detailTask.assignedUserNameSnapshot || '-' }}</el-descriptions-item>
          <el-descriptions-item label="触发来源">{{ detailTask.triggerSource || '-' }}</el-descriptions-item>
          <el-descriptions-item label="计划开始">{{ detailTask.plannedStartAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="计划完成">{{ detailTask.plannedFinishAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="逾期">{{ flagText(detailTask.isOverdue) }}</el-descriptions-item>
          <el-descriptions-item label="要求停机">{{ flagText(detailTask.requireShutdown) }}</el-descriptions-item>
          <el-descriptions-item label="实际开始">{{ detailTask.actualStartAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="实际完成">{{ detailTask.actualFinishAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="验收检查任务">{{ detailTask.acceptanceInspectionTaskId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="工作总结" :span="2">{{ detailTask.workSummary || '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="taskRecord" label="完工结果">{{ optionLabel(RECORD_RESULT_OPTIONS, taskRecord.resultStatus) }}</el-descriptions-item>
          <el-descriptions-item v-if="taskRecord" label="物料成本">{{ taskRecord.totalMaterialCost ?? '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="taskRecord" label="人工成本">{{ taskRecord.totalLaborCost ?? '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="taskRecord" label="总成本">{{ taskRecord.totalCost ?? '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="taskRecord" label="停机分钟">{{ taskRecord.downtimeMinutes ?? '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="taskRecord" label="后续整改">{{ flagText(taskRecord.followUpRequired) }}{{ taskRecord.followUpRectificationId ? `（${taskRecord.followUpRectificationId}）` : '' }}</el-descriptions-item>
        </el-descriptions>

        <el-tabs v-model="detailTab" class="detail-tabs">
          <el-tab-pane :label="`保养项目 (${resultForms.length})`" name="items">
            <el-table :data="resultForms" border size="small" max-height="420">
              <el-table-column prop="itemCode" label="编码" width="110" />
              <el-table-column label="项目" min-width="180">
                <template #default="{ row }">
                  <div>{{ row.itemName }}</div>
                  <div v-if="row.operationDescription" class="sub-text">{{ optionLabel(OPERATION_TYPE_OPTIONS, row.operationType) }}：{{ row.operationDescription }}</div>
                  <div v-if="row.acceptanceCriteria" class="sub-text">验收标准：{{ row.acceptanceCriteria }}</div>
                  <div class="sub-text">
                    必做：{{ flagText(row.isRequired) }}；照片：{{ flagText(row.requirePhoto) }}；{{ row.dataTypeLabel || row.dataType }}；{{ row.collectionStrategy === 'READ_ONLY' ? '只读' : '可编辑' }}
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="项目状态" width="90">
                <template #default="{ row }">{{ ITEM_STATUS_LABELS[row.itemStatus] || row.itemStatus || '-' }}</template>
              </el-table-column>
              <el-table-column v-if="detailTask.taskStatus === 'IN_PROGRESS'" label="结果录入" min-width="330">
                <template #default="{ row }">
                  <template v-if="row.collectionStrategy === 'READ_ONLY'">
                    <span>{{ optionLabel(RESULT_STATUS_OPTIONS, row.resultStatus) }}</span>
                    <span class="sub-text"> {{ row.executionResultText }}</span>
                  </template>
                  <template v-else>
                    <div class="inline-row">
                      <el-select v-model="row.resultStatus" size="small" style="width: 105px">
                        <el-option v-for="o in RESULT_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
                      </el-select>
                      <el-select
                        v-if="row.dataType === 'BOOLEAN'"
                        v-model="row.executionResultInput"
                        size="small"
                        placeholder="请选择"
                        style="flex: 1; min-width: 100px"
                      >
                        <el-option :label="row.fieldCfg.trueLabel || '是'" value="true" />
                        <el-option :label="row.fieldCfg.falseLabel || '否'" value="false" />
                      </el-select>
                      <el-input-number
                        v-else-if="row.dataType === 'NUMBER'"
                        v-model="row.executionResultInput"
                        size="small"
                        :min="cfgNumber(row.fieldCfg.min)"
                        :max="cfgNumber(row.fieldCfg.max)"
                        :precision="cfgOptionalInteger(row.fieldCfg.precision)"
                        controls-position="right"
                        placeholder="数值"
                        style="flex: 1; min-width: 110px"
                      />
                      <el-date-picker
                        v-else-if="row.dataType === 'DATE'"
                        v-model="row.executionResultInput"
                        size="small"
                        type="date"
                        value-format="YYYY-MM-DD"
                        :placeholder="row.fieldCfg.placeholder || '选择日期'"
                        :disabled-date="dateDisabled(row)"
                        style="flex: 1; min-width: 120px"
                      />
                      <el-date-picker
                        v-else-if="row.dataType === 'DATETIME'"
                        v-model="row.executionResultInput"
                        size="small"
                        type="datetime"
                        value-format="YYYY-MM-DD HH:mm:ss"
                        :placeholder="row.fieldCfg.placeholder || '选择时间'"
                        :disabled-date="dateDisabled(row)"
                        style="flex: 1; min-width: 150px"
                      />
                      <el-select
                        v-else-if="row.dataType === 'SINGLE_SELECT'"
                        v-model="row.executionResultInput"
                        size="small"
                        filterable
                        allow-create
                        default-first-option
                        :placeholder="row.fieldCfg.placeholder || '请选择或输入'"
                        style="flex: 1; min-width: 120px"
                      >
                        <el-option v-for="opt in row.resultOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                      </el-select>
                      <el-select
                        v-else-if="row.dataType === 'MULTI_SELECT'"
                        v-model="row.executionResultValues"
                        size="small"
                        multiple
                        filterable
                        allow-create
                        default-first-option
                        collapse-tags
                        :placeholder="row.fieldCfg.placeholder || '多选或输入后回车'"
                        style="flex: 1; min-width: 160px"
                      >
                        <el-option v-for="opt in row.resultOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                      </el-select>
                      <el-input
                        v-else-if="row.dataType === 'TEXT'"
                        v-model="row.executionResultInput"
                        size="small"
                        type="textarea"
                        :rows="cfgRows(row.fieldCfg.rows)"
                        :placeholder="row.fieldCfg.placeholder || '请输入文本结果'"
                        style="flex: 1; min-width: 120px"
                      />
                      <el-input
                        v-else
                        v-model="row.executionResultInput"
                        size="small"
                        :placeholder="row.fieldCfg.placeholder || '请输入执行结果'"
                        style="flex: 1; min-width: 100px"
                      />
                    </div>
                    <div class="inline-row" style="margin-top: 4px">
                      <el-input-number v-model="row.actualMinutes" size="small" :min="0" controls-position="right" placeholder="工时(分)" style="width: 105px" />
                      <el-input v-model="row.fileIdsText" size="small" placeholder="照片文件ID，逗号分隔" style="flex: 1; min-width: 100px" />
                    </div>
                    <div class="inline-row" style="margin-top: 4px">
                      <el-input v-model="row.remark" size="small" placeholder="备注" style="flex: 1" />
                      <el-button type="primary" size="small" :loading="savingItemId === String(row.id)" @click="saveItem(row)">保存</el-button>
                    </div>
                  </template>
                </template>
              </el-table-column>
              <el-table-column label="结果" min-width="160">
                <template #default="{ row }">
                  <span>{{ optionLabel(RESULT_STATUS_OPTIONS, row.resultStatus) }}</span>
                  <span v-if="row.executionResultText" class="sub-text"> {{ row.executionResultText }}</span>
                  <div v-if="row.remark" class="sub-text">备注：{{ row.remark }}</div>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane :label="`物料 (${detailMaterials.length})`" name="materials">
            <el-table :data="detailMaterials" border size="small">
              <el-table-column prop="materialCodeSnapshot" label="物料编码" width="120" />
              <el-table-column prop="materialNameSnapshot" label="物料名称" min-width="140" />
              <el-table-column prop="specificationSnapshot" label="规格" width="120" />
              <el-table-column label="数量" width="110">
                <template #default="{ row }">{{ row.quantity }} {{ row.unit }}</template>
              </el-table-column>
              <el-table-column prop="unitCost" label="单位成本" width="100" />
              <el-table-column prop="amount" label="金额" width="110" />
              <el-table-column label="领料状态" width="90">
                <template #default="{ row }">{{ optionLabel(ISSUE_STATUS_OPTIONS, row.issueStatus) }}</template>
              </el-table-column>
              <el-table-column prop="inventoryTransactionId" label="库存流水ID" width="170" />
              <el-table-column prop="remark" label="备注" min-width="100" />
              <el-table-column v-if="can(PERM.execute)" label="操作" width="80" fixed="right">
                <template #default="{ row }">
                  <el-button v-if="detailTask.taskStatus === 'PENDING' || detailTask.taskStatus === 'IN_PROGRESS'" link type="danger" @click="removeMaterial(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-form v-if="can(PERM.execute) && (detailTask.taskStatus === 'PENDING' || detailTask.taskStatus === 'IN_PROGRESS')" :inline="true" class="add-form">
              <el-form-item label="物料ID"><el-input v-model="materialForm.materialId" style="width: 140px" /></el-form-item>
              <el-form-item label="编码"><el-input v-model="materialForm.materialCode" style="width: 110px" /></el-form-item>
              <el-form-item label="名称"><el-input v-model="materialForm.materialName" style="width: 130px" /></el-form-item>
              <el-form-item label="仓库ID"><el-input v-model="materialForm.warehouseId" style="width: 110px" /></el-form-item>
              <el-form-item label="数量"><el-input-number v-model="materialForm.quantity" :min="0.01" :precision="4" style="width: 110px" /></el-form-item>
              <el-form-item label="单位"><el-input v-model="materialForm.unit" style="width: 80px" /></el-form-item>
              <el-form-item label="单价"><el-input-number v-model="materialForm.unitCost" :min="0" :precision="4" style="width: 120px" /></el-form-item>
              <el-form-item label="领料">
                <el-select v-model="materialForm.issueStatus" style="width: 100px">
                  <el-option v-for="o in ISSUE_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="库存流水ID"><el-input v-model="materialForm.inventoryTransactionId" placeholder="已发料必填" style="width: 160px" /></el-form-item>
              <el-form-item label="备注"><el-input v-model="materialForm.remark" style="width: 130px" /></el-form-item>
              <el-form-item><BzButton variant="primary" @click="submitMaterial">登记物料</BzButton></el-form-item>
            </el-form>
          </el-tab-pane>

          <el-tab-pane :label="`人工 (${detailLabors.length})`" name="labors">
            <el-table :data="detailLabors" border size="small">
              <el-table-column prop="employeeNameSnapshot" label="员工" width="120" />
              <el-table-column prop="laborRole" label="角色" width="100" />
              <el-table-column prop="laborMinutes" label="工时(分)" width="90" />
              <el-table-column prop="hourlyRate" label="时薪" width="90" />
              <el-table-column prop="laborCost" label="人工成本" width="110" />
              <el-table-column prop="workStartAt" label="开始时间" width="160" />
              <el-table-column prop="workEndAt" label="结束时间" width="160" />
              <el-table-column prop="remark" label="备注" min-width="100" />
              <el-table-column v-if="can(PERM.execute)" label="操作" width="80" fixed="right">
                <template #default="{ row }">
                  <el-button v-if="detailTask.taskStatus === 'PENDING' || detailTask.taskStatus === 'IN_PROGRESS'" link type="danger" @click="removeLabor(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-form v-if="can(PERM.execute) && (detailTask.taskStatus === 'PENDING' || detailTask.taskStatus === 'IN_PROGRESS')" :inline="true" class="add-form">
              <el-form-item label="员工ID"><el-input v-model="laborForm.employeeId" style="width: 140px" /></el-form-item>
              <el-form-item label="姓名"><el-input v-model="laborForm.employeeName" style="width: 110px" /></el-form-item>
              <el-form-item label="角色">
                <el-select v-model="laborForm.laborRole" style="width: 110px">
                  <el-option v-for="o in LABOR_ROLE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="工时(分)"><el-input-number v-model="laborForm.laborMinutes" :min="0" style="width: 110px" /></el-form-item>
              <el-form-item label="时薪"><el-input-number v-model="laborForm.hourlyRate" :min="0" :precision="2" style="width: 110px" /></el-form-item>
              <el-form-item label="开始"><el-date-picker v-model="laborForm.workStartAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 180px" /></el-form-item>
              <el-form-item label="结束"><el-date-picker v-model="laborForm.workEndAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 180px" /></el-form-item>
              <el-form-item label="备注"><el-input v-model="laborForm.remark" style="width: 130px" /></el-form-item>
              <el-form-item><BzButton variant="primary" @click="submitLabor">登记人工</BzButton></el-form-item>
            </el-form>
          </el-tab-pane>

          <el-tab-pane :label="`文件 (${detailFiles.length})`" name="files">
            <el-table :data="detailFiles" border size="small">
              <el-table-column prop="fileId" label="文件ID" width="190" />
              <el-table-column prop="fileNameSnapshot" label="文件名" min-width="180" />
              <el-table-column prop="fileRole" label="角色" width="100" />
              <el-table-column prop="maintenanceTaskItemId" label="项目ID" width="190" />
              <el-table-column prop="createTime" label="上传时间" width="170" />
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </div>
      <template #footer>
        <BzButton @click="detailVisible = false">关闭</BzButton>
        <BzButton v-if="can(PERM.execute) && detailTask.taskStatus === 'PENDING'" variant="primary" @click="start">开始工单</BzButton>
        <BzButton v-if="can(PERM.execute) && detailTask.taskStatus !== 'COMPLETED' && detailTask.taskStatus !== 'CANCELLED'" @click="linkInspection">关联验收检查</BzButton>
        <el-button v-if="can(PERM.execute) && detailTask.taskStatus === 'IN_PROGRESS'" type="success" @click="openComplete">完工提交</el-button>
        <el-button v-if="can(PERM.accept) && detailTask.taskStatus === 'PENDING_ACCEPTANCE'" type="success" @click="accept">验收</el-button>
        <BzButton v-if="can(PERM.execute) && detailTask.taskStatus !== 'COMPLETED' && detailTask.taskStatus !== 'CANCELLED'" variant="danger" @click="cancelTask">取消工单</BzButton>
      </template>
    </el-dialog>

    <!-- 完工提交 -->
    <el-dialog v-model="completeVisible" title="保养工单完工提交" width="760px">
      <el-form label-width="130px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="完工结果">
              <el-select v-model="completeForm.resultStatus" style="width: 100%">
                <el-option v-for="o in RECORD_RESULT_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="实际运行小时"><el-input-number v-model="completeForm.actualRunHours" :min="0" :precision="2" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="实际产量"><el-input-number v-model="completeForm.actualProductionQty" :min="0" :precision="2" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="停机分钟"><el-input-number v-model="completeForm.downtimeMinutes" :min="0" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="工作摘要"><el-input v-model="completeForm.workSummary" type="textarea" :rows="2" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="保养发现"><el-input v-model="completeForm.findings" type="textarea" :rows="2" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="照片文件ID"><el-input v-model="completeForm.fileIdsText" placeholder="逗号分隔" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="文件角色">
              <el-select v-model="completeForm.fileRole" style="width: 100%">
                <el-option v-for="o in FILE_ROLE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="需后续整改"><el-select v-model="completeForm.followUpRequired" style="width: 100%"><el-option label="否" :value="0" /><el-option label="是" :value="1" /></el-select></el-form-item></el-col>
          <el-col v-if="Number(completeForm.followUpRequired) === 1" :span="12">
            <el-form-item label="整改等级">
              <el-select v-model="completeForm.level" style="width: 100%">
                <el-option v-for="o in LEVEL_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col v-if="Number(completeForm.followUpRequired) === 1" :span="24"><el-form-item label="整改标题"><el-input v-model="completeForm.followUpTitle" /></el-form-item></el-col>
          <el-col v-if="Number(completeForm.followUpRequired) === 1" :span="24"><el-form-item label="整改说明"><el-input v-model="completeForm.followUpDescription" type="textarea" :rows="2" /></el-form-item></el-col>
          <el-col v-if="Number(completeForm.followUpRequired) === 1" :span="12"><el-form-item label="责任人姓名"><el-input v-model="completeForm.responsibleUserName" /></el-form-item></el-col>
          <el-col v-if="Number(completeForm.followUpRequired) === 1" :span="12"><el-form-item label="复查人ID"><el-input v-model="completeForm.reviewerUserId" /></el-form-item></el-col>
          <el-col v-if="Number(completeForm.followUpRequired) === 1" :span="12"><el-form-item label="复查人姓名"><el-input v-model="completeForm.reviewerUserName" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="completeVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="completing" @click="submitComplete">提交完工</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.query-form { margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.sub-text { color: #909399; font-size: 12px; line-height: 18px; }
.inline-row { display: flex; gap: 6px; align-items: center; }
.detail-tabs { margin-top: 12px; }
.add-form { margin-top: 12px; padding-top: 8px; border-top: 1px dashed #dcdfe6; }
</style>
