import type { TagType } from '@/utils/gad/common/display'

/**
 * CRM-07 客户服务类型定义。
 *
 * 字段与后端 `CrmServiceDtos`（query / save / action request）及
 * `com.bory.crm.service.vo` 的 VO 保持 camelCase 一一对应；
 * Long 主键统一 string（Jackson Long -> 字符串）。
 */

export type ServiceTicketStatus =
  | 'PENDING'
  | 'ACCEPTED'
  | 'ASSIGNED'
  | 'PROCESSING'
  | 'WAITING_CUSTOMER'
  | 'WAITING_INTERNAL'
  | 'RESOLVED'
  | 'CLOSED'
  | 'CANCELLED'

export type ServiceTicketType =
  | 'QUALITY'
  | 'DELIVERY'
  | 'TECHNICAL'
  | 'AFTER_SALES'
  | 'COMPLAINT'
  | 'RETURN'
  | 'EXCHANGE'
  | 'OTHER'

export type ServiceProblemPriority = 'LOW' | 'NORMAL' | 'HIGH' | 'URGENT'

export type ServiceProcessType =
  | 'COMMUNICATION'
  | 'INVESTIGATION'
  | 'SOLUTION'
  | 'FOLLOWUP'
  | 'OTHER'

export type ServiceSatisfactionLevel =
  | 'VERY_SATISFIED'
  | 'SATISFIED'
  | 'NEUTRAL'
  | 'DISSATISFIED'

export type ServiceTicketActionCode =
  | 'ACCEPT'
  | 'ASSIGN'
  | 'PROCESS'
  | 'RESOLVE'
  | 'CLOSE'
  | 'REOPEN'
  | 'FEEDBACK'

/** 服务单状态标签色（对应 el-tag type） */
export type ServiceTagType = TagType | 'primary'

export interface ServiceOption {
  value: string
  label: string
}

/* ==================== 查询 ==================== */

/** 对应 `CrmServiceDtos.Query`（分页参数由 BaseEntity/PageDomain 提供） */
export interface ServiceTicketQuery {
  pageNum: number
  pageSize: number
  keyword?: string
  ticketNo?: string
  ticketTitle?: string
  customerId?: string
  contactId?: string
  ticketType?: string
  problemCategory?: string
  ticketStatus?: string
  problemPriority?: string
  responsibleEmployeeId?: string
  deptId?: string
  overdue?: number
  /** yyyy-MM-dd HH:mm:ss */
  receivedFrom?: string
  receivedTo?: string
  customerFeedbackFrom?: string
  customerFeedbackTo?: string
  expectedFinishFrom?: string
  expectedFinishTo?: string
}

/* ==================== VO ==================== */

/** 对应 `CrmServiceTicketVO` */
export interface ServiceTicketVO {
  id: string
  ticketNo: string
  companyId?: string | null
  customerId: string
  customerName?: string | null
  contactId?: string | null
  ticketType: ServiceTicketType | string
  problemCategory?: string | null
  ticketTitle: string
  problemDescription?: string | null
  customerRequirement?: string | null
  complaintLevel?: string | null
  problemPriority: ServiceProblemPriority | string
  contractId?: string | null
  productId?: string | null
  salesOrderId?: string | null
  batchCode?: string | null
  customerFeedbackAt?: string | null
  receivedAt?: string | null
  expectedFinishAt?: string | null
  responsibleEmployeeId?: string | null
  deptId?: string | null
  ticketStatus: ServiceTicketStatus | string
  isQualityIssue?: number | null
  qmsIssueId?: string | null
  erpReturnId?: string | null
  erpRepairId?: string | null
  customerConfirmed?: number | null
  closedAt?: string | null
  closedBy?: string | null
  closeReason?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  version?: number | null
}

/** 对应 `CrmServiceTicketItemVO` */
export interface ServiceTicketItemVO {
  id: string
  companyId?: string | null
  ticketId?: string
  lineNo?: number | null
  problemCategory?: string | null
  productId?: string | null
  productCode?: string | null
  productName?: string | null
  specification?: string | null
  batchCode?: string | null
  affectedQuantity?: string | number | null
  affectedUnit?: string | null
  problemDescription?: string | null
  customerRequirement?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 对应 `CrmServiceAssignmentVO` */
export interface ServiceAssignmentVO {
  id: string
  companyId?: string | null
  ticketId?: string
  assignmentNo?: number | null
  fromEmployeeId?: string | null
  toEmployeeId?: string | null
  fromDeptId?: string | null
  toDeptId?: string | null
  assignmentReason?: string | null
  assignedBy?: string | null
  assignedAt?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 对应 `CrmServiceProcessVO` */
export interface ServiceProcessVO {
  id: string
  companyId?: string | null
  ticketId?: string
  processNo?: number | null
  processType?: ServiceProcessType | string | null
  processTitle?: string | null
  processContent?: string | null
  investigationResult?: string | null
  solutionContent?: string | null
  isCustomerVisible?: number | null
  processEmployeeId?: string | null
  processAt?: string | null
  nextFollowupAt?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 对应 `CrmServiceFeedbackVO` */
export interface ServiceFeedbackVO {
  id: string
  companyId?: string | null
  ticketId?: string
  feedbackNo?: number | null
  customerConfirmed?: number | null
  satisfactionScore?: number | null
  satisfactionLevel?: ServiceSatisfactionLevel | string | null
  feedbackContent?: string | null
  feedbackContactId?: string | null
  feedbackAt?: string | null
  needFollowup?: number | null
  followupAt?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 对应 `CrmServiceTicketDetailVO`：主表 + 问题明细 + 分派记录 + 处理记录 + 客户反馈 */
export interface ServiceTicketDetailVO {
  ticket: ServiceTicketVO | null
  items: ServiceTicketItemVO[]
  assignments: ServiceAssignmentVO[]
  processes: ServiceProcessVO[]
  feedbacks: ServiceFeedbackVO[]
}

/* ==================== 请求体 ==================== */

/** 对应 `CrmServiceDtos.ItemInput` */
export interface ServiceTicketItemInput {
  problemCategory?: string | null
  productId?: string | null
  productCode?: string | null
  productName?: string | null
  specification?: string | null
  batchCode?: string | null
  affectedQuantity?: number | null
  affectedUnit?: string | null
  problemDescription: string
  customerRequirement?: string | null
}

/** 对应 `CrmServiceDtos.SaveRequest`（POST /ticket、PUT /ticket/{id}） */
export interface ServiceTicketSavePayload {
  customerId: string
  contactId?: string | null
  ticketType: string
  problemCategory?: string | null
  ticketTitle: string
  problemDescription?: string | null
  customerRequirement?: string | null
  complaintLevel?: string | null
  problemPriority?: string | null
  contractId?: string | null
  productId?: string | null
  salesOrderId?: string | null
  batchCode?: string | null
  /** yyyy-MM-dd HH:mm:ss */
  customerFeedbackAt?: string | null
  /** yyyy-MM-dd HH:mm:ss */
  expectedFinishAt?: string | null
  responsibleEmployeeId: string
  deptId?: string | null
  isQualityIssue?: number | null
  qmsIssueId?: string | null
  erpReturnId?: string | null
  erpRepairId?: string | null
  remarks?: string | null
  items: ServiceTicketItemInput[]
  version?: number | null
}

/** 对应 `CrmServiceDtos.AcceptRequest` */
export interface ServiceAcceptPayload {
  responsibleEmployeeId?: string | null
  deptId?: string | null
  reason?: string | null
}

/** 对应 `CrmServiceDtos.AssignRequest` */
export interface ServiceAssignPayload {
  toEmployeeId: string
  toDeptId?: string | null
  assignmentReason?: string | null
}

/** 对应 `CrmServiceDtos.ProcessRequest` */
export interface ServiceProcessPayload {
  processType?: string | null
  processTitle?: string | null
  processContent: string
  investigationResult?: string | null
  solutionContent?: string | null
  isCustomerVisible?: number | null
  /** yyyy-MM-dd HH:mm:ss */
  nextFollowupAt?: string | null
  processEmployeeId?: string | null
}

/** 对应 `CrmServiceDtos.ResolveRequest` */
export interface ServiceResolvePayload {
  resolveContent: string
  investigationResult?: string | null
  isCustomerVisible?: number | null
  /** yyyy-MM-dd HH:mm:ss */
  nextFollowupAt?: string | null
}

/** 对应 `CrmServiceDtos.CloseRequest` */
export interface ServiceClosePayload {
  closeReason: string
}

/** 对应 `CrmServiceDtos.ReopenRequest` */
export interface ServiceReopenPayload {
  reopenReason: string
}

/** 对应 `CrmServiceDtos.FeedbackRequest` */
export interface ServiceFeedbackPayload {
  customerConfirmed?: number | null
  satisfactionScore?: number | null
  satisfactionLevel?: string | null
  feedbackContent?: string | null
  feedbackContactId?: string | null
  /** yyyy-MM-dd HH:mm:ss */
  feedbackAt?: string | null
  needFollowup?: number | null
  /** yyyy-MM-dd HH:mm:ss */
  followupAt?: string | null
}

/* ==================== 客户联系人（客户选择辅助） ==================== */

/** 对应 `CrmCustomerContactVO` 的展示子集（GET /crm/customer/{id}/contacts） */
export interface ServiceCustomerContactVO {
  id: string
  customerId?: string
  contactName?: string
  departmentName?: string | null
  positionName?: string | null
  mobile?: string | null
  telephone?: string | null
  email?: string | null
  isPrimary?: number | null
  contactStatus?: string | null
}

/* ==================== 本地字典 fallback ==================== */

export const SERVICE_TICKET_TYPE_OPTIONS: ServiceOption[] = [
  { value: 'QUALITY', label: '质量问题' },
  { value: 'DELIVERY', label: '交付问题' },
  { value: 'TECHNICAL', label: '技术问题' },
  { value: 'AFTER_SALES', label: '售后服务' },
  { value: 'COMPLAINT', label: '投诉' },
  { value: 'RETURN', label: '退货' },
  { value: 'EXCHANGE', label: '换货' },
  { value: 'OTHER', label: '其他' }
]

export const SERVICE_PROBLEM_CATEGORY_OPTIONS: ServiceOption[] = [
  { value: 'QUALITY_DEFECT', label: '质量缺陷' },
  { value: 'DIMENSION_DEVIATION', label: '尺寸超差' },
  { value: 'APPEARANCE_DEFECT', label: '外观不良' },
  { value: 'DELIVERY_DELAY', label: '交付延迟' },
  { value: 'QUANTITY_MISMATCH', label: '数量不符' },
  { value: 'TECHNICAL_CONSULT', label: '技术咨询' },
  { value: 'OTHER', label: '其他' }
]

export const SERVICE_PROBLEM_PRIORITY_OPTIONS: ServiceOption[] = [
  { value: 'LOW', label: '低' },
  { value: 'NORMAL', label: '普通' },
  { value: 'HIGH', label: '高' },
  { value: 'URGENT', label: '紧急' }
]

export const SERVICE_TICKET_STATUS_OPTIONS: ServiceOption[] = [
  { value: 'PENDING', label: '待受理' },
  { value: 'ACCEPTED', label: '已受理' },
  { value: 'ASSIGNED', label: '已分派' },
  { value: 'PROCESSING', label: '处理中' },
  { value: 'WAITING_CUSTOMER', label: '待客户反馈' },
  { value: 'WAITING_INTERNAL', label: '待内部处理' },
  { value: 'RESOLVED', label: '已解决' },
  { value: 'CLOSED', label: '已关闭' },
  { value: 'CANCELLED', label: '已取消' }
]

export const SERVICE_PROCESS_TYPE_OPTIONS: ServiceOption[] = [
  { value: 'COMMUNICATION', label: '沟通记录' },
  { value: 'INVESTIGATION', label: '调查分析' },
  { value: 'SOLUTION', label: '处理方案' },
  { value: 'FOLLOWUP', label: '后续跟进' },
  { value: 'OTHER', label: '其他' }
]

export const SERVICE_SATISFACTION_LEVEL_OPTIONS: ServiceOption[] = [
  { value: 'VERY_SATISFIED', label: '非常满意' },
  { value: 'SATISFIED', label: '满意' },
  { value: 'NEUTRAL', label: '一般' },
  { value: 'DISSATISFIED', label: '不满意' }
]

const FALLBACK_LABEL_MAPS: Record<string, Record<string, string>> = {
  crm_service_ticket_type: toLabelMap(SERVICE_TICKET_TYPE_OPTIONS),
  crm_service_problem_category: toLabelMap(SERVICE_PROBLEM_CATEGORY_OPTIONS),
  crm_service_problem_priority: toLabelMap(SERVICE_PROBLEM_PRIORITY_OPTIONS),
  crm_service_ticket_status: toLabelMap(SERVICE_TICKET_STATUS_OPTIONS),
  crm_service_process_type: toLabelMap(SERVICE_PROCESS_TYPE_OPTIONS)
}

function toLabelMap(options: ServiceOption[]): Record<string, string> {
  const map: Record<string, string> = {}
  options.forEach((item) => {
    map[item.value] = item.label
  })
  return map
}

export function serviceOptionLabel(options: ServiceOption[], value?: string | null): string {
  if (!value) return '—'
  const hit = options.find((item) => item.value === value)
  return hit ? hit.label : value
}

/**
 * 字典优先：传入 useDict 取回的字典项（label/value），为空或未命中时回退到本地固定枚举。
 */
export function serviceDictLabel(
  dictItems: Array<{ label?: string; value?: string }> | undefined,
  dictType: string,
  value?: string | null
): string {
  if (!value) return '—'
  const hit = (dictItems || []).find((item) => item.value === value)
  if (hit?.label) return hit.label
  return FALLBACK_LABEL_MAPS[dictType]?.[value] || value
}

export function serviceTicketStatusTagType(status?: string | null): ServiceTagType {
  switch (status) {
    case 'PENDING':
      return 'warning'
    case 'ACCEPTED':
    case 'ASSIGNED':
    case 'PROCESSING':
      return 'primary'
    case 'WAITING_CUSTOMER':
    case 'WAITING_INTERNAL':
      return 'warning'
    case 'RESOLVED':
    case 'CLOSED':
      return 'success'
    case 'CANCELLED':
      return 'danger'
    default:
      return 'info'
  }
}

export function servicePriorityTagType(priority?: string | null): ServiceTagType {
  switch (priority) {
    case 'URGENT':
      return 'danger'
    case 'HIGH':
      return 'warning'
    case 'NORMAL':
      return 'primary'
    case 'LOW':
      return 'info'
    default:
      return 'info'
  }
}

export function serviceSatisfactionTagType(level?: string | null): ServiceTagType {
  switch (level) {
    case 'VERY_SATISFIED':
    case 'SATISFIED':
      return 'success'
    case 'NEUTRAL':
      return 'info'
    case 'DISSATISFIED':
      return 'danger'
    default:
      return 'info'
  }
}

/* ==================== 状态机（对齐 CrmServiceTicketAction） ==================== */

export const SERVICE_TICKET_ACTION_LABELS: Record<ServiceTicketActionCode, string> = {
  ACCEPT: '受理',
  ASSIGN: '分派',
  PROCESS: '新增处理记录',
  RESOLVE: '提交处理结果',
  CLOSE: '关闭',
  REOPEN: '重新打开',
  FEEDBACK: '记录客户反馈'
}

/** 每个动作允许的来源状态（与后端 CrmServiceTicketAction 一致） */
export const SERVICE_TICKET_ACTION_ALLOWED_FROM: Record<
  ServiceTicketActionCode,
  ServiceTicketStatus[]
> = {
  ACCEPT: ['PENDING'],
  ASSIGN: ['ACCEPTED', 'ASSIGNED', 'PROCESSING', 'WAITING_CUSTOMER', 'WAITING_INTERNAL'],
  PROCESS: ['ACCEPTED', 'ASSIGNED', 'PROCESSING', 'WAITING_CUSTOMER', 'WAITING_INTERNAL'],
  RESOLVE: ['ACCEPTED', 'ASSIGNED', 'PROCESSING', 'WAITING_CUSTOMER', 'WAITING_INTERNAL'],
  CLOSE: ['RESOLVED', 'WAITING_CUSTOMER'],
  REOPEN: ['RESOLVED', 'CLOSED'],
  FEEDBACK: ['RESOLVED', 'WAITING_CUSTOMER', 'CLOSED']
}

/** 给定状态可执行的动作（顺序即界面展示顺序） */
export function serviceActionsForStatus(status?: string | null): ServiceTicketActionCode[] {
  if (!status) return []
  return (Object.keys(SERVICE_TICKET_ACTION_ALLOWED_FROM) as ServiceTicketActionCode[]).filter(
    (action) => SERVICE_TICKET_ACTION_ALLOWED_FROM[action].includes(status as ServiceTicketStatus)
  )
}

/**
 * 可编辑服务单的状态。
 * 后端 updateTicket 仅允许 PENDING（待受理）状态修改，其余状态一律拒绝。
 */
export const SERVICE_TICKET_EDITABLE_STATUSES: ServiceTicketStatus[] = ['PENDING']

export function isServiceTicketEditable(status?: string | null): boolean {
  if (!status) return false
  return SERVICE_TICKET_EDITABLE_STATUSES.includes(status as ServiceTicketStatus)
}

/** 0/1 标记转文字 */
export function serviceFlagLabel(value?: number | string | null): string {
  if (value === null || value === undefined || value === '') return '—'
  return Number(value) === 1 ? '是' : '否'
}
