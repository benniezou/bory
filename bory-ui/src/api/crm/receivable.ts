import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  CollectionFollowupQuery,
  CollectionFollowupSavePayload,
  CollectionFollowupVO,
  CrmContractOption,
  CrmCustomerOption,
  CrmReceivablePlanOption,
  ErpReceiptQuery,
  ErpReceiptSyncVO,
  OverdueReceivableQuery,
  OverdueReceivableVO,
  PaymentRecordQuery,
  PaymentRecordSavePayload,
  PaymentRecordVO,
  ReceiptAllocationQuery,
  ReceiptAllocationSyncVO,
  ReceivableAdjustmentApprovePayload,
  ReceivableAdjustmentCreatePayload,
  ReceivableAdjustmentQuery,
  ReceivableAdjustmentVO,
  ReceivablePlanQuery,
  ReceivablePlanSavePayload,
  ReceivablePlanVO
} from '@/types/crm/receivable'

/**
 * CRM-05 应收与回款 API（权限 crm:receivable:list / crm:receivable:adjust）。
 *
 * 真实后端契约（CrmReceivableController）：
 * - 应收计划：GET /crm/receivable/plan/list、GET /crm/receivable/plan/{id}、
 *   POST /crm/receivable/plan、PUT /crm/receivable/plan/{id}（仅未同步 ERP 可编辑）；
 * - 计划调整：POST /crm/receivable/plan/{id}/adjustment、GET /crm/receivable/adjustment/list、
 *   GET /crm/receivable/adjustment/{id}、POST /crm/receivable/adjustment/{id}/approve、
 *   POST /crm/receivable/adjustment/{id}/apply；
 * - 付款申报：POST /crm/receivable/payment/record、GET /crm/receivable/payment/list；
 * - 催收跟进：POST /crm/receivable/collection/followup、GET /crm/receivable/collection/followup/list；
 * - 逾期账款：GET /crm/receivable/overdue/list；
 * - ERP 到账/到账分配只读：GET /crm/receivable/receipt/list、GET /crm/receivable/receipt/allocation/list；
 * - 客户/合同/应收计划选项由本模块封装真实列表接口，接口不可用时返回空集合，由页面降级为手工输入；
 * - 写请求由 request 拦截器自动附带 X-No-Duplicate-Submit，无需页面处理。
 */

const BASE_URL = '/crm/receivable'

const SILENT_HEADERS: Record<string, string> = { silentErrorMessage: 'true' }

function idPath(id: string): string {
  return encodeURIComponent(String(id))
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function trimToUndefined(value?: string | null): string | undefined {
  const text = (value ?? '').trim()
  return text === '' ? undefined : text
}

function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function optionalIdParam(value?: string | null): string | undefined {
  const text = (value ?? '').trim()
  return text === '' ? undefined : text
}

function toId(value: unknown): string | null {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  return text === '' ? null : text
}

function strOrNull(value: unknown): string | null {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  return text === '' ? null : text
}

function decOrNull(value: unknown): string | number | null {
  if (value === null || value === undefined || value === '') return null
  return typeof value === 'number' ? value : String(value)
}

/* ==================== 应收计划 ==================== */

export async function listReceivablePlans(query: ReceivablePlanQuery): Promise<PageResult<ReceivablePlanVO>> {
  const response = await request({
    url: `${BASE_URL}/plan/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      planNo: trimToUndefined(query.planNo),
      customerId: optionalIdParam(query.customerId),
      contractId: optionalIdParam(query.contractId),
      planStatus: trimToUndefined(query.planStatus),
      erpSynced: query.erpSynced,
      planDateFrom: trimToUndefined(query.planDateFrom),
      planDateTo: trimToUndefined(query.planDateTo)
    }
  })
  return normalizePage<ReceivablePlanVO>(unwrapResponse<unknown>(response))
}

export async function getReceivablePlan(id: string): Promise<ReceivablePlanVO> {
  const response = await request({
    url: `${BASE_URL}/plan/${idPath(id)}`,
    method: 'get'
  })
  return unwrapResponse<ReceivablePlanVO>(response)
}

function buildPlanBody(payload: ReceivablePlanSavePayload): Record<string, unknown> {
  return {
    customerId: trimToNull(payload.customerId),
    contractId: trimToNull(payload.contractId),
    contractChangeId: trimToNull(payload.contractChangeId),
    installmentNo: payload.installmentNo,
    installmentName: (payload.installmentName ?? '').trim(),
    paymentCondition: trimToNull(payload.paymentCondition),
    planRatio: payload.planRatio ?? null,
    currencyCode: trimToUndefined(payload.currencyCode)?.toUpperCase() ?? null,
    planAmount: payload.planAmount,
    planDate: trimToUndefined(payload.planDate) ?? null,
    remarks: trimToNull(payload.remarks),
    version: payload.version
  }
}

export async function createReceivablePlan(payload: ReceivablePlanSavePayload): Promise<ReceivablePlanVO> {
  const response = await request({
    url: `${BASE_URL}/plan`,
    method: 'post',
    data: buildPlanBody(payload)
  })
  return unwrapResponse<ReceivablePlanVO>(response)
}

export async function updateReceivablePlan(
  id: string,
  payload: ReceivablePlanSavePayload
): Promise<ReceivablePlanVO> {
  const response = await request({
    url: `${BASE_URL}/plan/${idPath(id)}`,
    method: 'put',
    data: buildPlanBody(payload)
  })
  return unwrapResponse<ReceivablePlanVO>(response)
}

/* ==================== 应收计划调整 ==================== */

export async function listReceivableAdjustments(
  query: ReceivableAdjustmentQuery
): Promise<PageResult<ReceivableAdjustmentVO>> {
  const response = await request({
    url: `${BASE_URL}/adjustment/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      adjustmentNo: trimToUndefined(query.adjustmentNo),
      receivablePlanId: optionalIdParam(query.receivablePlanId),
      contractId: optionalIdParam(query.contractId),
      adjustStatus: trimToUndefined(query.adjustStatus)
    }
  })
  return normalizePage<ReceivableAdjustmentVO>(unwrapResponse<unknown>(response))
}

export async function getReceivableAdjustment(id: string): Promise<ReceivableAdjustmentVO> {
  const response = await request({
    url: `${BASE_URL}/adjustment/${idPath(id)}`,
    method: 'get'
  })
  return unwrapResponse<ReceivableAdjustmentVO>(response)
}

export async function createReceivableAdjustment(
  planId: string,
  payload: ReceivableAdjustmentCreatePayload
): Promise<ReceivableAdjustmentVO> {
  const response = await request({
    url: `${BASE_URL}/plan/${idPath(planId)}/adjustment`,
    method: 'post',
    data: {
      afterAmount: payload.afterAmount,
      afterDate: trimToUndefined(payload.afterDate) ?? null,
      adjustReason: (payload.adjustReason ?? '').trim(),
      contractChangeId: trimToNull(payload.contractChangeId)
    }
  })
  return unwrapResponse<ReceivableAdjustmentVO>(response)
}

export async function approveReceivableAdjustment(
  id: string,
  payload: ReceivableAdjustmentApprovePayload
): Promise<ReceivableAdjustmentVO> {
  const response = await request({
    url: `${BASE_URL}/adjustment/${idPath(id)}/approve`,
    method: 'post',
    data: {
      approved: payload.approved,
      version: payload.version
    }
  })
  return unwrapResponse<ReceivableAdjustmentVO>(response)
}

/** 应用已审批通过的调整（服务端回写计划，无需请求体）。 */
export async function applyReceivableAdjustment(id: string): Promise<ReceivableAdjustmentVO> {
  const response = await request({
    url: `${BASE_URL}/adjustment/${idPath(id)}/apply`,
    method: 'post'
  })
  return unwrapResponse<ReceivableAdjustmentVO>(response)
}

/* ==================== 客户付款申报 ==================== */

export async function listPaymentRecords(query: PaymentRecordQuery): Promise<PageResult<PaymentRecordVO>> {
  const response = await request({
    url: `${BASE_URL}/payment/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      paymentNo: trimToUndefined(query.paymentNo),
      customerId: optionalIdParam(query.customerId),
      contractId: optionalIdParam(query.contractId),
      receivablePlanId: optionalIdParam(query.receivablePlanId),
      paymentStatus: trimToUndefined(query.paymentStatus),
      paymentMethod: trimToUndefined(query.paymentMethod),
      paymentDateFrom: trimToUndefined(query.paymentDateFrom),
      paymentDateTo: trimToUndefined(query.paymentDateTo)
    }
  })
  return normalizePage<PaymentRecordVO>(unwrapResponse<unknown>(response))
}

export async function recordPayment(payload: PaymentRecordSavePayload): Promise<PaymentRecordVO> {
  const response = await request({
    url: `${BASE_URL}/payment/record`,
    method: 'post',
    data: {
      customerId: trimToNull(payload.customerId),
      contractId: trimToNull(payload.contractId),
      receivablePlanId: trimToNull(payload.receivablePlanId),
      paymentDate: trimToUndefined(payload.paymentDate) ?? null,
      paymentAmount: payload.paymentAmount,
      currencyCode: trimToUndefined(payload.currencyCode)?.toUpperCase() ?? null,
      payerName: trimToNull(payload.payerName),
      paymentReference: trimToNull(payload.paymentReference),
      paymentMethod: trimToUndefined(payload.paymentMethod) ?? null,
      remarks: trimToNull(payload.remarks)
    }
  })
  return unwrapResponse<PaymentRecordVO>(response)
}

/* ==================== 应收催收跟进 ==================== */

export async function listCollectionFollowups(
  query: CollectionFollowupQuery
): Promise<PageResult<CollectionFollowupVO>> {
  const response = await request({
    url: `${BASE_URL}/collection/followup/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      followupNo: trimToUndefined(query.followupNo),
      customerId: optionalIdParam(query.customerId),
      contractId: optionalIdParam(query.contractId),
      receivablePlanId: optionalIdParam(query.receivablePlanId),
      ownerEmployeeId: optionalIdParam(query.ownerEmployeeId),
      followupType: trimToUndefined(query.followupType),
      followupStatus: trimToUndefined(query.followupStatus),
      followupAtFrom: trimToUndefined(query.followupAtFrom),
      followupAtTo: trimToUndefined(query.followupAtTo)
    }
  })
  return normalizePage<CollectionFollowupVO>(unwrapResponse<unknown>(response))
}

export async function createCollectionFollowup(
  payload: CollectionFollowupSavePayload
): Promise<CollectionFollowupVO> {
  const response = await request({
    url: `${BASE_URL}/collection/followup`,
    method: 'post',
    data: {
      customerId: trimToNull(payload.customerId),
      contractId: trimToNull(payload.contractId),
      receivablePlanId: trimToNull(payload.receivablePlanId),
      ownerEmployeeId: trimToNull(payload.ownerEmployeeId),
      followupType: trimToUndefined(payload.followupType) ?? null,
      followupAt: trimToUndefined(payload.followupAt) ?? null,
      contactPerson: trimToNull(payload.contactPerson),
      followupResult: (payload.followupResult ?? '').trim(),
      nextFollowupAt: trimToNull(payload.nextFollowupAt),
      remarks: trimToNull(payload.remarks)
    }
  })
  return unwrapResponse<CollectionFollowupVO>(response)
}

/* ==================== 逾期应收（只读） ==================== */

export async function listOverdueReceivables(
  query: OverdueReceivableQuery
): Promise<PageResult<OverdueReceivableVO>> {
  const response = await request({
    url: `${BASE_URL}/overdue/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      planNo: trimToUndefined(query.planNo),
      customerId: optionalIdParam(query.customerId),
      contractId: optionalIdParam(query.contractId)
    }
  })
  return normalizePage<OverdueReceivableVO>(unwrapResponse<unknown>(response))
}

/* ==================== ERP 到账 / 到账分配同步（只读） ==================== */

export async function listErpReceipts(query: ErpReceiptQuery): Promise<PageResult<ErpReceiptSyncVO>> {
  const response = await request({
    url: `${BASE_URL}/receipt/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      customerId: optionalIdParam(query.customerId),
      contractId: optionalIdParam(query.contractId),
      syncStatus: trimToUndefined(query.syncStatus),
      erpStatus: trimToUndefined(query.erpStatus),
      writeoffStatus: trimToUndefined(query.writeoffStatus),
      receiptDateFrom: trimToUndefined(query.receiptDateFrom),
      receiptDateTo: trimToUndefined(query.receiptDateTo)
    }
  })
  return normalizePage<ErpReceiptSyncVO>(unwrapResponse<unknown>(response))
}

export async function listReceiptAllocations(
  query: ReceiptAllocationQuery
): Promise<PageResult<ReceiptAllocationSyncVO>> {
  const response = await request({
    url: `${BASE_URL}/receipt/allocation/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      customerId: optionalIdParam(query.customerId),
      erpReceiptId: trimToUndefined(query.erpReceiptId),
      erpReceivableId: trimToUndefined(query.erpReceivableId),
      receiptSyncId: optionalIdParam(query.receiptSyncId),
      receivableSyncId: optionalIdParam(query.receivableSyncId),
      syncStatus: trimToUndefined(query.syncStatus),
      allocationDateFrom: trimToUndefined(query.allocationDateFrom),
      allocationDateTo: trimToUndefined(query.allocationDateTo)
    }
  })
  return normalizePage<ReceiptAllocationSyncVO>(unwrapResponse<unknown>(response))
}

/* ==================== 本模块选项封装（客户 / 合同 / 应收计划） ==================== */

interface CustomerOptionRow {
  id?: string | number
  customerCode?: string
  customerName?: string
  customerStatus?: string
  taxpayerNo?: string
  mainPhone?: string
  mainEmail?: string
  creditCurrencyCode?: string
}

function toCustomerOption(row: unknown): CrmCustomerOption | null {
  if (!isRecord(row)) return null
  const typed = row as CustomerOptionRow
  const id = toId(typed.id)
  const customerName = strOrNull(typed.customerName)
  if (!id || !customerName) return null
  const customerCode = strOrNull(typed.customerCode)
  return {
    id,
    label: customerCode ? `${customerName}（${customerCode}）` : customerName,
    customerCode,
    customerName,
    customerStatus: strOrNull(typed.customerStatus),
    taxpayerNo: strOrNull(typed.taxpayerNo),
    mainPhone: strOrNull(typed.mainPhone),
    mainEmail: strOrNull(typed.mainEmail),
    currencyCode: strOrNull(typed.creditCurrencyCode)
  }
}

/** 客户下拉：真实接口 GET /crm/customer/list（需 crm:customer:list，失败时返回空集合由页面降级为手工输入）。 */
export async function listReceivableCustomerOptions(keyword?: string): Promise<CrmCustomerOption[]> {
  try {
    const response = await request({
      url: '/crm/customer/list',
      method: 'get',
      headers: SILENT_HEADERS,
      params: {
        pageNum: 1,
        pageSize: 50,
        keyword: trimToUndefined(keyword)
      }
    })
    const page = normalizePage<unknown>(unwrapResponse<unknown>(response))
    return page.rows.map(toCustomerOption).filter((item): item is CrmCustomerOption => item !== null)
  } catch {
    return []
  }
}

/** 客户简要资料：真实接口 GET /crm/customer/{id}（用于带出默认币种），失败返回 null。 */
export async function getReceivableCustomerBrief(customerId: string): Promise<CrmCustomerOption | null> {
  try {
    const response = await request({
      url: `/crm/customer/${idPath(customerId)}`,
      method: 'get',
      headers: SILENT_HEADERS
    })
    return toCustomerOption(unwrapResponse<unknown>(response))
  } catch {
    return null
  }
}

interface ContractOptionRow {
  id?: string | number
  contractNo?: string
  contractName?: string
  customerId?: string | number
  customerNameSnapshot?: string
  currencyCode?: string
  currentAmount?: string | number
  contractStatus?: string
}

function toContractOption(row: unknown): CrmContractOption | null {
  if (!isRecord(row)) return null
  const typed = row as ContractOptionRow
  const id = toId(typed.id)
  if (!id) return null
  const contractNo = strOrNull(typed.contractNo)
  const contractName = strOrNull(typed.contractName)
  const label = [contractNo, contractName].filter((part): part is string => Boolean(part)).join(' ') || id
  return {
    id,
    label,
    contractNo,
    contractName,
    customerId: toId(typed.customerId),
    customerName: strOrNull(typed.customerNameSnapshot),
    currencyCode: strOrNull(typed.currencyCode),
    currentAmount: decOrNull(typed.currentAmount),
    contractStatus: strOrNull(typed.contractStatus)
  }
}

/** 合同下拉：真实接口 GET /crm/contract/list；接口不可用时返回空集合，表单允许手工输入。 */
export async function listReceivableContractOptions(params?: {
  keyword?: string
  customerId?: string
}): Promise<CrmContractOption[]> {
  try {
    const response = await request({
      url: '/crm/contract/list',
      method: 'get',
      headers: SILENT_HEADERS,
      params: {
        pageNum: 1,
        pageSize: 50,
        keyword: trimToUndefined(params?.keyword),
        customerId: optionalIdParam(params?.customerId)
      }
    })
    const page = normalizePage<unknown>(unwrapResponse<unknown>(response))
    return page.rows.map(toContractOption).filter((item): item is CrmContractOption => item !== null)
  } catch {
    return []
  }
}

function toPlanOption(row: unknown): CrmReceivablePlanOption | null {
  if (!isRecord(row)) return null
  const record = row as Partial<ReceivablePlanVO>
  const id = toId(record.id)
  if (!id) return null
  const planNo = strOrNull(record.planNo)
  const installmentName = strOrNull(record.installmentName)
  const customerName = strOrNull(record.customerName)
  const parts = [
    planNo ?? id,
    installmentName
      ? record.installmentNo != null
        ? `第${record.installmentNo}期 ${installmentName}`
        : installmentName
      : '',
    customerName ?? ''
  ].filter((part) => part !== '')
  return {
    id,
    label: parts.join(' / '),
    planNo,
    customerId: toId(record.customerId),
    contractId: toId(record.contractId),
    installmentNo: typeof record.installmentNo === 'number' ? record.installmentNo : null,
    installmentName,
    planAmount: decOrNull(record.planAmount),
    planDate: strOrNull(record.planDate),
    currencyCode: strOrNull(record.currencyCode),
    planStatus: strOrNull(record.planStatus),
    erpReceivableId: strOrNull(record.erpReceivableId)
  }
}

/** 应收计划下拉：复用 GET /crm/receivable/plan/list；失败时返回空集合由页面降级。 */
export async function listReceivablePlanOptions(params?: {
  keyword?: string
  customerId?: string
  contractId?: string
}): Promise<CrmReceivablePlanOption[]> {
  try {
    const response = await request({
      url: `${BASE_URL}/plan/list`,
      method: 'get',
      headers: SILENT_HEADERS,
      params: {
        pageNum: 1,
        pageSize: 100,
        keyword: trimToUndefined(params?.keyword),
        customerId: optionalIdParam(params?.customerId),
        contractId: optionalIdParam(params?.contractId)
      }
    })
    const page = normalizePage<unknown>(unwrapResponse<unknown>(response))
    return page.rows.map(toPlanOption).filter((item): item is CrmReceivablePlanOption => item !== null)
  } catch {
    return []
  }
}
