import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type {
  CrmCustomerContactVO,
  CrmCustomerOption
} from '@/types/crm/customer'
import type {
  CrmActivityContactInput,
  CrmActivityEmployeeInput,
  CrmActivityQuery,
  CrmActivitySaveRequest,
  CrmActivityVoidRequest,
  CrmCustomerActivityVO,
  CrmFollowupPlanCancelRequest,
  CrmFollowupPlanCompleteRequest,
  CrmFollowupPlanQuery,
  CrmFollowupPlanSaveRequest,
  CrmFollowupPlanVO,
  CrmTimelineItemVO
} from '@/types/crm/followup'
import type { PageResult } from '@/types/gad/common/api'

/**
 * CRM-02 客户跟进 API（CrmFollowupController，基路径 `/crm/followup`）。
 *
 * - 所有读接口（计划/活动/时间线、详情）：`crm:customer:list`；
 * - 所有写接口（计划新增/编辑/开始/完成/取消、活动新增/编辑/作废）：`crm:customer:edit`；
 * - 本模块自行实现客户远程搜索/联系人加载，不依赖其他并行模块。
 */

const FOLLOWUP_BASE = '/crm/followup'
const CUSTOMER_BASE = '/crm/customer'

type Id = string | number

function valueToText(value: Id | null | undefined): string {
  if (value === null || value === undefined) return ''
  return String(value).trim()
}

function idPath(id: Id, label = 'ID'): string {
  const text = valueToText(id)
  if (text === '') {
    throw new Error(`${label}不能为空`)
  }
  return encodeURIComponent(text)
}

function requiredText(value: string | null | undefined, label: string): string {
  const text = value === null || value === undefined ? '' : value.trim()
  if (text === '') {
    throw new Error(`${label}不能为空`)
  }
  return text
}

function textOrNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const trimmed = value.trim()
  return trimmed === '' ? null : trimmed
}

function idOrNull(value?: Id | null): string | null {
  const text = valueToText(value)
  return text === '' ? null : text
}

function nullableFlag(value?: number | null): number | null {
  if (value === null || value === undefined) return null
  const num = Number(value)
  return Number.isFinite(num) ? Math.trunc(num) : null
}

function nullableNumber(value?: number | string | null): number | null {
  if (value === null || value === undefined || value === '') return null
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function nullableInt(value?: number | null): number | null {
  const num = nullableNumber(value)
  return num === null ? null : Math.trunc(num)
}

/* ------------------------------------------------------------------ */
/* 跟进计划（/crm/followup/plan）                                       */
/* ------------------------------------------------------------------ */

/** 跟进计划分页列表（GET `/crm/followup/plan/list`） */
export async function listFollowupPlans(
  query: CrmFollowupPlanQuery
): Promise<PageResult<CrmFollowupPlanVO>> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/plan/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword?.trim() || undefined,
      planNo: query.planNo?.trim() || undefined,
      planTitle: query.planTitle?.trim() || undefined,
      customerId: valueToText(query.customerId) || undefined,
      contactId: valueToText(query.contactId) || undefined,
      ownerEmployeeId: valueToText(query.ownerEmployeeId) || undefined,
      planType: query.planType?.trim() || undefined,
      priority: query.priority?.trim() || undefined,
      planStatus: query.planStatus?.trim() || undefined,
      sourceActivityId: valueToText(query.sourceActivityId) || undefined,
      overdue: query.overdue === undefined ? undefined : nullableFlag(query.overdue) ?? undefined,
      plannedStartFrom: textOrNull(query.plannedStartFrom) ?? undefined,
      plannedStartTo: textOrNull(query.plannedStartTo) ?? undefined
    }
  })
  return normalizePage<CrmFollowupPlanVO>(unwrapResponse<unknown>(response))
}

/** 跟进计划详情（GET `/crm/followup/plan/{id}`） */
export async function getFollowupPlan(id: Id): Promise<CrmFollowupPlanVO> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/plan/${idPath(id, '计划ID')}`,
    method: 'get'
  })
  return unwrapResponse<CrmFollowupPlanVO>(response)
}

function buildPlanBody(data: CrmFollowupPlanSaveRequest): Record<string, unknown> {
  return {
    customerId: requiredText(data.customerId, '客户'),
    contactId: idOrNull(data.contactId),
    ownerEmployeeId: requiredText(data.ownerEmployeeId, '负责人'),
    deptId: idOrNull(data.deptId),
    sourceActivityId: idOrNull(data.sourceActivityId),
    planType: requiredText(data.planType, '计划类型'),
    planTitle: requiredText(data.planTitle, '计划标题'),
    plannedStartAt: requiredText(data.plannedStartAt, '计划开始时间'),
    plannedEndAt: textOrNull(data.plannedEndAt),
    remindEnabled: nullableFlag(data.remindEnabled),
    remindAt: textOrNull(data.remindAt),
    priority: textOrNull(data.priority),
    planContent: textOrNull(data.planContent),
    remarks: textOrNull(data.remarks),
    version: nullableInt(data.version)
  }
}

/** 新增跟进计划（POST `/crm/followup/plan`，创建后状态 PENDING） */
export async function createFollowupPlan(data: CrmFollowupPlanSaveRequest): Promise<void> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/plan`,
    method: 'post',
    data: buildPlanBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 编辑跟进计划（PUT `/crm/followup/plan/{id}`，仅 PENDING/IN_PROGRESS 可改，必须携带 version） */
export async function updateFollowupPlan(id: Id, data: CrmFollowupPlanSaveRequest): Promise<void> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/plan/${idPath(id, '计划ID')}`,
    method: 'put',
    data: buildPlanBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 开始跟进计划（POST `/crm/followup/plan/{id}/start`，仅 PENDING 可开始） */
export async function startFollowupPlan(id: Id): Promise<void> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/plan/${idPath(id, '计划ID')}/start`,
    method: 'post'
  })
  unwrapResponse<unknown>(response)
}

/** 完成跟进计划（POST `/crm/followup/plan/{id}/complete`，activityId 与 activity 不可同时传） */
export async function completeFollowupPlan(
  id: Id,
  payload?: CrmFollowupPlanCompleteRequest | null
): Promise<void> {
  const hasActivityId = payload?.activityId !== undefined && payload?.activityId !== null && valueToText(payload.activityId) !== ''
  const hasActivity = payload?.activity !== undefined && payload?.activity !== null
  if (hasActivityId && hasActivity) {
    throw new Error('关联已有活动与新增活动不能同时提交')
  }
  const data: Record<string, unknown> = {}
  if (hasActivityId) {
    data.activityId = valueToText(payload?.activityId)
  } else if (hasActivity) {
    data.activity = buildActivityBody(payload!.activity as CrmActivitySaveRequest)
  }
  const response = await request({
    url: `${FOLLOWUP_BASE}/plan/${idPath(id, '计划ID')}/complete`,
    method: 'post',
    data: Object.keys(data).length > 0 ? data : undefined
  })
  unwrapResponse<unknown>(response)
}

/** 取消跟进计划（POST `/crm/followup/plan/{id}/cancel`，原因必填；已完成计划不可取消） */
export async function cancelFollowupPlan(id: Id, data: CrmFollowupPlanCancelRequest): Promise<void> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/plan/${idPath(id, '计划ID')}/cancel`,
    method: 'post',
    data: {
      cancelReason: requiredText(data.cancelReason, '取消原因')
    }
  })
  unwrapResponse<unknown>(response)
}

/* ------------------------------------------------------------------ */
/* 跟进活动（/crm/followup/activity）                                   */
/* ------------------------------------------------------------------ */

/** 跟进活动分页列表（GET `/crm/followup/activity/list`） */
export async function listFollowupActivities(
  query: CrmActivityQuery
): Promise<PageResult<CrmCustomerActivityVO>> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/activity/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword?.trim() || undefined,
      activityNo: query.activityNo?.trim() || undefined,
      subject: query.subject?.trim() || undefined,
      customerId: valueToText(query.customerId) || undefined,
      followupPlanId: valueToText(query.followupPlanId) || undefined,
      contactId: valueToText(query.contactId) || undefined,
      ownerEmployeeId: valueToText(query.ownerEmployeeId) || undefined,
      activityType: query.activityType?.trim() || undefined,
      activityDirection: query.activityDirection?.trim() || undefined,
      activityStatus: query.activityStatus?.trim() || undefined,
      activityStartFrom: textOrNull(query.activityStartFrom) ?? undefined,
      activityStartTo: textOrNull(query.activityStartTo) ?? undefined
    }
  })
  return normalizePage<CrmCustomerActivityVO>(unwrapResponse<unknown>(response))
}

/** 跟进活动详情（GET `/crm/followup/activity/{id}`，含参与联系人/员工） */
export async function getFollowupActivity(id: Id): Promise<CrmCustomerActivityVO> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/activity/${idPath(id, '活动ID')}`,
    method: 'get'
  })
  return unwrapResponse<CrmCustomerActivityVO>(response)
}

function buildActivityContacts(contacts?: CrmActivityContactInput[] | null): Array<Record<string, unknown>> {
  if (!contacts || contacts.length === 0) return []
  return contacts.map((item) => ({
    contactId: requiredText(item.contactId, '参与联系人'),
    participantRole: textOrNull(item.participantRole),
    isPrimary: nullableFlag(item.isPrimary)
  }))
}

function buildActivityEmployees(employees?: CrmActivityEmployeeInput[] | null): Array<Record<string, unknown>> {
  if (!employees || employees.length === 0) return []
  return employees.map((item) => ({
    employeeId: requiredText(item.employeeId, '参与员工'),
    participantRole: textOrNull(item.participantRole)
  }))
}

function buildActivityBody(data: CrmActivitySaveRequest): Record<string, unknown> {
  return {
    customerId: requiredText(data.customerId, '客户'),
    followupPlanId: idOrNull(data.followupPlanId),
    ownerEmployeeId: idOrNull(data.ownerEmployeeId),
    deptId: idOrNull(data.deptId),
    activityType: requiredText(data.activityType, '活动类型'),
    activityDirection: textOrNull(data.activityDirection),
    subject: requiredText(data.subject, '活动主题'),
    activityStartAt: requiredText(data.activityStartAt, '活动开始时间'),
    activityEndAt: textOrNull(data.activityEndAt),
    durationMinutes: nullableInt(data.durationMinutes),
    activityLocation: textOrNull(data.activityLocation),
    activityContent: requiredText(data.activityContent, '活动内容'),
    activityResult: textOrNull(data.activityResult),
    nextAction: textOrNull(data.nextAction),
    nextFollowupAt: textOrNull(data.nextFollowupAt),
    contacts: buildActivityContacts(data.contacts),
    employees: buildActivityEmployees(data.employees),
    version: nullableInt(data.version)
  }
}

/** 新增跟进活动（POST `/crm/followup/activity`） */
export async function createFollowupActivity(data: CrmActivitySaveRequest): Promise<void> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/activity`,
    method: 'post',
    data: buildActivityBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 编辑跟进活动（PUT `/crm/followup/activity/{id}`，仅 NORMAL 可改，必须携带 version） */
export async function updateFollowupActivity(id: Id, data: CrmActivitySaveRequest): Promise<void> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/activity/${idPath(id, '活动ID')}`,
    method: 'put',
    data: buildActivityBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 作废跟进活动（POST `/crm/followup/activity/{id}/void`，原因必填；已作废不可重复作废） */
export async function voidFollowupActivity(id: Id, data: CrmActivityVoidRequest): Promise<void> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/activity/${idPath(id, '活动ID')}/void`,
    method: 'post',
    data: {
      voidReason: requiredText(data.voidReason, '作废原因')
    }
  })
  unwrapResponse<unknown>(response)
}

/* ------------------------------------------------------------------ */
/* 客户时间线                                                          */
/* ------------------------------------------------------------------ */

/** 客户时间线（GET `/crm/followup/customer/{customerId}/timeline?limit=`，默认 200，最大 1000） */
export async function getCustomerTimeline(customerId: Id, limit = 200): Promise<CrmTimelineItemVO[]> {
  const response = await request({
    url: `${FOLLOWUP_BASE}/customer/${idPath(customerId, '客户ID')}/timeline`,
    method: 'get',
    params: {
      limit
    }
  })
  return normalizeRows<CrmTimelineItemVO>(unwrapResponse<unknown>(response))
}

/* ------------------------------------------------------------------ */
/* 辅助下拉数据（自行实现，供本页远程搜索/关联选择）                     */
/* ------------------------------------------------------------------ */

/** 客户远程搜索（自行调用 GET `/crm/customer/list`，不依赖其他并行模块） */
export async function loadCustomerOptions(keyword?: string, pageSize = 20): Promise<CrmCustomerOption[]> {
  const response = await request({
    url: `${CUSTOMER_BASE}/list`,
    method: 'get',
    params: {
      pageNum: 1,
      pageSize,
      keyword: keyword?.trim() || undefined
    }
  })
  const page = normalizePage<Record<string, unknown>>(unwrapResponse<unknown>(response))
  return page.rows.map((row) => {
    const id = valueToText(row.id as Id | null | undefined)
    const name = typeof row.customerName === 'string' ? row.customerName : ''
    const code = typeof row.customerCode === 'string' ? row.customerCode : ''
    return {
      id,
      customerName: name,
      customerCode: code,
      label: code ? `${code} - ${name}` : name
    }
  }).filter((item) => item.id !== '')
}

/** 某客户的联系人列表（GET `/crm/customer/{customerId}/contacts`） */
export async function loadCustomerContacts(customerId: Id): Promise<CrmCustomerContactVO[]> {
  const response = await request({
    url: `${CUSTOMER_BASE}/${idPath(customerId, '客户ID')}/contacts`,
    method: 'get'
  })
  return normalizeRows<CrmCustomerContactVO>(unwrapResponse<unknown>(response))
}

/** 某客户的可关联跟进计划（GET `/crm/followup/plan/list`，供活动表单选择） */
export async function loadCustomerPlanOptions(customerId: Id, pageSize = 100): Promise<CrmFollowupPlanVO[]> {
  const page = await listFollowupPlans({
    pageNum: 1,
    pageSize,
    customerId: valueToText(customerId)
  })
  return page.rows
}
