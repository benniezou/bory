import request from '@/utils/request'
import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type { Id, SelectOption, SelectQuery } from '@/types/gad/common/selector'
import type { RemoteSelectLoader } from '@/composables/gad/common/useRemoteSelect'
import type {
  ServiceAcceptPayload,
  ServiceAssignPayload,
  ServiceClosePayload,
  ServiceCustomerContactVO,
  ServiceFeedbackPayload,
  ServiceProcessPayload,
  ServiceReopenPayload,
  ServiceResolvePayload,
  ServiceTicketDetailVO,
  ServiceTicketQuery,
  ServiceTicketSavePayload,
  ServiceTicketVO
} from '@/types/crm/service'

/**
 * CRM-07 客户服务 API（基路径 `/crm/service`，对应 CrmServiceController）。
 *
 * - 列表/详情：GET /crm/service/ticket/list、GET /crm/service/ticket/{id}
 * - 创建/修改：POST /crm/service/ticket、PUT /crm/service/ticket/{id}
 * - 状态动作：accept / assign / process / resolve / close / reopen / feedback
 * - 客户选择器数据源在本文件内自行封装（GET /crm/customer/list、GET /crm/customer/{id}），
 *   不依赖其他并行 CRM 模块文件。
 *
 * 请求/响应统一走 @/utils/request + unwrapResponse/normalizePage/normalizeRows；
 * 写请求由 request 拦截器自动附加 X-No-Duplicate-Submit。
 */

const BASE_URL = '/crm/service'
const CUSTOMER_BASE_URL = '/crm/customer'

type IdValue = string | number

function idPath(id: IdValue): string {
  return encodeURIComponent(String(id))
}

function textOrNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const trimmed = value.trim()
  return trimmed === '' ? null : trimmed
}

function optionalId(value?: IdValue | null): string | null {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  return text === '' ? null : text
}

function optionalNumber(value?: number | string | null): number | null {
  if (value === null || value === undefined || value === '') return null
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function nullableFlag(value?: number | boolean | null): number | null {
  if (value === null || value === undefined) return null
  if (typeof value === 'boolean') return value ? 1 : 0
  return value
}

/* ==================== 服务单列表 / 详情 ==================== */

export async function listServiceTickets(
  query: ServiceTicketQuery
): Promise<PageResult<ServiceTicketVO>> {
  const response = await request({
    url: `${BASE_URL}/ticket/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: textOrNull(query.keyword) ?? undefined,
      ticketNo: textOrNull(query.ticketNo) ?? undefined,
      ticketTitle: textOrNull(query.ticketTitle) ?? undefined,
      customerId: optionalId(query.customerId) ?? undefined,
      contactId: optionalId(query.contactId) ?? undefined,
      ticketType: query.ticketType || undefined,
      problemCategory: query.problemCategory || undefined,
      ticketStatus: query.ticketStatus || undefined,
      problemPriority: query.problemPriority || undefined,
      responsibleEmployeeId: optionalId(query.responsibleEmployeeId) ?? undefined,
      deptId: optionalId(query.deptId) ?? undefined,
      overdue: query.overdue ?? undefined,
      receivedFrom: query.receivedFrom || undefined,
      receivedTo: query.receivedTo || undefined,
      customerFeedbackFrom: query.customerFeedbackFrom || undefined,
      customerFeedbackTo: query.customerFeedbackTo || undefined,
      expectedFinishFrom: query.expectedFinishFrom || undefined,
      expectedFinishTo: query.expectedFinishTo || undefined
    }
  })
  return normalizePage<ServiceTicketVO>(unwrapResponse<unknown>(response))
}

function normalizeDetail(value: unknown): ServiceTicketDetailVO {
  const data = (value && typeof value === 'object' ? value : null) as Partial<ServiceTicketDetailVO> | null
  return {
    ticket: data?.ticket ?? null,
    items: Array.isArray(data?.items) ? data.items : [],
    assignments: Array.isArray(data?.assignments) ? data.assignments : [],
    processes: Array.isArray(data?.processes) ? data.processes : [],
    feedbacks: Array.isArray(data?.feedbacks) ? data.feedbacks : []
  }
}

export async function getServiceTicket(id: IdValue): Promise<ServiceTicketDetailVO> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}`,
    method: 'get'
  })
  return normalizeDetail(unwrapResponse<unknown>(response))
}

/* ==================== 创建 / 修改 ==================== */

function buildSaveBody(data: ServiceTicketSavePayload): Record<string, unknown> {
  return {
    customerId: optionalId(data.customerId),
    contactId: optionalId(data.contactId),
    ticketType: data.ticketType,
    problemCategory: textOrNull(data.problemCategory),
    ticketTitle: data.ticketTitle.trim(),
    problemDescription: textOrNull(data.problemDescription),
    customerRequirement: textOrNull(data.customerRequirement),
    complaintLevel: textOrNull(data.complaintLevel),
    problemPriority: textOrNull(data.problemPriority),
    contractId: optionalId(data.contractId),
    productId: optionalId(data.productId),
    salesOrderId: optionalId(data.salesOrderId),
    batchCode: textOrNull(data.batchCode),
    customerFeedbackAt: textOrNull(data.customerFeedbackAt),
    expectedFinishAt: textOrNull(data.expectedFinishAt),
    responsibleEmployeeId: optionalId(data.responsibleEmployeeId),
    deptId: optionalId(data.deptId),
    isQualityIssue: nullableFlag(data.isQualityIssue),
    qmsIssueId: optionalId(data.qmsIssueId),
    erpReturnId: textOrNull(data.erpReturnId),
    erpRepairId: textOrNull(data.erpRepairId),
    remarks: textOrNull(data.remarks),
    items: (data.items || []).map((item) => ({
      problemCategory: textOrNull(item.problemCategory),
      productId: optionalId(item.productId),
      productCode: textOrNull(item.productCode),
      productName: textOrNull(item.productName),
      specification: textOrNull(item.specification),
      batchCode: textOrNull(item.batchCode),
      affectedQuantity: optionalNumber(item.affectedQuantity),
      affectedUnit: textOrNull(item.affectedUnit),
      problemDescription: item.problemDescription.trim(),
      customerRequirement: textOrNull(item.customerRequirement)
    })),
    version: data.version ?? null
  }
}

/** 创建服务单（后端返回 CrmServiceTicketDetailVO） */
export async function createServiceTicket(
  data: ServiceTicketSavePayload
): Promise<ServiceTicketDetailVO> {
  const response = await request({
    url: `${BASE_URL}/ticket`,
    method: 'post',
    data: buildSaveBody(data)
  })
  return normalizeDetail(unwrapResponse<unknown>(response))
}

/** 修改服务单（仅 PENDING 状态可改；后端返回 CrmServiceTicketDetailVO） */
export async function updateServiceTicket(
  id: IdValue,
  data: ServiceTicketSavePayload
): Promise<ServiceTicketDetailVO> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}`,
    method: 'put',
    data: buildSaveBody(data)
  })
  return normalizeDetail(unwrapResponse<unknown>(response))
}

/* ==================== 状态动作 ==================== */

/** 受理：PENDING -> ACCEPTED（CrmServiceDtos.AcceptRequest） */
export async function acceptServiceTicket(
  id: IdValue,
  data: ServiceAcceptPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}/accept`,
    method: 'post',
    data: {
      responsibleEmployeeId: optionalId(data.responsibleEmployeeId),
      deptId: optionalId(data.deptId),
      reason: textOrNull(data.reason)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 分派：-> ASSIGNED（CrmServiceDtos.AssignRequest） */
export async function assignServiceTicket(
  id: IdValue,
  data: ServiceAssignPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}/assign`,
    method: 'post',
    data: {
      toEmployeeId: optionalId(data.toEmployeeId),
      toDeptId: optionalId(data.toDeptId),
      assignmentReason: textOrNull(data.assignmentReason)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 新增处理记录：-> PROCESSING（CrmServiceDtos.ProcessRequest） */
export async function processServiceTicket(
  id: IdValue,
  data: ServiceProcessPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}/process`,
    method: 'post',
    data: {
      processType: textOrNull(data.processType),
      processTitle: textOrNull(data.processTitle),
      processContent: data.processContent.trim(),
      investigationResult: textOrNull(data.investigationResult),
      solutionContent: textOrNull(data.solutionContent),
      isCustomerVisible: nullableFlag(data.isCustomerVisible),
      nextFollowupAt: textOrNull(data.nextFollowupAt),
      processEmployeeId: optionalId(data.processEmployeeId)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 提交处理结果：-> RESOLVED（CrmServiceDtos.ResolveRequest） */
export async function resolveServiceTicket(
  id: IdValue,
  data: ServiceResolvePayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}/resolve`,
    method: 'post',
    data: {
      resolveContent: data.resolveContent.trim(),
      investigationResult: textOrNull(data.investigationResult),
      isCustomerVisible: nullableFlag(data.isCustomerVisible),
      nextFollowupAt: textOrNull(data.nextFollowupAt)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 关闭：-> CLOSED（CrmServiceDtos.CloseRequest） */
export async function closeServiceTicket(
  id: IdValue,
  data: ServiceClosePayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}/close`,
    method: 'post',
    data: {
      closeReason: data.closeReason.trim()
    }
  })
  unwrapResponse<unknown>(response)
}

/** 重新打开：-> PROCESSING（CrmServiceDtos.ReopenRequest） */
export async function reopenServiceTicket(
  id: IdValue,
  data: ServiceReopenPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}/reopen`,
    method: 'post',
    data: {
      reopenReason: data.reopenReason.trim()
    }
  })
  unwrapResponse<unknown>(response)
}

/** 记录客户反馈（CrmServiceDtos.FeedbackRequest） */
export async function feedbackServiceTicket(
  id: IdValue,
  data: ServiceFeedbackPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/ticket/${idPath(id)}/feedback`,
    method: 'post',
    data: {
      customerConfirmed: nullableFlag(data.customerConfirmed),
      satisfactionScore: optionalNumber(data.satisfactionScore),
      satisfactionLevel: textOrNull(data.satisfactionLevel),
      feedbackContent: textOrNull(data.feedbackContent),
      feedbackContactId: optionalId(data.feedbackContactId),
      feedbackAt: textOrNull(data.feedbackAt),
      needFollowup: nullableFlag(data.needFollowup),
      followupAt: textOrNull(data.followupAt)
    }
  })
  unwrapResponse<unknown>(response)
}

/* ==================== 客户选择器（本模块自封装，仅用 /crm/customer） ==================== */

interface CrmCustomerRow {
  id?: string | number
  customerCode?: string
  customerName?: string
  customerStatus?: string
}

function mapCustomerOption(row: CrmCustomerRow): SelectOption | null {
  if (row.id === undefined || row.id === null) return null
  const id = String(row.id)
  const name = row.customerName || id
  const code = row.customerCode || ''
  return {
    id,
    label: code ? `${code} - ${name}` : name,
    code: code || undefined,
    status: row.customerStatus,
    extra: {
      customerName: row.customerName,
      customerCode: row.customerCode,
      customerStatus: row.customerStatus
    }
  }
}

async function searchCustomerOptions(
  query: SelectQuery,
  signal?: AbortSignal
): Promise<SelectOption[]> {
  const keyword = query.keyword?.trim()
  const response = await request({
    url: `${CUSTOMER_BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum ?? 1,
      pageSize: query.pageSize ?? 20,
      keyword: keyword === '' ? undefined : keyword,
      customerName: keyword === '' ? undefined : keyword
    },
    signal
  })
  return normalizeRows<CrmCustomerRow>(unwrapResponse<unknown>(response))
    .map(mapCustomerOption)
    .filter((item): item is SelectOption => item !== null)
}

async function loadCustomerSelected(
  id: Id,
  signal?: AbortSignal
): Promise<SelectOption | null> {
  try {
    const response = await request({
      url: `${CUSTOMER_BASE_URL}/${encodeURIComponent(String(id))}`,
      method: 'get',
      signal
    })
    const data = unwrapResponse<CrmCustomerRow | null>(response)
    if (!data || typeof data !== 'object' || data.id === undefined || data.id === null) return null
    return mapCustomerOption(data)
  } catch {
    return null
  }
}

/** CRM 客户远程选择器 loader：搜索走 /crm/customer/list，回显走 /crm/customer/{id} */
export const crmCustomerSelectorLoader: RemoteSelectLoader = {
  search: (query, signal) => searchCustomerOptions(query, signal),
  loadSelected: (id, signal) => loadCustomerSelected(id, signal)
}

/** 客户联系人列表（GET /crm/customer/{id}/contacts） */
export async function listCustomerContacts(customerId: IdValue): Promise<ServiceCustomerContactVO[]> {
  const response = await request({
    url: `${CUSTOMER_BASE_URL}/${idPath(customerId)}/contacts`,
    method: 'get'
  })
  return normalizeRows<ServiceCustomerContactVO>(unwrapResponse<unknown>(response))
}
