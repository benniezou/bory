<script setup lang="ts" name="CrmServiceTicket" >
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormItemRule,
  type FormRules
} from 'element-plus'
import { ArrowDown } from '@element-plus/icons-vue'

import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import DepartmentSelect from '@/components/gad/common/selector/DepartmentSelect.vue'
import EmployeeSelect from '@/components/gad/common/selector/EmployeeSelect.vue'
import RemoteSelect from '@/components/gad/common/selector/RemoteSelect.vue'

import {
  acceptServiceTicket,
  assignServiceTicket,
  closeServiceTicket,
  createServiceTicket,
  crmCustomerSelectorLoader,
  feedbackServiceTicket,
  getServiceTicket,
  listCustomerContacts,
  listServiceTickets,
  processServiceTicket,
  reopenServiceTicket,
  resolveServiceTicket,
  updateServiceTicket
} from '@/api/crm/service'
import {
  SERVICE_PROBLEM_CATEGORY_OPTIONS,
  SERVICE_PROBLEM_PRIORITY_OPTIONS,
  SERVICE_PROCESS_TYPE_OPTIONS,
  SERVICE_SATISFACTION_LEVEL_OPTIONS,
  SERVICE_TICKET_ACTION_LABELS,
  SERVICE_TICKET_STATUS_OPTIONS,
  SERVICE_TICKET_TYPE_OPTIONS,
  isServiceTicketEditable,
  serviceActionsForStatus,
  serviceDictLabel,
  serviceFlagLabel,
  serviceOptionLabel,
  servicePriorityTagType,
  serviceSatisfactionTagType,
  serviceTicketStatusTagType,
  type ServiceAcceptPayload,
  type ServiceAssignPayload,
  type ServiceCustomerContactVO,
  type ServiceOption,
  type ServiceProcessPayload,
  type ServiceResolvePayload,
  type ServiceTicketActionCode,
  type ServiceTicketDetailVO,
  type ServiceTicketItemInput,
  type ServiceTicketQuery,
  type ServiceTicketSavePayload,
  type ServiceTicketVO
} from '@/types/crm/service'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

/**
 * CRM-07 客户服务（服务单）列表页。
 *
 * 对应后端 CrmServiceController（基路径 `/crm/service`）：
 * - 列表/详情：crm:service:list
 * - 新建/修改/受理/处理/解决/关闭/重开/反馈：crm:service:process
 * - 分派：crm:service:assign
 * - 仅 PENDING（待受理）状态可编辑；状态动作按后端状态机与权限共同显隐，原因类字段必填校验。
 * - 客户选择器复用本模块封装的 /crm/customer 接口；员工/部门选择使用公共 EmployeeSelect/DepartmentSelect。
 */

const PERM = {
  list: 'crm:service:list',
  process: 'crm:service:process',
  assign: 'crm:service:assign'
} as const

const {
  crm_service_ticket_type: ticketTypeDict,
  crm_service_problem_category: problemCategoryDict,
  crm_service_problem_priority: problemPriorityDict,
  crm_service_ticket_status: ticketStatusDict,
  crm_service_process_type: processTypeDict
} = useDict(
  'crm_service_ticket_type',
  'crm_service_problem_category',
  'crm_service_problem_priority',
  'crm_service_ticket_status',
  'crm_service_process_type'
)

function hasPerm(code: string): boolean {
  return checkPermi([code])
}

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId ? `${normalized.message}（traceId: ${normalized.traceId}）` : normalized.message
}

/** 公共选择器回调值可能是 Id | Id[] | null，这里统一归一化为单个字符串 ID */
function normalizeSingleId(value: unknown): string | null {
  if (value === null || value === undefined) return null
  if (Array.isArray(value)) {
    return value.length > 0 ? String(value[0]) : null
  }
  const text = String(value).trim()
  return text === '' ? null : text
}

function dictDerivedOptions(
  dictRef: { value?: Array<{ label?: string; value?: string }> } | undefined,
  fallback: ServiceOption[]
): ServiceOption[] {
  const dictItems = dictRef?.value || []
  const mapped: ServiceOption[] = []
  dictItems.forEach((item) => {
    if (!item || item.value === undefined || item.value === null) return
    const value = String(item.value)
    if (value === '') return
    mapped.push({ value, label: item.label ? String(item.label) : value })
  })
  return mapped.length > 0 ? mapped : fallback
}

const ticketTypeOptions = computed(() =>
  dictDerivedOptions(ticketTypeDict, SERVICE_TICKET_TYPE_OPTIONS)
)
const problemCategoryOptions = computed(() =>
  dictDerivedOptions(problemCategoryDict, SERVICE_PROBLEM_CATEGORY_OPTIONS)
)
const problemPriorityOptions = computed(() =>
  dictDerivedOptions(problemPriorityDict, SERVICE_PROBLEM_PRIORITY_OPTIONS)
)
const ticketStatusOptions = computed(() =>
  dictDerivedOptions(ticketStatusDict, SERVICE_TICKET_STATUS_OPTIONS)
)
const processTypeOptions = computed(() =>
  dictDerivedOptions(processTypeDict, SERVICE_PROCESS_TYPE_OPTIONS)
)
const satisfactionLevelOptions = computed(() => SERVICE_SATISFACTION_LEVEL_OPTIONS)

function ticketTypeLabel(value?: string | null): string {
  return serviceDictLabel(ticketTypeDict.value, 'crm_service_ticket_type', value)
}
function problemCategoryLabel(value?: string | null): string {
  return serviceDictLabel(problemCategoryDict.value, 'crm_service_problem_category', value)
}
function problemPriorityLabel(value?: string | null): string {
  return serviceDictLabel(problemPriorityDict.value, 'crm_service_problem_priority', value)
}
function ticketStatusLabel(value?: string | null): string {
  return serviceDictLabel(ticketStatusDict.value, 'crm_service_ticket_status', value)
}
function processTypeLabel(value?: string | null): string {
  return serviceDictLabel(processTypeDict.value, 'crm_service_process_type', value)
}
function satisfactionLevelLabel(value?: string | null): string {
  return serviceOptionLabel(SERVICE_SATISFACTION_LEVEL_OPTIONS, value)
}

function orDash(value?: string | number | null): string {
  if (value === null || value === undefined) return '—'
  const text = String(value).trim()
  return text === '' ? '—' : text
}

function formatQuantity(value?: string | number | null, unit?: string | null): string {
  if (value === null || value === undefined || value === '') return '—'
  return unit ? `${value} ${unit}` : String(value)
}

function toDateTimeValue(value?: string | null): string {
  if (!value) return ''
  const formatted = formatDateTime(value)
  return formatted === '—' ? '' : formatted
}

function actionPermission(action: ServiceTicketActionCode): string {
  return action === 'ASSIGN' ? PERM.assign : PERM.process
}

function allowedActions(ticket: ServiceTicketVO | null | undefined): ServiceTicketActionCode[] {
  if (!ticket) return []
  return serviceActionsForStatus(ticket.ticketStatus).filter((action) =>
    hasPerm(actionPermission(action))
  )
}

function canEdit(ticket: ServiceTicketVO | null | undefined): boolean {
  return !!ticket && hasPerm(PERM.process) && isServiceTicketEditable(ticket.ticketStatus)
}

function actionButtonType(
  action: ServiceTicketActionCode
): 'primary' | 'success' | 'warning' | 'danger' | 'info' {
  switch (action) {
    case 'ACCEPT':
    case 'ASSIGN':
    case 'PROCESS':
      return 'primary'
    case 'RESOLVE':
    case 'FEEDBACK':
      return 'success'
    case 'CLOSE':
      return 'warning'
    case 'REOPEN':
      return 'danger'
    default:
      return 'info'
  }
}

/* ==================== 列表查询 ==================== */

interface TicketQueryForm {
  ticketNo: string
  ticketTitle: string
  customerId: string | null
  ticketType: string
  problemPriority: string
  ticketStatus: string
  responsibleEmployeeId: string | null
}

const query = reactive<TicketQueryForm>({
  ticketNo: '',
  ticketTitle: '',
  customerId: null,
  ticketType: '',
  problemPriority: '',
  ticketStatus: '',
  responsibleEmployeeId: null
})

const receivedRange = ref<string[]>([])

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const rows = ref<ServiceTicketVO[]>([])
const listLoading = ref(false)
let listSeq = 0

function buildListQuery(): ServiceTicketQuery {
  const range = receivedRange.value || []
  const start = range[0]
  const end = range[1]
  return {
    pageNum: pagination.pageNum,
    pageSize: pagination.pageSize,
    ticketNo: query.ticketNo.trim() || undefined,
    ticketTitle: query.ticketTitle.trim() || undefined,
    customerId: query.customerId || undefined,
    ticketType: query.ticketType || undefined,
    problemPriority: query.problemPriority || undefined,
    ticketStatus: query.ticketStatus || undefined,
    responsibleEmployeeId: query.responsibleEmployeeId || undefined,
    receivedFrom: start ? `${start} 00:00:00` : undefined,
    receivedTo: end ? `${end} 23:59:59` : undefined
  }
}

async function loadList(): Promise<void> {
  if (!hasPerm(PERM.list)) {
    rows.value = []
    pagination.total = 0
    return
  }
  const seq = ++listSeq
  listLoading.value = true
  try {
    const page = await listServiceTickets(buildListQuery())
    if (seq !== listSeq) return
    rows.value = page.rows
    pagination.total = page.total
  } catch (error) {
    if (seq !== listSeq) return
    rows.value = []
    pagination.total = 0
    ElMessage.error(`服务单列表加载失败：${errorMessage(error)}`)
  } finally {
    if (seq === listSeq) listLoading.value = false
  }
}

function handleQuery(): void {
  pagination.pageNum = 1
  void loadList()
}

function resetQuery(): void {
  query.ticketNo = ''
  query.ticketTitle = ''
  query.customerId = null
  query.ticketType = ''
  query.problemPriority = ''
  query.ticketStatus = ''
  query.responsibleEmployeeId = null
  receivedRange.value = []
  pagination.pageNum = 1
  void loadList()
}

function handleQueryCustomerChange(value: unknown): void {
  query.customerId = normalizeSingleId(value)
}

function handleQueryResponsibleChange(value: unknown): void {
  query.responsibleEmployeeId = normalizeSingleId(value)
}

function handlePageChange(page: number): void {
  pagination.pageNum = Math.max(1, page)
  void loadList()
}

function handleSizeChange(size: number): void {
  pagination.pageSize = Math.max(1, size)
  pagination.pageNum = 1
  void loadList()
}

/* ==================== 详情抽屉 ==================== */

function emptyDetail(): ServiceTicketDetailVO {
  return { ticket: null, items: [], assignments: [], processes: [], feedbacks: [] }
}

const detailVisible = ref(false)
const detailLoading = ref(false)
const detailId = ref<string | null>(null)
const detail = ref<ServiceTicketDetailVO>(emptyDetail())
const detailActiveTab = ref('basic')
const detailContacts = ref<ServiceCustomerContactVO[]>([])
let detailSeq = 0
let detailContactsSeq = 0

const detailTicket = computed(() => detail.value.ticket)
const detailActions = computed(() => allowedActions(detail.value.ticket))
const detailDrawerTitle = computed(() =>
  detailTicket.value?.ticketNo ? `服务单详情 · ${detailTicket.value.ticketNo}` : '服务单详情'
)

function openDetail(row: ServiceTicketVO): void {
  if (!hasPerm(PERM.list)) {
    ElMessage.warning('当前用户没有查看服务单详情的权限')
    return
  }
  detailId.value = row.id
  detail.value = emptyDetail()
  detailActiveTab.value = 'basic'
  detailContacts.value = []
  detailContactsSeq++
  detailVisible.value = true
  void loadDetail(row.id)
}

async function loadDetail(id: string): Promise<void> {
  const seq = ++detailSeq
  detailLoading.value = true
  try {
    const data = await getServiceTicket(id)
    if (seq !== detailSeq) return
    detail.value = data
    const customerId = data.ticket?.customerId
    if (customerId) void loadDetailContacts(String(customerId))
  } catch (error) {
    if (seq !== detailSeq) return
    detail.value = emptyDetail()
    detailVisible.value = false
    ElMessage.error(`服务单详情加载失败：${errorMessage(error)}`)
  } finally {
    if (seq === detailSeq) detailLoading.value = false
  }
}

async function loadDetailContacts(customerId: string): Promise<void> {
  const seq = ++detailContactsSeq
  try {
    const list = await listCustomerContacts(customerId)
    if (seq !== detailContactsSeq) return
    detailContacts.value = list
  } catch (error) {
    if (seq !== detailContactsSeq) return
    detailContacts.value = []
    console.warn('[crm/service] 客户联系人加载失败', error)
  }
}

function handleDetailClosed(): void {
  detailSeq++
  detailContactsSeq++
  detailId.value = null
  detailLoading.value = false
  detail.value = emptyDetail()
  detailContacts.value = []
}

function detailContactName(contactId?: string | null): string {
  if (!contactId) return '—'
  const hit = detailContacts.value.find(
    (item: ServiceCustomerContactVO) => item.id === String(contactId)
  )
  return hit?.contactName || String(contactId)
}

/* ==================== 状态动作弹窗 ==================== */

interface ActionFormModel {
  responsibleEmployeeId: string | null
  deptId: string | null
  reason: string
  toEmployeeId: string | null
  toDeptId: string | null
  assignmentReason: string
  processType: string
  processTitle: string
  processContent: string
  investigationResult: string
  solutionContent: string
  isCustomerVisible: boolean
  nextFollowupAt: string
  processEmployeeId: string | null
  resolveContent: string
  closeReason: string
  reopenReason: string
  customerConfirmed: boolean
  satisfactionScore: number | null
  satisfactionLevel: string
  feedbackContent: string
  feedbackContactId: string | null
  feedbackAt: string
  needFollowup: boolean
  followupAt: string
}

function createActionForm(): ActionFormModel {
  return {
    responsibleEmployeeId: null,
    deptId: null,
    reason: '',
    toEmployeeId: null,
    toDeptId: null,
    assignmentReason: '',
    processType: 'OTHER',
    processTitle: '',
    processContent: '',
    investigationResult: '',
    solutionContent: '',
    isCustomerVisible: false,
    nextFollowupAt: '',
    processEmployeeId: null,
    resolveContent: '',
    closeReason: '',
    reopenReason: '',
    customerConfirmed: false,
    satisfactionScore: null,
    satisfactionLevel: '',
    feedbackContent: '',
    feedbackContactId: null,
    feedbackAt: '',
    needFollowup: false,
    followupAt: ''
  }
}

const actionVisible = ref(false)
const actionSubmitting = ref(false)
const actionCode = ref<ServiceTicketActionCode | ''>('')
const actionTicket = ref<ServiceTicketVO | null>(null)
const actionFormRef = ref<FormInstance>()
const actionForm = reactive<ActionFormModel>(createActionForm())
const actionContacts = ref<ServiceCustomerContactVO[]>([])
const actionContactsLoading = ref(false)
let actionContactsSeq = 0

function handleActionResponsibleChange(value: unknown): void {
  actionForm.responsibleEmployeeId = normalizeSingleId(value)
}

function handleActionDeptChange(value: unknown): void {
  actionForm.deptId = normalizeSingleId(value)
}

function handleActionToEmployeeChange(value: unknown): void {
  actionForm.toEmployeeId = normalizeSingleId(value)
}

function handleActionToDeptChange(value: unknown): void {
  actionForm.toDeptId = normalizeSingleId(value)
}

function handleActionProcessEmployeeChange(value: unknown): void {
  actionForm.processEmployeeId = normalizeSingleId(value)
}

function handleActionCustomerVisibleChange(value: unknown): void {
  actionForm.isCustomerVisible = value === true
}

function handleActionCustomerConfirmedChange(value: unknown): void {
  actionForm.customerConfirmed = value === true
}

function handleActionNeedFollowupChange(value: unknown): void {
  actionForm.needFollowup = value === true
}

function handleActionSatisfactionScoreChange(value: number | undefined | null): void {
  actionForm.satisfactionScore =
    value === null || value === undefined || !Number.isFinite(value) ? null : value
}

function actionCodeLabel(code: unknown): string {
  if (code === null || code === undefined || code === '') return ''
  const key = String(code) as ServiceTicketActionCode
  return SERVICE_TICKET_ACTION_LABELS[key] || String(code)
}

const actionDialogTitle = computed(() => {
  const label = actionCodeLabel(actionCode.value) || '服务单操作'
  const no = actionTicket.value?.ticketNo
  return no ? `${label} · ${no}` : label
})

const actionRules = computed<FormRules>(() => {
  switch (actionCode.value) {
    case 'ASSIGN':
      return {
        toEmployeeId: [{ required: true, message: '请选择被分派员工', trigger: 'change' }]
      }
    case 'PROCESS':
      return {
        processContent: [{ required: true, message: '请输入处理内容', trigger: 'blur' }]
      }
    case 'RESOLVE':
      return {
        resolveContent: [{ required: true, message: '请输入解决说明', trigger: 'blur' }]
      }
    case 'CLOSE':
      return {
        closeReason: [
          { required: true, message: '请输入关闭原因', trigger: 'blur' },
          { max: 1000, message: '关闭原因不能超过1000个字符', trigger: 'blur' }
        ]
      }
    case 'REOPEN':
      return {
        reopenReason: [
          { required: true, message: '请输入重新打开原因', trigger: 'blur' },
          { max: 1000, message: '重新打开原因不能超过1000个字符', trigger: 'blur' }
        ]
      }
    default:
      return {}
  }
})

const actionContactOptions = computed(() =>
  actionContacts.value.map((item: ServiceCustomerContactVO) => ({
    value: item.id,
    label: contactOptionLabel(item)
  }))
)

function contactOptionLabel(contact: ServiceCustomerContactVO): string {
  const name = contact.contactName || `联系人#${contact.id}`
  const extra = contact.mobile || contact.departmentName || ''
  return extra ? `${name}（${extra}）` : name
}

function handleAction(
  ticket: ServiceTicketVO | null | undefined,
  code: string | ServiceTicketActionCode
): void {
  if (!ticket) return
  const action = String(code) as ServiceTicketActionCode
  if (!SERVICE_TICKET_ACTION_LABELS[action]) return
  if (!hasPerm(actionPermission(action))) {
    ElMessage.warning('当前用户没有执行该操作的权限')
    return
  }
  if (!serviceActionsForStatus(ticket.ticketStatus).includes(action)) {
    ElMessage.warning('当前服务单状态不允许执行该操作')
    return
  }
  actionCode.value = action
  actionTicket.value = ticket
  Object.assign(actionForm, createActionForm())
  actionContacts.value = []
  actionContactsSeq++
  actionContactsLoading.value = false
  if (action === 'ACCEPT') {
    actionForm.responsibleEmployeeId = ticket.responsibleEmployeeId
      ? String(ticket.responsibleEmployeeId)
      : null
    actionForm.deptId = ticket.deptId ? String(ticket.deptId) : null
  } else if (action === 'PROCESS') {
    actionForm.processType = 'OTHER'
    actionForm.processEmployeeId = ticket.responsibleEmployeeId
      ? String(ticket.responsibleEmployeeId)
      : null
  } else if (action === 'FEEDBACK') {
    if (ticket.customerId) void loadActionContacts(String(ticket.customerId))
  }
  actionVisible.value = true
  nextTick(() => {
    actionFormRef.value?.clearValidate()
  })
}

async function loadActionContacts(customerId: string): Promise<void> {
  const seq = ++actionContactsSeq
  actionContactsLoading.value = true
  try {
    const list = await listCustomerContacts(customerId)
    if (seq !== actionContactsSeq) return
    actionContacts.value = list
  } catch (error) {
    if (seq !== actionContactsSeq) return
    actionContacts.value = []
    console.warn('[crm/service] 客户联系人加载失败', error)
  } finally {
    if (seq === actionContactsSeq) actionContactsLoading.value = false
  }
}

function handleActionBeforeClose(done: () => void): void {
  if (actionSubmitting.value) return
  done()
}

function handleActionClosed(): void {
  actionContactsSeq++
  actionContacts.value = []
  actionContactsLoading.value = false
  actionCode.value = ''
  actionTicket.value = null
  Object.assign(actionForm, createActionForm())
}

function handleRowCommand(row: ServiceTicketVO, command: string | number | object): void {
  handleAction(row, String(command))
}

function confirmText(action: ServiceTicketActionCode): string {
  switch (action) {
    case 'RESOLVE':
      return '提交处理结果后服务单将进入「已解决」状态，是否继续？'
    case 'CLOSE':
      return '关闭后服务单将不再进入处理流程，是否继续？'
    case 'REOPEN':
      return '重新打开后服务单将回到「处理中」状态，是否继续？'
    case 'FEEDBACK':
      return actionForm.customerConfirmed
        ? '客户已确认，记录反馈后服务单将转为「已解决」，是否继续？'
        : '客户未确认，记录反馈后服务单将进入「待客户反馈」，是否继续？'
    default:
      return ''
  }
}

async function submitAction(): Promise<void> {
  const formEl = actionFormRef.value
  const ticket = actionTicket.value
  const code = actionCode.value
  if (!formEl || !ticket || !code) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  const confirmMessage = confirmText(code)
  if (confirmMessage) {
    try {
      await ElMessageBox.confirm(confirmMessage, '确认操作', {
        type: 'warning',
        confirmButtonText: '确定',
        cancelButtonText: '取消'
      })
    } catch {
      return
    }
  }
  actionSubmitting.value = true
  try {
    if (code === 'ACCEPT') {
      const payload: ServiceAcceptPayload = {
        responsibleEmployeeId: actionForm.responsibleEmployeeId || null,
        deptId: actionForm.deptId || null,
        reason: actionForm.reason.trim() || null
      }
      await acceptServiceTicket(ticket.id, payload)
    } else if (code === 'ASSIGN') {
      const payload: ServiceAssignPayload = {
        toEmployeeId: actionForm.toEmployeeId || '',
        toDeptId: actionForm.toDeptId || null,
        assignmentReason: actionForm.assignmentReason.trim() || null
      }
      await assignServiceTicket(ticket.id, payload)
    } else if (code === 'PROCESS') {
      const payload: ServiceProcessPayload = {
        processType: actionForm.processType || null,
        processTitle: actionForm.processTitle.trim() || null,
        processContent: actionForm.processContent.trim(),
        investigationResult: actionForm.investigationResult.trim() || null,
        solutionContent: actionForm.solutionContent.trim() || null,
        isCustomerVisible: actionForm.isCustomerVisible ? 1 : 0,
        nextFollowupAt: actionForm.nextFollowupAt || null,
        processEmployeeId: actionForm.processEmployeeId || null
      }
      await processServiceTicket(ticket.id, payload)
    } else if (code === 'RESOLVE') {
      const payload: ServiceResolvePayload = {
        resolveContent: actionForm.resolveContent.trim(),
        investigationResult: actionForm.investigationResult.trim() || null,
        isCustomerVisible: actionForm.isCustomerVisible ? 1 : 0,
        nextFollowupAt: actionForm.nextFollowupAt || null
      }
      await resolveServiceTicket(ticket.id, payload)
    } else if (code === 'CLOSE') {
      await closeServiceTicket(ticket.id, { closeReason: actionForm.closeReason.trim() })
    } else if (code === 'REOPEN') {
      await reopenServiceTicket(ticket.id, { reopenReason: actionForm.reopenReason.trim() })
    } else if (code === 'FEEDBACK') {
      const score = actionForm.satisfactionScore
      await feedbackServiceTicket(ticket.id, {
        customerConfirmed: actionForm.customerConfirmed ? 1 : 0,
        satisfactionScore: score === null || Number.isNaN(score) ? null : score,
        satisfactionLevel: actionForm.satisfactionLevel || null,
        feedbackContent: actionForm.feedbackContent.trim() || null,
        feedbackContactId: actionForm.feedbackContactId || null,
        feedbackAt: actionForm.feedbackAt || null,
        needFollowup: actionForm.needFollowup ? 1 : 0,
        followupAt: actionForm.needFollowup ? actionForm.followupAt || null : null
      })
    }
    ElMessage.success(`${actionCodeLabel(code)}成功`)
    actionVisible.value = false
    await refreshAfterMutation(ticket.id)
  } catch (error) {
    ElMessage.error(`${actionCodeLabel(code)}失败：${errorMessage(error)}`)
  } finally {
    actionSubmitting.value = false
  }
}

async function refreshAfterMutation(ticketId?: string | null): Promise<void> {
  await loadList()
  if (detailVisible.value && detailId.value && (!ticketId || detailId.value === String(ticketId))) {
    await loadDetail(detailId.value)
  }
}

/* ==================== 新建 / 编辑抽屉 ==================== */

interface TicketItemForm {
  problemCategory: string
  productId: string
  productCode: string
  productName: string
  specification: string
  batchCode: string
  affectedQuantity: number | null
  affectedUnit: string
  problemDescription: string
  customerRequirement: string
}

interface TicketFormModel {
  customerId: string | null
  contactId: string | null
  ticketType: string
  problemCategory: string
  ticketTitle: string
  problemDescription: string
  customerRequirement: string
  complaintLevel: string
  problemPriority: string
  contractId: string
  productId: string
  salesOrderId: string
  batchCode: string
  customerFeedbackAt: string
  expectedFinishAt: string
  responsibleEmployeeId: string | null
  deptId: string | null
  isQualityIssue: boolean
  qmsIssueId: string
  erpReturnId: string
  erpRepairId: string
  remarks: string
  items: TicketItemForm[]
}

function createDefaultItem(): TicketItemForm {
  return {
    problemCategory: '',
    productId: '',
    productCode: '',
    productName: '',
    specification: '',
    batchCode: '',
    affectedQuantity: null,
    affectedUnit: '',
    problemDescription: '',
    customerRequirement: ''
  }
}

function createTicketForm(): TicketFormModel {
  return {
    customerId: null,
    contactId: null,
    ticketType: '',
    problemCategory: '',
    ticketTitle: '',
    problemDescription: '',
    customerRequirement: '',
    complaintLevel: '',
    problemPriority: 'NORMAL',
    contractId: '',
    productId: '',
    salesOrderId: '',
    batchCode: '',
    customerFeedbackAt: '',
    expectedFinishAt: '',
    responsibleEmployeeId: null,
    deptId: null,
    isQualityIssue: false,
    qmsIssueId: '',
    erpReturnId: '',
    erpRepairId: '',
    remarks: '',
    items: [createDefaultItem()]
  }
}

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const formTicketId = ref<string | null>(null)
const formVersion = ref<number | null>(null)
const formLoading = ref(false)
const formSubmitting = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<TicketFormModel>(createTicketForm())
const formCustomerName = ref('')
const formContacts = ref<ServiceCustomerContactVO[]>([])
const formContactsLoading = ref(false)
let formContactsSeq = 0
let formLoadSeq = 0

const formDrawerTitle = computed(() => (formMode.value === 'edit' ? '编辑服务单' : '新建服务单'))

function optionalDigitsValidator(
  label: string
): (rule: unknown, value: string | undefined, callback: (error?: string | Error) => void) => void {
  return (
    _rule: unknown,
    value: string | undefined,
    callback: (error?: string | Error) => void
  ): void => {
    const text = (value ?? '').trim()
    if (text !== '' && !/^\d+$/.test(text)) {
      callback(new Error(`${label}必须为数字`))
      return
    }
    callback()
  }
}

const formRules: FormRules = {
  customerId: [{ required: true, message: '请选择客户', trigger: 'change' }],
  ticketType: [{ required: true, message: '请选择服务类型', trigger: 'change' }],
  ticketTitle: [
    { required: true, message: '请输入问题标题', trigger: 'blur' },
    { max: 200, message: '问题标题不能超过200个字符', trigger: 'blur' }
  ],
  responsibleEmployeeId: [{ required: true, message: '请选择服务单负责人', trigger: 'change' }],
  complaintLevel: [{ max: 24, message: '投诉等级不能超过24个字符', trigger: 'blur' }],
  batchCode: [{ max: 100, message: '批次编号不能超过100个字符', trigger: 'blur' }],
  erpReturnId: [{ max: 128, message: '关联ERP退货单ID不能超过128个字符', trigger: 'blur' }],
  erpRepairId: [{ max: 128, message: '关联ERP维修单ID不能超过128个字符', trigger: 'blur' }],
  remarks: [{ max: 1000, message: '备注不能超过1000个字符', trigger: 'blur' }],
  contractId: [{ validator: optionalDigitsValidator('合同ID'), trigger: 'blur' }],
  productId: [{ validator: optionalDigitsValidator('产品ID'), trigger: 'blur' }],
  salesOrderId: [{ validator: optionalDigitsValidator('销售订单ID'), trigger: 'blur' }],
  qmsIssueId: [{ validator: optionalDigitsValidator('QMS问题ID'), trigger: 'blur' }]
}

const formContactOptions = computed(() => {
  const options: Array<{ value: string; label: string }> = formContacts.value.map(
    (item: ServiceCustomerContactVO) => ({
      value: item.id,
      label: contactOptionLabel(item)
    })
  )
  if (form.contactId && !options.some((item) => item.value === form.contactId)) {
    options.unshift({ value: form.contactId, label: `联系人#${form.contactId}` })
  }
  return options
})

const itemProductIdRules: FormItemRule[] = [
  { validator: optionalDigitsValidator('产品ID'), trigger: 'blur' }
]

function handleFormCustomerChange(value: unknown): void {
  const nextId = normalizeSingleId(value)
  form.customerId = nextId
  form.contactId = null
  void loadFormContacts(nextId)
}

function handleFormResponsibleChange(value: unknown): void {
  form.responsibleEmployeeId = normalizeSingleId(value)
}

function handleFormDeptChange(value: unknown): void {
  form.deptId = normalizeSingleId(value)
}

function handleFormQualityIssueChange(value: unknown): void {
  form.isQualityIssue = value === true
}

function handleFormItemQuantityChange(item: TicketItemForm, value: number | undefined | null): void {
  item.affectedQuantity =
    value === null || value === undefined || !Number.isFinite(value) ? null : value
}

function itemDisplayIndex(index: unknown): number {
  const num = Number(index)
  return Number.isFinite(num) ? num + 1 : 1
}

async function loadFormContacts(customerId: string | null): Promise<void> {
  const seq = ++formContactsSeq
  if (!customerId) {
    formContacts.value = []
    formContactsLoading.value = false
    return
  }
  formContactsLoading.value = true
  try {
    const list = await listCustomerContacts(customerId)
    if (seq !== formContactsSeq) return
    formContacts.value = list
  } catch (error) {
    if (seq !== formContactsSeq) return
    formContacts.value = []
    console.warn('[crm/service] 客户联系人加载失败', error)
  } finally {
    if (seq === formContactsSeq) formContactsLoading.value = false
  }
}

function openCreateForm(): void {
  if (!hasPerm(PERM.process)) {
    ElMessage.warning('当前用户没有新建服务单的权限')
    return
  }
  formMode.value = 'create'
  formTicketId.value = null
  formVersion.value = null
  formCustomerName.value = ''
  formLoadSeq++
  formContactsSeq++
  formContacts.value = []
  formContactsLoading.value = false
  Object.assign(form, createTicketForm())
  formVisible.value = true
  nextTick(() => {
    formRef.value?.clearValidate()
  })
}

async function openEditForm(row: ServiceTicketVO): Promise<void> {
  if (!hasPerm(PERM.process)) {
    ElMessage.warning('当前用户没有编辑服务单的权限')
    return
  }
  if (!isServiceTicketEditable(row.ticketStatus)) {
    ElMessage.warning('仅待受理状态的服务单可编辑')
    return
  }
  const seq = ++formLoadSeq
  formMode.value = 'edit'
  formTicketId.value = row.id
  formVersion.value = row.version ?? null
  formCustomerName.value = row.customerName || ''
  formContactsSeq++
  formContacts.value = []
  formContactsLoading.value = false
  Object.assign(form, createTicketForm())
  formVisible.value = true
  formLoading.value = true
  nextTick(() => {
    formRef.value?.clearValidate()
  })
  try {
    const data = await getServiceTicket(row.id)
    if (seq !== formLoadSeq) return
    if (!data.ticket) {
      formVisible.value = false
      ElMessage.error('服务单详情为空，无法编辑')
      return
    }
    if (!isServiceTicketEditable(data.ticket.ticketStatus)) {
      formVisible.value = false
      ElMessage.warning('服务单状态已变更，当前状态不允许编辑')
      void loadList()
      return
    }
    applyTicketToForm(data)
  } catch (error) {
    if (seq !== formLoadSeq) return
    formVisible.value = false
    ElMessage.error(`加载服务单详情失败：${errorMessage(error)}`)
  } finally {
    if (seq === formLoadSeq) formLoading.value = false
  }
}

function applyTicketToForm(data: ServiceTicketDetailVO): void {
  const ticket = data.ticket
  if (!ticket) return
  form.customerId = ticket.customerId ? String(ticket.customerId) : null
  form.contactId = ticket.contactId ? String(ticket.contactId) : null
  form.ticketType = ticket.ticketType || ''
  form.problemCategory = ticket.problemCategory || ''
  form.ticketTitle = ticket.ticketTitle || ''
  form.problemDescription = ticket.problemDescription || ''
  form.customerRequirement = ticket.customerRequirement || ''
  form.complaintLevel = ticket.complaintLevel || ''
  form.problemPriority = ticket.problemPriority || 'NORMAL'
  form.contractId = ticket.contractId ? String(ticket.contractId) : ''
  form.productId = ticket.productId ? String(ticket.productId) : ''
  form.salesOrderId = ticket.salesOrderId ? String(ticket.salesOrderId) : ''
  form.batchCode = ticket.batchCode || ''
  form.customerFeedbackAt = toDateTimeValue(ticket.customerFeedbackAt)
  form.expectedFinishAt = toDateTimeValue(ticket.expectedFinishAt)
  form.responsibleEmployeeId = ticket.responsibleEmployeeId
    ? String(ticket.responsibleEmployeeId)
    : null
  form.deptId = ticket.deptId ? String(ticket.deptId) : null
  form.isQualityIssue = Number(ticket.isQualityIssue) === 1
  form.qmsIssueId = ticket.qmsIssueId ? String(ticket.qmsIssueId) : ''
  form.erpReturnId = ticket.erpReturnId || ''
  form.erpRepairId = ticket.erpRepairId || ''
  form.remarks = ticket.remarks || ''
  formCustomerName.value = ticket.customerName || formCustomerName.value
  form.items =
    data.items.length > 0
      ? data.items.map((item) => ({
          problemCategory: item.problemCategory || '',
          productId: item.productId ? String(item.productId) : '',
          productCode: item.productCode || '',
          productName: item.productName || '',
          specification: item.specification || '',
          batchCode: item.batchCode || '',
          affectedQuantity:
            item.affectedQuantity === null || item.affectedQuantity === undefined || item.affectedQuantity === ''
              ? null
              : Number(item.affectedQuantity),
          affectedUnit: item.affectedUnit || '',
          problemDescription: item.problemDescription || '',
          customerRequirement: item.customerRequirement || ''
        }))
      : [createDefaultItem()]
  formVersion.value = ticket.version ?? formVersion.value
  if (ticket.customerId) void loadFormContacts(String(ticket.customerId))
}

function addFormItem(): void {
  form.items.push(createDefaultItem())
}

function removeFormItem(index: number): void {
  if (form.items.length <= 1) return
  form.items.splice(index, 1)
}

function buildSavePayload(): ServiceTicketSavePayload {
  const items: ServiceTicketItemInput[] = form.items.map((item: TicketItemForm) => {
    const quantity =
      item.affectedQuantity === null ||
      item.affectedQuantity === undefined ||
      Number.isNaN(item.affectedQuantity)
        ? null
        : item.affectedQuantity
    return {
      problemCategory: item.problemCategory || null,
      productId: item.productId.trim() || null,
      productCode: item.productCode.trim() || null,
      productName: item.productName.trim() || null,
      specification: item.specification.trim() || null,
      batchCode: item.batchCode.trim() || null,
      affectedQuantity: quantity,
      affectedUnit: item.affectedUnit.trim() || null,
      problemDescription: item.problemDescription.trim(),
      customerRequirement: item.customerRequirement.trim() || null
    }
  })
  return {
    customerId: form.customerId || '',
    contactId: form.contactId || null,
    ticketType: form.ticketType,
    problemCategory: form.problemCategory || null,
    ticketTitle: form.ticketTitle.trim(),
    problemDescription: form.problemDescription.trim() || null,
    customerRequirement: form.customerRequirement.trim() || null,
    complaintLevel: form.complaintLevel.trim() || null,
    problemPriority: form.problemPriority || null,
    contractId: form.contractId.trim() || null,
    productId: form.productId.trim() || null,
    salesOrderId: form.salesOrderId.trim() || null,
    batchCode: form.batchCode.trim() || null,
    customerFeedbackAt: form.customerFeedbackAt || null,
    expectedFinishAt: form.expectedFinishAt || null,
    responsibleEmployeeId: form.responsibleEmployeeId || '',
    deptId: form.deptId || null,
    isQualityIssue: form.isQualityIssue ? 1 : 0,
    qmsIssueId: form.qmsIssueId.trim() || null,
    erpReturnId: form.erpReturnId.trim() || null,
    erpRepairId: form.erpRepairId.trim() || null,
    remarks: form.remarks.trim() || null,
    items,
    version: formMode.value === 'edit' ? formVersion.value : null
  }
}

async function submitForm(): Promise<void> {
  const formEl = formRef.value
  if (!formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  if (formMode.value === 'edit' && !formTicketId.value) {
    ElMessage.warning('缺少服务单ID，无法保存')
    return
  }
  const isEdit = formMode.value === 'edit' && !!formTicketId.value
  const payload = buildSavePayload()
  formSubmitting.value = true
  try {
    const saved = isEdit && formTicketId.value
      ? await updateServiceTicket(formTicketId.value, payload)
      : await createServiceTicket(payload)
    ElMessage.success(isEdit ? '服务单修改成功' : '服务单创建成功')
    formVisible.value = false
    const savedId = saved.ticket?.id ? String(saved.ticket.id) : formTicketId.value
    await refreshAfterMutation(savedId)
  } catch (error) {
    ElMessage.error(`${isEdit ? '修改' : '创建'}服务单失败：${errorMessage(error)}`)
  } finally {
    formSubmitting.value = false
  }
}

function handleFormClosed(): void {
  formLoadSeq++
  formContactsSeq++
  formContacts.value = []
  formContactsLoading.value = false
  formLoading.value = false
  formSubmitting.value = false
  formTicketId.value = null
  formVersion.value = null
  formCustomerName.value = ''
  Object.assign(form, createTicketForm())
}

onMounted(() => {
  void loadList()
})
</script>

<template>
  <div class="app-container crm-service-page">
    <el-card shadow="never" class="filter-card">
      <el-form :model="query" label-width="76px" class="filter-form" @submit.prevent>
        <el-row :gutter="12">
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="服务单号">
              <el-input
                v-model="query.ticketNo"
                placeholder="请输入服务单号"
                clearable
                @keyup.enter="handleQuery"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="问题标题">
              <el-input
                v-model="query.ticketTitle"
                placeholder="请输入问题标题"
                clearable
                @keyup.enter="handleQuery"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="客户">
              <RemoteSelect
                :model-value="query.customerId || null"
                :loader="crmCustomerSelectorLoader"
                placeholder="搜索客户名称/编码"
                @update:model-value="handleQueryCustomerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="服务类型">
              <el-select
                v-model="query.ticketType"
                placeholder="请选择服务类型"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="opt in ticketTypeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="优先级">
              <el-select
                v-model="query.problemPriority"
                placeholder="请选择优先级"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="opt in problemPriorityOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="服务单状态">
              <el-select
                v-model="query.ticketStatus"
                placeholder="请选择状态"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="opt in ticketStatusOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="负责人">
              <EmployeeSelect
                :model-value="query.responsibleEmployeeId || null"
                placeholder="搜索并选择负责人"
                @update:model-value="handleQueryResponsibleChange"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label="受理日期">
              <el-date-picker
                v-model="receivedRange"
                type="daterange"
                value-format="YYYY-MM-DD"
                range-separator="-"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :md="6" :lg="6">
            <el-form-item label-width="0" class="filter-actions">
              <el-button type="primary" icon="Search" @click="handleQuery">查询</el-button>
              <el-button icon="Refresh" @click="resetQuery">重置</el-button>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <div class="table-toolbar">
        <div class="table-toolbar__title">服务单列表</div>
        <el-button
          v-if="hasPerm(PERM.process)"
          type="primary"
          icon="Plus"
          @click="openCreateForm"
        >
          新建服务单
        </el-button>
      </div>
      <el-table
        v-loading="listLoading"
        :data="rows"
        border
        stripe
        size="small"
        row-key="id"
        empty-text="暂无服务单"
      >
        <el-table-column prop="ticketNo" label="服务单号" width="150" show-overflow-tooltip />
        <el-table-column prop="ticketTitle" label="问题标题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="customerName" label="客户" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            {{ orDash(row.customerName) }}
          </template>
        </el-table-column>
        <el-table-column label="服务类型" width="100" align="center">
          <template #default="{ row }">
            {{ ticketTypeLabel(row.ticketType) }}
          </template>
        </el-table-column>
        <el-table-column label="优先级" width="84" align="center">
          <template #default="{ row }">
            <el-tag :type="servicePriorityTagType(row.problemPriority)" size="small">
              {{ problemPriorityLabel(row.problemPriority) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="serviceTicketStatusTagType(row.ticketStatus)" size="small">
              {{ ticketStatusLabel(row.ticketStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="负责人" width="120" show-overflow-tooltip>
          <template #default="{ row }">
            <GadRefLabel kind="employee" :value="row.responsibleEmployeeId" />
          </template>
        </el-table-column>
        <el-table-column label="受理时间" width="150" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.receivedAt) }}
          </template>
        </el-table-column>
        <el-table-column label="期望完成" width="150" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.expectedFinishAt) }}
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="150" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="canEdit(row)"
                link
                type="primary"
                size="small"
                @click="openEditForm(row)"
              >
                编辑
              </el-button>
              <el-dropdown
                v-if="allowedActions(row).length > 0"
                trigger="click"
                @command="(command: string | number | object) => handleRowCommand(row, command)"
              >
                <el-button link type="primary" size="small">
                  更多
                  <el-icon class="el-icon--right"><ArrowDown /></el-icon>
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item
                      v-for="action in allowedActions(row)"
                      :key="action"
                      :command="action"
                    >
                      {{ SERVICE_TICKET_ACTION_LABELS[action] }}
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :total="pagination.total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          small
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 详情抽屉 -->
    <el-drawer
      v-model="detailVisible"
      :title="detailDrawerTitle"
      size="960px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
      @closed="handleDetailClosed"
    >
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detailTicket">
          <div class="detail-header">
            <div class="detail-header__main">
              <span class="detail-ticket-no">{{ detailTicket.ticketNo }}</span>
              <el-tag :type="serviceTicketStatusTagType(detailTicket.ticketStatus)" size="small">
                {{ ticketStatusLabel(detailTicket.ticketStatus) }}
              </el-tag>
              <el-tag :type="servicePriorityTagType(detailTicket.problemPriority)" size="small">
                {{ problemPriorityLabel(detailTicket.problemPriority) }}
              </el-tag>
              <el-tag type="info" size="small">{{ ticketTypeLabel(detailTicket.ticketType) }}</el-tag>
              <el-tag v-if="Number(detailTicket.isQualityIssue) === 1" type="danger" size="small">
                质量问题
              </el-tag>
            </div>
            <div class="detail-header__actions">
              <el-button
                v-for="action in detailActions"
                :key="action"
                size="small"
                :type="actionButtonType(action)"
                :disabled="actionSubmitting"
                @click="handleAction(detailTicket, action)"
              >
                {{ SERVICE_TICKET_ACTION_LABELS[action] }}
              </el-button>
              <el-button
                v-if="canEdit(detailTicket)"
                size="small"
                type="primary"
                plain
                :disabled="actionSubmitting"
                @click="openEditForm(detailTicket)"
              >
                编辑
              </el-button>
            </div>
          </div>

          <el-tabs v-model="detailActiveTab">
            <el-tab-pane label="基本信息" name="basic">
              <el-descriptions :column="2" border size="small">
                <el-descriptions-item label="服务单号">
                  {{ orDash(detailTicket.ticketNo) }}
                </el-descriptions-item>
                <el-descriptions-item label="服务单状态">
                  <el-tag :type="serviceTicketStatusTagType(detailTicket.ticketStatus)" size="small">
                    {{ ticketStatusLabel(detailTicket.ticketStatus) }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="客户">
                  {{ orDash(detailTicket.customerName || detailTicket.customerId) }}
                </el-descriptions-item>
                <el-descriptions-item label="联系人">
                  {{ detailContactName(detailTicket.contactId) }}
                </el-descriptions-item>
                <el-descriptions-item label="服务类型">
                  {{ ticketTypeLabel(detailTicket.ticketType) }}
                </el-descriptions-item>
                <el-descriptions-item label="问题分类">
                  {{ problemCategoryLabel(detailTicket.problemCategory) }}
                </el-descriptions-item>
                <el-descriptions-item label="优先级">
                  <el-tag
                    :type="servicePriorityTagType(detailTicket.problemPriority)"
                    size="small"
                  >
                    {{ problemPriorityLabel(detailTicket.problemPriority) }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="投诉等级">
                  {{ orDash(detailTicket.complaintLevel) }}
                </el-descriptions-item>
                <el-descriptions-item label="负责人">
                  <GadRefLabel kind="employee" :value="detailTicket.responsibleEmployeeId" />
                </el-descriptions-item>
                <el-descriptions-item label="所属部门">
                  <GadRefLabel kind="department" :value="detailTicket.deptId" />
                </el-descriptions-item>
                <el-descriptions-item label="受理时间">
                  {{ formatDateTime(detailTicket.receivedAt) }}
                </el-descriptions-item>
                <el-descriptions-item label="期望完成时间">
                  {{ formatDateTime(detailTicket.expectedFinishAt) }}
                </el-descriptions-item>
                <el-descriptions-item label="客户反馈时间">
                  {{ formatDateTime(detailTicket.customerFeedbackAt) }}
                </el-descriptions-item>
                <el-descriptions-item label="是否质量问题">
                  {{ serviceFlagLabel(detailTicket.isQualityIssue) }}
                </el-descriptions-item>
                <el-descriptions-item label="客户确认">
                  {{ serviceFlagLabel(detailTicket.customerConfirmed) }}
                </el-descriptions-item>
                <el-descriptions-item label="关闭时间">
                  {{ formatDateTime(detailTicket.closedAt) }}
                </el-descriptions-item>
                <el-descriptions-item label="关闭人">
                  <GadRefLabel kind="person" :value="detailTicket.closedBy" />
                </el-descriptions-item>
                <el-descriptions-item label="关闭原因">
                  {{ orDash(detailTicket.closeReason) }}
                </el-descriptions-item>
                <el-descriptions-item label="合同ID">
                  {{ orDash(detailTicket.contractId) }}
                </el-descriptions-item>
                <el-descriptions-item label="产品ID">
                  {{ orDash(detailTicket.productId) }}
                </el-descriptions-item>
                <el-descriptions-item label="销售订单ID">
                  {{ orDash(detailTicket.salesOrderId) }}
                </el-descriptions-item>
                <el-descriptions-item label="批次编号">
                  {{ orDash(detailTicket.batchCode) }}
                </el-descriptions-item>
                <el-descriptions-item label="QMS问题ID">
                  {{ orDash(detailTicket.qmsIssueId) }}
                </el-descriptions-item>
                <el-descriptions-item label="关联ERP退货单ID">
                  {{ orDash(detailTicket.erpReturnId) }}
                </el-descriptions-item>
                <el-descriptions-item label="关联ERP维修单ID" :span="2">
                  {{ orDash(detailTicket.erpRepairId) }}
                </el-descriptions-item>
                <el-descriptions-item label="创建人">
                  <GadRefLabel kind="person" :value="detailTicket.createBy" />
                </el-descriptions-item>
                <el-descriptions-item label="创建时间">
                  {{ formatDateTime(detailTicket.createTime) }}
                </el-descriptions-item>
                <el-descriptions-item label="更新人">
                  <GadRefLabel kind="person" :value="detailTicket.updateBy" />
                </el-descriptions-item>
                <el-descriptions-item label="更新时间">
                  {{ formatDateTime(detailTicket.updateTime) }}
                </el-descriptions-item>
                <el-descriptions-item label="版本号">
                  {{ orDash(detailTicket.version) }}
                </el-descriptions-item>
              </el-descriptions>
              <div class="detail-block">
                <div class="detail-block__title">问题描述</div>
                <div class="detail-text">{{ orDash(detailTicket.problemDescription) }}</div>
              </div>
              <div class="detail-block">
                <div class="detail-block__title">客户要求</div>
                <div class="detail-text">{{ orDash(detailTicket.customerRequirement) }}</div>
              </div>
              <div class="detail-block">
                <div class="detail-block__title">备注</div>
                <div class="detail-text">{{ orDash(detailTicket.remarks) }}</div>
              </div>
            </el-tab-pane>

            <el-tab-pane name="items">
              <template #label>服务项目 ({{ detail.items.length }})</template>
              <el-table :data="detail.items" border size="small" empty-text="暂无服务项目">
                <el-table-column prop="lineNo" label="行号" width="64" align="center" />
                <el-table-column label="问题分类" width="110">
                  <template #default="{ row }">
                    {{ problemCategoryLabel(row.problemCategory) }}
                  </template>
                </el-table-column>
                <el-table-column label="产品编码" width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.productCode) }}</template>
                </el-table-column>
                <el-table-column label="产品名称" min-width="140" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.productName) }}</template>
                </el-table-column>
                <el-table-column label="规格" min-width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.specification) }}</template>
                </el-table-column>
                <el-table-column label="批次编号" width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.batchCode) }}</template>
                </el-table-column>
                <el-table-column label="影响数量" width="110" align="right">
                  <template #default="{ row }">
                    {{ formatQuantity(row.affectedQuantity, row.affectedUnit) }}
                  </template>
                </el-table-column>
                <el-table-column label="问题描述" min-width="180" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.problemDescription) }}</template>
                </el-table-column>
                <el-table-column label="客户要求" min-width="160" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.customerRequirement) }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane name="assignments">
              <template #label>指派记录 ({{ detail.assignments.length }})</template>
              <el-table :data="detail.assignments" border size="small" empty-text="暂无指派记录">
                <el-table-column prop="assignmentNo" label="序号" width="64" align="center" />
                <el-table-column label="原负责人" width="110" show-overflow-tooltip>
                  <template #default="{ row }">
                    <GadRefLabel kind="employee" :value="row.fromEmployeeId" />
                  </template>
                </el-table-column>
                <el-table-column label="原部门" width="120" show-overflow-tooltip>
                  <template #default="{ row }">
                    <GadRefLabel kind="department" :value="row.fromDeptId" />
                  </template>
                </el-table-column>
                <el-table-column label="被分派人" width="110" show-overflow-tooltip>
                  <template #default="{ row }">
                    <GadRefLabel kind="employee" :value="row.toEmployeeId" />
                  </template>
                </el-table-column>
                <el-table-column label="目标部门" width="120" show-overflow-tooltip>
                  <template #default="{ row }">
                    <GadRefLabel kind="department" :value="row.toDeptId" />
                  </template>
                </el-table-column>
                <el-table-column label="分派原因" min-width="180" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.assignmentReason) }}</template>
                </el-table-column>
                <el-table-column label="分派人" width="100" show-overflow-tooltip>
                  <template #default="{ row }">
                    <GadRefLabel kind="person" :value="row.assignedBy" />
                  </template>
                </el-table-column>
                <el-table-column label="分派时间" width="150" align="center">
                  <template #default="{ row }">{{ formatDateTime(row.assignedAt) }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane name="processes">
              <template #label>处理记录 ({{ detail.processes.length }})</template>
              <el-table :data="detail.processes" border size="small" empty-text="暂无处理记录">
                <el-table-column prop="processNo" label="序号" width="64" align="center" />
                <el-table-column label="处理类型" width="100" align="center">
                  <template #default="{ row }">{{ processTypeLabel(row.processType) }}</template>
                </el-table-column>
                <el-table-column label="处理标题" min-width="140" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.processTitle) }}</template>
                </el-table-column>
                <el-table-column label="处理内容" min-width="180" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.processContent) }}</template>
                </el-table-column>
                <el-table-column label="调查结果" min-width="160" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.investigationResult) }}</template>
                </el-table-column>
                <el-table-column label="解决方案" min-width="160" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.solutionContent) }}</template>
                </el-table-column>
                <el-table-column label="客户可见" width="84" align="center">
                  <template #default="{ row }">{{ serviceFlagLabel(row.isCustomerVisible) }}</template>
                </el-table-column>
                <el-table-column label="处理人" width="100" show-overflow-tooltip>
                  <template #default="{ row }">
                    <GadRefLabel kind="employee" :value="row.processEmployeeId" />
                  </template>
                </el-table-column>
                <el-table-column label="处理时间" width="150" align="center">
                  <template #default="{ row }">{{ formatDateTime(row.processAt) }}</template>
                </el-table-column>
                <el-table-column label="下次跟进" width="150" align="center">
                  <template #default="{ row }">{{ formatDateTime(row.nextFollowupAt) }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane name="feedbacks">
              <template #label>客户反馈 ({{ detail.feedbacks.length }})</template>
              <el-table :data="detail.feedbacks" border size="small" empty-text="暂无客户反馈">
                <el-table-column prop="feedbackNo" label="序号" width="64" align="center" />
                <el-table-column label="客户确认" width="84" align="center">
                  <template #default="{ row }">{{ serviceFlagLabel(row.customerConfirmed) }}</template>
                </el-table-column>
                <el-table-column label="满意度评分" width="96" align="center">
                  <template #default="{ row }">{{ orDash(row.satisfactionScore) }}</template>
                </el-table-column>
                <el-table-column label="满意度等级" width="110" align="center">
                  <template #default="{ row }">
                    <el-tag
                      v-if="row.satisfactionLevel"
                      :type="serviceSatisfactionTagType(row.satisfactionLevel)"
                      size="small"
                    >
                      {{ satisfactionLevelLabel(row.satisfactionLevel) }}
                    </el-tag>
                    <span v-else>—</span>
                  </template>
                </el-table-column>
                <el-table-column label="反馈内容" min-width="180" show-overflow-tooltip>
                  <template #default="{ row }">{{ orDash(row.feedbackContent) }}</template>
                </el-table-column>
                <el-table-column label="反馈联系人" width="110" show-overflow-tooltip>
                  <template #default="{ row }">{{ detailContactName(row.feedbackContactId) }}</template>
                </el-table-column>
                <el-table-column label="反馈时间" width="150" align="center">
                  <template #default="{ row }">{{ formatDateTime(row.feedbackAt) }}</template>
                </el-table-column>
                <el-table-column label="需跟进" width="76" align="center">
                  <template #default="{ row }">{{ serviceFlagLabel(row.needFollowup) }}</template>
                </el-table-column>
                <el-table-column label="跟进时间" width="150" align="center">
                  <template #default="{ row }">{{ formatDateTime(row.followupAt) }}</template>
                </el-table-column>
                <el-table-column label="登记时间" width="150" align="center">
                  <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
                </el-table-column>
              </el-table>
            </el-tab-pane>
          </el-tabs>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无服务单详情" />
      </div>
    </el-drawer>

    <!-- 状态动作弹窗 -->
    <el-dialog
      v-model="actionVisible"
      :title="actionDialogTitle"
      width="620px"
      append-to-body
      destroy-on-close
      :close-on-click-modal="false"
      :close-on-press-escape="!actionSubmitting"
      :before-close="handleActionBeforeClose"
      @closed="handleActionClosed"
    >
      <el-form
        ref="actionFormRef"
        :model="actionForm"
        :rules="actionRules"
        label-width="108px"
        @submit.prevent
      >
        <template v-if="actionCode === 'ACCEPT'">
          <el-form-item label="当前负责人">
            <GadRefLabel kind="employee" :value="actionTicket?.responsibleEmployeeId" />
          </el-form-item>
          <el-form-item label="受理负责人" prop="responsibleEmployeeId">
            <EmployeeSelect
              :model-value="actionForm.responsibleEmployeeId || null"
              placeholder="不选则沿用当前负责人"
              @update:model-value="handleActionResponsibleChange"
            />
          </el-form-item>
          <el-form-item label="所属部门" prop="deptId">
            <DepartmentSelect
              :model-value="actionForm.deptId || null"
              placeholder="可选，选择负责部门"
              @update:model-value="handleActionDeptChange"
            />
          </el-form-item>
          <el-form-item label="受理说明" prop="reason">
            <el-input
              v-model="actionForm.reason"
              type="textarea"
              :rows="3"
              maxlength="1000"
              show-word-limit
              placeholder="请输入受理说明（选填）"
            />
          </el-form-item>
        </template>

        <template v-else-if="actionCode === 'ASSIGN'">
          <el-form-item label="被分派员工" prop="toEmployeeId">
            <EmployeeSelect
              :model-value="actionForm.toEmployeeId || null"
              placeholder="搜索并选择被分派员工"
              @update:model-value="handleActionToEmployeeChange"
            />
          </el-form-item>
          <el-form-item label="目标部门" prop="toDeptId">
            <DepartmentSelect
              :model-value="actionForm.toDeptId || null"
              placeholder="可选，选择目标部门"
              @update:model-value="handleActionToDeptChange"
            />
          </el-form-item>
          <el-form-item label="分派原因" prop="assignmentReason">
            <el-input
              v-model="actionForm.assignmentReason"
              type="textarea"
              :rows="3"
              maxlength="1000"
              show-word-limit
              placeholder="请输入分派原因（选填）"
            />
          </el-form-item>
        </template>

        <template v-else-if="actionCode === 'PROCESS'">
          <el-form-item label="处理类型" prop="processType">
            <el-select v-model="actionForm.processType" placeholder="请选择处理类型" style="width: 100%">
              <el-option
                v-for="opt in processTypeOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="处理标题" prop="processTitle">
            <el-input
              v-model="actionForm.processTitle"
              maxlength="200"
              show-word-limit
              placeholder="请输入处理标题（选填）"
            />
          </el-form-item>
          <el-form-item label="处理内容" prop="processContent">
            <el-input
              v-model="actionForm.processContent"
              type="textarea"
              :rows="4"
              maxlength="2000"
              show-word-limit
              placeholder="请输入处理内容"
            />
          </el-form-item>
          <el-form-item label="调查结果" prop="investigationResult">
            <el-input
              v-model="actionForm.investigationResult"
              type="textarea"
              :rows="2"
              placeholder="请输入调查结果（选填）"
            />
          </el-form-item>
          <el-form-item label="解决方案" prop="solutionContent">
            <el-input
              v-model="actionForm.solutionContent"
              type="textarea"
              :rows="2"
              placeholder="请输入解决方案（选填）"
            />
          </el-form-item>
          <el-form-item label="处理人" prop="processEmployeeId">
            <EmployeeSelect
              :model-value="actionForm.processEmployeeId || null"
              placeholder="不选则默认当前负责人"
              @update:model-value="handleActionProcessEmployeeChange"
            />
          </el-form-item>
          <el-form-item label="对客户可见" prop="isCustomerVisible">
            <el-switch
              :model-value="actionForm.isCustomerVisible"
              @update:model-value="handleActionCustomerVisibleChange"
            />
          </el-form-item>
          <el-form-item label="下次跟进时间" prop="nextFollowupAt">
            <el-date-picker
              v-model="actionForm.nextFollowupAt"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="请选择下次跟进时间"
              style="width: 100%"
            />
          </el-form-item>
        </template>

        <template v-else-if="actionCode === 'RESOLVE'">
          <el-form-item label="解决说明" prop="resolveContent">
            <el-input
              v-model="actionForm.resolveContent"
              type="textarea"
              :rows="4"
              maxlength="2000"
              show-word-limit
              placeholder="请输入解决说明"
            />
          </el-form-item>
          <el-form-item label="调查结果" prop="investigationResult">
            <el-input
              v-model="actionForm.investigationResult"
              type="textarea"
              :rows="2"
              placeholder="请输入调查结果（选填）"
            />
          </el-form-item>
          <el-form-item label="对客户可见" prop="isCustomerVisible">
            <el-switch
              :model-value="actionForm.isCustomerVisible"
              @update:model-value="handleActionCustomerVisibleChange"
            />
          </el-form-item>
          <el-form-item label="下次跟进时间" prop="nextFollowupAt">
            <el-date-picker
              v-model="actionForm.nextFollowupAt"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="请选择下次跟进时间"
              style="width: 100%"
            />
          </el-form-item>
        </template>

        <template v-else-if="actionCode === 'CLOSE'">
          <el-alert
            type="warning"
            :closable="false"
            show-icon
            title="关闭后服务单不再进入处理流程，如客户尚未确认请通过关闭原因说明内部关闭依据。"
            class="dialog-alert"
          />
          <el-form-item label="关闭原因" prop="closeReason">
            <el-input
              v-model="actionForm.closeReason"
              type="textarea"
              :rows="4"
              maxlength="1000"
              show-word-limit
              placeholder="请输入关闭原因"
            />
          </el-form-item>
        </template>

        <template v-else-if="actionCode === 'REOPEN'">
          <el-form-item label="重开原因" prop="reopenReason">
            <el-input
              v-model="actionForm.reopenReason"
              type="textarea"
              :rows="4"
              maxlength="1000"
              show-word-limit
              placeholder="请输入重新打开原因"
            />
          </el-form-item>
        </template>

        <template v-else-if="actionCode === 'FEEDBACK'">
          <el-alert
            type="info"
            :closable="false"
            show-icon
            title="客户确认后服务单转为「已解决」，未确认则进入「待客户反馈」。"
            class="dialog-alert"
          />
          <el-form-item label="客户是否确认" prop="customerConfirmed">
            <el-switch
              :model-value="actionForm.customerConfirmed"
              @update:model-value="handleActionCustomerConfirmedChange"
            />
          </el-form-item>
          <el-form-item label="满意度评分" prop="satisfactionScore">
            <el-input-number
              :model-value="actionForm.satisfactionScore"
              :min="0"
              :max="10"
              :step="1"
              controls-position="right"
              placeholder="0-10"
              style="width: 180px"
              @update:model-value="handleActionSatisfactionScoreChange"
            />
          </el-form-item>
          <el-form-item label="满意度等级" prop="satisfactionLevel">
            <el-select
              v-model="actionForm.satisfactionLevel"
              placeholder="请选择满意度等级"
              clearable
              style="width: 100%"
            >
              <el-option
                v-for="opt in satisfactionLevelOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="反馈联系人" prop="feedbackContactId">
            <el-select
              v-model="actionForm.feedbackContactId"
              placeholder="请选择反馈联系人（选填）"
              clearable
              filterable
              :loading="actionContactsLoading"
              style="width: 100%"
            >
              <el-option
                v-for="opt in actionContactOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="反馈时间" prop="feedbackAt">
            <el-date-picker
              v-model="actionForm.feedbackAt"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="不选则默认当前时间"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="需跟进" prop="needFollowup">
            <el-switch
              :model-value="actionForm.needFollowup"
              @update:model-value="handleActionNeedFollowupChange"
            />
          </el-form-item>
          <el-form-item v-if="actionForm.needFollowup" label="跟进时间" prop="followupAt">
            <el-date-picker
              v-model="actionForm.followupAt"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="请选择跟进时间"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="反馈内容" prop="feedbackContent">
            <el-input
              v-model="actionForm.feedbackContent"
              type="textarea"
              :rows="3"
              placeholder="请输入客户反馈内容（选填）"
            />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <BzButton :disabled="actionSubmitting" @click="actionVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="actionSubmitting" @click="submitAction">
            确定
          </BzButton>
        </div>
      </template>
    </el-dialog>

    <!-- 新建 / 编辑表单抽屉 -->
    <el-drawer
      v-model="formVisible"
      :title="formDrawerTitle"
      size="900px"
      destroy-on-close
      :close-on-click-modal="false"
      append-to-body
      @closed="handleFormClosed"
    >
      <el-form
        ref="formRef"
        v-loading="formLoading"
        :model="form"
        :rules="formRules"
        label-width="108px"
        scroll-to-error
        @submit.prevent
      >
        <el-divider content-position="left">基本信息</el-divider>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="客户" prop="customerId">
              <RemoteSelect
                :model-value="form.customerId || null"
                :loader="crmCustomerSelectorLoader"
                :disabled="formMode === 'edit'"
                :fallback-label="formCustomerName"
                placeholder="搜索客户名称/编码"
                @update:model-value="handleFormCustomerChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人" prop="contactId">
              <el-select
                v-model="form.contactId"
                placeholder="请选择客户联系人"
                clearable
                filterable
                :loading="formContactsLoading"
                :disabled="!form.customerId"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in formContactOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="服务类型" prop="ticketType">
              <el-select
                v-model="form.ticketType"
                placeholder="请选择服务类型"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in ticketTypeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="问题分类" prop="problemCategory">
              <el-select
                v-model="form.problemCategory"
                placeholder="请选择问题分类"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="opt in problemCategoryOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="问题标题" prop="ticketTitle">
              <el-input
                v-model="form.ticketTitle"
                maxlength="200"
                show-word-limit
                placeholder="请输入问题标题"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="负责人" prop="responsibleEmployeeId">
              <EmployeeSelect
                :model-value="form.responsibleEmployeeId || null"
                placeholder="搜索并选择负责人"
                @update:model-value="handleFormResponsibleChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属部门" prop="deptId">
              <DepartmentSelect
                :model-value="form.deptId || null"
                placeholder="请选择所属部门"
                @update:model-value="handleFormDeptChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="优先级" prop="problemPriority">
              <el-select
                v-model="form.problemPriority"
                placeholder="请选择优先级"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in problemPriorityOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="投诉等级" prop="complaintLevel">
              <el-input
                v-model="form.complaintLevel"
                maxlength="24"
                placeholder="请输入投诉等级（选填）"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="客户反馈时间" prop="customerFeedbackAt">
              <el-date-picker
                v-model="form.customerFeedbackAt"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择客户反馈时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="期望完成时间" prop="expectedFinishAt">
              <el-date-picker
                v-model="form.expectedFinishAt"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择期望完成时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否质量问题" prop="isQualityIssue">
              <el-switch
                :model-value="form.isQualityIssue"
                @update:model-value="handleFormQualityIssueChange"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">问题描述</el-divider>
        <el-row :gutter="16">
          <el-col :span="24">
            <el-form-item label="问题描述" prop="problemDescription">
              <el-input
                v-model="form.problemDescription"
                type="textarea"
                :rows="3"
                placeholder="请输入问题描述（选填）"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="客户要求" prop="customerRequirement">
              <el-input
                v-model="form.customerRequirement"
                type="textarea"
                :rows="2"
                placeholder="请输入客户要求（选填）"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">关联信息</el-divider>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="合同ID" prop="contractId">
              <el-input v-model="form.contractId" placeholder="关联合同ID（选填）" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="产品ID" prop="productId">
              <el-input v-model="form.productId" placeholder="关联产品ID（选填）" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="销售订单ID" prop="salesOrderId">
              <el-input v-model="form.salesOrderId" placeholder="关联销售订单ID（选填）" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="批次编号" prop="batchCode">
              <el-input
                v-model="form.batchCode"
                maxlength="100"
                placeholder="请输入批次编号（选填）"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="QMS问题ID" prop="qmsIssueId">
              <el-input v-model="form.qmsIssueId" placeholder="关联QMS问题ID（选填）" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="ERP退货单ID" prop="erpReturnId">
              <el-input
                v-model="form.erpReturnId"
                maxlength="128"
                placeholder="关联ERP退货单ID（选填）"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="ERP维修单ID" prop="erpRepairId">
              <el-input
                v-model="form.erpRepairId"
                maxlength="128"
                placeholder="关联ERP维修单ID（选填）"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remarks">
              <el-input
                v-model="form.remarks"
                type="textarea"
                :rows="2"
                maxlength="1000"
                show-word-limit
                placeholder="请输入备注（选填）"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">问题明细</el-divider>
        <div v-for="(item, index) in form.items" :key="index" class="item-card">
          <div class="item-card__header">
            <span class="item-card__title">问题明细 #{{ itemDisplayIndex(index) }}</span>
            <el-button
              v-if="form.items.length > 1"
              link
              type="danger"
              size="small"
              @click="removeFormItem(index)"
            >
              删除
            </el-button>
          </div>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="问题分类" label-width="88px" :prop="`items.${index}.problemCategory`">
                <el-select
                  v-model="item.problemCategory"
                  placeholder="请选择问题分类"
                  clearable
                  style="width: 100%"
                >
                  <el-option
                    v-for="opt in problemCategoryOptions"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item
                label="产品ID"
                label-width="88px"
                :prop="`items.${index}.productId`"
                :rules="itemProductIdRules"
              >
                <el-input v-model="item.productId" placeholder="产品ID（选填）" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="产品编码" label-width="88px" :prop="`items.${index}.productCode`">
                <el-input v-model="item.productCode" maxlength="64" placeholder="产品编码（选填）" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="产品名称" label-width="88px" :prop="`items.${index}.productName`">
                <el-input v-model="item.productName" maxlength="200" placeholder="产品名称（选填）" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="规格" label-width="88px" :prop="`items.${index}.specification`">
                <el-input v-model="item.specification" maxlength="500" placeholder="规格（选填）" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="批次编号" label-width="88px" :prop="`items.${index}.batchCode`">
                <el-input v-model="item.batchCode" maxlength="100" placeholder="批次编号（选填）" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item
                label="影响数量"
                label-width="88px"
                :prop="`items.${index}.affectedQuantity`"
              >
                <el-input-number
                  :model-value="item.affectedQuantity"
                  :min="0"
                  controls-position="right"
                  placeholder="影响数量（选填）"
                  style="width: 100%"
                  @update:model-value="(value: number | undefined | null) => handleFormItemQuantityChange(item, value)"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="数量单位" label-width="88px" :prop="`items.${index}.affectedUnit`">
                <el-input v-model="item.affectedUnit" maxlength="32" placeholder="数量单位（选填）" />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item
                label="问题描述"
                label-width="88px"
                :prop="`items.${index}.problemDescription`"
                :rules="[
                  { required: true, message: '请输入问题描述', trigger: 'blur' }
                ]"
              >
                <el-input
                  v-model="item.problemDescription"
                  type="textarea"
                  :rows="2"
                  placeholder="请输入问题描述"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item
                label="客户要求"
                label-width="88px"
                :prop="`items.${index}.customerRequirement`"
              >
                <el-input
                  v-model="item.customerRequirement"
                  type="textarea"
                  :rows="2"
                  placeholder="请输入客户要求（选填）"
                />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
        <div class="item-add">
          <el-button type="primary" plain size="small" icon="Plus" @click="addFormItem">
            新增问题明细
          </el-button>
        </div>
      </el-form>
      <template #footer>
        <div class="drawer-footer">
          <BzButton :disabled="formSubmitting" @click="formVisible = false">取消</BzButton>
          <BzButton
            variant="primary"
            :loading="formSubmitting"
            :disabled="formLoading"
            @click="submitForm"
          >
            保存
          </BzButton>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.crm-service-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.filter-card :deep(.el-card__body) {
  padding: 14px 16px 0;
}

.filter-form :deep(.el-form-item) {
  margin-bottom: 12px;
}

.filter-actions :deep(.el-form-item__content) {
  justify-content: flex-start;
}

.table-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.table-toolbar__title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.row-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.row-actions .el-dropdown {
  vertical-align: middle;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.detail-body {
  min-height: 240px;
}

.detail-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
}

.detail-header__main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.detail-ticket-no {
  font-size: 15px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.detail-header__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.detail-block {
  margin-top: 12px;
}

.detail-block__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
  margin-bottom: 6px;
}

.detail-text {
  padding: 8px 10px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-primary);
  background-color: var(--el-fill-color-light);
  border-radius: 4px;
  white-space: pre-wrap;
  word-break: break-word;
}

.dialog-alert {
  margin-bottom: 12px;
}

.dialog-footer,
.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.item-card {
  margin-bottom: 12px;
  padding: 10px 12px 0;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 4px;
  background-color: var(--el-fill-color-blank);
}

.item-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.item-card__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.item-add {
  margin-bottom: 8px;
}
</style>
