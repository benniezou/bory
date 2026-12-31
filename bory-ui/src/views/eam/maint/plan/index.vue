<script setup name="GadEamMaintPlan" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  changeMaintPlanStatus,
  createMaintPlan,
  generateMaintDuePlans,
  generateMaintPlanTasks,
  getMaintPlan,
  listMaintPlans,
  replaceMaintPlanEquipments,
  updateMaintPlan
} from '@/api/eam/insp'
import {
  MAINT_TYPE_OPTIONS,
  PLAN_STATUS_OPTIONS,
  TRIGGER_MODE_OPTIONS,
  optionLabel,
  optionTagType,
  type InspRow
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import {
  clearReactive,
  emptyToNull,
  flagInt,
  nextLocalKey,
  safeNumber,
  type RowCollectResult
} from '../../insp/config'
import { detailArray, detailRecord, notifyError, prettyJson } from '../../insp/shared'
import InspRemoteSelect from '../../insp/components/InspRemoteSelect.vue'

const PERM = {
  list: 'eam:maint:list',
  query: 'eam:maint:query',
  edit: 'eam:maint:edit',
  generate: 'eam:maint:generate'
} as const

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  status: '',
  keyword: ''
})

function can(code: string): boolean {
  return checkPermi([code])
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listMaintPlans(query)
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
  query.status = ''
  query.keyword = ''
  query.pageNum = 1
  void load()
}

const CALENDAR_UNIT_OPTIONS = [
  { label: '天', value: 'DAY' },
  { label: '周', value: 'WEEK' },
  { label: '月', value: 'MONTH' }
]

function needCalendar(mode: string): boolean {
  return mode === 'CALENDAR' || mode === 'COMBINED'
}

function needRunHours(mode: string): boolean {
  return mode === 'RUN_HOURS' || mode === 'COMBINED'
}

function needProductionQty(mode: string): boolean {
  return mode === 'PRODUCTION_QTY' || mode === 'COMBINED'
}

function normalizeDateTime(value: unknown): string {
  if (value === null || value === undefined) return ''
  const text = String(value).trim()
  if (!text) return ''
  return text.replace('T', ' ').slice(0, 19)
}

function nullableNumber(value: unknown): number | undefined {
  if (value === null || value === undefined || value === '') return undefined
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : undefined
}

// ---------------------------------------------------------------- 计划编辑
const editVisible = ref(false)
const saving = ref(false)
const editId = ref('')
const editStatus = ref('DRAFT')
const form = reactive<Record<string, any>>({})
const planEquipments = ref<InspRow[]>([])

const DEFAULTS = {
  planCode: '',
  planName: '',
  standardId: '',
  maintenanceType: 'ROUTINE',
  triggerMode: 'CALENDAR',
  calendarIntervalValue: 1,
  calendarIntervalUnit: 'MONTH',
  runHoursInterval: null,
  productionQtyInterval: null,
  combinedPolicy: 'ANY',
  leadTimeHours: 0,
  startDate: '',
  endDate: '',
  defaultAssigneeId: '',
  requireShutdown: 0,
  generationEnabled: 1,
  remark: ''
}

const equipmentsLocked = computed(
  () => !!editId.value && (editStatus.value === 'ACTIVE' || editStatus.value === 'CLOSED')
)
const standardLocked = computed(() => !!editId.value && editStatus.value === 'ACTIVE')

function newEquipmentRow(raw: InspRow = {}): InspRow {
  const parts = [raw.equipmentCodeSnapshot, raw.equipmentNameSnapshot]
    .map((part) => (part === null || part === undefined ? '' : String(part).trim()))
    .filter((part) => part !== '')
  return {
    _key: nextLocalKey('meq'),
    equipmentId: raw.equipmentId === null || raw.equipmentId === undefined ? '' : String(raw.equipmentId),
    _equipLabel: parts.join(' - '),
    locationId: raw.locationId === null || raw.locationId === undefined ? '' : String(raw.locationId),
    lastMaintenanceAt: normalizeDateTime(raw.lastMaintenanceAt),
    nextDueAt: normalizeDateTime(raw.nextDueAt),
    lastMaintenanceRunHours: nullableNumber(raw.lastMaintenanceRunHours),
    lastMaintenanceProductionQty: nullableNumber(raw.lastMaintenanceProductionQty),
    nextDueRunHours: nullableNumber(raw.nextDueRunHours),
    nextDueProductionQty: nullableNumber(raw.nextDueProductionQty),
    enabled: flagInt(raw.enabled, 1)
  }
}

function resetForm(): void {
  editId.value = ''
  editStatus.value = 'DRAFT'
  clearReactive(form)
  Object.assign(form, { ...DEFAULTS })
  planEquipments.value = []
}

async function openEdit(row?: InspRow): Promise<void> {
  resetForm()
  if (row?.id) {
    try {
      const detail = detailRecord(await getMaintPlan(row.id))
      const plan = detailRecord(detail.plan)
      Object.assign(form, plan)
      form.planCode = plan.planCode === null || plan.planCode === undefined ? '' : String(plan.planCode)
      form.planName = plan.planName === null || plan.planName === undefined ? '' : String(plan.planName)
      form.standardId = plan.standardId === null || plan.standardId === undefined ? '' : String(plan.standardId)
      form.maintenanceType = plan.maintenanceType ? String(plan.maintenanceType).toUpperCase() : 'ROUTINE'
      form.triggerMode = plan.triggerMode ? String(plan.triggerMode).toUpperCase() : 'CALENDAR'
      form.calendarIntervalValue = plan.calendarIntervalValue === null || plan.calendarIntervalValue === undefined
        ? 1
        : safeNumber(plan.calendarIntervalValue, 1)
      form.calendarIntervalUnit = plan.calendarIntervalUnit ? String(plan.calendarIntervalUnit).toUpperCase() : 'MONTH'
      form.runHoursInterval = nullableNumber(plan.runHoursInterval) ?? null
      form.productionQtyInterval = nullableNumber(plan.productionQtyInterval) ?? null
      form.combinedPolicy = plan.combinedPolicy ? String(plan.combinedPolicy).toUpperCase() : 'ANY'
      form.leadTimeHours = plan.leadTimeHours === null || plan.leadTimeHours === undefined
        ? 0
        : safeNumber(plan.leadTimeHours, 0)
      form.startDate = plan.startDate ? String(plan.startDate) : ''
      form.endDate = plan.endDate ? String(plan.endDate) : ''
      form.defaultAssigneeId = plan.defaultAssigneeId === null || plan.defaultAssigneeId === undefined
        ? ''
        : String(plan.defaultAssigneeId)
      form.requireShutdown = flagInt(plan.requireShutdown, 0)
      form.generationEnabled = flagInt(plan.generationEnabled, 1)
      form.remark = plan.remark === null || plan.remark === undefined ? '' : String(plan.remark)
      editStatus.value = plan.status ? String(plan.status).toUpperCase() : 'DRAFT'
      editId.value = String(row.id)
      planEquipments.value = detailArray(detail.equipments).map((equipment) => newEquipmentRow(equipment))
    } catch (error) {
      notifyError(error)
      return
    }
  }
  editVisible.value = true
}

function addEquipment(): void {
  planEquipments.value = [...planEquipments.value, newEquipmentRow()]
}

function removeEquipment(index: number): void {
  planEquipments.value = planEquipments.value.filter((_row: InspRow, idx: number) => idx !== index)
}

function parseOptionalDecimal(value: unknown): { ok: boolean; value: number | null } {
  if (value === null || value === undefined || value === '') return { ok: true, value: null }
  const parsed = Number(value)
  if (!Number.isFinite(parsed) || parsed < 0) return { ok: false, value: null }
  return { ok: true, value: parsed }
}

function collectEquipments(): RowCollectResult {
  const seen = new Set<string>()
  const result: InspRow[] = []
  const datetimePattern = /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/
  const numericFields: { field: string; label: string }[] = [
    { field: 'lastMaintenanceRunHours', label: '上次运行小时' },
    { field: 'lastMaintenanceProductionQty', label: '上次累计产量' },
    { field: 'nextDueRunHours', label: '下次运行小时' },
    { field: 'nextDueProductionQty', label: '下次累计产量' }
  ]
  for (let index = 0; index < planEquipments.value.length; index += 1) {
    const row = planEquipments.value[index]
    const label = `第 ${index + 1} 台设备`
    const equipmentId = String(row.equipmentId ?? '').trim()
    if (!equipmentId) {
      return { ok: false, message: `${label}请选择设备`, rows: [] }
    }
    if (seen.has(equipmentId)) {
      return { ok: false, message: '计划设备重复', rows: [] }
    }
    seen.add(equipmentId)
    const lastMaintenanceAt = normalizeDateTime(row.lastMaintenanceAt)
    if (lastMaintenanceAt && !datetimePattern.test(lastMaintenanceAt)) {
      return { ok: false, message: `${label}上次保养时间格式应为 YYYY-MM-DD HH:mm:ss`, rows: [] }
    }
    const nextDueAt = normalizeDateTime(row.nextDueAt)
    if (nextDueAt && !datetimePattern.test(nextDueAt)) {
      return { ok: false, message: `${label}下次到期时间格式应为 YYYY-MM-DD HH:mm:ss`, rows: [] }
    }
    const numbers: Record<string, number | null> = {}
    for (const item of numericFields) {
      const parsed = parseOptionalDecimal(row[item.field])
      if (!parsed.ok) {
        return { ok: false, message: `${label}${item.label}必须为非负数`, rows: [] }
      }
      numbers[item.field] = parsed.value
    }
    result.push({
      equipmentId,
      locationId: emptyToNull(row.locationId),
      lastMaintenanceAt: lastMaintenanceAt || null,
      nextDueAt: nextDueAt || null,
      lastMaintenanceRunHours: numbers.lastMaintenanceRunHours,
      lastMaintenanceProductionQty: numbers.lastMaintenanceProductionQty,
      nextDueRunHours: numbers.nextDueRunHours,
      nextDueProductionQty: numbers.nextDueProductionQty,
      enabled: flagInt(row.enabled, 1)
    })
  }
  return { ok: true, message: '', rows: result }
}

function planPayload(): Record<string, any> {
  const mode = String(form.triggerMode || 'CALENDAR').trim().toUpperCase()
  const numOrNull = (value: unknown): number | null => {
    if (value === '' || value === null || value === undefined) return null
    const parsed = Number(value)
    return Number.isFinite(parsed) ? parsed : null
  }
  const defaultAssigneeId = String(form.defaultAssigneeId ?? '').trim()
  return {
    planCode: String(form.planCode ?? '').trim() || undefined,
    planName: String(form.planName ?? '').trim(),
    standardId: String(form.standardId ?? '').trim() || undefined,
    maintenanceType: String(form.maintenanceType || 'ROUTINE').trim().toUpperCase(),
    triggerMode: mode,
    calendarIntervalValue: needCalendar(mode) ? numOrNull(form.calendarIntervalValue) : null,
    calendarIntervalUnit: needCalendar(mode) ? String(form.calendarIntervalUnit || 'DAY').trim().toUpperCase() : null,
    runHoursInterval: needRunHours(mode) ? numOrNull(form.runHoursInterval) : null,
    productionQtyInterval: needProductionQty(mode) ? numOrNull(form.productionQtyInterval) : null,
    combinedPolicy: mode === 'COMBINED' ? String(form.combinedPolicy || 'ANY').trim().toUpperCase() : null,
    leadTimeHours: safeNumber(form.leadTimeHours, 0),
    startDate: String(form.startDate ?? '').trim() || null,
    endDate: String(form.endDate ?? '').trim() || null,
    defaultAssigneeId: defaultAssigneeId || null,
    requireShutdown: flagInt(form.requireShutdown, 0),
    generationEnabled: flagInt(form.generationEnabled, 1),
    remark: emptyToNull(form.remark)
  }
}

async function save(): Promise<void> {
  const planName = String(form.planName ?? '').trim()
  if (!planName) {
    ElMessage.warning('请填写计划名称')
    return
  }
  if (planName.length > 200) {
    ElMessage.warning('计划名称不能超过 200 个字符')
    return
  }
  const planCode = String(form.planCode ?? '').trim()
  if (planCode.length > 64) {
    ElMessage.warning('计划编号不能超过 64 个字符')
    return
  }
  const standardId = String(form.standardId ?? '').trim()
  if (!standardId) {
    ElMessage.warning('请选择保养标准')
    return
  }
  const startDate = String(form.startDate ?? '').trim()
  if (!startDate) {
    ElMessage.warning('请选择开始日期')
    return
  }
  const endDate = String(form.endDate ?? '').trim()
  if (endDate && endDate < startDate) {
    ElMessage.warning('结束日期不能早于开始日期')
    return
  }
  const defaultAssigneeId = String(form.defaultAssigneeId ?? '').trim()
  if (defaultAssigneeId && !/^\d+$/.test(defaultAssigneeId)) {
    ElMessage.warning('默认执行人ID必须为数字')
    return
  }
  const remark = String(form.remark ?? '').trim()
  if (remark.length > 500) {
    ElMessage.warning('备注不能超过 500 个字符')
    return
  }
  const mode = String(form.triggerMode || 'CALENDAR').trim().toUpperCase()
  if (!['CALENDAR', 'RUN_HOURS', 'PRODUCTION_QTY', 'COMBINED', 'MANUAL'].includes(mode)) {
    ElMessage.warning('触发方式不合法')
    return
  }
  if (needCalendar(mode)) {
    const calVal = safeNumber(form.calendarIntervalValue, 0)
    if (!Number.isInteger(calVal) || calVal <= 0) {
      ElMessage.warning('日历间隔值必须为大于 0 的整数')
      return
    }
    const unit = String(form.calendarIntervalUnit || '').trim().toUpperCase()
    if (!['DAY', 'WEEK', 'MONTH'].includes(unit)) {
      ElMessage.warning('请选择日历间隔单位')
      return
    }
  }
  if (needRunHours(mode)) {
    const runHours = Number(form.runHoursInterval)
    if (!Number.isFinite(runHours) || runHours <= 0) {
      ElMessage.warning('运行小时间隔必须大于 0')
      return
    }
  }
  if (needProductionQty(mode)) {
    const productionQty = Number(form.productionQtyInterval)
    if (!Number.isFinite(productionQty) || productionQty <= 0) {
      ElMessage.warning('产量间隔必须大于 0')
      return
    }
  }
  if (mode === 'COMBINED') {
    const policy = String(form.combinedPolicy || '').trim().toUpperCase()
    if (!['ANY', 'ALL'].includes(policy)) {
      ElMessage.warning('请选择组合策略')
      return
    }
  }
  const leadTimeHours = safeNumber(form.leadTimeHours, 0)
  if (!Number.isInteger(leadTimeHours) || leadTimeHours < 0) {
    ElMessage.warning('提前生成小时数必须为非负整数')
    return
  }
  let equipmentPayloads: InspRow[] = []
  if (!equipmentsLocked.value) {
    const equipmentResult = collectEquipments()
    if (!equipmentResult.ok) {
      ElMessage.error(equipmentResult.message)
      return
    }
    equipmentPayloads = equipmentResult.rows
  }

  saving.value = true
  try {
    const payload = planPayload()
    let savedId = editId.value
    if (savedId) {
      await updateMaintPlan(savedId, payload)
    } else {
      savedId = String(await createMaintPlan(payload))
    }
    if (!equipmentsLocked.value) {
      await replaceMaintPlanEquipments(savedId, equipmentPayloads)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    saving.value = false
  }
}

// ---------------------------------------------------------------- 状态/生成
async function changeStatus(row: InspRow, targetStatus: string): Promise<void> {
  try {
    if (targetStatus === 'CLOSED' || targetStatus === 'SUSPENDED') {
      const result = await ElMessageBox.prompt('请输入变更原因（可选）', '状态变更', {
        inputPlaceholder: '原因',
        confirmButtonText: '确定',
        cancelButtonText: '取消'
      })
      await changeMaintPlanStatus(row.id, { targetStatus, reason: result.value || '' })
    } else {
      await ElMessageBox.confirm(`确认将保养计划「${row.planName}」变更为启用？`, '状态变更', { type: 'warning' })
      await changeMaintPlanStatus(row.id, { targetStatus })
    }
    ElMessage.success('状态已更新')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') notifyError(error)
  }
}

const generateVisible = ref(false)
const generatePlanId = ref('')
const generateDate = ref('')
const generating = ref(false)
const generateResult = ref('')

function openGenerate(row: InspRow): void {
  generatePlanId.value = String(row.id)
  generateDate.value = ''
  generateResult.value = ''
  generateVisible.value = true
}

async function runGenerate(): Promise<void> {
  generating.value = true
  try {
    const result = await generateMaintPlanTasks(generatePlanId.value, generateDate.value || undefined)
    ElMessage.success('生成完成')
    generateResult.value = prettyJson(result)
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    generating.value = false
  }
}

const dueVisible = ref(false)
const dueDate = ref('')
const dueResult = ref('')

function openDue(): void {
  dueDate.value = ''
  dueResult.value = ''
  dueVisible.value = true
}

async function runGenerateDue(): Promise<void> {
  try {
    const result = await generateMaintDuePlans(dueDate.value || undefined)
    ElMessage.success('到期计划批量生成完成')
    dueResult.value = prettyJson(result)
    await load()
  } catch (error) {
    notifyError(error)
  }
}

onMounted(load)
</script>

<template>
  <div class="app-container">
    <el-form :inline="true" class="query-form">
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 130px">
          <el-option v-for="o in PLAN_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" clearable placeholder="计划编号/名称" style="width: 180px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" @click="search">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
        <el-button v-if="can(PERM.edit)" type="success" @click="openEdit()">新增保养计划</el-button>
        <el-button v-if="can(PERM.generate)" type="warning" @click="openDue">到期批量生成</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="planCode" label="计划编号" width="170" />
      <el-table-column prop="planName" label="计划名称" min-width="170" />
      <el-table-column label="保养类型" width="120">
        <template #default="{ row }">{{ optionLabel(MAINT_TYPE_OPTIONS, row.maintenanceType) }}</template>
      </el-table-column>
      <el-table-column label="触发方式" width="120">
        <template #default="{ row }">{{ optionLabel(TRIGGER_MODE_OPTIONS, row.triggerMode) }}</template>
      </el-table-column>
      <el-table-column prop="startDate" label="开始日期" width="110" />
      <el-table-column prop="endDate" label="结束日期" width="110" />
      <el-table-column prop="leadTimeHours" label="提前生成(小时)" width="120" />
      <el-table-column prop="generationEnabled" label="自动生成" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="optionTagType(PLAN_STATUS_OPTIONS, row.status)">
            {{ optionLabel(PLAN_STATUS_OPTIONS, row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="310" fixed="right">
        <template #default="{ row }">
          <el-button v-if="can(PERM.edit) && row.status !== 'CLOSED'" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="can(PERM.edit) && row.status === 'DRAFT'" link type="success" @click="changeStatus(row, 'ACTIVE')">启用</el-button>
          <el-button v-if="can(PERM.edit) && row.status === 'ACTIVE'" link type="warning" @click="changeStatus(row, 'SUSPENDED')">暂停</el-button>
          <el-button v-if="can(PERM.edit) && row.status === 'SUSPENDED'" link type="success" @click="changeStatus(row, 'ACTIVE')">恢复</el-button>
          <el-button v-if="can(PERM.edit) && row.status !== 'CLOSED'" link type="danger" @click="changeStatus(row, 'CLOSED')">关闭</el-button>
          <el-button v-if="can(PERM.generate) && row.status === 'ACTIVE'" link type="primary" @click="openGenerate(row)">生成工单</el-button>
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

    <el-dialog v-model="editVisible" :title="editId ? '编辑保养计划' : '新增保养计划'" width="1080px" top="5vh">
      <el-alert
        v-if="equipmentsLocked"
        class="cfg-alert"
        type="warning"
        :closable="false"
        show-icon
        title="启用中或已关闭的计划不可修改设备，启用中的计划也不可更换保养标准，请先暂停后再调整"
      />
      <el-form label-width="130px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="计划编号">
              <el-input v-model="form.planCode" :disabled="!!editId" placeholder="留空自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划名称" required>
              <el-input v-model="form.planName" placeholder="请输入保养计划名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="保养标准" required>
              <InspRemoteSelect
                v-model="form.standardId"
                kind="STANDARD"
                :disabled="standardLocked"
                :clearable="false"
                placeholder="请选择保养标准"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="保养类型">
              <el-select v-model="form.maintenanceType" style="width: 100%">
                <el-option v-for="o in MAINT_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="触发方式" required>
              <el-select v-model="form.triggerMode" style="width: 100%">
                <el-option v-for="o in TRIGGER_MODE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="默认执行人ID">
              <el-input v-model="form.defaultAssigneeId" placeholder="可选，员工ID" clearable />
            </el-form-item>
          </el-col>
          <el-col v-if="needCalendar(form.triggerMode)" :span="12">
            <el-form-item label="日历间隔" required>
              <div class="inline-fields">
                <el-input-number v-model="form.calendarIntervalValue" :min="1" :precision="0" controls-position="right" style="width: 130px" />
                <el-select v-model="form.calendarIntervalUnit" style="width: 100px">
                  <el-option v-for="o in CALENDAR_UNIT_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
                </el-select>
              </div>
            </el-form-item>
          </el-col>
          <el-col v-if="needRunHours(form.triggerMode)" :span="12">
            <el-form-item label="运行小时间隔" required>
              <el-input-number v-model="form.runHoursInterval" :min="0.01" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col v-if="needProductionQty(form.triggerMode)" :span="12">
            <el-form-item label="产量间隔" required>
              <el-input-number v-model="form.productionQtyInterval" :min="0.01" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.triggerMode === 'COMBINED'" :span="12">
            <el-form-item label="组合策略" required>
              <el-select v-model="form.combinedPolicy" style="width: 100%">
                <el-option label="任一满足" value="ANY" />
                <el-option label="全部满足" value="ALL" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="提前生成(小时)">
              <el-input-number v-model="form.leadTimeHours" :min="0" :precision="0" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="开始日期" required>
              <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" placeholder="请选择开始日期" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束日期">
              <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" placeholder="可选" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="要求停机">
              <el-select v-model="form.requireShutdown" style="width: 100%">
                <el-option label="否" :value="0" />
                <el-option label="是" :value="1" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="自动生成工单">
              <el-select v-model="form.generationEnabled" style="width: 100%">
                <el-option label="否" :value="0" />
                <el-option label="是" :value="1" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="可选" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="cfg-area" :class="{ 'cfg-locked': equipmentsLocked }" :inert="equipmentsLocked || undefined">
        <div class="cfg-section-header">
          <span class="cfg-section-title">计划设备</span>
          <el-button type="primary" link @click="addEquipment">+ 添加设备</el-button>
        </div>
        <div v-if="planEquipments.length === 0" class="cfg-empty">暂无计划设备，点击“添加设备”配置保养对象</div>
        <div v-for="(eq, eqIndex) in planEquipments" :key="eq._key" class="cfg-card">
          <div class="cfg-card-header">
            <span>计划设备 #{{ Number(eqIndex) + 1 }}</span>
            <el-button type="danger" link @click="removeEquipment(Number(eqIndex))">删除设备</el-button>
          </div>
          <el-form label-width="118px" size="small">
            <el-row :gutter="8">
              <el-col :span="12">
                <el-form-item label="设备" required>
                  <InspRemoteSelect
                    v-model="eq.equipmentId"
                    kind="EQUIPMENT"
                    :fallback-label="eq._equipLabel"
                    placeholder="请选择设备"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="设备位置">
                  <InspRemoteSelect
                    v-model="eq.locationId"
                    kind="SITE"
                    placeholder="可选，默认取设备位置"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="上次保养时间">
                  <el-date-picker
                    v-model="eq.lastMaintenanceAt"
                    type="datetime"
                    value-format="YYYY-MM-DD HH:mm:ss"
                    format="YYYY-MM-DD HH:mm:ss"
                    style="width: 100%"
                    placeholder="可选"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="下次到期时间">
                  <el-date-picker
                    v-model="eq.nextDueAt"
                    type="datetime"
                    value-format="YYYY-MM-DD HH:mm:ss"
                    format="YYYY-MM-DD HH:mm:ss"
                    style="width: 100%"
                    placeholder="留空默认计划开始日/沿用原值"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="上次运行小时">
                  <el-input-number v-model="eq.lastMaintenanceRunHours" :min="0" :precision="4" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="上次累计产量">
                  <el-input-number v-model="eq.lastMaintenanceProductionQty" :min="0" :precision="4" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="下次运行小时">
                  <el-input-number v-model="eq.nextDueRunHours" :min="0" :precision="4" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="下次累计产量">
                  <el-input-number v-model="eq.nextDueProductionQty" :min="0" :precision="4" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="启用">
                  <el-select v-model="eq.enabled" style="width: 100%">
                    <el-option label="否" :value="0" />
                    <el-option label="是" :value="1" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </div>
      </div>

      <template #footer>
        <BzButton @click="editVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="saving" @click="save">保存</BzButton>
      </template>
    </el-dialog>

    <el-dialog v-model="generateVisible" title="生成保养工单" width="520px">
      <el-form label-width="100px">
        <el-form-item label="生成日期">
          <el-date-picker v-model="generateDate" type="date" value-format="YYYY-MM-DD" placeholder="留空默认当天" style="width: 100%" />
        </el-form-item>
        <el-form-item v-if="generateResult" label="生成结果">
          <pre class="result-json">{{ generateResult }}</pre>
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="generateVisible = false">关闭</BzButton>
        <BzButton variant="primary" :loading="generating" @click="runGenerate">生成</BzButton>
      </template>
    </el-dialog>

    <el-dialog v-model="dueVisible" title="到期计划批量生成" width="520px">
      <el-form label-width="100px">
        <el-form-item label="生成日期">
          <el-date-picker v-model="dueDate" type="date" value-format="YYYY-MM-DD" placeholder="留空默认当天" style="width: 100%" />
        </el-form-item>
        <el-form-item v-if="dueResult" label="生成结果">
          <pre class="result-json">{{ dueResult }}</pre>
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="dueVisible = false">关闭</BzButton>
        <BzButton variant="primary" @click="runGenerateDue">生成</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.query-form { margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.result-json { max-height: 260px; overflow: auto; background: #f5f7fa; padding: 12px; margin: 0; width: 100%; }
.cfg-alert { margin-bottom: 12px; }
.cfg-area { margin-top: 4px; }
.cfg-area.cfg-locked { opacity: .65; pointer-events: none; }
.cfg-section-header { display: flex; align-items: center; justify-content: space-between; margin: 12px 0 8px; }
.cfg-section-title { font-size: 14px; font-weight: 600; color: var(--el-text-color-primary); }
.cfg-card { border: 1px solid var(--el-border-color-lighter); border-radius: 6px; padding: 12px; margin-bottom: 10px; background: #fafafa; }
.cfg-card-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; font-size: 13px; font-weight: 600; color: var(--el-text-color-regular); }
.cfg-empty { color: var(--el-text-color-secondary); font-size: 12px; padding: 4px 0; }
.cfg-hint { color: var(--el-text-color-secondary); font-size: 12px; margin-top: 4px; }
.inline-fields { display: flex; gap: 8px; width: 100%; }
</style>
