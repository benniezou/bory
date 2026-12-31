<script setup lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import EmployeeSelect from '@/components/gad/common/selector/EmployeeSelect.vue'
import DepartmentSelect from '@/components/gad/common/selector/DepartmentSelect.vue'

import {
  cancelFollowupPlan,
  completeFollowupPlan,
  createFollowupActivity,
  createFollowupPlan,
  getCustomerTimeline,
  getFollowupActivity,
  getFollowupPlan,
  listFollowupActivities,
  listFollowupPlans,
  loadCustomerContacts,
  loadCustomerOptions,
  loadCustomerPlanOptions,
  startFollowupPlan,
  updateFollowupActivity,
  updateFollowupPlan,
  voidFollowupActivity
} from '@/api/crm/followup'
import { resolveGadRefLabel } from '@/api/gad/common/ref-label'
import type { CrmCustomerContactVO, CrmCustomerOption } from '@/types/crm/customer'
import type {
  CrmActivityContactInput,
  CrmActivityEmployeeInput,
  CrmActivitySaveRequest,
  CrmCustomerActivityVO,
  CrmFollowupPlanSaveRequest,
  CrmFollowupPlanVO,
  CrmTimelineItemVO
} from '@/types/crm/followup'
import { useDict } from '@/utils/dict'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

/**
 * CRM-02 客户跟进（菜单组件 crm/followup/index）。
 *
 * 后端契约：CrmFollowupController（基路径 `/crm/followup`）
 * - 读（计划/活动列表与详情、客户时间线）：`crm:customer:list`
 * - 写（计划新增/编辑/开始/完成/取消，活动新增/编辑/作废）：`crm:customer:edit`
 * - 计划编辑/活动编辑必须回传详情最新 version（后端乐观锁，冲突返回 409）
 * - 完成计划：activityId 与 activity 二选一；都不传时要求计划下已有正常（NORMAL）活动
 */

type UiTagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

interface UiOption {
  label: string
  value: string
  tagType: UiTagType
}

const PERM = {
  list: 'crm:customer:list',
  edit: 'crm:customer:edit'
} as const

function hasPermission(code: string): boolean {
  return checkPermi([code])
}

const canWrite = computed<boolean>(() => hasPermission(PERM.edit))

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

/** 组件清空可能写回 undefined，这里统一安全取字符串 */
function str(value: unknown): string {
  if (value === null || value === undefined) return ''
  return String(value).trim()
}

function nullIfEmpty(value: unknown): string | null {
  const text = str(value)
  return text === '' ? null : text
}

function toNumberOrUndefined(value: number | string | null | undefined): number | undefined {
  if (value === null || value === undefined || value === '') return undefined
  const num = Number(value)
  return Number.isFinite(num) ? num : undefined
}

function toVersionOrNull(value: number | string | null | undefined): number | null {
  const num = toNumberOrUndefined(value)
  return num === null || num === undefined ? null : Math.trunc(num)
}

/* ------------------------------------------------------------------ */
/* 字典与兜底选项（与 20261222_crm_08_init.sql 字典初始化保持一致）      */
/* ------------------------------------------------------------------ */

const PLAN_TYPE_FALLBACK: UiOption[] = [
  { value: 'VISIT', label: '上门拜访', tagType: 'primary' },
  { value: 'CALL', label: '电话沟通', tagType: 'success' },
  { value: 'MEETING', label: '会议', tagType: 'info' },
  { value: 'EMAIL', label: '邮件沟通', tagType: 'info' },
  { value: 'ONLINE', label: '线上沟通', tagType: 'info' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const PLAN_PRIORITY_FALLBACK: UiOption[] = [
  { value: 'LOW', label: '低', tagType: 'info' },
  { value: 'NORMAL', label: '普通', tagType: 'primary' },
  { value: 'HIGH', label: '高', tagType: 'warning' },
  { value: 'URGENT', label: '紧急', tagType: 'danger' }
]

const PLAN_STATUS_FALLBACK: UiOption[] = [
  { value: 'PENDING', label: '待处理', tagType: 'warning' },
  { value: 'IN_PROGRESS', label: '进行中', tagType: 'primary' },
  { value: 'COMPLETED', label: '已完成', tagType: 'success' },
  { value: 'CANCELLED', label: '已取消', tagType: 'danger' }
]

const ACTIVITY_TYPE_FALLBACK: UiOption[] = [
  { value: 'VISIT', label: '上门拜访', tagType: 'primary' },
  { value: 'CALL', label: '电话沟通', tagType: 'success' },
  { value: 'MEETING', label: '会议', tagType: 'info' },
  { value: 'EMAIL', label: '邮件沟通', tagType: 'info' },
  { value: 'ONLINE', label: '线上沟通', tagType: 'info' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const ACTIVITY_DIRECTION_FALLBACK: UiOption[] = [
  { value: 'OUTBOUND', label: '主动发出', tagType: 'primary' },
  { value: 'INBOUND', label: '客户发起', tagType: 'success' }
]

const ACTIVITY_STATUS_FALLBACK: UiOption[] = [
  { value: 'NORMAL', label: '正常', tagType: 'success' },
  { value: 'VOIDED', label: '已作废', tagType: 'danger' }
]

const ACTIVITY_CONTACT_ROLE_FALLBACK: UiOption[] = [
  { value: 'PRIMARY', label: '主要联系人', tagType: 'success' },
  { value: 'ATTENDEE', label: '参与人', tagType: 'info' },
  { value: 'DECISION', label: '决策人', tagType: 'primary' },
  { value: 'TECHNICAL', label: '技术负责人', tagType: 'primary' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const ACTIVITY_EMPLOYEE_ROLE_FALLBACK: UiOption[] = [
  { value: 'OWNER', label: '负责人', tagType: 'primary' },
  { value: 'ATTENDEE', label: '参与人', tagType: 'info' },
  { value: 'ASSISTANT', label: '协助人', tagType: 'success' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const {
  crm_followup_plan_type,
  crm_followup_priority,
  crm_followup_plan_status,
  crm_activity_type,
  crm_activity_direction,
  crm_activity_status,
  crm_activity_contact_role,
  crm_activity_employee_role
} = useDict(
  'crm_followup_plan_type',
  'crm_followup_priority',
  'crm_followup_plan_status',
  'crm_activity_type',
  'crm_activity_direction',
  'crm_activity_status',
  'crm_activity_contact_role',
  'crm_activity_employee_role'
)

function toTagType(raw: unknown): UiTagType {
  if (raw === 'primary' || raw === 'success' || raw === 'info' || raw === 'warning' || raw === 'danger') {
    return raw
  }
  return 'info'
}

function normalizeOptions(list: unknown, fallback: UiOption[]): UiOption[] {
  if (!Array.isArray(list) || list.length === 0) return fallback
  const mapped: UiOption[] = []
  list.forEach((item: unknown) => {
    if (item === null || item === undefined || typeof item !== 'object') return
    const record = item as Record<string, unknown>
    const value = record.value === null || record.value === undefined ? '' : String(record.value)
    if (value === '') return
    const label = record.label === null || record.label === undefined ? value : String(record.label)
    mapped.push({ value, label, tagType: toTagType(record.elTagType ?? record.listClass) })
  })
  return mapped.length > 0 ? mapped : fallback
}

const planTypeOptions = computed<UiOption[]>(() => normalizeOptions(crm_followup_plan_type.value, PLAN_TYPE_FALLBACK))
const priorityOptions = computed<UiOption[]>(() => normalizeOptions(crm_followup_priority.value, PLAN_PRIORITY_FALLBACK))
const planStatusOptions = computed<UiOption[]>(() => normalizeOptions(crm_followup_plan_status.value, PLAN_STATUS_FALLBACK))
const activityTypeOptions = computed<UiOption[]>(() => normalizeOptions(crm_activity_type.value, ACTIVITY_TYPE_FALLBACK))
const activityDirectionOptions = computed<UiOption[]>(() => normalizeOptions(crm_activity_direction.value, ACTIVITY_DIRECTION_FALLBACK))
const activityStatusOptions = computed<UiOption[]>(() => normalizeOptions(crm_activity_status.value, ACTIVITY_STATUS_FALLBACK))
const activityContactRoleOptions = computed<UiOption[]>(() => normalizeOptions(crm_activity_contact_role.value, ACTIVITY_CONTACT_ROLE_FALLBACK))
const activityEmployeeRoleOptions = computed<UiOption[]>(() => normalizeOptions(crm_activity_employee_role.value, ACTIVITY_EMPLOYEE_ROLE_FALLBACK))

function optionLabel(options: UiOption[], value?: string | null): string {
  const key = str(value)
  if (key === '') return '—'
  const hit = options.find((item) => item.value === key)
  return hit ? hit.label : key
}

function optionTagType(options: UiOption[], value?: string | null): UiTagType {
  const key = str(value)
  const hit = options.find((item) => item.value === key)
  return hit ? hit.tagType : 'info'
}

/* ------------------------------------------------------------------ */
/* 负责人 / 部门名称解析（VO 只返回 ID，尽力查询 HRM 标签并保留兜底）    */
/* ------------------------------------------------------------------ */

const employeeLabels = reactive<Record<string, string>>({})
const deptLabels = reactive<Record<string, string>>({})
const resolvingEmployeeIds = new Set<string>()
const resolvingDeptIds = new Set<string>()

function ensureEmployeeLabel(id: unknown): void {
  const key = str(id)
  if (key === '' || employeeLabels[key] !== undefined || resolvingEmployeeIds.has(key)) return
  resolvingEmployeeIds.add(key)
  // resolveGadRefLabel 内部吞掉失败并返回 null，这里保留兜底文案，不阻塞页面
  void resolveGadRefLabel('employee', key)
    .then((label) => {
      if (label) employeeLabels[key] = label
    })
    .catch(() => undefined)
    .finally(() => {
      resolvingEmployeeIds.delete(key)
    })
}

function ensureDeptLabel(id: unknown): void {
  const key = str(id)
  if (key === '' || deptLabels[key] !== undefined || resolvingDeptIds.has(key)) return
  resolvingDeptIds.add(key)
  void resolveGadRefLabel('department', key)
    .then((label) => {
      if (label) deptLabels[key] = label
    })
    .catch(() => undefined)
    .finally(() => {
      resolvingDeptIds.delete(key)
    })
}

function employeeLabel(id?: string | null): string {
  const key = str(id)
  if (key === '') return '—'
  return employeeLabels[key] ?? `员工 ${key}`
}

function deptLabel(id?: string | null): string {
  const key = str(id)
  if (key === '') return '—'
  return deptLabels[key] ?? `部门 ${key}`
}

/* ------------------------------------------------------------------ */
/* 客户远程搜索（共享选项池，各下拉按需合并保留已选项）                  */
/* ------------------------------------------------------------------ */

const customerOptionPool = ref<CrmCustomerOption[]>([])
const customerOptionsLoading = ref(false)
const customerOptionsError = ref('')
let customerOptionsSeq = 0

function mergeCustomerOptions(list: CrmCustomerOption[]): void {
  const map = new Map<string, CrmCustomerOption>()
  customerOptionPool.value.forEach((item: CrmCustomerOption) => map.set(item.id, item))
  list.forEach((item) => {
    if (item.id !== '') map.set(item.id, item)
  })
  customerOptionPool.value = Array.from(map.values())
}

function ensureCustomerOption(option: CrmCustomerOption | null | undefined): void {
  if (!option || option.id === '') return
  if (customerOptionPool.value.some((item: CrmCustomerOption) => item.id === option.id)) return
  mergeCustomerOptions([option])
}

async function searchCustomerOptions(keyword: string): Promise<void> {
  const seq = customerOptionsSeq + 1
  customerOptionsSeq = seq
  customerOptionsLoading.value = true
  customerOptionsError.value = ''
  try {
    const list = await loadCustomerOptions(keyword ?? '', 20)
    if (seq !== customerOptionsSeq) return
    mergeCustomerOptions(list)
  } catch (error) {
    if (seq !== customerOptionsSeq) return
    // 后端/HTTP 错误已由 request.ts 弹窗提示，这里保留内联提示
    customerOptionsError.value = errorMessage(error)
  } finally {
    if (seq === customerOptionsSeq) customerOptionsLoading.value = false
  }
}

/* ------------------------------------------------------------------ */
/* Tab 切换                                                            */
/* ------------------------------------------------------------------ */

const activeTab = ref<string>('plan')
const activityLoaded = ref(false)

function handleTabChange(name: string | number): void {
  if (name === 'plan') {
    void getPlanList()
  } else if (name === 'activity') {
    activityLoaded.value = true
    void getActivityList()
  }
}

/* ------------------------------------------------------------------ */
/* 跟进计划：列表                                                       */
/* ------------------------------------------------------------------ */

const planQuery = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  customerId: '',
  planType: '',
  planStatus: '',
  priority: '',
  overdue: ''
})

const planLoading = ref(false)
const planRows = ref<CrmFollowupPlanVO[]>([])
const planTotal = ref(0)
const planError = ref('')
const planActionId = ref('')
let planSeq = 0

async function getPlanList(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    planRows.value = []
    planTotal.value = 0
    planError.value = `当前账号缺少客户查询权限（${PERM.list}）`
    return
  }
  const seq = planSeq + 1
  planSeq = seq
  planLoading.value = true
  planError.value = ''
  try {
    const result = await listFollowupPlans({
      pageNum: planQuery.pageNum,
      pageSize: planQuery.pageSize,
      keyword: str(planQuery.keyword) || undefined,
      customerId: str(planQuery.customerId) || undefined,
      planType: str(planQuery.planType) || undefined,
      planStatus: str(planQuery.planStatus) || undefined,
      priority: str(planQuery.priority) || undefined,
      overdue: planQuery.overdue === '1' ? 1 : undefined
    })
    if (seq !== planSeq) return
    planRows.value = result.rows
    planTotal.value = result.total
    result.rows.forEach((row: CrmFollowupPlanVO) => {
      if (row.ownerEmployeeId) ensureEmployeeLabel(row.ownerEmployeeId)
    })
  } catch (error) {
    if (seq !== planSeq) return
    planRows.value = []
    planTotal.value = 0
    planError.value = errorMessage(error)
  } finally {
    if (seq === planSeq) planLoading.value = false
  }
}

function refreshPlanList(): void {
  void getPlanList()
}

function onPlanQueryCustomerChange(value: unknown): void {
  planQuery.customerId = typeof value === 'string' ? value : ''
}

function handlePlanQuery(): void {
  planQuery.pageNum = 1
  void getPlanList()
}

function resetPlanQuery(): void {
  planQuery.keyword = ''
  planQuery.customerId = ''
  planQuery.planType = ''
  planQuery.planStatus = ''
  planQuery.priority = ''
  planQuery.overdue = ''
  planQuery.pageNum = 1
  void getPlanList()
}

function handlePlanPageChange(page: number): void {
  planQuery.pageNum = page
  void getPlanList()
}

function handlePlanSizeChange(size: number): void {
  planQuery.pageSize = size
  planQuery.pageNum = 1
  void getPlanList()
}

/* ------------------------------------------------------------------ */
/* 跟进计划：新增 / 编辑 / 查看抽屉                                     */
/* ------------------------------------------------------------------ */

interface PlanFormModel {
  customerId: string
  customerName: string
  contactId: string
  ownerEmployeeId: string
  deptId: string
  sourceActivityId: string
  planType: string
  planTitle: string
  plannedStartAt: string
  plannedEndAt: string
  remindEnabled: number
  remindAt: string
  priority: string
  planContent: string
  remarks: string
}

function createEmptyPlanForm(): PlanFormModel {
  return {
    customerId: '',
    customerName: '',
    contactId: '',
    ownerEmployeeId: '',
    deptId: '',
    sourceActivityId: '',
    planType: '',
    planTitle: '',
    plannedStartAt: '',
    plannedEndAt: '',
    remindEnabled: 1,
    remindAt: '',
    priority: 'NORMAL',
    planContent: '',
    remarks: ''
  }
}

const planDrawerVisible = ref(false)
const planDrawerMode = ref<'create' | 'edit' | 'view'>('create')
const planDrawerLoading = ref(false)
const planDrawerSubmitting = ref(false)
const planDrawerError = ref('')
const planForm = reactive<PlanFormModel>(createEmptyPlanForm())
let planEditId = ''
let planEditVersion: number | null = null
let planDetailSeq = 0

const planViewMode = computed<boolean>(() => planDrawerMode.value === 'view')
const planDrawerTitle = computed<string>(() => {
  if (planDrawerMode.value === 'create') return '新增跟进计划'
  if (planDrawerMode.value === 'edit') return '编辑跟进计划'
  return '跟进计划详情'
})

const planContactOptions = ref<CrmCustomerContactVO[]>([])
const planContactLoading = ref(false)
let planContactSeq = 0

async function loadPlanContactOptions(customerId: string, keepContactId?: string): Promise<void> {
  if (customerId === '') {
    planContactOptions.value = []
    return
  }
  const seq = planContactSeq + 1
  planContactSeq = seq
  planContactLoading.value = true
  try {
    const list = await loadCustomerContacts(customerId)
    if (seq !== planContactSeq) return
    const merged = list.slice()
    const keepId = str(keepContactId ?? planForm.contactId)
    if (keepId !== '' && !merged.some((item) => item.id === keepId)) {
      const existing = planContactOptions.value.find((item: CrmCustomerContactVO) => item.id === keepId)
      merged.unshift(existing ?? { id: keepId, customerId, contactName: `联系人 ${keepId}` })
    }
    planContactOptions.value = merged
  } catch (error) {
    if (seq !== planContactSeq) return
    // 联系人下拉加载失败不阻塞表单：保留当前值并给出内联提示（request.ts 已提示）
    const keepId = str(keepContactId ?? planForm.contactId)
    if (keepId !== '' && !planContactOptions.value.some((item: CrmCustomerContactVO) => item.id === keepId)) {
      planContactOptions.value = [{ id: keepId, customerId, contactName: `联系人 ${keepId}` }]
    }
    planDrawerError.value = errorMessage(error)
  } finally {
    if (seq === planContactSeq) planContactLoading.value = false
  }
}

function onPlanCustomerChange(value: unknown): void {
  const nextId = typeof value === 'string' ? value : ''
  planForm.customerId = nextId
  if (planDrawerMode.value !== 'create') return
  planForm.contactId = ''
  planForm.sourceActivityId = ''
  planContactOptions.value = []
  if (nextId !== '') void loadPlanContactOptions(nextId)
}

function onPlanOwnerChange(value: unknown): void {
  planForm.ownerEmployeeId = typeof value === 'string' ? value : ''
}

function onPlanDeptChange(value: unknown): void {
  planForm.deptId = typeof value === 'string' ? value : ''
}

function onPlanRemindChange(value: unknown): void {
  const enabled = value === 1 || value === '1' || value === true ? 1 : 0
  planForm.remindEnabled = enabled
  if (enabled === 0) planForm.remindAt = ''
}

function toPlanFormModel(detail: CrmFollowupPlanVO): PlanFormModel {
  return {
    customerId: detail.customerId ? String(detail.customerId) : '',
    customerName: detail.customerName ?? '',
    contactId: detail.contactId ? String(detail.contactId) : '',
    ownerEmployeeId: detail.ownerEmployeeId ? String(detail.ownerEmployeeId) : '',
    deptId: detail.deptId ? String(detail.deptId) : '',
    sourceActivityId: detail.sourceActivityId ? String(detail.sourceActivityId) : '',
    planType: detail.planType ?? '',
    planTitle: detail.planTitle ?? '',
    plannedStartAt: detail.plannedStartAt ?? '',
    plannedEndAt: detail.plannedEndAt ?? '',
    remindEnabled: detail.remindEnabled === 0 ? 0 : 1,
    remindAt: detail.remindAt ?? '',
    priority: detail.priority ?? 'NORMAL',
    planContent: detail.planContent ?? '',
    remarks: detail.remarks ?? ''
  }
}

function openPlanCreate(): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  planDetailSeq += 1
  planContactSeq += 1
  planDrawerMode.value = 'create'
  planEditId = ''
  planEditVersion = null
  planDrawerLoading.value = false
  planContactLoading.value = false
  planContactOptions.value = []
  planDrawerError.value = ''
  Object.assign(planForm, createEmptyPlanForm())
  planDrawerVisible.value = true
}

async function openPlanDrawer(mode: 'edit' | 'view', row: CrmFollowupPlanVO): Promise<void> {
  if (mode === 'edit' && !hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  const seq = planDetailSeq + 1
  planDetailSeq = seq
  planDrawerMode.value = mode
  planEditId = row.id
  planEditVersion = null
  planDrawerError.value = ''
  planContactOptions.value = []
  Object.assign(planForm, createEmptyPlanForm())
  ensureCustomerOption({
    id: row.customerId,
    customerName: row.customerName ?? '',
    customerCode: '',
    label: row.customerName || `客户 ${row.customerId}`
  })
  planDrawerVisible.value = true
  planDrawerLoading.value = true
  try {
    const detail = await getFollowupPlan(row.id)
    if (seq !== planDetailSeq) return
    planEditVersion = toVersionOrNull(detail.version)
    Object.assign(planForm, toPlanFormModel(detail))
    ensureCustomerOption({
      id: detail.customerId,
      customerName: detail.customerName ?? '',
      customerCode: '',
      label: detail.customerName || `客户 ${detail.customerId}`
    })
    if (detail.ownerEmployeeId) ensureEmployeeLabel(detail.ownerEmployeeId)
    if (detail.deptId) ensureDeptLabel(detail.deptId)
    if (detail.contactId) {
      const contactId = String(detail.contactId)
      planContactOptions.value = [{ id: contactId, customerId: detail.customerId, contactName: `联系人 ${contactId}` }]
    }
    void loadPlanContactOptions(detail.customerId, detail.contactId ? String(detail.contactId) : undefined)
  } catch (error) {
    if (seq !== planDetailSeq) return
    planDrawerError.value = errorMessage(error)
  } finally {
    if (seq === planDetailSeq) planDrawerLoading.value = false
  }
}

function openPlanEdit(row: CrmFollowupPlanVO): void {
  void openPlanDrawer('edit', row)
}

function openPlanView(row: CrmFollowupPlanVO): void {
  void openPlanDrawer('view', row)
}

function validatePlanForm(): string | null {
  if (str(planForm.customerId) === '') return '请选择客户'
  if (str(planForm.ownerEmployeeId) === '') return '请选择计划负责人'
  if (str(planForm.planType) === '') return '请选择计划类型'
  const title = str(planForm.planTitle)
  if (title === '') return '请填写计划标题'
  if (title.length > 200) return '计划标题不能超过 200 个字符'
  const start = str(planForm.plannedStartAt)
  if (start === '') return '请选择计划开始时间'
  const end = str(planForm.plannedEndAt)
  if (end !== '' && end < start) return '计划结束时间不能早于计划开始时间'
  if (str(planForm.remarks).length > 1000) return '备注不能超过 1000 个字符'
  return null
}

function buildPlanPayload(): CrmFollowupPlanSaveRequest {
  const remindEnabled = planForm.remindEnabled === 0 ? 0 : 1
  return {
    customerId: str(planForm.customerId),
    contactId: nullIfEmpty(planForm.contactId),
    ownerEmployeeId: str(planForm.ownerEmployeeId),
    deptId: nullIfEmpty(planForm.deptId),
    sourceActivityId: nullIfEmpty(planForm.sourceActivityId),
    planType: str(planForm.planType),
    planTitle: str(planForm.planTitle),
    plannedStartAt: str(planForm.plannedStartAt),
    plannedEndAt: nullIfEmpty(planForm.plannedEndAt),
    remindEnabled,
    remindAt: remindEnabled === 1 ? nullIfEmpty(planForm.remindAt) : null,
    priority: nullIfEmpty(planForm.priority),
    planContent: nullIfEmpty(planForm.planContent),
    remarks: nullIfEmpty(planForm.remarks),
    version: planDrawerMode.value === 'edit' ? planEditVersion : null
  }
}

async function submitPlanForm(): Promise<void> {
  if (planDrawerSubmitting.value) return
  if (planViewMode.value) return
  planDrawerError.value = ''
  const validation = validatePlanForm()
  if (validation !== null) {
    planDrawerError.value = validation
    return
  }
  if (planDrawerMode.value === 'edit' && (planEditVersion === null || !Number.isFinite(planEditVersion))) {
    planDrawerError.value = '缺少版本号，请关闭后重新打开编辑'
    return
  }
  const payload = buildPlanPayload()
  planDrawerSubmitting.value = true
  try {
    if (planDrawerMode.value === 'create') {
      await createFollowupPlan(payload)
      ElMessage.success('跟进计划已创建')
    } else {
      await updateFollowupPlan(planEditId, payload)
      ElMessage.success('跟进计划已保存')
    }
    planDrawerVisible.value = false
    void getPlanList()
  } catch (error) {
    // 后端错误（含 409 乐观锁冲突）已由 request.ts 弹窗提示，同时保留抽屉内联错误
    planDrawerError.value = errorMessage(error)
  } finally {
    planDrawerSubmitting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 跟进计划：开始 / 完成 / 取消                                          */
/* ------------------------------------------------------------------ */

async function handleStartPlan(row: CrmFollowupPlanVO): Promise<void> {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  if (planActionId.value !== '') return
  try {
    await ElMessageBox.confirm(`确认开始处理跟进计划「${row.planTitle}」吗？`, '开始跟进计划', {
      type: 'info',
      confirmButtonText: '确认开始',
      cancelButtonText: '取消'
    })
  } catch {
    // 用户取消确认框（非业务异常）
    return
  }
  planActionId.value = row.id
  planError.value = ''
  try {
    await startFollowupPlan(row.id)
    ElMessage.success('计划已开始处理')
    void getPlanList()
  } catch (error) {
    // 后端状态冲突等错误已由 request.ts 弹窗提示，同时保留内联错误
    planError.value = errorMessage(error)
  } finally {
    if (planActionId.value === row.id) planActionId.value = ''
  }
}

const completeDialogVisible = ref(false)
const completeDialogLoading = ref(false)
const completeDialogSubmitting = ref(false)
const completeDialogError = ref('')
const completeTarget = ref<CrmFollowupPlanVO | null>(null)
const completeActivityId = ref('')
const completeActivityOptions = ref<CrmCustomerActivityVO[]>([])
let completeOptionsSeq = 0

async function openCompleteDialog(row: CrmFollowupPlanVO): Promise<void> {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  completeTarget.value = row
  completeActivityId.value = ''
  completeActivityOptions.value = []
  completeDialogError.value = ''
  completeDialogVisible.value = true
  const seq = completeOptionsSeq + 1
  completeOptionsSeq = seq
  completeDialogLoading.value = true
  try {
    const page = await listFollowupActivities({
      pageNum: 1,
      pageSize: 50,
      customerId: row.customerId,
      followupPlanId: row.id,
      activityStatus: 'NORMAL'
    })
    if (seq !== completeOptionsSeq) return
    completeActivityOptions.value = page.rows
  } catch (error) {
    if (seq !== completeOptionsSeq) return
    // 候选活动加载失败不阻塞直接完成；错误保留内联提示
    completeDialogError.value = errorMessage(error)
  } finally {
    if (seq === completeOptionsSeq) completeDialogLoading.value = false
  }
}

function goCreateActivityFromComplete(): void {
  const target = completeTarget.value
  if (!target) return
  completeDialogVisible.value = false
  openActivityCreate({
    customerId: target.customerId,
    customerName: target.customerName ?? null,
    followupPlanId: target.id,
    ownerEmployeeId: target.ownerEmployeeId ? String(target.ownerEmployeeId) : '',
    deptId: target.deptId ? String(target.deptId) : '',
    activityType: target.planType ?? '',
    subject: target.planTitle
  })
}

async function submitCompletePlan(): Promise<void> {
  if (completeDialogSubmitting.value) return
  const target = completeTarget.value
  if (!target) {
    completeDialogError.value = '未选择要完成的跟进计划'
    return
  }
  completeDialogError.value = ''
  completeDialogSubmitting.value = true
  try {
    const activityId = str(completeActivityId.value)
    if (activityId !== '') {
      await completeFollowupPlan(target.id, { activityId })
    } else {
      // 不关联新活动：后端会校验计划下是否已有正常（NORMAL）活动，否则报错
      await completeFollowupPlan(target.id, null)
    }
    ElMessage.success('跟进计划已完成')
    completeDialogVisible.value = false
    void getPlanList()
    if (activityLoaded.value) void getActivityList()
  } catch (error) {
    // 后端错误（如「完成计划必须关联或新增活动记录」）已由 request.ts 弹窗提示，同时保留内联错误
    completeDialogError.value = errorMessage(error)
  } finally {
    completeDialogSubmitting.value = false
  }
}

const cancelDialogVisible = ref(false)
const cancelDialogSubmitting = ref(false)
const cancelDialogError = ref('')
const cancelTarget = ref<CrmFollowupPlanVO | null>(null)
const cancelReason = ref('')

function openCancelDialog(row: CrmFollowupPlanVO): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  cancelTarget.value = row
  cancelReason.value = ''
  cancelDialogError.value = ''
  cancelDialogVisible.value = true
}

async function submitCancelPlan(): Promise<void> {
  if (cancelDialogSubmitting.value) return
  const target = cancelTarget.value
  if (!target) {
    cancelDialogError.value = '未选择要取消的跟进计划'
    return
  }
  cancelDialogError.value = ''
  const reason = str(cancelReason.value)
  if (reason === '') {
    cancelDialogError.value = '请填写取消原因'
    return
  }
  if (reason.length > 500) {
    cancelDialogError.value = '取消原因不能超过 500 个字符'
    return
  }
  cancelDialogSubmitting.value = true
  try {
    await cancelFollowupPlan(target.id, { cancelReason: reason })
    ElMessage.success('跟进计划已取消')
    cancelDialogVisible.value = false
    void getPlanList()
  } catch (error) {
    cancelDialogError.value = errorMessage(error)
  } finally {
    cancelDialogSubmitting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 跟进活动：列表                                                       */
/* ------------------------------------------------------------------ */

const actQuery = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  customerId: '',
  activityType: '',
  activityStatus: '',
  activityDirection: ''
})

const actLoading = ref(false)
const actRows = ref<CrmCustomerActivityVO[]>([])
const actTotal = ref(0)
const actError = ref('')
let actSeq = 0

async function getActivityList(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    actRows.value = []
    actTotal.value = 0
    actError.value = `当前账号缺少客户查询权限（${PERM.list}）`
    return
  }
  const seq = actSeq + 1
  actSeq = seq
  actLoading.value = true
  actError.value = ''
  try {
    const result = await listFollowupActivities({
      pageNum: actQuery.pageNum,
      pageSize: actQuery.pageSize,
      keyword: str(actQuery.keyword) || undefined,
      customerId: str(actQuery.customerId) || undefined,
      activityType: str(actQuery.activityType) || undefined,
      activityStatus: str(actQuery.activityStatus) || undefined,
      activityDirection: str(actQuery.activityDirection) || undefined
    })
    if (seq !== actSeq) return
    actRows.value = result.rows
    actTotal.value = result.total
    result.rows.forEach((row: CrmCustomerActivityVO) => {
      if (row.ownerEmployeeId) ensureEmployeeLabel(row.ownerEmployeeId)
    })
  } catch (error) {
    if (seq !== actSeq) return
    actRows.value = []
    actTotal.value = 0
    actError.value = errorMessage(error)
  } finally {
    if (seq === actSeq) actLoading.value = false
  }
}

function refreshActivityList(): void {
  void getActivityList()
}

function onActivityQueryCustomerChange(value: unknown): void {
  actQuery.customerId = typeof value === 'string' ? value : ''
}

function handleActivityQuery(): void {
  actQuery.pageNum = 1
  void getActivityList()
}

function resetActivityQuery(): void {
  actQuery.keyword = ''
  actQuery.customerId = ''
  actQuery.activityType = ''
  actQuery.activityStatus = ''
  actQuery.activityDirection = ''
  actQuery.pageNum = 1
  void getActivityList()
}

function handleActPageChange(page: number): void {
  actQuery.pageNum = page
  void getActivityList()
}

function handleActSizeChange(size: number): void {
  actQuery.pageSize = size
  actQuery.pageNum = 1
  void getActivityList()
}

/* ------------------------------------------------------------------ */
/* 跟进活动：新增 / 编辑 / 查看抽屉                                     */
/* ------------------------------------------------------------------ */

interface ActivityContactRow {
  rowKey: number
  contactId: string
  participantRole: string
  isPrimary: number
}

interface ActivityEmployeeRow {
  rowKey: number
  employeeId: string
  participantRole: string
}

interface ActivityFormModel {
  customerId: string
  followupPlanId: string
  ownerEmployeeId: string
  deptId: string
  activityType: string
  activityDirection: string
  subject: string
  activityStartAt: string
  activityEndAt: string
  durationMinutes: number | undefined
  activityLocation: string
  activityContent: string
  activityResult: string
  nextAction: string
  nextFollowupAt: string
  contacts: ActivityContactRow[]
  employees: ActivityEmployeeRow[]
  version: number | null
}

interface ActivityPrefill {
  customerId: string
  customerName?: string | null
  followupPlanId?: string
  ownerEmployeeId?: string
  deptId?: string
  activityType?: string
  subject?: string
}

let relationRowSeq = 0

function nextRowKey(): number {
  relationRowSeq += 1
  return relationRowSeq
}

function createEmptyActivityForm(): ActivityFormModel {
  return {
    customerId: '',
    followupPlanId: '',
    ownerEmployeeId: '',
    deptId: '',
    activityType: '',
    activityDirection: '',
    subject: '',
    activityStartAt: '',
    activityEndAt: '',
    durationMinutes: undefined,
    activityLocation: '',
    activityContent: '',
    activityResult: '',
    nextAction: '',
    nextFollowupAt: '',
    contacts: [],
    employees: [],
    version: null
  }
}

const actDrawerVisible = ref(false)
const actDrawerMode = ref<'create' | 'edit' | 'view'>('create')
const actDrawerLoading = ref(false)
const actDrawerSubmitting = ref(false)
const actDrawerError = ref('')
const actForm = reactive<ActivityFormModel>(createEmptyActivityForm())
let actEditId = ''
let actDetailSeq = 0

const actViewMode = computed<boolean>(() => actDrawerMode.value === 'view')
const actDrawerTitle = computed<string>(() => {
  if (actDrawerMode.value === 'create') return '新增跟进活动'
  if (actDrawerMode.value === 'edit') return '编辑跟进活动'
  return '跟进活动详情'
})

const actContactOptions = ref<CrmCustomerContactVO[]>([])
const actContactOptionsLoading = ref(false)
const actPlanOptions = ref<CrmFollowupPlanVO[]>([])
const actPlanOptionsLoading = ref(false)
let actContactOptionsSeq = 0
let actPlanOptionsSeq = 0

async function loadActivityContactOptions(customerId: string): Promise<void> {
  if (customerId === '') {
    actContactOptions.value = []
    return
  }
  const seq = actContactOptionsSeq + 1
  actContactOptionsSeq = seq
  actContactOptionsLoading.value = true
  try {
    const list = await loadCustomerContacts(customerId)
    if (seq !== actContactOptionsSeq) return
    const merged = list.slice()
    actForm.contacts.forEach((item: ActivityContactRow) => {
      const id = str(item.contactId)
      if (id !== '' && !merged.some((exist: CrmCustomerContactVO) => exist.id === id)) {
        merged.push({ id, customerId, contactName: `联系人 ${id}` })
      }
    })
    actContactOptions.value = merged
  } catch (error) {
    if (seq !== actContactOptionsSeq) return
    // 联系人下拉加载失败不阻塞表单：保留已选值的兜底选项并内联提示（request.ts 已提示）
    const fallback: CrmCustomerContactVO[] = []
    actForm.contacts.forEach((item: ActivityContactRow) => {
      const id = str(item.contactId)
      if (id !== '' && !fallback.some((exist: CrmCustomerContactVO) => exist.id === id)) {
        fallback.push({ id, customerId, contactName: `联系人 ${id}` })
      }
    })
    actContactOptions.value = fallback
    actDrawerError.value = errorMessage(error)
  } finally {
    if (seq === actContactOptionsSeq) actContactOptionsLoading.value = false
  }
}

async function loadActivityPlanOptions(customerId: string, keepPlanId?: string): Promise<void> {
  if (customerId === '') {
    actPlanOptions.value = []
    return
  }
  const seq = actPlanOptionsSeq + 1
  actPlanOptionsSeq = seq
  actPlanOptionsLoading.value = true
  try {
    const list = await loadCustomerPlanOptions(customerId)
    if (seq !== actPlanOptionsSeq) return
    const merged = list.slice()
    const planId = str(keepPlanId ?? actForm.followupPlanId)
    if (planId !== '' && !merged.some((item) => item.id === planId)) {
      const existing = actPlanOptions.value.find((item: CrmFollowupPlanVO) => item.id === planId)
      merged.unshift(existing ?? { id: planId, planNo: '', customerId, planTitle: `计划 ${planId}` })
    }
    actPlanOptions.value = merged
  } catch (error) {
    if (seq !== actPlanOptionsSeq) return
    const planId = str(keepPlanId ?? actForm.followupPlanId)
    if (planId !== '' && !actPlanOptions.value.some((item: CrmFollowupPlanVO) => item.id === planId)) {
      actPlanOptions.value = [{ id: planId, planNo: '', customerId, planTitle: `计划 ${planId}` }]
    }
    actDrawerError.value = errorMessage(error)
  } finally {
    if (seq === actPlanOptionsSeq) actPlanOptionsLoading.value = false
  }
}

function loadActivityCustomerRelations(customerId: string, keepPlanId?: string): void {
  if (customerId === '') {
    actContactOptionsSeq += 1
    actPlanOptionsSeq += 1
    actContactOptions.value = []
    actPlanOptions.value = []
    actContactOptionsLoading.value = false
    actPlanOptionsLoading.value = false
    return
  }
  void loadActivityContactOptions(customerId)
  void loadActivityPlanOptions(customerId, keepPlanId)
}

function onActivityCustomerChange(value: unknown): void {
  const nextId = typeof value === 'string' ? value : ''
  if (nextId === str(actForm.customerId)) return
  actForm.customerId = nextId
  if (actDrawerMode.value !== 'create') return
  // 切换客户后清空与原客户强相关的选择
  actForm.followupPlanId = ''
  actForm.contacts = []
  loadActivityCustomerRelations(nextId)
}

function onActivityPlanChange(value: unknown): void {
  const planId = typeof value === 'string' ? value : ''
  actForm.followupPlanId = planId
  if (actDrawerMode.value !== 'create' || planId === '') return
  const plan = actPlanOptions.value.find((item: CrmFollowupPlanVO) => item.id === planId)
  if (!plan) return
  if (str(actForm.ownerEmployeeId) === '' && plan.ownerEmployeeId) {
    actForm.ownerEmployeeId = String(plan.ownerEmployeeId)
  }
  if (str(actForm.deptId) === '' && plan.deptId) {
    actForm.deptId = String(plan.deptId)
  }
  if (str(actForm.activityType) === '' && plan.planType) {
    actForm.activityType = plan.planType
  }
  if (str(actForm.subject) === '') {
    actForm.subject = plan.planTitle
  }
}

function onActOwnerChange(value: unknown): void {
  actForm.ownerEmployeeId = typeof value === 'string' ? value : ''
}

function onActDeptChange(value: unknown): void {
  actForm.deptId = typeof value === 'string' ? value : ''
}

function addActivityContactRow(): void {
  if (actViewMode.value) return
  if (str(actForm.customerId) === '') {
    ElMessage.warning('请先选择客户')
    return
  }
  actForm.contacts.push({
    rowKey: nextRowKey(),
    contactId: '',
    participantRole: 'ATTENDEE',
    isPrimary: 0
  })
}

function removeActivityContactRow(row: ActivityContactRow): void {
  if (actViewMode.value) return
  const index = actForm.contacts.findIndex((item: ActivityContactRow) => item.rowKey === row.rowKey)
  if (index >= 0) actForm.contacts.splice(index, 1)
}

function onActivityContactPrimaryChange(row: ActivityContactRow, value: unknown): void {
  if (actViewMode.value) return
  const next = value === 1 || value === '1' || value === true ? 1 : 0
  if (next === 1) {
    // 后端规则：一次活动只能指定一名主要联系人
    actForm.contacts.forEach((item: ActivityContactRow) => {
      item.isPrimary = item.rowKey === row.rowKey ? 1 : 0
    })
  } else {
    row.isPrimary = 0
  }
}

function addActivityEmployeeRow(): void {
  if (actViewMode.value) return
  actForm.employees.push({
    rowKey: nextRowKey(),
    employeeId: '',
    participantRole: 'ATTENDEE'
  })
}

function removeActivityEmployeeRow(row: ActivityEmployeeRow): void {
  if (actViewMode.value) return
  const index = actForm.employees.findIndex((item: ActivityEmployeeRow) => item.rowKey === row.rowKey)
  if (index >= 0) actForm.employees.splice(index, 1)
}

function onActivityEmployeeChange(row: ActivityEmployeeRow, value: unknown): void {
  row.employeeId = typeof value === 'string' ? value : ''
}

function toActivityFormModel(detail: CrmCustomerActivityVO): ActivityFormModel {
  const contacts: ActivityContactRow[] = (detail.contacts ?? []).map((item) => ({
    rowKey: nextRowKey(),
    contactId: item.contactId ? String(item.contactId) : '',
    participantRole: item.participantRole ?? 'ATTENDEE',
    isPrimary: item.isPrimary === 1 ? 1 : 0
  }))
  const employees: ActivityEmployeeRow[] = (detail.employees ?? []).map((item) => ({
    rowKey: nextRowKey(),
    employeeId: item.employeeId ? String(item.employeeId) : '',
    participantRole: item.participantRole ?? 'ATTENDEE'
  }))
  return {
    customerId: detail.customerId ? String(detail.customerId) : '',
    followupPlanId: detail.followupPlanId ? String(detail.followupPlanId) : '',
    ownerEmployeeId: detail.ownerEmployeeId ? String(detail.ownerEmployeeId) : '',
    deptId: detail.deptId ? String(detail.deptId) : '',
    activityType: detail.activityType ?? '',
    activityDirection: detail.activityDirection ?? '',
    subject: detail.subject ?? '',
    activityStartAt: detail.activityStartAt ?? '',
    activityEndAt: detail.activityEndAt ?? '',
    durationMinutes: toNumberOrUndefined(detail.durationMinutes),
    activityLocation: detail.activityLocation ?? '',
    activityContent: detail.activityContent ?? '',
    activityResult: detail.activityResult ?? '',
    nextAction: detail.nextAction ?? '',
    nextFollowupAt: detail.nextFollowupAt ?? '',
    contacts,
    employees,
    version: toVersionOrNull(detail.version)
  }
}

function openActivityCreate(prefill?: ActivityPrefill): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  actDetailSeq += 1
  actContactOptionsSeq += 1
  actPlanOptionsSeq += 1
  actDrawerMode.value = 'create'
  actEditId = ''
  actDrawerLoading.value = false
  actDrawerSubmitting.value = false
  actContactOptionsLoading.value = false
  actPlanOptionsLoading.value = false
  actDrawerError.value = ''
  actContactOptions.value = []
  actPlanOptions.value = []
  Object.assign(actForm, createEmptyActivityForm())
  if (prefill) {
    const customerId = str(prefill.customerId)
    actForm.customerId = customerId
    actForm.followupPlanId = str(prefill.followupPlanId)
    actForm.ownerEmployeeId = str(prefill.ownerEmployeeId)
    actForm.deptId = str(prefill.deptId)
    actForm.activityType = str(prefill.activityType)
    actForm.subject = str(prefill.subject)
    if (customerId !== '') {
      ensureCustomerOption({
        id: customerId,
        customerName: prefill.customerName ?? '',
        customerCode: '',
        label: prefill.customerName || `客户 ${customerId}`
      })
      loadActivityCustomerRelations(customerId, actForm.followupPlanId)
    }
  }
  actDrawerVisible.value = true
}

async function openActivityDrawer(mode: 'edit' | 'view', row: CrmCustomerActivityVO): Promise<void> {
  if (mode === 'edit' && !hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  const seq = actDetailSeq + 1
  actDetailSeq = seq
  actDrawerMode.value = mode
  actEditId = row.id
  actDrawerError.value = ''
  actContactOptions.value = []
  actPlanOptions.value = []
  Object.assign(actForm, createEmptyActivityForm())
  ensureCustomerOption({
    id: row.customerId,
    customerName: row.customerName ?? '',
    customerCode: '',
    label: row.customerName || `客户 ${row.customerId}`
  })
  actDrawerVisible.value = true
  actDrawerLoading.value = true
  try {
    const detail = await getFollowupActivity(row.id)
    if (seq !== actDetailSeq) return
    Object.assign(actForm, toActivityFormModel(detail))
    ensureCustomerOption({
      id: detail.customerId,
      customerName: detail.customerName ?? '',
      customerCode: '',
      label: detail.customerName || `客户 ${detail.customerId}`
    })
    if (detail.ownerEmployeeId) ensureEmployeeLabel(detail.ownerEmployeeId)
    if (detail.deptId) ensureDeptLabel(detail.deptId)
    if (detail.followupPlanId) {
      const planId = String(detail.followupPlanId)
      actPlanOptions.value = [{ id: planId, planNo: '', customerId: detail.customerId, planTitle: `计划 ${planId}` }]
    }
    loadActivityCustomerRelations(detail.customerId, detail.followupPlanId ? String(detail.followupPlanId) : undefined)
  } catch (error) {
    if (seq !== actDetailSeq) return
    actDrawerError.value = errorMessage(error)
  } finally {
    if (seq === actDetailSeq) actDrawerLoading.value = false
  }
}

function openActivityEdit(row: CrmCustomerActivityVO): void {
  void openActivityDrawer('edit', row)
}

function openActivityView(row: CrmCustomerActivityVO): void {
  void openActivityDrawer('view', row)
}

function validateActivityForm(): string | null {
  if (str(actForm.customerId) === '') return '请选择客户'
  if (str(actForm.ownerEmployeeId) === '') return '请选择活动负责人'
  if (str(actForm.activityType) === '') return '请选择活动类型'
  const subject = str(actForm.subject)
  if (subject === '') return '请填写活动主题'
  if (subject.length > 200) return '活动主题不能超过 200 个字符'
  const start = str(actForm.activityStartAt)
  if (start === '') return '请选择活动开始时间'
  const end = str(actForm.activityEndAt)
  if (end !== '' && end < start) return '活动结束时间不能早于活动开始时间'
  if (typeof actForm.durationMinutes === 'number' && (!Number.isFinite(actForm.durationMinutes) || actForm.durationMinutes < 0)) {
    return '活动时长不能为负数'
  }
  if (str(actForm.activityLocation).length > 255) return '活动地点不能超过 255 个字符'
  if (str(actForm.activityContent) === '') return '请填写活动内容'
  if (str(actForm.nextAction).length > 500) return '下次行动不能超过 500 个字符'

  const seenContacts = new Set<string>()
  let primaryCount = 0
  for (const row of actForm.contacts) {
    const contactId = str(row.contactId)
    if (contactId === '') return '参与联系人存在空行，请选择联系人或移除该行'
    if (seenContacts.has(contactId)) return '参与联系人不能重复'
    seenContacts.add(contactId)
    if (row.isPrimary === 1) primaryCount += 1
  }
  if (primaryCount > 1) return '一次活动只能指定一名主要联系人'

  const seenEmployees = new Set<string>()
  for (const row of actForm.employees) {
    const employeeId = str(row.employeeId)
    if (employeeId === '') return '参与员工存在空行，请选择员工或移除该行'
    if (seenEmployees.has(employeeId)) return '参与员工不能重复'
    seenEmployees.add(employeeId)
  }
  return null
}

function buildActivityPayload(): CrmActivitySaveRequest {
  const contacts: CrmActivityContactInput[] = actForm.contacts.map((row: ActivityContactRow) => ({
    contactId: str(row.contactId),
    participantRole: nullIfEmpty(row.participantRole),
    isPrimary: row.isPrimary === 1 ? 1 : 0
  }))
  const employees: CrmActivityEmployeeInput[] = actForm.employees.map((row: ActivityEmployeeRow) => ({
    employeeId: str(row.employeeId),
    participantRole: nullIfEmpty(row.participantRole)
  }))
  return {
    customerId: str(actForm.customerId),
    followupPlanId: nullIfEmpty(actForm.followupPlanId),
    ownerEmployeeId: nullIfEmpty(actForm.ownerEmployeeId),
    deptId: nullIfEmpty(actForm.deptId),
    activityType: str(actForm.activityType),
    activityDirection: nullIfEmpty(actForm.activityDirection),
    subject: str(actForm.subject),
    activityStartAt: str(actForm.activityStartAt),
    activityEndAt: nullIfEmpty(actForm.activityEndAt),
    durationMinutes: typeof actForm.durationMinutes === 'number' && Number.isFinite(actForm.durationMinutes)
      ? Math.trunc(actForm.durationMinutes)
      : null,
    activityLocation: nullIfEmpty(actForm.activityLocation),
    activityContent: str(actForm.activityContent),
    activityResult: nullIfEmpty(actForm.activityResult),
    nextAction: nullIfEmpty(actForm.nextAction),
    nextFollowupAt: nullIfEmpty(actForm.nextFollowupAt),
    contacts,
    employees,
    version: actDrawerMode.value === 'edit' ? actForm.version : null
  }
}

async function submitActivityForm(): Promise<void> {
  if (actDrawerSubmitting.value) return
  if (actViewMode.value) return
  actDrawerError.value = ''
  const validation = validateActivityForm()
  if (validation !== null) {
    actDrawerError.value = validation
    return
  }
  if (actDrawerMode.value === 'edit' && (actForm.version === null || !Number.isFinite(actForm.version))) {
    actDrawerError.value = '缺少版本号，请关闭后重新打开编辑'
    return
  }
  const payload = buildActivityPayload()
  actDrawerSubmitting.value = true
  try {
    if (actDrawerMode.value === 'create') {
      await createFollowupActivity(payload)
      ElMessage.success('跟进活动已创建')
    } else {
      await updateFollowupActivity(actEditId, payload)
      ElMessage.success('跟进活动已保存')
    }
    actDrawerVisible.value = false
    void getActivityList()
    if (activeTab.value === 'plan') void getPlanList()
  } catch (error) {
    // 后端错误（含 409 乐观锁冲突、联系人/员工校验失败）已由 request.ts 弹窗提示，同时保留内联错误
    actDrawerError.value = errorMessage(error)
  } finally {
    actDrawerSubmitting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 跟进活动：作废                                                       */
/* ------------------------------------------------------------------ */

const voidDialogVisible = ref(false)
const voidDialogSubmitting = ref(false)
const voidDialogError = ref('')
const voidTarget = ref<CrmCustomerActivityVO | null>(null)
const voidReason = ref('')

function openVoidDialog(row: CrmCustomerActivityVO): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  if (row.activityStatus === 'VOIDED') {
    ElMessage.warning('活动记录已作废')
    return
  }
  voidTarget.value = row
  voidReason.value = ''
  voidDialogError.value = ''
  voidDialogVisible.value = true
}

async function submitVoidActivity(): Promise<void> {
  if (voidDialogSubmitting.value) return
  const target = voidTarget.value
  if (!target) {
    voidDialogError.value = '未选择要作废的活动'
    return
  }
  voidDialogError.value = ''
  const reason = str(voidReason.value)
  if (reason === '') {
    voidDialogError.value = '请填写作废原因'
    return
  }
  if (reason.length > 500) {
    voidDialogError.value = '作废原因不能超过 500 个字符'
    return
  }
  voidDialogSubmitting.value = true
  try {
    await voidFollowupActivity(target.id, { voidReason: reason })
    ElMessage.success('活动已作废')
    voidDialogVisible.value = false
    void getActivityList()
  } catch (error) {
    voidDialogError.value = errorMessage(error)
  } finally {
    voidDialogSubmitting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 客户时间线                                                          */
/* ------------------------------------------------------------------ */

const timelineCustomerId = ref('')
const timelineLoading = ref(false)
const timelineError = ref('')
const timelineItems = ref<CrmTimelineItemVO[]>([])
let timelineSeq = 0

function collectTimelineRefs(items: CrmTimelineItemVO[]): void {
  items.forEach((item) => {
    const ownerId = item.plan?.ownerEmployeeId ?? item.activity?.ownerEmployeeId ?? null
    if (ownerId) ensureEmployeeLabel(ownerId)
  })
}

async function loadTimeline(): Promise<void> {
  const customerId = str(timelineCustomerId.value)
  if (customerId === '') {
    timelineItems.value = []
    timelineError.value = '请先选择客户'
    timelineLoading.value = false
    return
  }
  if (!hasPermission(PERM.list)) {
    timelineItems.value = []
    timelineError.value = `当前账号缺少客户查询权限（${PERM.list}）`
    return
  }
  const seq = timelineSeq + 1
  timelineSeq = seq
  timelineLoading.value = true
  timelineError.value = ''
  try {
    const items = await getCustomerTimeline(customerId, 200)
    if (seq !== timelineSeq) return
    timelineItems.value = items
    collectTimelineRefs(items)
  } catch (error) {
    if (seq !== timelineSeq) return
    timelineItems.value = []
    timelineError.value = errorMessage(error)
  } finally {
    if (seq === timelineSeq) timelineLoading.value = false
  }
}

function onTimelineCustomerChange(value: unknown): void {
  const nextId = typeof value === 'string' ? value : ''
  timelineCustomerId.value = nextId
  if (nextId === '') {
    timelineSeq += 1
    timelineItems.value = []
    timelineError.value = ''
    timelineLoading.value = false
    return
  }
  void loadTimeline()
}

function refreshTimeline(): void {
  if (str(timelineCustomerId.value) === '') {
    timelineError.value = '请先选择客户'
    return
  }
  void loadTimeline()
}

function timelineItemKey(item: CrmTimelineItemVO, index: number): string {
  const id = item.plan?.id ?? item.activity?.id ?? String(index)
  return `${item.itemType}-${id}-${index}`
}

function timelineTypeLabel(item: CrmTimelineItemVO): string {
  if (item.plan) return optionLabel(planTypeOptions, item.plan.planType)
  if (item.activity) return optionLabel(activityTypeOptions, item.activity.activityType)
  return '—'
}

function timelineTitle(item: CrmTimelineItemVO): string {
  if (item.plan) return item.plan.planTitle || '（无标题）'
  if (item.activity) return item.activity.subject || '（无主题）'
  return '—'
}

function timelineOwnerLabel(item: CrmTimelineItemVO): string {
  const ownerId = item.plan?.ownerEmployeeId ?? item.activity?.ownerEmployeeId ?? null
  return employeeLabel(ownerId)
}

function timelineContent(item: CrmTimelineItemVO): string {
  if (item.plan) return item.plan.planContent ?? ''
  if (item.activity) {
    const parts: string[] = []
    if (item.activity.activityContent) parts.push(item.activity.activityContent)
    if (item.activity.activityResult) parts.push(`结果：${item.activity.activityResult}`)
    if (item.activity.nextAction) parts.push(`下一步：${item.activity.nextAction}`)
    return parts.join('；')
  }
  return ''
}

function timelineReason(item: CrmTimelineItemVO): string {
  if (item.plan?.cancelReason) return `取消原因：${item.plan.cancelReason}`
  if (item.activity?.voidReason) return `作废原因：${item.activity.voidReason}`
  return ''
}

function timelineStatusLabel(item: CrmTimelineItemVO): string {
  if (item.plan) return optionLabel(planStatusOptions, item.plan.planStatus)
  if (item.activity) return optionLabel(activityStatusOptions, item.activity.activityStatus)
  return ''
}

function timelineStatusTagType(item: CrmTimelineItemVO): UiTagType {
  if (item.plan) return optionTagType(planStatusOptions, item.plan.planStatus)
  if (item.activity) return optionTagType(activityStatusOptions, item.activity.activityStatus)
  return 'info'
}

function timelineIsPlan(item: CrmTimelineItemVO): boolean {
  return item.plan !== null && item.plan !== undefined
}

function timelineSecondaryTime(item: CrmTimelineItemVO): string {
  if (item.plan) {
    const start = formatDateTime(item.plan.plannedStartAt)
    const end = item.plan.plannedEndAt ? formatDateTime(item.plan.plannedEndAt) : ''
    return end === '' ? `计划时间：${start}` : `计划时间：${start} ~ ${end}`
  }
  if (item.activity) {
    const start = formatDateTime(item.activity.activityStartAt)
    const end = item.activity.activityEndAt ? formatDateTime(item.activity.activityEndAt) : ''
    return end === '' ? `活动时间：${start}` : `活动时间：${start} ~ ${end}`
  }
  return ''
}

/* ------------------------------------------------------------------ */
/* 初始化                                                              */
/* ------------------------------------------------------------------ */

onMounted(() => {
  void getPlanList()
})
</script>

<template>
  <div class="app-container followup-page">
    <el-tabs v-model="activeTab" class="followup-tabs" @tab-change="handleTabChange">
      <!-- ============================ 跟进计划 ============================ -->
      <el-tab-pane label="跟进计划" name="plan">
        <el-card shadow="never" class="search-card">
          <el-form :inline="true" :model="planQuery" @submit.prevent>
            <el-form-item label="关键词">
              <el-input
                v-model="planQuery.keyword"
                placeholder="计划编号/标题/内容"
                clearable
                style="width: 190px"
                @keyup.enter="handlePlanQuery"
              />
            </el-form-item>
            <el-form-item label="客户">
              <el-select
                :model-value="planQuery.customerId"
                filterable
                remote
                clearable
                :remote-method="searchCustomerOptions"
                :loading="customerOptionsLoading"
                placeholder="搜索并选择客户"
                style="width: 200px"
                @update:model-value="onPlanQueryCustomerChange"
              >
                <el-option v-for="opt in customerOptionPool" :key="opt.id" :label="opt.label" :value="opt.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="计划类型">
              <el-select v-model="planQuery.planType" placeholder="全部" clearable style="width: 130px">
                <el-option v-for="opt in planTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="计划状态">
              <el-select v-model="planQuery.planStatus" placeholder="全部" clearable style="width: 120px">
                <el-option v-for="opt in planStatusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="优先级">
              <el-select v-model="planQuery.priority" placeholder="全部" clearable style="width: 110px">
                <el-option v-for="opt in priorityOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="逾期">
              <el-select v-model="planQuery.overdue" placeholder="全部" clearable style="width: 100px">
                <el-option label="仅逾期" value="1" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <BzButton variant="primary" @click="handlePlanQuery">查询</BzButton>
              <BzButton @click="resetPlanQuery">重置</BzButton>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card shadow="never" class="table-card">
          <div class="table-toolbar">
            <BzButton v-hasPermi="['crm:customer:edit']" variant="primary" @click="openPlanCreate">新增计划</BzButton>
            <BzButton :loading="planLoading" @click="refreshPlanList">刷新</BzButton>
          </div>

          <el-alert
            v-if="customerOptionsError"
            :title="customerOptionsError"
            type="error"
            show-icon
            :closable="false"
            class="page-alert"
          />
          <el-alert
            v-if="planError"
            :title="planError"
            type="error"
            show-icon
            :closable="false"
            class="page-alert"
          />

          <el-table v-loading="planLoading" :data="planRows" border size="small" row-key="id" empty-text="暂无跟进计划">
            <el-table-column label="计划编号" prop="planNo" width="145" show-overflow-tooltip />
            <el-table-column label="客户" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.customerName || `客户 ${row.customerId}` }}</template>
            </el-table-column>
            <el-table-column label="计划标题" prop="planTitle" min-width="190" show-overflow-tooltip />
            <el-table-column label="计划类型" width="100" align="center">
              <template #default="{ row }">{{ optionLabel(planTypeOptions, row.planType) }}</template>
            </el-table-column>
            <el-table-column label="优先级" width="85" align="center">
              <template #default="{ row }">
                <el-tag :type="optionTagType(priorityOptions, row.priority)" size="small">
                  {{ optionLabel(priorityOptions, row.priority) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="计划时间" width="215" show-overflow-tooltip>
              <template #default="{ row }">
                {{ formatDateTime(row.plannedStartAt) }}
                <span v-if="row.plannedEndAt"> ~ {{ formatDateTime(row.plannedEndAt) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="负责人" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ employeeLabel(row.ownerEmployeeId) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="130" align="center">
              <template #default="{ row }">
                <el-tag :type="optionTagType(planStatusOptions, row.planStatus)" size="small">
                  {{ optionLabel(planStatusOptions, row.planStatus) }}
                </el-tag>
                <el-tag v-if="row.overdue" type="danger" size="small" effect="plain" class="overdue-tag">已逾期</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="270" fixed="right" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPlanView(row)">查看</el-button>
                <el-button
                  v-if="row.planStatus === 'PENDING' || row.planStatus === 'IN_PROGRESS'"
                  v-hasPermi="['crm:customer:edit']"
                  link
                  type="primary"
                  @click="openPlanEdit(row)"
                >编辑</el-button>
                <el-button
                  v-if="row.planStatus === 'PENDING'"
                  v-hasPermi="['crm:customer:edit']"
                  link
                  type="primary"
                  :loading="planActionId === row.id"
                  @click="handleStartPlan(row)"
                >开始</el-button>
                <el-button
                  v-if="row.planStatus === 'PENDING' || row.planStatus === 'IN_PROGRESS'"
                  v-hasPermi="['crm:customer:edit']"
                  link
                  type="primary"
                  @click="openCompleteDialog(row)"
                >完成</el-button>
                <el-button
                  v-if="row.planStatus === 'PENDING' || row.planStatus === 'IN_PROGRESS'"
                  v-hasPermi="['crm:customer:edit']"
                  link
                  type="primary"
                  @click="openCancelDialog(row)"
                >取消</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-wrap">
            <el-pagination
              :current-page="planQuery.pageNum"
              :page-size="planQuery.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              :total="planTotal"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="handlePlanSizeChange"
              @current-change="handlePlanPageChange"
            />
          </div>
        </el-card>
      </el-tab-pane>

      <!-- ============================ 跟进活动 ============================ -->
      <el-tab-pane label="跟进活动" name="activity">
        <el-card shadow="never" class="search-card">
          <el-form :inline="true" :model="actQuery" @submit.prevent>
            <el-form-item label="关键词">
              <el-input
                v-model="actQuery.keyword"
                placeholder="活动编号/主题/内容"
                clearable
                style="width: 190px"
                @keyup.enter="handleActivityQuery"
              />
            </el-form-item>
            <el-form-item label="客户">
              <el-select
                :model-value="actQuery.customerId"
                filterable
                remote
                clearable
                :remote-method="searchCustomerOptions"
                :loading="customerOptionsLoading"
                placeholder="搜索并选择客户"
                style="width: 200px"
                @update:model-value="onActivityQueryCustomerChange"
              >
                <el-option v-for="opt in customerOptionPool" :key="opt.id" :label="opt.label" :value="opt.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="活动类型">
              <el-select v-model="actQuery.activityType" placeholder="全部" clearable style="width: 130px">
                <el-option v-for="opt in activityTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="活动方向">
              <el-select v-model="actQuery.activityDirection" placeholder="全部" clearable style="width: 125px">
                <el-option v-for="opt in activityDirectionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="状态">
              <el-select v-model="actQuery.activityStatus" placeholder="全部" clearable style="width: 110px">
                <el-option v-for="opt in activityStatusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <BzButton variant="primary" @click="handleActivityQuery">查询</BzButton>
              <BzButton @click="resetActivityQuery">重置</BzButton>
            </el-form-item>
          </el-form>
        </el-card>

        <el-card shadow="never" class="table-card">
          <div class="table-toolbar">
            <BzButton v-hasPermi="['crm:customer:edit']" variant="primary" @click="openActivityCreate()">新增活动</BzButton>
            <BzButton :loading="actLoading" @click="refreshActivityList">刷新</BzButton>
          </div>

          <el-alert
            v-if="actError"
            :title="actError"
            type="error"
            show-icon
            :closable="false"
            class="page-alert"
          />

          <el-table v-loading="actLoading" :data="actRows" border size="small" row-key="id" empty-text="暂无跟进活动">
            <el-table-column label="活动编号" prop="activityNo" width="145" show-overflow-tooltip />
            <el-table-column label="客户" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.customerName || `客户 ${row.customerId}` }}</template>
            </el-table-column>
            <el-table-column label="活动主题" prop="subject" min-width="190" show-overflow-tooltip />
            <el-table-column label="活动类型" width="100" align="center">
              <template #default="{ row }">{{ optionLabel(activityTypeOptions, row.activityType) }}</template>
            </el-table-column>
            <el-table-column label="方向" width="95" align="center">
              <template #default="{ row }">{{ optionLabel(activityDirectionOptions, row.activityDirection) }}</template>
            </el-table-column>
            <el-table-column label="活动开始时间" width="160" align="center">
              <template #default="{ row }">{{ formatDateTime(row.activityStartAt) }}</template>
            </el-table-column>
            <el-table-column label="负责人" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ employeeLabel(row.ownerEmployeeId) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="optionTagType(activityStatusOptions, row.activityStatus)" size="small">
                  {{ optionLabel(activityStatusOptions, row.activityStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="下次跟进时间" width="160" align="center">
              <template #default="{ row }">{{ formatDateTime(row.nextFollowupAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="175" fixed="right" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="openActivityView(row)">查看</el-button>
                <el-button
                  v-if="row.activityStatus === 'NORMAL'"
                  v-hasPermi="['crm:customer:edit']"
                  link
                  type="primary"
                  @click="openActivityEdit(row)"
                >编辑</el-button>
                <el-button
                  v-if="row.activityStatus === 'NORMAL'"
                  v-hasPermi="['crm:customer:edit']"
                  link
                  type="danger"
                  @click="openVoidDialog(row)"
                >作废</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-wrap">
            <el-pagination
              :current-page="actQuery.pageNum"
              :page-size="actQuery.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              :total="actTotal"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="handleActSizeChange"
              @current-change="handleActPageChange"
            />
          </div>
        </el-card>
      </el-tab-pane>

      <!-- ============================ 客户时间线 ============================ -->
      <el-tab-pane label="客户时间线" name="timeline">
        <el-card shadow="never" class="search-card">
          <div class="timeline-toolbar">
            <span class="toolbar-label">选择客户：</span>
            <el-select
              :model-value="timelineCustomerId"
              filterable
              remote
              clearable
              :remote-method="searchCustomerOptions"
              :loading="customerOptionsLoading"
              placeholder="搜索并选择客户查看时间线"
              style="width: 320px"
              @update:model-value="onTimelineCustomerChange"
            >
              <el-option v-for="opt in customerOptionPool" :key="opt.id" :label="opt.label" :value="opt.id" />
            </el-select>
            <BzButton variant="primary" :loading="timelineLoading" :disabled="timelineCustomerId === ''" @click="refreshTimeline">
              刷新时间线
            </BzButton>
            <span v-if="timelineCustomerId !== '' && !timelineLoading && !timelineError" class="toolbar-count">
              共 {{ timelineItems.length }} 条记录
            </span>
          </div>
        </el-card>

        <el-card shadow="never" class="table-card">
          <el-alert
            v-if="timelineError"
            :title="timelineError"
            :type="timelineCustomerId === '' ? 'info' : 'error'"
            show-icon
            :closable="false"
            class="page-alert"
          />

          <div v-loading="timelineLoading" class="timeline-body">
            <el-empty
              v-if="timelineCustomerId === ''"
              description="请选择客户查看跟进计划与跟进活动时间线"
            />
            <el-empty
              v-else-if="!timelineLoading && !timelineError && timelineItems.length === 0"
              description="该客户暂无跟进记录"
            />

            <el-timeline v-if="timelineItems.length > 0">
              <el-timeline-item
                v-for="(item, index) in timelineItems"
                :key="timelineItemKey(item, index)"
                :timestamp="formatDateTime(item.occurredAt)"
                placement="top"
                :type="timelineIsPlan(item) ? 'primary' : 'success'"
              >
                <el-card shadow="never" class="timeline-card">
                  <div class="timeline-head">
                    <el-tag size="small" :type="timelineIsPlan(item) ? 'primary' : 'success'">
                      {{ timelineIsPlan(item) ? '跟进计划' : '跟进活动' }}
                    </el-tag>
                    <span class="timeline-title">{{ timelineTitle(item) }}</span>
                    <el-tag size="small" :type="timelineStatusTagType(item)">
                      {{ timelineStatusLabel(item) }}
                    </el-tag>
                    <el-tag
                      v-if="item.plan && item.plan.overdue"
                      size="small"
                      type="danger"
                      effect="plain"
                    >已逾期</el-tag>
                  </div>
                  <div v-if="timelineContent(item)" class="timeline-content">{{ timelineContent(item) }}</div>
                  <div v-if="timelineReason(item)" class="timeline-reason">{{ timelineReason(item) }}</div>
                  <div class="timeline-meta">
                    <span>类型：{{ timelineTypeLabel(item) }}</span>
                    <span>负责人：{{ timelineOwnerLabel(item) }}</span>
                    <span>{{ timelineSecondaryTime(item) }}</span>
                  </div>
                </el-card>
              </el-timeline-item>
            </el-timeline>
          </div>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- ============================ 计划抽屉 ============================ -->
    <el-drawer
      v-model="planDrawerVisible"
      :title="planDrawerTitle"
      size="760px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <div v-loading="planDrawerLoading" class="drawer-body">
        <el-alert
          v-if="planDrawerError"
          :title="planDrawerError"
          type="error"
          show-icon
          :closable="false"
          class="page-alert"
        />
        <el-alert
          v-if="planDrawerMode === 'create'"
          title="新建计划初始状态为「待处理」；保存后可通过列表操作进行开始、完成或取消。"
          type="info"
          show-icon
          :closable="false"
          class="page-alert"
        />

        <el-form :model="planForm" label-width="110px" :disabled="planViewMode" @submit.prevent>
          <el-divider content-position="left">基本信息</el-divider>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="客户" required>
                <el-select
                  :model-value="planForm.customerId"
                  filterable
                  remote
                  :clearable="planDrawerMode === 'create'"
                  :disabled="planDrawerMode !== 'create'"
                  :remote-method="searchCustomerOptions"
                  :loading="customerOptionsLoading"
                  placeholder="搜索并选择客户"
                  style="width: 100%"
                  @update:model-value="onPlanCustomerChange"
                >
                  <el-option v-for="opt in customerOptionPool" :key="opt.id" :label="opt.label" :value="opt.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="联系人">
                <el-select
                  v-model="planForm.contactId"
                  placeholder="请选择联系人（可选）"
                  clearable
                  filterable
                  :loading="planContactLoading"
                  :disabled="planForm.customerId === ''"
                  style="width: 100%"
                >
                  <el-option
                    v-for="opt in planContactOptions"
                    :key="opt.id"
                    :label="opt.contactName + (opt.isPrimary === 1 ? '（主要联系人）' : '')"
                    :value="opt.id"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="计划类型" required>
                <el-select v-model="planForm.planType" placeholder="请选择计划类型" clearable style="width: 100%">
                  <el-option v-for="opt in planTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="优先级">
                <el-select v-model="planForm.priority" placeholder="请选择优先级" clearable style="width: 100%">
                  <el-option v-for="opt in priorityOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="计划标题" required>
                <el-input v-model="planForm.planTitle" maxlength="200" placeholder="请输入计划标题" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="计划开始时间" required>
                <el-date-picker
                  v-model="planForm.plannedStartAt"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  placeholder="选择计划开始时间"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="计划结束时间">
                <el-date-picker
                  v-model="planForm.plannedEndAt"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  placeholder="选择计划结束时间（可选）"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="负责人" required>
                <EmployeeSelect
                  :model-value="planForm.ownerEmployeeId || null"
                  :fallback-label="employeeLabel(planForm.ownerEmployeeId)"
                  placeholder="搜索并选择负责人"
                  @update:model-value="onPlanOwnerChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="所属部门">
                <DepartmentSelect
                  :model-value="planForm.deptId || null"
                  :fallback-label="deptLabel(planForm.deptId)"
                  placeholder="请选择所属部门"
                  @update:model-value="onPlanDeptChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="开启提醒">
                <el-switch
                  v-model="planForm.remindEnabled"
                  :active-value="1"
                  :inactive-value="0"
                  active-text="是"
                  inactive-text="否"
                  @change="onPlanRemindChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="提醒时间">
                <el-date-picker
                  v-model="planForm.remindAt"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  :disabled="planViewMode || planForm.remindEnabled !== 1"
                  placeholder="选择提醒时间（可选）"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">计划内容</el-divider>
          <el-form-item label="计划内容">
            <el-input
              v-model="planForm.planContent"
              type="textarea"
              :rows="4"
              placeholder="请输入计划内容"
            />
          </el-form-item>
          <el-form-item label="备注">
            <el-input
              v-model="planForm.remarks"
              type="textarea"
              :rows="2"
              maxlength="1000"
              show-word-limit
              placeholder="请输入备注"
            />
          </el-form-item>
          <el-form-item v-if="planViewMode && planForm.sourceActivityId" label="来源活动">
            <span>活动 {{ planForm.sourceActivityId }}</span>
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <template v-if="planViewMode">
          <BzButton @click="planDrawerVisible = false">关闭</BzButton>
        </template>
        <template v-else>
          <BzButton @click="planDrawerVisible = false">取消</BzButton>
          <BzButton
            variant="primary"
            :loading="planDrawerSubmitting"
            :disabled="planDrawerLoading"
            @click="submitPlanForm"
          >保存</BzButton>
        </template>
      </template>
    </el-drawer>

    <!-- ============================ 完成计划对话框 ============================ -->
    <el-dialog
      v-model="completeDialogVisible"
      title="完成跟进计划"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-alert
        v-if="completeDialogError"
        :title="completeDialogError"
        type="error"
        show-icon
        :closable="false"
        class="page-alert"
      />
      <el-form label-width="110px" @submit.prevent>
        <el-form-item label="计划标题">
          <span>{{ completeTarget?.planTitle ?? '—' }}</span>
        </el-form-item>
        <el-form-item label="关联已有活动">
          <el-select
            v-model="completeActivityId"
            placeholder="可选：选择本计划下的正常活动进行关联"
            clearable
            filterable
            :loading="completeDialogLoading"
            style="width: 100%"
          >
            <el-option
              v-for="opt in completeActivityOptions"
              :key="opt.id"
              :label="`${opt.activityNo || '活动'} - ${opt.subject || ''}`"
              :value="opt.id"
            />
          </el-select>
          <div class="form-hint">
            不选择时直接完成：要求该计划下已存在正常（未作废）的关联活动，否则后端将拒绝完成。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="goCreateActivityFromComplete">去新增活动</BzButton>
        <BzButton @click="completeDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="completeDialogSubmitting" @click="submitCompletePlan">
          确认完成
        </BzButton>
      </template>
    </el-dialog>

    <!-- ============================ 取消计划对话框 ============================ -->
    <el-dialog
      v-model="cancelDialogVisible"
      title="取消跟进计划"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-alert
        v-if="cancelDialogError"
        :title="cancelDialogError"
        type="error"
        show-icon
        :closable="false"
        class="page-alert"
      />
      <el-form label-width="100px" @submit.prevent>
        <el-form-item label="计划标题">
          <span>{{ cancelTarget?.planTitle ?? '—' }}</span>
        </el-form-item>
        <el-form-item label="取消原因" required>
          <el-input
            v-model="cancelReason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请填写取消原因（必填）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="cancelDialogVisible = false">返回</BzButton>
        <BzButton variant="primary" :loading="cancelDialogSubmitting" @click="submitCancelPlan">确认取消计划</BzButton>
      </template>
    </el-dialog>

    <!-- ============================ 活动抽屉 ============================ -->
    <el-drawer
      v-model="actDrawerVisible"
      :title="actDrawerTitle"
      size="880px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <div v-loading="actDrawerLoading" class="drawer-body">
        <el-alert
          v-if="actDrawerError"
          :title="actDrawerError"
          type="error"
          show-icon
          :closable="false"
          class="page-alert"
        />

        <el-form :model="actForm" label-width="110px" :disabled="actViewMode" @submit.prevent>
          <el-divider content-position="left">基本信息</el-divider>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="客户" required>
                <el-select
                  :model-value="actForm.customerId"
                  filterable
                  remote
                  :clearable="actDrawerMode === 'create'"
                  :disabled="actDrawerMode !== 'create'"
                  :remote-method="searchCustomerOptions"
                  :loading="customerOptionsLoading"
                  placeholder="搜索并选择客户"
                  style="width: 100%"
                  @update:model-value="onActivityCustomerChange"
                >
                  <el-option v-for="opt in customerOptionPool" :key="opt.id" :label="opt.label" :value="opt.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="关联计划">
                <el-select
                  :model-value="actForm.followupPlanId"
                  clearable
                  filterable
                  :loading="actPlanOptionsLoading"
                  :disabled="actForm.customerId === ''"
                  placeholder="请选择关联计划（可选）"
                  style="width: 100%"
                  @update:model-value="onActivityPlanChange"
                >
                  <el-option
                    v-for="opt in actPlanOptions"
                    :key="opt.id"
                    :label="`${opt.planNo ? opt.planNo + ' - ' : ''}${opt.planTitle}`"
                    :value="opt.id"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="活动类型" required>
                <el-select v-model="actForm.activityType" placeholder="请选择活动类型" clearable style="width: 100%">
                  <el-option v-for="opt in activityTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="活动方向">
                <el-select v-model="actForm.activityDirection" placeholder="请选择活动方向" clearable style="width: 100%">
                  <el-option v-for="opt in activityDirectionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="活动主题" required>
                <el-input v-model="actForm.subject" maxlength="200" placeholder="请输入活动主题" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="活动开始时间" required>
                <el-date-picker
                  v-model="actForm.activityStartAt"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  placeholder="选择活动开始时间"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="活动结束时间">
                <el-date-picker
                  v-model="actForm.activityEndAt"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  placeholder="选择活动结束时间（可选）"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="活动时长(分钟)">
                <el-input-number
                  v-model="actForm.durationMinutes"
                  :min="0"
                  :step="15"
                  :precision="0"
                  :controls="false"
                  placeholder="请输入时长（分钟）"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="活动地点">
                <el-input v-model="actForm.activityLocation" maxlength="255" placeholder="请输入活动地点" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="负责人" required>
                <EmployeeSelect
                  :model-value="actForm.ownerEmployeeId || null"
                  :disabled="actViewMode"
                  :fallback-label="employeeLabel(actForm.ownerEmployeeId)"
                  placeholder="搜索并选择负责人"
                  @update:model-value="onActOwnerChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="所属部门">
                <DepartmentSelect
                  :model-value="actForm.deptId || null"
                  :disabled="actViewMode"
                  :fallback-label="deptLabel(actForm.deptId)"
                  placeholder="请选择所属部门"
                  @update:model-value="onActDeptChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="下次跟进时间">
                <el-date-picker
                  v-model="actForm.nextFollowupAt"
                  type="datetime"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  placeholder="选择下次跟进时间（可选）"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">活动内容</el-divider>
          <el-form-item label="活动内容" required>
            <el-input
              v-model="actForm.activityContent"
              type="textarea"
              :rows="3"
              placeholder="请输入活动内容"
            />
          </el-form-item>
          <el-form-item label="活动结果">
            <el-input
              v-model="actForm.activityResult"
              type="textarea"
              :rows="2"
              placeholder="请输入活动结果"
            />
          </el-form-item>
          <el-form-item label="下次行动">
            <el-input
              v-model="actForm.nextAction"
              type="textarea"
              :rows="2"
              maxlength="500"
              show-word-limit
              placeholder="请输入下次行动"
            />
          </el-form-item>

          <el-divider content-position="left">参与联系人</el-divider>
          <div v-if="!actViewMode" class="tab-toolbar">
            <el-button type="primary" size="small" @click="addActivityContactRow">添加联系人</el-button>
          </div>
          <el-table :data="actForm.contacts" border size="small" row-key="rowKey" empty-text="未选择参与联系人">
            <el-table-column label="联系人" min-width="200">
              <template #default="{ row }">
                <el-select
                  v-model="row.contactId"
                  placeholder="请选择联系人"
                  filterable
                  clearable
                  :loading="actContactOptionsLoading"
                  :disabled="actViewMode || actForm.customerId === ''"
                  style="width: 100%"
                >
                  <el-option
                    v-for="opt in actContactOptions"
                    :key="opt.id"
                    :label="opt.contactName + (opt.isPrimary === 1 ? '（主要联系人）' : '')"
                    :value="opt.id"
                  />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="参与角色" width="160">
              <template #default="{ row }">
                <el-select
                  v-model="row.participantRole"
                  placeholder="请选择角色"
                  :disabled="actViewMode"
                  style="width: 100%"
                >
                  <el-option
                    v-for="opt in activityContactRoleOptions"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="主要联系人" width="110" align="center">
              <template #default="{ row }">
                <el-switch
                  :model-value="row.isPrimary"
                  :active-value="1"
                  :inactive-value="0"
                  :disabled="actViewMode"
                  @update:model-value="onActivityContactPrimaryChange(row, $event)"
                />
              </template>
            </el-table-column>
            <el-table-column v-if="!actViewMode" label="操作" width="80" align="center">
              <template #default="{ row }">
                <el-button link type="danger" @click="removeActivityContactRow(row)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-divider content-position="left">参与员工</el-divider>
          <div v-if="!actViewMode" class="tab-toolbar">
            <el-button type="primary" size="small" @click="addActivityEmployeeRow">添加员工</el-button>
          </div>
          <el-table :data="actForm.employees" border size="small" row-key="rowKey" empty-text="未选择参与员工">
            <el-table-column label="员工" min-width="240">
              <template #default="{ row }">
                <EmployeeSelect
                  :model-value="row.employeeId || null"
                  :disabled="actViewMode"
                  :fallback-label="employeeLabel(row.employeeId)"
                  placeholder="搜索并选择员工"
                  @update:model-value="onActivityEmployeeChange(row, $event)"
                />
              </template>
            </el-table-column>
            <el-table-column label="参与角色" width="180">
              <template #default="{ row }">
                <el-select
                  v-model="row.participantRole"
                  placeholder="请选择角色"
                  :disabled="actViewMode"
                  style="width: 100%"
                >
                  <el-option
                    v-for="opt in activityEmployeeRoleOptions"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column v-if="!actViewMode" label="操作" width="80" align="center">
              <template #default="{ row }">
                <el-button link type="danger" @click="removeActivityEmployeeRow(row)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-form>
      </div>
      <template #footer>
        <template v-if="actViewMode">
          <BzButton @click="actDrawerVisible = false">关闭</BzButton>
        </template>
        <template v-else>
          <BzButton @click="actDrawerVisible = false">取消</BzButton>
          <BzButton
            variant="primary"
            :loading="actDrawerSubmitting"
            :disabled="actDrawerLoading"
            @click="submitActivityForm"
          >保存</BzButton>
        </template>
      </template>
    </el-drawer>

    <!-- ============================ 作废活动对话框 ============================ -->
    <el-dialog
      v-model="voidDialogVisible"
      title="作废跟进活动"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-alert
        v-if="voidDialogError"
        :title="voidDialogError"
        type="error"
        show-icon
        :closable="false"
        class="page-alert"
      />
      <el-form label-width="100px" @submit.prevent>
        <el-form-item label="活动主题">
          <span>{{ voidTarget?.subject ?? '—' }}</span>
        </el-form-item>
        <el-form-item label="作废原因" required>
          <el-input
            v-model="voidReason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请填写作废原因（必填）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="voidDialogVisible = false">返回</BzButton>
        <BzButton variant="danger" :loading="voidDialogSubmitting" @click="submitVoidActivity">确认作废</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.followup-page {
  padding: 12px;
}

.followup-tabs :deep(.el-tabs__header) {
  margin-bottom: 10px;
}

.search-card {
  margin-bottom: 10px;
}

.search-card :deep(.el-form-item) {
  margin-bottom: 8px;
}

.table-toolbar,
.tab-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.page-alert {
  margin-bottom: 10px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.overdue-tag {
  margin-left: 4px;
}

.drawer-body {
  min-height: 200px;
}

.timeline-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.toolbar-label {
  font-size: 13px;
  color: #606266;
}

.toolbar-count {
  font-size: 12px;
  color: #909399;
}

.timeline-body {
  min-height: 160px;
}

.timeline-card {
  border-radius: 4px;
}

.timeline-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}

.timeline-title {
  font-weight: 600;
  color: #303133;
}

.timeline-content {
  margin-top: 8px;
  color: #606266;
  font-size: 13px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}

.timeline-reason {
  margin-top: 6px;
  color: #f56c6c;
  font-size: 12px;
}

.timeline-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 8px;
  color: #909399;
  font-size: 12px;
}

.field-hint,
.form-hint {
  color: #909399;
  font-size: 12px;
  line-height: 1.5;
}

.form-hint {
  margin-top: 4px;
}
</style>
