<script setup name="GadVisitorVisit" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import { quickCreateVisitorProfile } from '@/api/gad/visitor/profile'
import {
  abnormalVisit,
  approveVisitBelonging,
  cancelVisit,
  changeVisit,
  checkVisitBelonging,
  checkinVisit,
  checkoutVisit,
  confirmVisit,
  createVisit,
  createVisitBelonging,
  createVisitVehicle,
  enterVisit,
  entryVisitVehicle,
  exitVisitVehicle,
  extendVisitPass,
  getVisit,
  issueVisitPass,
  listVisits,
  loseVisitPass,
  parkingVisitVehicle,
  rejectVisit,
  returnVisitPass,
  revokeVisitPass,
  submitVisit,
  updateVisit
} from '@/api/gad/visitor/visit'
import type {
  Id,
  VisitorAppointmentGuestVO,
  VisitorAppointmentRequirementVO,
  VisitorAppointmentStatus,
  VisitorAppointmentType,
  VisitorAppointmentUpdatePayload,
  VisitorAppointmentUpsertPayload,
  VisitorAppointmentVO,
  VisitorConfirmResult,
  VisitorRequirementInput,
  VisitorSourceType
} from '@/types/gad/visitor/appointment'
import {
  VISITOR_APPOINTMENT_STATUS_LABELS,
  VISITOR_APPOINTMENT_TYPE_LABELS,
  VISITOR_CONFIRM_RESULT_LABELS,
  VISITOR_SOURCE_TYPE_LABELS,
  visitorAppointmentStatusTagType,
  visitorConfirmResultTagType
} from '@/types/gad/visitor/appointment'
import type {
  BelongingCheckResult,
  BelongingEntryStatus,
  BelongingEventType,
  BelongingType,
  BelongingVO
} from '@/types/gad/visitor/belonging'
import {
  BELONGING_ENTRY_STATUS_LABELS,
  BELONGING_TYPE_LABELS
} from '@/types/gad/visitor/belonging'
import type { VehicleRecordSource, VehicleStatus, VehicleVO } from '@/types/gad/visitor/vehicle'
import {
  VEHICLE_RECORD_SOURCE_LABELS,
  VEHICLE_STATUS_LABELS
} from '@/types/gad/visitor/vehicle'
import type { VisitorProfileQuickCreatePayload } from '@/types/gad/visitor/profile'
import { VISITOR_CATEGORY_LABELS } from '@/types/gad/visitor/profile'
import type {
  VisitorCheckinMethod,
  VisitorCheckoutMethod,
  VisitorCheckoutResult,
  VisitorPassType
} from '@/types/gad/visitor/visit'
import {
  VISIT_APPOINTMENT_TYPE_OPTIONS,
  VISIT_CHECKIN_METHOD_OPTIONS,
  VISIT_CHECKOUT_METHOD_OPTIONS,
  VISIT_CHECKOUT_RESULT_OPTIONS,
  VISIT_PASS_TYPE_OPTIONS,
  VISIT_SOURCE_TYPE_OPTIONS,
  VISIT_STATUS_OPTIONS,
  visitCheckinMethodLabel,
  visitCheckoutMethodLabel,
  visitCheckoutResultLabel,
  visitPassStatusLabel,
  visitPassStatusTagType,
  visitPassTypeLabel
} from '@/types/gad/visitor/visit'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

/**
 * 统一来访管理页（菜单 component = gad/visitor/visit/index）。
 *
 * 口径：
 * - 预约 / 申请 / 审核 / 入访 / 在厂 / 异常 / 离访 / 通行证统一在来访单主表完成；
 * - 来访人员仅选择访客档案（visitorId），展示由档案派生；支持快速新建档案后回填；
 * - 被访部门筛选后联动被访员工下拉（按部门组织过滤）；
 * - 物品与车辆为来访单子表，仅在已确认 / 待入厂 / 在厂状态允许登记。
 */

const PERM = {
  list: 'gad:visitor:visit:list',
  query: 'gad:visitor:visit:query',
  add: 'gad:visitor:visit:add',
  edit: 'gad:visitor:visit:edit',
  submit: 'gad:visitor:visit:submit',
  cancel: 'gad:visitor:visit:cancel',
  change: 'gad:visitor:visit:change',
  confirm: 'gad:visitor:visit:confirm',
  checkin: 'gad:visitor:visit:checkin',
  checkout: 'gad:visitor:visit:checkout',
  pass: 'gad:visitor:visit:pass',
  belonging: 'gad:visitor:visit:belonging',
  vehicle: 'gad:visitor:visit:vehicle',
  visitorAdd: 'gad:visitor:visit:visitor:add'
} as const

const VISITOR_DOC_TYPE_OPTIONS = [
  { value: 'ID_CARD', label: '居民身份证' },
  { value: 'PASSPORT', label: '护照' },
  { value: 'OTHER', label: '其他证件' }
]

const VISITOR_CATEGORY_OPTIONS = Object.entries(VISITOR_CATEGORY_LABELS).map(
  ([value, label]) => ({ value, label })
)

const VISITOR_BELONGING_TYPE_OPTIONS: Array<{ value: BelongingType; label: string }> = [
  { value: 'EQUIPMENT', label: '设备' },
  { value: 'TOOL', label: '工具' },
  { value: 'GOODS', label: '物料' },
  { value: 'PERSONAL', label: '个人物品' },
  { value: 'OTHER', label: '其他' }
]

const BELONGING_EVENT_TYPE_OPTIONS: Array<{ value: BelongingEventType; label: string }> = [
  { value: 'ENTRY', label: '带入' },
  { value: 'EXIT', label: '带出' }
]

const BELONGING_CHECK_RESULT_OPTIONS: Array<{ value: BelongingCheckResult; label: string }> = [
  { value: 'MATCHED', label: '一致' },
  { value: 'DIFFERENT', label: '不符' },
  { value: 'EXCEPTION', label: '异常' }
]

const VEHICLE_RECORD_SOURCE_OPTIONS: Array<{ value: VehicleRecordSource; label: string }> = [
  { value: 'MANUAL', label: '手工' },
  { value: 'GATE_SYSTEM', label: '道闸系统' }
]

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

function isCancel(error: unknown): boolean {
  return error === 'cancel' || error === 'close'
}

function statusLabel(value?: string): string {
  if (!value) return '—'
  return VISITOR_APPOINTMENT_STATUS_LABELS[value as VisitorAppointmentStatus] ?? value
}

function typeLabel(value?: string): string {
  if (!value) return '—'
  return VISITOR_APPOINTMENT_TYPE_LABELS[value as VisitorAppointmentType] ?? value
}

function sourceTypeLabel(value?: string): string {
  if (!value) return '—'
  return VISITOR_SOURCE_TYPE_LABELS[value as VisitorSourceType] ?? value
}

function confirmResultLabel(value?: string): string {
  if (!value) return '—'
  return VISITOR_CONFIRM_RESULT_LABELS[value as VisitorConfirmResult] ?? value
}

function yesNo(value?: boolean): string {
  if (value === true) return '是'
  if (value === false) return '否'
  return '—'
}

function versionOf(row: VisitorAppointmentVO): number {
  return typeof row.version === 'number' ? row.version : 1
}

function primaryGuest(row: VisitorAppointmentVO): VisitorAppointmentGuestVO | undefined {
  const guests = row.guests ?? []
  return guests.find((guest) => guest.isPrimaryContact === true) ?? guests[0]
}

function guestCount(row: VisitorAppointmentVO): number | string {
  if (row.guests && row.guests.length > 0) return row.guests.length
  if (typeof row.visitorCount === 'number') return row.visitorCount
  return '—'
}

function belongingStatusLabel(value?: string): string {
  if (!value) return '—'
  return BELONGING_ENTRY_STATUS_LABELS[value as BelongingEntryStatus] ?? value
}

function belongingStatusTagType(value?: string): 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'APPROVED' || value === 'EXITED') return 'success'
  if (value === 'REGISTERED') return 'warning'
  if (value === 'REJECTED') return 'danger'
  return 'info'
}

function belongingTypeLabel(value?: string): string {
  if (!value) return '—'
  return BELONGING_TYPE_LABELS[value as BelongingType] ?? value
}

function vehicleStatusLabel(value?: string): string {
  if (!value) return '—'
  return VEHICLE_STATUS_LABELS[value as VehicleStatus] ?? value
}

function vehicleStatusTagType(value?: string): 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'PARKED' || value === 'EXITED') return 'success'
  if (value === 'REGISTERED' || value === 'ENTERED') return 'warning'
  if (value === 'ABNORMAL') return 'danger'
  return 'info'
}

function recordSourceLabel(value?: string): string {
  if (!value) return '—'
  return VEHICLE_RECORD_SOURCE_LABELS[value as VehicleRecordSource] ?? value
}

function canRegisterChild(status?: string): boolean {
  return status === 'CONFIRMED' || status === 'CHECKED_IN' || status === 'IN_SITE'
}

// ---------------------------------------------------------------- 列表

const loading = ref(false)
const rows = ref<VisitorAppointmentVO[]>([])
const total = ref(0)
const busy = ref(false)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: '',
  sourceType: '',
  appointmentType: '',
  hostDeptId: '',
  hostEmployeeId: '',
  dateRange: null as [string, string] | null
})

let listRequestSeq = 0

async function getList(): Promise<void> {
  if (!checkPermi([PERM.list])) {
    ElMessage.warning('当前用户没有来访管理查询权限')
    return
  }
  const seq = listRequestSeq + 1
  listRequestSeq = seq
  loading.value = true
  try {
    const result = await listVisits({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword.trim() || undefined,
      status: query.status || undefined,
      sourceType: query.sourceType || undefined,
      appointmentType: query.appointmentType || undefined,
      hostDeptId: query.hostDeptId || undefined,
      hostEmployeeId: query.hostEmployeeId || undefined,
      dateFrom: query.dateRange?.[0],
      dateTo: query.dateRange?.[1]
    })
    if (seq !== listRequestSeq) return
    rows.value = result.rows
    total.value = result.total
  } catch (error) {
    if (seq !== listRequestSeq) return
    rows.value = []
    total.value = 0
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === listRequestSeq) loading.value = false
  }
}

function handleQuery(): void {
  query.pageNum = 1
  void getList()
}

function resetQuery(): void {
  query.keyword = ''
  query.status = ''
  query.sourceType = ''
  query.appointmentType = ''
  query.hostDeptId = ''
  query.hostEmployeeId = ''
  query.dateRange = null
  query.pageNum = 1
  void getList()
}

function handleQueryDeptChange(value: string): void {
  if (query.hostDeptId === value) return
  query.hostDeptId = value
  query.hostEmployeeId = ''
}

async function refreshAfterAction(): Promise<void> {
  await getList()
  if (detailVisible.value && detail.value) {
    await loadDetail(detail.value.id)
  }
}

async function runAction(
  action: () => Promise<unknown>,
  successMsg: string,
  afterSuccess?: () => void
): Promise<void> {
  if (busy.value) return
  busy.value = true
  try {
    await action()
    ElMessage.success(successMsg)
    afterSuccess?.()
    await refreshAfterAction()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    busy.value = false
  }
}

async function runConfirmed(
  message: string,
  action: () => Promise<unknown>,
  successMsg: string
): Promise<void> {
  if (busy.value) return
  try {
    await ElMessageBox.confirm(message, '请确认', { type: 'warning' })
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  await runAction(action, successMsg)
}

// ---------------------------------------------------------------- 新建 / 编辑 / 变更

interface GuestFormRow {
  visitorId: string
  isPrimaryContact: boolean
  remark: string
}

interface RequirementFormRow {
  requirementType: string
  requirementDesc: string
  requiredAt: string
  locationId: string
}

interface VisitFormState {
  id: Id
  version: number
  sourceType: VisitorSourceType
  appointmentType: VisitorAppointmentType
  visitSubject: string
  visitPurpose: string
  visitReason: string
  receptionistId: string
  hostDeptId: string
  hostEmployeeId: string
  expectedArrivalAt: string
  expectedLeaveAt: string
  visitLocationId: string
  entryGateLocationId: string
  remark: string
  guests: GuestFormRow[]
  requirements: RequirementFormRow[]
}

function createDefaultForm(): VisitFormState {
  return {
    id: '',
    version: 1,
    sourceType: 'APPOINTMENT',
    appointmentType: 'NORMAL',
    visitSubject: '',
    visitPurpose: '',
    visitReason: '',
    receptionistId: '',
    hostDeptId: '',
    hostEmployeeId: '',
    expectedArrivalAt: '',
    expectedLeaveAt: '',
    visitLocationId: '',
    entryGateLocationId: '',
    remark: '',
    guests: [{ visitorId: '', isPrimaryContact: true, remark: '' }],
    requirements: []
  }
}

const formVisible = ref(false)
const formLoading = ref(false)
const formSaving = ref(false)
const formMode = ref<'create' | 'edit' | 'change'>('create')
const formFormRef = ref<FormInstance>()
const form = reactive<VisitFormState>(createDefaultForm())

const formRules: FormRules = {
  sourceType: [{ required: true, message: '请选择来源类型', trigger: 'change' }],
  appointmentType: [{ required: true, message: '请选择来访类型', trigger: 'change' }],
  visitSubject: [
    { required: true, message: '请输入来访主题', trigger: 'blur' },
    { max: 255, message: '来访主题不能超过 255 字', trigger: 'blur' }
  ],
  hostDeptId: [{ required: true, message: '请选择被访部门', trigger: 'change' }],
  hostEmployeeId: [{ required: true, message: '请选择被访人', trigger: 'change' }],
  expectedArrivalAt: [{ required: true, message: '请选择预计到访时间', trigger: 'change' }]
}

const formTitle = computed<string>(() => {
  if (formMode.value === 'edit') return '编辑来访单'
  if (formMode.value === 'change') return '变更来访单'
  return '新建来访单'
})

const primaryGuestIndex = computed<number>(() =>
  form.guests.findIndex((row: GuestFormRow) => row.isPrimaryContact)
)

function fillFormFromRow(row: VisitorAppointmentVO): void {
  const guests = (row.guests ?? []).map((guest) => ({
    visitorId: guest.visitorId ?? '',
    isPrimaryContact: guest.isPrimaryContact === true,
    remark: guest.remark ?? ''
  }))
  if (guests.length === 0) {
    guests.push({ visitorId: '', isPrimaryContact: true, remark: '' })
  } else if (!guests.some((guest) => guest.isPrimaryContact)) {
    guests[0].isPrimaryContact = true
  }
  Object.assign(form, {
    id: row.id,
    version: versionOf(row),
    sourceType: (row.sourceType as VisitorSourceType | undefined) ?? 'APPOINTMENT',
    appointmentType: (row.appointmentType as VisitorAppointmentType | undefined) ?? 'NORMAL',
    visitSubject: row.visitSubject ?? '',
    visitPurpose: row.visitPurpose ?? '',
    visitReason: row.visitReason ?? '',
    receptionistId: row.receptionistId ?? '',
    hostDeptId: row.hostDeptId ?? '',
    hostEmployeeId: row.hostEmployeeId ?? '',
    expectedArrivalAt: row.expectedArrivalAt ?? '',
    expectedLeaveAt: row.expectedLeaveAt ?? '',
    visitLocationId: row.visitLocationId ?? '',
    entryGateLocationId: row.entryGateLocationId ?? '',
    remark: row.remark ?? '',
    guests,
    requirements: (row.requirements ?? []).map((req: VisitorAppointmentRequirementVO) => ({
      requirementType: req.requirementType ?? '',
      requirementDesc: req.requirementDesc ?? '',
      requiredAt: req.requiredAt ?? '',
      locationId: req.locationId ?? ''
    }))
  })
}

function openCreate(): void {
  if (!checkPermi([PERM.add])) {
    ElMessage.warning('当前用户没有来访单新增权限')
    return
  }
  formMode.value = 'create'
  Object.assign(form, createDefaultForm())
  formFormRef.value?.clearValidate()
  formVisible.value = true
}

async function openWithDetail(mode: 'edit' | 'change', row: VisitorAppointmentVO): Promise<void> {
  if (mode === 'edit' && !checkPermi([PERM.edit])) {
    ElMessage.warning('当前用户没有来访单编辑权限')
    return
  }
  if (mode === 'change' && !checkPermi([PERM.change])) {
    ElMessage.warning('当前用户没有来访单变更权限')
    return
  }
  if (formLoading.value) return
  formLoading.value = true
  try {
    const detail = await getVisit(row.id)
    formMode.value = mode
    fillFormFromRow(detail)
    formFormRef.value?.clearValidate()
    formVisible.value = true
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    formLoading.value = false
  }
}

function handleFormDeptChange(value: string): void {
  if (form.hostDeptId === value) return
  form.hostDeptId = value
  form.hostEmployeeId = ''
}

function addGuestRow(): void {
  form.guests.push({
    visitorId: '',
    isPrimaryContact: form.guests.length === 0,
    remark: ''
  })
}

function removeGuestRow(index: number): void {
  const removed = form.guests[index]
  form.guests.splice(index, 1)
  if (removed?.isPrimaryContact && form.guests.length > 0 && primaryGuestIndex.value < 0) {
    form.guests[0].isPrimaryContact = true
  }
}

function setPrimaryGuest(index: number): void {
  form.guests.forEach((row: GuestFormRow, idx: number) => {
    row.isPrimaryContact = idx === index
  })
}

async function handleFormSubmit(): Promise<void> {
  if (formMode.value === 'create' && !checkPermi([PERM.add])) {
    ElMessage.warning('当前用户没有来访单新增权限')
    return
  }
  if (formMode.value === 'edit' && !checkPermi([PERM.edit])) {
    ElMessage.warning('当前用户没有来访单编辑权限')
    return
  }
  if (formMode.value === 'change' && !checkPermi([PERM.change])) {
    ElMessage.warning('当前用户没有来访单变更权限')
    return
  }
  if (formSaving.value) return
  const formEl = formFormRef.value
  if (!formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return

  if (form.guests.length === 0) {
    ElMessage.warning('来访人员至少选择 1 人')
    return
  }
  const missingIndex = form.guests.findIndex((row: GuestFormRow) => !row.visitorId)
  if (missingIndex >= 0) {
    ElMessage.warning(`请为第 ${missingIndex + 1} 行选择来访人员`)
    return
  }
  const visitorIds = form.guests.map((row: GuestFormRow) => row.visitorId)
  if (new Set(visitorIds).size !== visitorIds.length) {
    ElMessage.warning('同一来访单中来访人员不能重复')
    return
  }
  const primaryCount = form.guests.filter((row: GuestFormRow) => row.isPrimaryContact).length
  if (primaryCount !== 1) {
    ElMessage.warning('请指定一位主要联系人')
    return
  }
  if (
    form.expectedLeaveAt !== '' &&
    form.expectedLeaveAt <= form.expectedArrivalAt
  ) {
    ElMessage.warning('预计离开时间必须晚于预计到访时间')
    return
  }

  const guests = form.guests.map((row: GuestFormRow, index: number) => ({
    guestSequence: index + 1,
    visitorId: row.visitorId,
    isPrimaryContact: row.isPrimaryContact,
    remark: row.remark.trim() || undefined
  }))
  const requirements: VisitorRequirementInput[] = form.requirements
    .filter((req: RequirementFormRow) => req.requirementType !== '' && req.requirementDesc !== '')
    .map((req: RequirementFormRow) => ({
      requirementType: req.requirementType,
      requirementDesc: req.requirementDesc,
      requiredAt: req.requiredAt || undefined,
      locationId: req.locationId || undefined
    }))
  const base: VisitorAppointmentUpsertPayload = {
    sourceType: form.sourceType,
    appointmentType: form.appointmentType,
    visitSubject: form.visitSubject.trim(),
    visitPurpose: form.visitPurpose.trim() || undefined,
    visitReason: form.visitReason.trim() || undefined,
    receptionistId: form.receptionistId || undefined,
    visitorCount: guests.length,
    hostDeptId: form.hostDeptId || undefined,
    hostEmployeeId: form.hostEmployeeId,
    expectedArrivalAt: form.expectedArrivalAt,
    expectedLeaveAt: form.expectedLeaveAt || undefined,
    visitLocationId: form.visitLocationId || undefined,
    entryGateLocationId: form.entryGateLocationId || undefined,
    remark: form.remark.trim() || undefined,
    guests,
    requirements
  }

  formSaving.value = true
  try {
    if (formMode.value === 'create') {
      await createVisit(base)
      ElMessage.success('新建成功')
    } else {
      const payload: VisitorAppointmentUpdatePayload = { ...base, version: form.version }
      if (formMode.value === 'edit') {
        await updateVisit(form.id, payload)
        ElMessage.success('修改成功')
      } else {
        await changeVisit(form.id, payload)
        ElMessage.success('变更成功，单据已退回待审核')
      }
    }
    formVisible.value = false
    await refreshAfterAction()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    formSaving.value = false
  }
}

// ---------------------------------------------------------------- 快速新增访客档案

const quickVisible = ref(false)
const quickSaving = ref(false)
const quickTargetIndex = ref(-1)
const quickForm = reactive({
  visitorName: '',
  unitName: '',
  visitorCategory: 'CUSTOMER',
  mobile: '',
  docType: '',
  docNo: '',
  remark: ''
})

function openQuickCreate(index: number): void {
  if (!checkPermi([PERM.visitorAdd])) {
    ElMessage.warning('当前用户没有访客档案快速新增权限')
    return
  }
  quickTargetIndex.value = index
  Object.assign(quickForm, {
    visitorName: '',
    unitName: '',
    visitorCategory: 'CUSTOMER',
    mobile: '',
    docType: '',
    docNo: '',
    remark: ''
  })
  quickVisible.value = true
}

async function submitQuickCreate(): Promise<void> {
  if (!checkPermi([PERM.visitorAdd])) {
    ElMessage.warning('当前用户没有访客档案快速新增权限')
    return
  }
  if (quickSaving.value) return
  const visitorName = quickForm.visitorName.trim()
  if (visitorName === '') {
    ElMessage.warning('请输入访客姓名')
    return
  }
  if ((quickForm.docType === '') !== (quickForm.docNo.trim() === '')) {
    ElMessage.warning('证件类型与证件号必须同时填写')
    return
  }
  const payload: VisitorProfileQuickCreatePayload = {
    visitorName,
    unitName: quickForm.unitName.trim() || undefined,
    visitorCategory: quickForm.visitorCategory || undefined,
    mobile: quickForm.mobile.trim() || undefined,
    docType: quickForm.docType || undefined,
    docNo: quickForm.docType ? quickForm.docNo.trim() : undefined,
    remark: quickForm.remark.trim() || undefined
  }
  quickSaving.value = true
  try {
    const created = await quickCreateVisitorProfile(payload)
    const index = quickTargetIndex.value
    if (index >= 0 && form.guests[index]) {
      form.guests[index].visitorId = String(created.id)
      if (primaryGuestIndex.value < 0) {
        form.guests[index].isPrimaryContact = true
      }
    }
    ElMessage.success('访客档案已创建并选中')
    quickVisible.value = false
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    quickSaving.value = false
  }
}

// ---------------------------------------------------------------- 详情

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<VisitorAppointmentVO | null>(null)
const detailTab = ref('basic')

async function loadDetail(id: Id): Promise<void> {
  detailLoading.value = true
  try {
    detail.value = await getVisit(id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    detailLoading.value = false
  }
}

async function openDetail(row: VisitorAppointmentVO, tab = 'basic'): Promise<void> {
  if (!checkPermi([PERM.query])) {
    ElMessage.warning('当前用户没有来访管理详情查看权限')
    return
  }
  detailVisible.value = true
  detailTab.value = tab
  detail.value = null
  await loadDetail(row.id)
}

// ---------------------------------------------------------------- 审核 / 入访 / 离访 / 取消 动作

const decisionVisible = ref(false)
const decisionTarget = ref<VisitorAppointmentVO | null>(null)
const decisionForm = reactive({
  decision: 'APPROVED' as VisitorConfirmResult,
  comment: ''
})

function openDecision(row: VisitorAppointmentVO): void {
  if (!checkPermi([PERM.confirm])) {
    ElMessage.warning('当前用户没有来访单审核权限')
    return
  }
  decisionTarget.value = row
  decisionForm.decision = 'APPROVED'
  decisionForm.comment = ''
  decisionVisible.value = true
}

async function submitDecision(): Promise<void> {
  if (!checkPermi([PERM.confirm])) {
    ElMessage.warning('当前用户没有来访单审核权限')
    return
  }
  const target = decisionTarget.value
  if (!target) return
  if (decisionForm.decision !== 'APPROVED' && decisionForm.comment.trim() === '') {
    ElMessage.warning('驳回或退回必须填写意见')
    return
  }
  await runAction(
    () =>
      confirmVisit(target.id, {
        version: versionOf(target),
        decision: decisionForm.decision,
        comment: decisionForm.comment.trim() || undefined
      }),
    '审核已处理',
    () => {
      decisionVisible.value = false
    }
  )
}

const checkinVisible = ref(false)
const checkinTarget = ref<VisitorAppointmentVO | null>(null)
const checkinForm = reactive({
  checkinMethod: 'MANUAL' as VisitorCheckinMethod,
  identityVerified: false,
  visitReason: '',
  receptionistId: '',
  actualGuestCount: 1,
  remark: ''
})

function openCheckin(row: VisitorAppointmentVO): void {
  if (!checkPermi([PERM.checkin])) {
    ElMessage.warning('当前用户没有入访登记权限')
    return
  }
  checkinTarget.value = row
  checkinForm.checkinMethod = 'MANUAL'
  checkinForm.identityVerified = false
  checkinForm.visitReason = row.visitReason ?? ''
  checkinForm.receptionistId = row.receptionistId ?? ''
  checkinForm.actualGuestCount =
    row.guests && row.guests.length > 0
      ? row.guests.length
      : typeof row.visitorCount === 'number' && row.visitorCount > 0
        ? row.visitorCount
        : 1
  checkinForm.remark = ''
  checkinVisible.value = true
}

async function submitCheckin(): Promise<void> {
  if (!checkPermi([PERM.checkin])) {
    ElMessage.warning('当前用户没有入访登记权限')
    return
  }
  const target = checkinTarget.value
  if (!target) return
  if (
    typeof checkinForm.actualGuestCount !== 'number' ||
    checkinForm.actualGuestCount <= 0
  ) {
    ElMessage.warning('实际到访人数必须大于 0')
    return
  }
  await runAction(
    () =>
      checkinVisit(target.id, {
        version: versionOf(target),
        checkinMethod: checkinForm.checkinMethod,
        identityVerified: checkinForm.identityVerified,
        visitReason: checkinForm.visitReason.trim() || undefined,
        receptionistId: checkinForm.receptionistId || undefined,
        actualGuestCount: checkinForm.actualGuestCount,
        remark: checkinForm.remark.trim() || undefined
      }),
    '入访登记成功',
    () => {
      checkinVisible.value = false
    }
  )
}

type ReasonMode = 'reject' | 'abnormal' | 'passRevoke' | 'passLost'

const reasonDialog = reactive<{
  visible: boolean
  mode: ReasonMode
  target: VisitorAppointmentVO | null
  reason: string
}>({
  visible: false,
  mode: 'reject',
  target: null,
  reason: ''
})

const reasonTitle = computed<string>(() => {
  if (reasonDialog.mode === 'reject') return '拒绝入厂'
  if (reasonDialog.mode === 'abnormal') return '来访异常登记'
  if (reasonDialog.mode === 'passRevoke') return '通行证撤销'
  return '通行证挂失'
})

function openReason(mode: ReasonMode, target: VisitorAppointmentVO): void {
  if (mode === 'reject' || mode === 'abnormal') {
    if (!checkPermi([PERM.checkin])) {
      ElMessage.warning('当前用户没有入访登记权限')
      return
    }
  } else if (!checkPermi([PERM.pass])) {
    ElMessage.warning('当前用户没有通行证管理权限')
    return
  }
  reasonDialog.mode = mode
  reasonDialog.target = target
  reasonDialog.reason = ''
  reasonDialog.visible = true
}

async function submitReason(): Promise<void> {
  if (reasonDialog.mode === 'reject' || reasonDialog.mode === 'abnormal') {
    if (!checkPermi([PERM.checkin])) {
      ElMessage.warning('当前用户没有入访登记权限')
      return
    }
  } else if (!checkPermi([PERM.pass])) {
    ElMessage.warning('当前用户没有通行证管理权限')
    return
  }
  const target = reasonDialog.target
  if (!target) return
  const reason = reasonDialog.reason.trim()
  if (reason === '') {
    ElMessage.warning('请填写原因')
    return
  }
  const mode = reasonDialog.mode
  const payload = { version: versionOf(target), reason }
  let action: () => Promise<void>
  let successMsg = ''
  if (mode === 'reject') {
    action = () => rejectVisit(target.id, payload)
    successMsg = '已拒绝入厂'
  } else if (mode === 'abnormal') {
    action = () => abnormalVisit(target.id, payload)
    successMsg = '已登记异常'
  } else if (mode === 'passRevoke') {
    action = () => revokeVisitPass(target.id, payload)
    successMsg = '通行证已撤销'
  } else {
    action = () => loseVisitPass(target.id, payload)
    successMsg = '通行证已挂失'
  }
  await runAction(action, successMsg, () => {
    reasonDialog.visible = false
  })
}

const checkoutVisible = ref(false)
const checkoutTarget = ref<VisitorAppointmentVO | null>(null)
const checkoutForm = reactive({
  checkoutGateLocationId: '',
  checkoutMethod: 'MANUAL' as VisitorCheckoutMethod,
  passReturned: false,
  belongingsChecked: false,
  vehicleChecked: false,
  hostConfirmed: false,
  checkoutResult: 'NORMAL' as VisitorCheckoutResult,
  exceptionNote: ''
})

function openCheckout(row: VisitorAppointmentVO): void {
  if (!checkPermi([PERM.checkout])) {
    ElMessage.warning('当前用户没有离访登记权限')
    return
  }
  checkoutTarget.value = row
  checkoutForm.checkoutGateLocationId = row.checkoutGateLocationId ?? row.entryGateLocationId ?? ''
  checkoutForm.checkoutMethod = 'MANUAL'
  checkoutForm.passReturned = row.passReturned === true
  checkoutForm.belongingsChecked = row.belongingsChecked === true
  checkoutForm.vehicleChecked = row.vehicleChecked === true
  checkoutForm.hostConfirmed = row.hostConfirmed === true
  checkoutForm.checkoutResult = 'NORMAL'
  checkoutForm.exceptionNote = ''
  checkoutVisible.value = true
}

async function submitCheckout(): Promise<void> {
  if (!checkPermi([PERM.checkout])) {
    ElMessage.warning('当前用户没有离访登记权限')
    return
  }
  const target = checkoutTarget.value
  if (!target) return
  if (
    checkoutForm.checkoutResult !== 'NORMAL' &&
    checkoutForm.exceptionNote.trim() === ''
  ) {
    ElMessage.warning('异常离访必须填写异常说明')
    return
  }
  await runAction(
    () =>
      checkoutVisit(target.id, {
        version: versionOf(target),
        checkoutGateLocationId: checkoutForm.checkoutGateLocationId || undefined,
        checkoutMethod: checkoutForm.checkoutMethod,
        passReturned: checkoutForm.passReturned,
        belongingsChecked: checkoutForm.belongingsChecked,
        vehicleChecked: checkoutForm.vehicleChecked,
        hostConfirmed: checkoutForm.hostConfirmed,
        checkoutResult: checkoutForm.checkoutResult,
        exceptionNote: checkoutForm.exceptionNote.trim() || undefined
      }),
    '离访登记成功',
    () => {
      checkoutVisible.value = false
    }
  )
}

async function handleSubmitVisit(row: VisitorAppointmentVO): Promise<void> {
  if (!checkPermi([PERM.submit])) {
    ElMessage.warning('当前用户没有来访单提交权限')
    return
  }
  await runConfirmed(
    `确认提交来访单 ${row.appointmentNo}？`,
    () => submitVisit(row.id, { version: versionOf(row) }),
    '已提交'
  )
}

async function handleEnter(row: VisitorAppointmentVO): Promise<void> {
  if (!checkPermi([PERM.checkin])) {
    ElMessage.warning('当前用户没有入访登记权限')
    return
  }
  await runConfirmed(
    `确认访客已进入厂区（单号 ${row.appointmentNo}）？`,
    () => enterVisit(row.id, { version: versionOf(row) }),
    '已进入在厂状态'
  )
}

async function handleCancel(row: VisitorAppointmentVO): Promise<void> {
  if (!checkPermi([PERM.cancel])) {
    ElMessage.warning('当前用户没有来访单取消权限')
    return
  }
  if (busy.value) return
  let reason = ''
  try {
    const result = await ElMessageBox.prompt('请输入取消原因', `取消来访单 ${row.appointmentNo}`, {
      inputPlaceholder: '取消原因（必填）',
      inputValidator: (value: string) => (value && value.trim() !== '' ? true : '请输入取消原因')
    })
    reason = String(result.value ?? '').trim()
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  if (reason === '') return
  await runAction(
    () => cancelVisit(row.id, { version: versionOf(row), reason }),
    '已取消'
  )
}

async function handleReturnPass(row: VisitorAppointmentVO): Promise<void> {
  if (!checkPermi([PERM.pass])) {
    ElMessage.warning('当前用户没有通行证管理权限')
    return
  }
  await runConfirmed(
    `确认归还来访单 ${row.appointmentNo} 的通行证？`,
    () => returnVisitPass(row.id, { version: versionOf(row) }),
    '通行证已归还'
  )
}

// ---------------------------------------------------------------- 通行证

const passIssueVisible = ref(false)
const passIssueTarget = ref<VisitorAppointmentVO | null>(null)
const passIssueForm = reactive({
  passType: 'TEMPORARY' as VisitorPassType,
  passCardNo: '',
  validFrom: '',
  validTo: ''
})

function openPassIssue(row: VisitorAppointmentVO): void {
  if (!checkPermi([PERM.pass])) {
    ElMessage.warning('当前用户没有通行证管理权限')
    return
  }
  passIssueTarget.value = row
  passIssueForm.passType = 'TEMPORARY'
  passIssueForm.passCardNo = ''
  passIssueForm.validFrom = ''
  passIssueForm.validTo = ''
  passIssueVisible.value = true
}

async function submitPassIssue(): Promise<void> {
  if (!checkPermi([PERM.pass])) {
    ElMessage.warning('当前用户没有通行证管理权限')
    return
  }
  const target = passIssueTarget.value
  if (!target) return
  if (
    passIssueForm.validFrom !== '' &&
    passIssueForm.validTo !== '' &&
    passIssueForm.validTo <= passIssueForm.validFrom
  ) {
    ElMessage.warning('失效时间必须晚于生效时间')
    return
  }
  await runAction(
    () =>
      issueVisitPass(target.id, {
        version: versionOf(target),
        passType: passIssueForm.passType,
        passCardNo: passIssueForm.passCardNo.trim() || undefined,
        validFrom: passIssueForm.validFrom || undefined,
        validTo: passIssueForm.validTo || undefined
      }),
    '通行证已发放',
    () => {
      passIssueVisible.value = false
      detailTab.value = 'pass'
    }
  )
}

const passExtendVisible = ref(false)
const passExtendTarget = ref<VisitorAppointmentVO | null>(null)
const passExtendForm = reactive({
  validTo: ''
})

function openPassExtend(row: VisitorAppointmentVO): void {
  if (!checkPermi([PERM.pass])) {
    ElMessage.warning('当前用户没有通行证管理权限')
    return
  }
  passExtendTarget.value = row
  passExtendForm.validTo = ''
  passExtendVisible.value = true
}

async function submitPassExtend(): Promise<void> {
  if (!checkPermi([PERM.pass])) {
    ElMessage.warning('当前用户没有通行证管理权限')
    return
  }
  const target = passExtendTarget.value
  if (!target) return
  if (passExtendForm.validTo === '') {
    ElMessage.warning('请选择延期后的失效时间')
    return
  }
  if (target.passValidTo && passExtendForm.validTo <= target.passValidTo) {
    ElMessage.warning('延期后的失效时间必须晚于当前失效时间')
    return
  }
  await runAction(
    () =>
      extendVisitPass(target.id, {
        version: versionOf(target),
        validTo: passExtendForm.validTo
      }),
    '通行证已延期',
    () => {
      passExtendVisible.value = false
    }
  )
}

// ---------------------------------------------------------------- 物品子表

const belongingVisible = ref(false)
const belongingForm = reactive({
  belongingType: 'EQUIPMENT' as BelongingType,
  belongingName: '',
  specification: '',
  serialNo: '',
  quantity: '1',
  unitCode: '',
  remark: ''
})

function openBelongingDialog(): void {
  if (!checkPermi([PERM.belonging])) {
    ElMessage.warning('当前用户没有物品登记/核对权限')
    return
  }
  if (!detail.value) return
  Object.assign(belongingForm, {
    belongingType: 'EQUIPMENT',
    belongingName: '',
    specification: '',
    serialNo: '',
    quantity: '1',
    unitCode: '',
    remark: ''
  })
  belongingVisible.value = true
}

function isValidDecimal(value: string): boolean {
  return /^\d+(\.\d+)?$/.test(value) && Number(value) > 0
}

async function submitBelonging(): Promise<void> {
  if (!checkPermi([PERM.belonging])) {
    ElMessage.warning('当前用户没有物品登记/核对权限')
    return
  }
  const target = detail.value
  if (!target) return
  if (belongingForm.belongingName.trim() === '') {
    ElMessage.warning('请输入物品名称')
    return
  }
  if (!isValidDecimal(belongingForm.quantity.trim())) {
    ElMessage.warning('数量必须为大于 0 的数字')
    return
  }
  await runAction(
    () =>
      createVisitBelonging(target.id, {
        appointmentId: target.id,
        belongingType: belongingForm.belongingType,
        belongingName: belongingForm.belongingName.trim(),
        specification: belongingForm.specification.trim() || undefined,
        serialNo: belongingForm.serialNo.trim() || undefined,
        quantity: belongingForm.quantity.trim(),
        unitCode: belongingForm.unitCode.trim() || undefined,
        remark: belongingForm.remark.trim() || undefined
      }),
    '物品已登记',
    () => {
      belongingVisible.value = false
    }
  )
}

function handleApproveBelonging(row: BelongingVO, result: 'APPROVED' | 'REJECTED'): void {
  if (!checkPermi([PERM.belonging])) {
    ElMessage.warning('当前用户没有物品登记/核对权限')
    return
  }
  const target = detail.value
  if (!target) return
  const label = result === 'APPROVED' ? '批准' : '驳回'
  void runConfirmed(
    `确认${label}物品「${row.belongingName}」？`,
    () =>
      approveVisitBelonging(target.id, row.id, {
        version: typeof row.version === 'number' ? row.version : 1,
        result
      }),
    `已${label}`
  )
}

const belongingCheckVisible = ref(false)
const belongingCheckTarget = ref<BelongingVO | null>(null)
const belongingCheckForm = reactive({
  eventType: 'ENTRY' as BelongingEventType,
  quantity: '1',
  checkResult: 'MATCHED' as BelongingCheckResult,
  differenceNote: ''
})

function openBelongingCheck(row: BelongingVO): void {
  if (!checkPermi([PERM.belonging])) {
    ElMessage.warning('当前用户没有物品登记/核对权限')
    return
  }
  belongingCheckTarget.value = row
  belongingCheckForm.eventType = 'ENTRY'
  belongingCheckForm.quantity = row.quantity ?? '1'
  belongingCheckForm.checkResult = 'MATCHED'
  belongingCheckForm.differenceNote = ''
  belongingCheckVisible.value = true
}

async function submitBelongingCheck(): Promise<void> {
  if (!checkPermi([PERM.belonging])) {
    ElMessage.warning('当前用户没有物品登记/核对权限')
    return
  }
  const target = detail.value
  const belonging = belongingCheckTarget.value
  if (!target || !belonging) return
  if (!isValidDecimal(belongingCheckForm.quantity.trim())) {
    ElMessage.warning('核对数量必须为大于 0 的数字')
    return
  }
  if (
    belongingCheckForm.checkResult !== 'MATCHED' &&
    belongingCheckForm.differenceNote.trim() === ''
  ) {
    ElMessage.warning('核对结果不一致或异常时必须填写说明')
    return
  }
  await runAction(
    () =>
      checkVisitBelonging(target.id, belonging.id, {
        version: typeof belonging.version === 'number' ? belonging.version : 1,
        eventType: belongingCheckForm.eventType,
        quantity: belongingCheckForm.quantity.trim(),
        checkResult: belongingCheckForm.checkResult,
        differenceNote: belongingCheckForm.differenceNote.trim() || undefined
      }),
    '物品核对已记录',
    () => {
      belongingCheckVisible.value = false
    }
  )
}

// ---------------------------------------------------------------- 车辆子表

const vehicleVisible = ref(false)
const vehicleForm = reactive({
  vehiclePlate: '',
  vehicleType: '',
  vehicleBrand: '',
  vehicleColor: '',
  driverName: '',
  driverMobile: '',
  parkingRequired: false,
  parkingLocationId: '',
  parkingSpace: '',
  recordSource: 'MANUAL' as VehicleRecordSource,
  remark: ''
})

function openVehicleDialog(): void {
  if (!checkPermi([PERM.vehicle])) {
    ElMessage.warning('当前用户没有车辆登记/核对权限')
    return
  }
  if (!detail.value) return
  Object.assign(vehicleForm, {
    vehiclePlate: '',
    vehicleType: '',
    vehicleBrand: '',
    vehicleColor: '',
    driverName: '',
    driverMobile: '',
    parkingRequired: false,
    parkingLocationId: '',
    parkingSpace: '',
    recordSource: 'MANUAL',
    remark: ''
  })
  vehicleVisible.value = true
}

async function submitVehicle(): Promise<void> {
  if (!checkPermi([PERM.vehicle])) {
    ElMessage.warning('当前用户没有车辆登记/核对权限')
    return
  }
  const target = detail.value
  if (!target) return
  if (vehicleForm.vehiclePlate.trim() === '') {
    ElMessage.warning('请输入车牌号')
    return
  }
  await runAction(
    () =>
      createVisitVehicle(target.id, {
        appointmentId: target.id,
        vehiclePlate: vehicleForm.vehiclePlate.trim(),
        vehicleType: vehicleForm.vehicleType.trim() || undefined,
        vehicleBrand: vehicleForm.vehicleBrand.trim() || undefined,
        vehicleColor: vehicleForm.vehicleColor.trim() || undefined,
        driverName: vehicleForm.driverName.trim() || undefined,
        driverMobile: vehicleForm.driverMobile.trim() || undefined,
        parkingRequired: vehicleForm.parkingRequired,
        parkingLocationId: vehicleForm.parkingLocationId || undefined,
        parkingSpace: vehicleForm.parkingSpace.trim() || undefined,
        recordSource: vehicleForm.recordSource,
        remark: vehicleForm.remark.trim() || undefined
      }),
    '车辆已登记',
    () => {
      vehicleVisible.value = false
    }
  )
}

function handleVehicleEntry(row: VehicleVO): void {
  if (!checkPermi([PERM.vehicle])) {
    ElMessage.warning('当前用户没有车辆登记/核对权限')
    return
  }
  const target = detail.value
  if (!target) return
  void runConfirmed(
    `确认车辆 ${row.vehiclePlate} 入场？`,
    () =>
      entryVisitVehicle(target.id, row.id, {
        version: typeof row.version === 'number' ? row.version : 1
      }),
    '车辆已入场'
  )
}

function handleVehicleExit(row: VehicleVO): void {
  if (!checkPermi([PERM.vehicle])) {
    ElMessage.warning('当前用户没有车辆登记/核对权限')
    return
  }
  const target = detail.value
  if (!target) return
  void runConfirmed(
    `确认车辆 ${row.vehiclePlate} 离场？`,
    () =>
      exitVisitVehicle(target.id, row.id, {
        version: typeof row.version === 'number' ? row.version : 1
      }),
    '车辆已离场'
  )
}

const vehicleParkingVisible = ref(false)
const vehicleParkingTarget = ref<VehicleVO | null>(null)
const vehicleParkingForm = reactive({
  parkingLocationId: '',
  parkingSpace: ''
})

function openVehicleParking(row: VehicleVO): void {
  if (!checkPermi([PERM.vehicle])) {
    ElMessage.warning('当前用户没有车辆登记/核对权限')
    return
  }
  vehicleParkingTarget.value = row
  vehicleParkingForm.parkingLocationId = row.parkingLocationId ?? ''
  vehicleParkingForm.parkingSpace = row.parkingSpace ?? ''
  vehicleParkingVisible.value = true
}

async function submitVehicleParking(): Promise<void> {
  if (!checkPermi([PERM.vehicle])) {
    ElMessage.warning('当前用户没有车辆登记/核对权限')
    return
  }
  const target = detail.value
  const vehicle = vehicleParkingTarget.value
  if (!target || !vehicle) return
  if (vehicleParkingForm.parkingLocationId === '') {
    ElMessage.warning('请选择停车地点')
    return
  }
  await runAction(
    () =>
      parkingVisitVehicle(target.id, vehicle.id, {
        version: typeof vehicle.version === 'number' ? vehicle.version : 1,
        parkingLocationId: vehicleParkingForm.parkingLocationId,
        parkingSpace: vehicleParkingForm.parkingSpace.trim() || undefined
      }),
    '停车已登记',
    () => {
      vehicleParkingVisible.value = false
    }
  )
}

onMounted(() => {
  void getList()
})
</script>

<template>
  <div class="vv">
    <!-- 筛选区 -->
    <el-card shadow="never" class="vv__card">
      <el-form :inline="true" :model="query" class="vv__filter">
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            placeholder="单号 / 主题 / 访客"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部状态" style="width: 150px">
            <el-option
              v-for="item in VISIT_STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="query.sourceType" clearable placeholder="全部来源" style="width: 130px">
            <el-option
              v-for="item in VISIT_SOURCE_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="来访类型">
          <el-select v-model="query.appointmentType" clearable placeholder="全部类型" style="width: 130px">
            <el-option
              v-for="item in VISIT_APPOINTMENT_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="被访部门">
          <GadRefInput
            :model-value="query.hostDeptId"
            kind="department"
            clearable
            placeholder="搜索并选择部门"
            style="width: 220px"
            @update:model-value="handleQueryDeptChange"
          />
        </el-form-item>
        <el-form-item label="被访人">
          <GadRefInput
            :model-value="query.hostEmployeeId"
            kind="employee"
            :org-id="query.hostDeptId || null"
            clearable
            placeholder="搜索并选择员工"
            style="width: 220px"
            @update:model-value="query.hostEmployeeId = $event"
          />
        </el-form-item>
        <el-form-item label="预计到访">
          <el-date-picker
            v-model="query.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 250px"
          />
        </el-form-item>
        <el-form-item>
          <el-button v-if="checkPermi([PERM.list])" type="primary" icon="Search" @click="handleQuery">
            查询
          </el-button>
          <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 列表 -->
    <el-card shadow="never" class="vv__card">
      <div class="vv__toolbar">
        <el-button
          v-if="checkPermi([PERM.add])"
          type="primary"
          icon="Plus"
          @click="openCreate"
        >
          新建来访
        </el-button>
      </div>
      <el-table v-loading="loading" :data="rows" row-key="id" border>
        <el-table-column prop="appointmentNo" label="单号" width="150" show-overflow-tooltip />
        <el-table-column prop="visitSubject" label="来访主题" min-width="170" show-overflow-tooltip />
        <el-table-column label="来源" width="90" align="center">
          <template #default="scope">{{ sourceTypeLabel(scope.row.sourceType) }}</template>
        </el-table-column>
        <el-table-column label="类型" width="90" align="center">
          <template #default="scope">{{ typeLabel(scope.row.appointmentType) }}</template>
        </el-table-column>
        <el-table-column label="主要联系人" min-width="190" show-overflow-tooltip>
          <template #default="scope">
            <template v-if="primaryGuest(scope.row)">
              <div>{{ primaryGuest(scope.row)?.guestName || '—' }}</div>
              <div class="vv__sub">
                {{ primaryGuest(scope.row)?.visitorCode || '—' }} · {{ primaryGuest(scope.row)?.mobileMasked || '—' }}
              </div>
            </template>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="人数" width="70" align="center">
          <template #default="scope">{{ guestCount(scope.row) }}</template>
        </el-table-column>
        <el-table-column label="被访部门" width="150" show-overflow-tooltip>
          <template #default="scope">
            <GadRefLabel kind="department" :value="scope.row.hostDeptId" />
          </template>
        </el-table-column>
        <el-table-column label="被访人" width="130" show-overflow-tooltip>
          <template #default="scope">
            <GadRefLabel kind="employee" :value="scope.row.hostEmployeeId" />
          </template>
        </el-table-column>
        <el-table-column label="预计到访" width="155">
          <template #default="scope">{{ formatDateTime(scope.row.expectedArrivalAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="115" align="center">
          <template #default="scope">
            <el-tag :type="visitorAppointmentStatusTagType(scope.row.status)" size="small">
              {{ statusLabel(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="360" fixed="right">
          <template #default="scope">
            <el-button
              v-if="checkPermi([PERM.query])"
              link
              type="primary"
              size="small"
              @click="openDetail(scope.row)"
            >
              详情
            </el-button>
            <el-button
              v-if="checkPermi([PERM.edit]) && scope.row.status === 'DRAFT'"
              link
              type="primary"
              size="small"
              @click="openWithDetail('edit', scope.row)"
            >
              编辑
            </el-button>
            <el-button
              v-if="checkPermi([PERM.submit]) && scope.row.status === 'DRAFT'"
              link
              type="primary"
              size="small"
              @click="handleSubmitVisit(scope.row)"
            >
              提交
            </el-button>
            <el-button
              v-if="checkPermi([PERM.confirm]) && scope.row.status === 'SUBMITTED'"
              link
              type="primary"
              size="small"
              @click="openDecision(scope.row)"
            >
              确认
            </el-button>
            <el-button
              v-if="checkPermi([PERM.checkin]) && scope.row.status === 'CONFIRMED'"
              link
              type="primary"
              size="small"
              @click="openCheckin(scope.row)"
            >
              入访
            </el-button>
            <el-button
              v-if="
                checkPermi([PERM.checkout]) &&
                (scope.row.status === 'CHECKED_IN' ||
                  scope.row.status === 'IN_SITE' ||
                  scope.row.status === 'ABNORMAL')
              "
              link
              type="primary"
              size="small"
              @click="openCheckout(scope.row)"
            >
              离访
            </el-button>
            <el-button
              v-if="
                checkPermi([PERM.change]) &&
                (scope.row.status === 'SUBMITTED' || scope.row.status === 'CONFIRMED')
              "
              link
              type="primary"
              size="small"
              @click="openWithDetail('change', scope.row)"
            >
              变更
            </el-button>
            <el-button
              v-if="
                checkPermi([PERM.cancel]) &&
                (scope.row.status === 'DRAFT' ||
                  scope.row.status === 'SUBMITTED' ||
                  scope.row.status === 'CONFIRMED')
              "
              link
              type="danger"
              size="small"
              @click="handleCancel(scope.row)"
            >
              取消
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="vv__pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="() => getList()"
          @size-change="handleQuery"
        />
      </div>
    </el-card>

    <!-- 新建 / 编辑 / 变更表单 -->
    <el-dialog
      v-model="formVisible"
      :title="formTitle"
      width="980px"
      :close-on-click-modal="false"
      top="5vh"
    >
      <el-alert
        v-if="formMode === 'change'"
        type="warning"
        :closable="false"
        show-icon
        class="vv__alert"
        title="变更提交后单据将退回待审核，需重新审核确认。"
      />
      <el-form ref="formFormRef" :model="form" :rules="formRules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="来源类型" prop="sourceType">
              <el-select v-model="form.sourceType" :disabled="formMode !== 'create'" style="width: 100%">
                <el-option
                  v-for="item in VISIT_SOURCE_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来访类型" prop="appointmentType">
              <el-select v-model="form.appointmentType" style="width: 100%">
                <el-option
                  v-for="item in VISIT_APPOINTMENT_TYPE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来访主题" prop="visitSubject">
              <el-input v-model="form.visitSubject" maxlength="255" placeholder="必填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来访事由">
              <el-input v-model="form.visitReason" maxlength="500" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="来访目的">
              <el-input v-model="form.visitPurpose" maxlength="1000" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="被访部门" prop="hostDeptId">
              <GadRefInput
                :model-value="form.hostDeptId"
                kind="department"
                clearable
                placeholder="请选择被访部门"
                @update:model-value="handleFormDeptChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="被访人" prop="hostEmployeeId">
              <GadRefInput
                :model-value="form.hostEmployeeId"
                kind="employee"
                :org-id="form.hostDeptId || null"
                clearable
                placeholder="请选择被访人"
                @update:model-value="form.hostEmployeeId = $event"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="接待人">
              <GadRefInput
                v-model="form.receptionistId"
                kind="employee"
                clearable
                placeholder="选填"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预计到访" prop="expectedArrivalAt">
              <el-date-picker
                v-model="form.expectedArrivalAt"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="必填"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预计离开">
              <el-date-picker
                v-model="form.expectedLeaveAt"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="选填，需晚于预计到访"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来访地点">
              <GadRefInput
                v-model="form.visitLocationId"
                kind="location"
                clearable
                placeholder="请选择来访地点"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="入厂门岗">
              <GadRefInput
                v-model="form.entryGateLocationId"
                kind="location"
                clearable
                placeholder="请选择入厂门岗"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="vv__section-title">
        <span>来访人员（选择访客档案）</span>
        <el-button link type="primary" icon="Plus" @click="addGuestRow">添加来访人员</el-button>
      </div>
      <el-table :data="form.guests" border size="small">
        <el-table-column label="序号" width="60" align="center">
          <template #default="scope">{{ scope.$index + 1 }}</template>
        </el-table-column>
        <el-table-column label="访客档案" min-width="320">
          <template #default="scope">
            <GadRefInput
              v-model="scope.row.visitorId"
              kind="visitor"
              clearable
              placeholder="选择历史访客档案"
            />
          </template>
        </el-table-column>
        <el-table-column label="主要联系人" width="110" align="center">
          <template #default="scope">
            <el-radio
              :model-value="primaryGuestIndex"
              :value="scope.$index"
              @change="setPrimaryGuest(scope.$index)"
            >
              主
            </el-radio>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="160">
          <template #default="scope">
            <el-input v-model="scope.row.remark" maxlength="500" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" align="center">
          <template #default="scope">
            <el-button
              v-if="checkPermi([PERM.visitorAdd])"
              link
              type="primary"
              @click="openQuickCreate(scope.$index)"
            >
              新增访客
            </el-button>
            <el-button
              link
              type="danger"
              :disabled="form.guests.length <= 1"
              @click="removeGuestRow(scope.$index)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="vv__tip">
        来访人员仅关联访客档案（手机号等敏感信息以掩码展示）；历史档案中没有的访客可点击“新增访客”快速建档并自动选中。被访人下拉按所选被访部门过滤。
      </div>
      <template #footer>
        <BzButton @click="formVisible = false">取消</BzButton>
        <BzButton
          v-if="formMode === 'create'"
          variant="primary"
          :loading="formSaving"
          @click="handleFormSubmit"
        >
          保存草稿
        </BzButton>
        <BzButton v-else variant="primary" :loading="formSaving" @click="handleFormSubmit">
          {{ formMode === 'change' ? '提交变更' : '保存修改' }}
        </BzButton>
      </template>
    </el-dialog>

    <!-- 快速新增访客档案 -->
    <el-dialog
      v-model="quickVisible"
      title="快速新增访客档案"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form label-width="90px">
        <el-form-item label="访客姓名" required>
          <el-input v-model="quickForm.visitorName" maxlength="128" placeholder="必填" />
        </el-form-item>
        <el-form-item label="所属单位">
          <el-input v-model="quickForm.unitName" maxlength="255" placeholder="选填" />
        </el-form-item>
        <el-form-item label="访客分类">
          <el-select v-model="quickForm.visitorCategory" style="width: 100%">
            <el-option
              v-for="item in VISITOR_CATEGORY_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="quickForm.mobile" maxlength="32" placeholder="选填" />
        </el-form-item>
        <el-form-item label="证件类型">
          <el-select v-model="quickForm.docType" clearable placeholder="选填（与证件号成对填写）" style="width: 100%">
            <el-option
              v-for="item in VISITOR_DOC_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="证件号">
          <el-input v-model="quickForm.docNo" maxlength="64" placeholder="选填（与证件类型成对填写）" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="quickForm.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="quickVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="quickSaving" @click="submitQuickCreate">
          保存并选中
        </BzButton>
      </template>
    </el-dialog>

    <!-- 审核确认 -->
    <el-dialog v-model="decisionVisible" title="来访确认" width="520px" :close-on-click-modal="false">
      <el-form label-width="90px">
        <el-form-item label="来访单号">
          <span>{{ decisionTarget?.appointmentNo || '—' }}</span>
        </el-form-item>
        <el-form-item label="确认结果" required>
          <el-radio-group v-model="decisionForm.decision">
            <el-radio value="APPROVED">通过</el-radio>
            <el-radio value="REJECTED">驳回</el-radio>
            <el-radio value="RETURNED">退回修改</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="确认意见" :required="decisionForm.decision !== 'APPROVED'">
          <el-input
            v-model="decisionForm.comment"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="驳回或退回时必填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="decisionVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitDecision">确定</BzButton>
      </template>
    </el-dialog>

    <!-- 入访登记 -->
    <el-dialog v-model="checkinVisible" title="入访登记" width="600px" :close-on-click-modal="false">
      <el-form label-width="100px">
        <el-form-item label="来访单号">
          <span>{{ checkinTarget?.appointmentNo || '—' }}</span>
        </el-form-item>
        <el-form-item label="入访方式">
          <el-select v-model="checkinForm.checkinMethod" style="width: 100%">
            <el-option
              v-for="item in VISIT_CHECKIN_METHOD_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="身份核验">
          <el-checkbox v-model="checkinForm.identityVerified">已完成身份核验</el-checkbox>
        </el-form-item>
        <el-form-item label="实际到访人数">
          <el-input-number v-model="checkinForm.actualGuestCount" :min="1" :max="9999" controls-position="right" />
        </el-form-item>
        <el-form-item label="接待人">
          <GadRefInput
            v-model="checkinForm.receptionistId"
            kind="employee"
            clearable
            placeholder="选填"
          />
        </el-form-item>
        <el-form-item label="来访事由">
          <el-input v-model="checkinForm.visitReason" maxlength="500" placeholder="选填" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="checkinForm.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="checkinVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitCheckin">确认入访</BzButton>
      </template>
    </el-dialog>

    <!-- 拒绝 / 异常 / 通行证撤销 / 挂失 原因 -->
    <el-dialog v-model="reasonDialog.visible" :title="reasonTitle" width="500px" :close-on-click-modal="false">
      <el-form label-width="90px">
        <el-form-item label="来访单号">
          <span>{{ reasonDialog.target?.appointmentNo || '—' }}</span>
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input
            v-model="reasonDialog.reason"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="必填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="reasonDialog.visible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitReason">确定</BzButton>
      </template>
    </el-dialog>

    <!-- 离访登记 -->
    <el-dialog v-model="checkoutVisible" title="离访登记" width="640px" :close-on-click-modal="false">
      <el-form label-width="110px">
        <el-form-item label="来访单号">
          <span>{{ checkoutTarget?.appointmentNo || '—' }}</span>
        </el-form-item>
        <el-form-item label="离访门岗">
          <GadRefInput
            v-model="checkoutForm.checkoutGateLocationId"
            kind="location"
            clearable
            placeholder="选填"
          />
        </el-form-item>
        <el-form-item label="离访方式">
          <el-select v-model="checkoutForm.checkoutMethod" style="width: 100%">
            <el-option
              v-for="item in VISIT_CHECKOUT_METHOD_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="离访核对">
          <el-checkbox v-model="checkoutForm.passReturned">通行证已归还</el-checkbox>
          <el-checkbox v-model="checkoutForm.belongingsChecked">物品已核对</el-checkbox>
          <el-checkbox v-model="checkoutForm.vehicleChecked">车辆已核对</el-checkbox>
          <el-checkbox v-model="checkoutForm.hostConfirmed">被访人已确认</el-checkbox>
        </el-form-item>
        <el-form-item label="离访结果">
          <el-select v-model="checkoutForm.checkoutResult" style="width: 100%">
            <el-option
              v-for="item in VISIT_CHECKOUT_RESULT_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="异常说明" :required="checkoutForm.checkoutResult !== 'NORMAL'">
          <el-input
            v-model="checkoutForm.exceptionNote"
            type="textarea"
            :rows="2"
            maxlength="1000"
            show-word-limit
            placeholder="异常或待复核时必填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="checkoutVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitCheckout">确认离访</BzButton>
      </template>
    </el-dialog>

    <!-- 通行证发放 -->
    <el-dialog v-model="passIssueVisible" title="发放通行证" width="560px" :close-on-click-modal="false">
      <el-form label-width="100px">
        <el-form-item label="通行证类型">
          <el-select v-model="passIssueForm.passType" style="width: 100%">
            <el-option
              v-for="item in VISIT_PASS_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="证卡号">
          <el-input v-model="passIssueForm.passCardNo" maxlength="64" placeholder="选填" />
        </el-form-item>
        <el-form-item label="生效时间">
          <el-date-picker
            v-model="passIssueForm.validFrom"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="缺省取当前时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="失效时间">
          <el-date-picker
            v-model="passIssueForm.validTo"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="缺省取预计离开时间或 8 小时后"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="passIssueVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitPassIssue">发放</BzButton>
      </template>
    </el-dialog>

    <!-- 通行证延期 -->
    <el-dialog v-model="passExtendVisible" title="通行证延期" width="480px" :close-on-click-modal="false">
      <el-form label-width="110px">
        <el-form-item label="当前失效时间">
          <span>{{ formatDateTime(passExtendTarget?.passValidTo) }}</span>
        </el-form-item>
        <el-form-item label="延期至" required>
          <el-date-picker
            v-model="passExtendForm.validTo"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="必须晚于当前失效时间"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="passExtendVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitPassExtend">确定延期</BzButton>
      </template>
    </el-dialog>

    <!-- 物品登记 -->
    <el-dialog v-model="belongingVisible" title="登记携带物品" width="620px" :close-on-click-modal="false">
      <el-form label-width="90px">
        <el-form-item label="物品类型" required>
          <el-select v-model="belongingForm.belongingType" style="width: 100%">
            <el-option
              v-for="item in VISITOR_BELONGING_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="物品名称" required>
          <el-input v-model="belongingForm.belongingName" maxlength="128" />
        </el-form-item>
        <el-form-item label="规格型号">
          <el-input v-model="belongingForm.specification" maxlength="128" />
        </el-form-item>
        <el-form-item label="序列号">
          <el-input v-model="belongingForm.serialNo" maxlength="128" />
        </el-form-item>
        <el-form-item label="数量" required>
          <el-input v-model="belongingForm.quantity" maxlength="20" placeholder="大于 0 的数字" />
        </el-form-item>
        <el-form-item label="单位">
          <el-input v-model="belongingForm.unitCode" maxlength="32" placeholder="如 台 / 件" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="belongingForm.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="belongingVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitBelonging">保存</BzButton>
      </template>
    </el-dialog>

    <!-- 物品出入核对 -->
    <el-dialog v-model="belongingCheckVisible" title="物品出入核对" width="560px" :close-on-click-modal="false">
      <el-form label-width="100px">
        <el-form-item label="物品名称">
          <span>{{ belongingCheckTarget?.belongingName || '—' }}</span>
        </el-form-item>
        <el-form-item label="核对方向" required>
          <el-radio-group v-model="belongingCheckForm.eventType">
            <el-radio
              v-for="item in BELONGING_EVENT_TYPE_OPTIONS"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="核对数量" required>
          <el-input v-model="belongingCheckForm.quantity" maxlength="20" />
        </el-form-item>
        <el-form-item label="核对结果" required>
          <el-select v-model="belongingCheckForm.checkResult" style="width: 100%">
            <el-option
              v-for="item in BELONGING_CHECK_RESULT_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item
          label="差异说明"
          :required="belongingCheckForm.checkResult !== 'MATCHED'"
        >
          <el-input
            v-model="belongingCheckForm.differenceNote"
            type="textarea"
            :rows="2"
            maxlength="1000"
            placeholder="不一致或异常时必填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="belongingCheckVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitBelongingCheck">记录核对</BzButton>
      </template>
    </el-dialog>

    <!-- 车辆登记 -->
    <el-dialog v-model="vehicleVisible" title="登记来访车辆" width="700px" :close-on-click-modal="false">
      <el-form label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="车牌号" required>
              <el-input v-model="vehicleForm.vehiclePlate" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="车辆类型">
              <el-input v-model="vehicleForm.vehicleType" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="品牌">
              <el-input v-model="vehicleForm.vehicleBrand" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="颜色">
              <el-input v-model="vehicleForm.vehicleColor" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="司机姓名">
              <el-input v-model="vehicleForm.driverName" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="司机手机">
              <el-input v-model="vehicleForm.driverMobile" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="登记来源">
              <el-select v-model="vehicleForm.recordSource" style="width: 100%">
                <el-option
                  v-for="item in VEHICLE_RECORD_SOURCE_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="需要停车">
              <el-checkbox v-model="vehicleForm.parkingRequired" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="停车地点">
              <GadRefInput
                v-model="vehicleForm.parkingLocationId"
                kind="location"
                clearable
                placeholder="选填"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="车位号">
              <el-input v-model="vehicleForm.parkingSpace" maxlength="64" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="vehicleForm.remark" type="textarea" :rows="2" maxlength="500" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="vehicleVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitVehicle">保存</BzButton>
      </template>
    </el-dialog>

    <!-- 车辆停车登记 -->
    <el-dialog v-model="vehicleParkingVisible" title="车辆停车登记" width="500px" :close-on-click-modal="false">
      <el-form label-width="90px">
        <el-form-item label="车牌号">
          <span>{{ vehicleParkingTarget?.vehiclePlate || '—' }}</span>
        </el-form-item>
        <el-form-item label="停车地点" required>
          <GadRefInput
            v-model="vehicleParkingForm.parkingLocationId"
            kind="location"
            clearable
            placeholder="请选择停车地点"
          />
        </el-form-item>
        <el-form-item label="车位号">
          <el-input v-model="vehicleParkingForm.parkingSpace" maxlength="64" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="vehicleParkingVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="busy" @click="submitVehicleParking">保存</BzButton>
      </template>
    </el-dialog>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" size="1020px" :title="`来访详情 ${detail?.appointmentNo ?? ''}`">
      <div v-loading="detailLoading" class="vv__detail">
        <template v-if="detail">
          <div class="vv__actions">
            <el-button
              v-if="checkPermi([PERM.edit]) && detail.status === 'DRAFT'"
              type="primary"
              size="small"
              @click="openWithDetail('edit', detail)"
            >
              编辑
            </el-button>
            <el-button
              v-if="checkPermi([PERM.submit]) && detail.status === 'DRAFT'"
              type="primary"
              size="small"
              @click="handleSubmitVisit(detail)"
            >
              提交
            </el-button>
            <el-button
              v-if="checkPermi([PERM.change]) && (detail.status === 'SUBMITTED' || detail.status === 'CONFIRMED')"
              size="small"
              @click="openWithDetail('change', detail)"
            >
              变更
            </el-button>
            <el-button
              v-if="checkPermi([PERM.confirm]) && detail.status === 'SUBMITTED'"
              type="primary"
              size="small"
              @click="openDecision(detail)"
            >
              确认
            </el-button>
            <el-button
              v-if="checkPermi([PERM.checkin]) && detail.status === 'CONFIRMED'"
              type="primary"
              size="small"
              @click="openCheckin(detail)"
            >
              入访登记
            </el-button>
            <el-button
              v-if="checkPermi([PERM.checkin]) && detail.status === 'CHECKED_IN'"
              type="primary"
              size="small"
              @click="handleEnter(detail)"
            >
              进入在厂
            </el-button>
            <el-button
              v-if="checkPermi([PERM.checkin]) && (detail.status === 'CONFIRMED' || detail.status === 'CHECKED_IN')"
              type="danger"
              size="small"
              plain
              @click="openReason('reject', detail)"
            >
              拒绝入厂
            </el-button>
            <el-button
              v-if="checkPermi([PERM.checkin]) && (detail.status === 'CHECKED_IN' || detail.status === 'IN_SITE')"
              type="danger"
              size="small"
              plain
              @click="openReason('abnormal', detail)"
            >
              异常登记
            </el-button>
            <el-button
              v-if="
                checkPermi([PERM.checkout]) &&
                (detail.status === 'CHECKED_IN' ||
                  detail.status === 'IN_SITE' ||
                  detail.status === 'ABNORMAL')
              "
              type="primary"
              size="small"
              @click="openCheckout(detail)"
            >
              离访登记
            </el-button>
            <el-button
              v-if="
                checkPermi([PERM.cancel]) &&
                (detail.status === 'DRAFT' ||
                  detail.status === 'SUBMITTED' ||
                  detail.status === 'CONFIRMED')
              "
              type="danger"
              size="small"
              plain
              @click="handleCancel(detail)"
            >
              取消
            </el-button>
          </div>

          <el-tabs v-model="detailTab">
            <el-tab-pane label="基本信息" name="basic">
              <el-descriptions :column="2" border>
                <el-descriptions-item label="来访单号">{{ detail.appointmentNo }}</el-descriptions-item>
                <el-descriptions-item label="状态">
                  <el-tag :type="visitorAppointmentStatusTagType(detail.status)" size="small">
                    {{ statusLabel(detail.status) }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="来源">{{ sourceTypeLabel(detail.sourceType) }}</el-descriptions-item>
                <el-descriptions-item label="来访类型">{{ typeLabel(detail.appointmentType) }}</el-descriptions-item>
                <el-descriptions-item label="来访主题" :span="2">{{ detail.visitSubject || '—' }}</el-descriptions-item>
                <el-descriptions-item label="来访事由" :span="2">{{ detail.visitReason || '—' }}</el-descriptions-item>
                <el-descriptions-item label="来访目的" :span="2">{{ detail.visitPurpose || '—' }}</el-descriptions-item>
                <el-descriptions-item label="被访部门">
                  <GadRefLabel kind="department" :value="detail.hostDeptId" />
                </el-descriptions-item>
                <el-descriptions-item label="被访人">
                  <GadRefLabel kind="employee" :value="detail.hostEmployeeId" />
                </el-descriptions-item>
                <el-descriptions-item label="接待人">
                  <GadRefLabel kind="employee" :value="detail.receptionistId" />
                </el-descriptions-item>
                <el-descriptions-item label="版本">{{ detail.version ?? '—' }}</el-descriptions-item>
                <el-descriptions-item label="预计到访">{{ formatDateTime(detail.expectedArrivalAt) }}</el-descriptions-item>
                <el-descriptions-item label="预计离开">{{ formatDateTime(detail.expectedLeaveAt) }}</el-descriptions-item>
                <el-descriptions-item label="来访地点">
                  <GadRefLabel kind="location" :value="detail.visitLocationId" />
                </el-descriptions-item>
                <el-descriptions-item label="入厂门岗">
                  <GadRefLabel kind="location" :value="detail.entryGateLocationId" />
                </el-descriptions-item>
                <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
              </el-descriptions>

              <div class="vv__section-title"><span>来访人员明细</span></div>
              <el-table :data="detail.guests ?? []" border size="small">
                <el-table-column prop="guestSequence" label="序号" width="60" align="center" />
                <el-table-column prop="visitorCode" label="访客编码" width="140" show-overflow-tooltip />
                <el-table-column prop="guestName" label="姓名" width="100" show-overflow-tooltip />
                <el-table-column prop="unitName" label="所属单位" min-width="150" show-overflow-tooltip />
                <el-table-column prop="mobileMasked" label="手机号（掩码）" width="130" />
                <el-table-column label="主要联系人" width="95" align="center">
                  <template #default="scope">
                    <el-tag v-if="scope.row.isPrimaryContact" type="success" size="small">主联系人</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="入离访" name="process">
              <el-descriptions :column="2" border>
                <el-descriptions-item label="入访单号">{{ detail.checkinNo || '—' }}</el-descriptions-item>
                <el-descriptions-item label="入访时间">{{ formatDateTime(detail.checkinAt) }}</el-descriptions-item>
                <el-descriptions-item label="入访方式">{{ visitCheckinMethodLabel(detail.checkinMethod) }}</el-descriptions-item>
                <el-descriptions-item label="身份核验">{{ yesNo(detail.identityVerified) }}</el-descriptions-item>
                <el-descriptions-item label="核验人">{{ detail.verifiedBy || '—' }}</el-descriptions-item>
                <el-descriptions-item label="核验时间">{{ formatDateTime(detail.verifiedAt) }}</el-descriptions-item>
                <el-descriptions-item label="实际到访人数">{{ detail.actualGuestCount ?? '—' }}</el-descriptions-item>
                <el-descriptions-item label="入访备注" :span="2">{{ detail.checkinRemark || '—' }}</el-descriptions-item>
                <el-descriptions-item label="离访单号">{{ detail.checkoutNo || '—' }}</el-descriptions-item>
                <el-descriptions-item label="离访时间">{{ formatDateTime(detail.checkoutAt) }}</el-descriptions-item>
                <el-descriptions-item label="离访门岗">
                  <GadRefLabel kind="location" :value="detail.checkoutGateLocationId" />
                </el-descriptions-item>
                <el-descriptions-item label="离访方式">{{ visitCheckoutMethodLabel(detail.checkoutMethod) }}</el-descriptions-item>
                <el-descriptions-item label="离访结果">{{ visitCheckoutResultLabel(detail.checkoutResult) }}</el-descriptions-item>
                <el-descriptions-item label="通行证已归还">{{ yesNo(detail.passReturned) }}</el-descriptions-item>
                <el-descriptions-item label="物品已核对">{{ yesNo(detail.belongingsChecked) }}</el-descriptions-item>
                <el-descriptions-item label="车辆已核对">{{ yesNo(detail.vehicleChecked) }}</el-descriptions-item>
                <el-descriptions-item label="被访人已确认">{{ yesNo(detail.hostConfirmed) }}</el-descriptions-item>
                <el-descriptions-item label="离访操作人">{{ detail.checkoutOperatorId || '—' }}</el-descriptions-item>
                <el-descriptions-item label="取消原因">{{ detail.cancelReason || '—' }}</el-descriptions-item>
                <el-descriptions-item label="异常/拒绝说明" :span="2">{{ detail.exceptionNote || '—' }}</el-descriptions-item>
              </el-descriptions>
            </el-tab-pane>

            <el-tab-pane label="物品" name="belonging">
              <div class="vv__toolbar">
                <el-button
                  v-if="checkPermi([PERM.belonging]) && canRegisterChild(detail.status)"
                  type="primary"
                  size="small"
                  icon="Plus"
                  @click="openBelongingDialog"
                >
                  登记物品
                </el-button>
              </div>
              <el-table :data="detail.belongings ?? []" border size="small">
                <el-table-column prop="belongingNo" label="物品编号" width="150" show-overflow-tooltip />
                <el-table-column label="类型" width="90">
                  <template #default="scope">{{ belongingTypeLabel(scope.row.belongingType) }}</template>
                </el-table-column>
                <el-table-column prop="belongingName" label="物品名称" min-width="130" show-overflow-tooltip />
                <el-table-column label="规格 / 序列号" min-width="150" show-overflow-tooltip>
                  <template #default="scope">
                    {{ [scope.row.specification, scope.row.serialNo].filter(Boolean).join(' / ') || '—' }}
                  </template>
                </el-table-column>
                <el-table-column label="数量" width="100">
                  <template #default="scope">
                    {{ scope.row.quantity ?? '—' }} {{ scope.row.unitCode || '' }}
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="90" align="center">
                  <template #default="scope">
                    <el-tag :type="belongingStatusTagType(scope.row.entryStatus)" size="small">
                      {{ belongingStatusLabel(scope.row.entryStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="170" fixed="right">
                  <template #default="scope">
                    <template v-if="checkPermi([PERM.belonging])">
                      <template v-if="scope.row.entryStatus === 'REGISTERED'">
                        <el-button
                          link
                          type="primary"
                          size="small"
                          @click="handleApproveBelonging(scope.row, 'APPROVED')"
                        >
                          批准
                        </el-button>
                        <el-button
                          link
                          type="danger"
                          size="small"
                          @click="handleApproveBelonging(scope.row, 'REJECTED')"
                        >
                          驳回
                        </el-button>
                      </template>
                      <el-button
                        v-else-if="scope.row.entryStatus === 'APPROVED'"
                        link
                        type="primary"
                        size="small"
                        @click="openBelongingCheck(scope.row)"
                      >
                        出入核对
                      </el-button>
                    </template>
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="车辆" name="vehicle">
              <div class="vv__toolbar">
                <el-button
                  v-if="checkPermi([PERM.vehicle]) && canRegisterChild(detail.status)"
                  type="primary"
                  size="small"
                  icon="Plus"
                  @click="openVehicleDialog"
                >
                  登记车辆
                </el-button>
              </div>
              <el-table :data="detail.vehicles ?? []" border size="small">
                <el-table-column prop="vehiclePlate" label="车牌号" width="120" show-overflow-tooltip />
                <el-table-column label="品牌 / 颜色 / 类型" min-width="150" show-overflow-tooltip>
                  <template #default="scope">
                    {{ [scope.row.vehicleBrand, scope.row.vehicleColor, scope.row.vehicleType].filter(Boolean).join(' / ') || '—' }}
                  </template>
                </el-table-column>
                <el-table-column label="司机" width="130" show-overflow-tooltip>
                  <template #default="scope">
                    <div>{{ scope.row.driverName || '—' }}</div>
                    <div class="vv__sub">{{ scope.row.driverMobile || '' }}</div>
                  </template>
                </el-table-column>
                <el-table-column label="停车" width="150" show-overflow-tooltip>
                  <template #default="scope">
                    <template v-if="scope.row.parkingRequired">
                      <GadRefLabel kind="location" :value="scope.row.parkingLocationId" />
                      <span v-if="scope.row.parkingSpace"> {{ scope.row.parkingSpace }}</span>
                    </template>
                    <span v-else>无需停车</span>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="90" align="center">
                  <template #default="scope">
                    <el-tag :type="vehicleStatusTagType(scope.row.vehicleStatus)" size="small">
                      {{ vehicleStatusLabel(scope.row.vehicleStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="入场 / 离场" width="160">
                  <template #default="scope">
                    <div>{{ formatDateTime(scope.row.entryAt) }}</div>
                    <div class="vv__sub">{{ formatDateTime(scope.row.exitAt) }}</div>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="170" fixed="right">
                  <template #default="scope">
                    <template v-if="checkPermi([PERM.vehicle])">
                      <el-button
                        v-if="scope.row.vehicleStatus === 'REGISTERED'"
                        link
                        type="primary"
                        size="small"
                        @click="handleVehicleEntry(scope.row)"
                      >
                        入场
                      </el-button>
                      <el-button
                        v-if="scope.row.vehicleStatus === 'ENTERED'"
                        link
                        type="primary"
                        size="small"
                        @click="openVehicleParking(scope.row)"
                      >
                        停车
                      </el-button>
                      <el-button
                        v-if="scope.row.vehicleStatus === 'ENTERED' || scope.row.vehicleStatus === 'PARKED'"
                        link
                        type="danger"
                        size="small"
                        @click="handleVehicleExit(scope.row)"
                      >
                        离场
                      </el-button>
                    </template>
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="通行证" name="pass">
              <div class="vv__toolbar">
                <template v-if="checkPermi([PERM.pass])">
                  <el-button
                    v-if="canRegisterChild(detail.status) && detail.passStatus !== 'ISSUED'"
                    type="primary"
                    size="small"
                    @click="openPassIssue(detail)"
                  >
                    发放通行证
                  </el-button>
                  <el-button
                    v-if="detail.passStatus === 'ISSUED' || detail.passStatus === 'LOST'"
                    size="small"
                    @click="handleReturnPass(detail)"
                  >
                    归还
                  </el-button>
                  <el-button
                    v-if="detail.passStatus === 'ISSUED'"
                    size="small"
                    @click="openPassExtend(detail)"
                  >
                    延期
                  </el-button>
                  <el-button
                    v-if="detail.passStatus === 'ISSUED'"
                    type="danger"
                    plain
                    size="small"
                    @click="openReason('passLost', detail)"
                  >
                    挂失
                  </el-button>
                  <el-button
                    v-if="detail.passStatus === 'ISSUED' || detail.passStatus === 'LOST'"
                    type="danger"
                    plain
                    size="small"
                    @click="openReason('passRevoke', detail)"
                  >
                    撤销
                  </el-button>
                </template>
              </div>
              <el-alert
                v-if="!detail.passStatus"
                type="info"
                :closable="false"
                show-icon
                title="尚未发放通行证。"
              />
              <el-descriptions v-else :column="2" border>
                <el-descriptions-item label="通行证编号">{{ detail.passNo || '—' }}</el-descriptions-item>
                <el-descriptions-item label="通行证状态">
                  <el-tag :type="visitPassStatusTagType(detail.passStatus)" size="small">
                    {{ visitPassStatusLabel(detail.passStatus) }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="通行证类型">{{ visitPassTypeLabel(detail.passType) }}</el-descriptions-item>
                <el-descriptions-item label="证卡号">{{ detail.passCardNo || '—' }}</el-descriptions-item>
                <el-descriptions-item label="生效时间">{{ formatDateTime(detail.passValidFrom) }}</el-descriptions-item>
                <el-descriptions-item label="失效时间">{{ formatDateTime(detail.passValidTo) }}</el-descriptions-item>
                <el-descriptions-item label="发放人">{{ detail.passIssuedBy || '—' }}</el-descriptions-item>
                <el-descriptions-item label="发放时间">{{ formatDateTime(detail.passIssuedAt) }}</el-descriptions-item>
                <el-descriptions-item label="归还人">{{ detail.passReturnedBy || '—' }}</el-descriptions-item>
                <el-descriptions-item label="归还时间">{{ formatDateTime(detail.passReturnedAt) }}</el-descriptions-item>
                <el-descriptions-item label="撤销人">{{ detail.passRevokedBy || '—' }}</el-descriptions-item>
                <el-descriptions-item label="撤销时间">{{ formatDateTime(detail.passRevokedAt) }}</el-descriptions-item>
                <el-descriptions-item label="撤销/挂失原因" :span="2">{{ detail.passRevokeReason || '—' }}</el-descriptions-item>
              </el-descriptions>
            </el-tab-pane>

            <el-tab-pane label="审核记录" name="review">
              <el-table :data="detail.reviews ?? []" border size="small">
                <el-table-column label="结果" width="100" align="center">
                  <template #default="scope">
                    <el-tag :type="visitorConfirmResultTagType(scope.row.reviewResult)" size="small">
                      {{ confirmResultLabel(scope.row.reviewResult) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="reviewerId" label="审核人" width="150" show-overflow-tooltip />
                <el-table-column prop="reviewComment" label="意见" min-width="200" show-overflow-tooltip />
                <el-table-column label="审核时间" width="160">
                  <template #default="scope">{{ formatDateTime(scope.row.reviewedAt) }}</template>
                </el-table-column>
                <template #empty>
                  <el-empty :image-size="50" description="暂无审核记录" />
                </template>
              </el-table>
            </el-tab-pane>
          </el-tabs>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情" />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.vv__card {
  margin-bottom: 12px;
}

.vv__filter :deep(.el-form-item) {
  margin-bottom: 8px;
}

.vv__toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 10px;
}

.vv__pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.vv__alert {
  margin-bottom: 12px;
}

.vv__section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 14px 0 8px;
  font-weight: 600;
}

.vv__tip {
  margin-top: 8px;
  color: #909399;
  font-size: 12px;
  line-height: 1.6;
}

.vv__sub {
  color: #909399;
  font-size: 12px;
}

.vv__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.vv__detail {
  min-height: 200px;
}
</style>
