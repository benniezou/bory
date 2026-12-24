import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type { CrmContractOption, CrmCustomerOption } from '@/types/crm/receivable'
import type {
  InvoiceApplicationApprovePayload,
  InvoiceApplicationItemPayload,
  InvoiceApplicationQuery,
  InvoiceApplicationRejectPayload,
  InvoiceApplicationSavePayload,
  InvoiceApplicationVO,
  InvoiceRelationQuery,
  InvoiceRelationSyncVO,
  InvoiceSyncOption,
  InvoiceSyncQuery,
  InvoiceSyncVO
} from '@/types/crm/invoice'

/**
 * CRM-06 销售发票管理 API（权限 crm:invoice:list / crm:invoice:approve）。
 *
 * 真实后端契约：
 * - 开票申请：GET /crm/invoice/application/list、GET /crm/invoice/application/{id}、
 *   POST /crm/invoice/application、PUT /crm/invoice/application/{id}、
 *   POST /crm/invoice/application/{id}/submit|approve|reject；
 * - ERP 发票同步 GET /crm/invoice/sync/list、发票业务关联 GET /crm/invoice/relation/list 只读；
 * - 客户/合同选项由本模块封装真实列表接口（/crm/customer/list、/crm/contract/list），
 *   接口不可用（无权限等）时返回空集合由页面降级为手工输入；
 * - 写请求由 request 拦截器自动附带 X-No-Duplicate-Submit，无需页面处理。
 */

const BASE_URL = '/crm/invoice'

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

/* ==================== 开票申请 ==================== */

export async function listInvoiceApplications(
  query: InvoiceApplicationQuery
): Promise<PageResult<InvoiceApplicationVO>> {
  const response = await request({
    url: `${BASE_URL}/application/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      applicationNo: trimToUndefined(query.applicationNo),
      customerId: optionalIdParam(query.customerId),
      contractId: optionalIdParam(query.contractId),
      applicationType: trimToUndefined(query.applicationType),
      invoiceType: trimToUndefined(query.invoiceType),
      invoiceTitleType: trimToUndefined(query.invoiceTitleType),
      applicationStatus: trimToUndefined(query.applicationStatus),
      currencyCode: trimToUndefined(query.currencyCode),
      ownerEmployeeId: optionalIdParam(query.ownerEmployeeId),
      submittedFrom: trimToUndefined(query.submittedFrom),
      submittedTo: trimToUndefined(query.submittedTo)
    }
  })
  return normalizePage<InvoiceApplicationVO>(unwrapResponse<unknown>(response))
}

export async function getInvoiceApplication(id: string): Promise<InvoiceApplicationVO> {
  const response = await request({
    url: `${BASE_URL}/application/${idPath(id)}`,
    method: 'get'
  })
  return unwrapResponse<InvoiceApplicationVO>(response)
}

function buildItemBody(item: InvoiceApplicationItemPayload): Record<string, unknown> {
  return {
    productId: trimToNull(item.productId),
    productCode: trimToNull(item.productCode),
    productName: (item.productName ?? '').trim(),
    specification: trimToNull(item.specification),
    unitCode: trimToNull(item.unitCode),
    quantity: item.quantity,
    unitPrice: item.unitPrice,
    taxRate: item.taxRate,
    invoiceItemCategory: trimToNull(item.invoiceItemCategory),
    remarks: trimToNull(item.remarks)
  }
}

function buildApplicationBody(payload: InvoiceApplicationSavePayload): Record<string, unknown> {
  return {
    customerId: trimToNull(payload.customerId),
    contractId: trimToNull(payload.contractId),
    applicationType: trimToUndefined(payload.applicationType)?.toUpperCase() ?? null,
    originalInvoiceId: trimToNull(payload.originalInvoiceId),
    customerNameSnapshot: trimToNull(payload.customerNameSnapshot),
    taxpayerNoSnapshot: trimToNull(payload.taxpayerNoSnapshot),
    invoiceAddressSnapshot: trimToNull(payload.invoiceAddressSnapshot),
    invoicePhoneSnapshot: trimToNull(payload.invoicePhoneSnapshot),
    bankNameSnapshot: trimToNull(payload.bankNameSnapshot),
    bankAccountSnapshot: trimToNull(payload.bankAccountSnapshot),
    invoiceType: trimToUndefined(payload.invoiceType)?.toUpperCase() ?? null,
    invoiceTitleType: trimToUndefined(payload.invoiceTitleType)?.toUpperCase() ?? null,
    currencyCode: trimToUndefined(payload.currencyCode)?.toUpperCase() ?? null,
    taxIncluded: payload.taxIncluded,
    applicationReason: trimToNull(payload.applicationReason),
    remarks: trimToNull(payload.remarks),
    items: payload.items.map((item) => buildItemBody(item)),
    version: payload.version
  }
}

export async function createInvoiceApplication(
  payload: InvoiceApplicationSavePayload
): Promise<InvoiceApplicationVO> {
  const response = await request({
    url: `${BASE_URL}/application`,
    method: 'post',
    data: buildApplicationBody(payload)
  })
  return unwrapResponse<InvoiceApplicationVO>(response)
}

export async function updateInvoiceApplication(
  id: string,
  payload: InvoiceApplicationSavePayload
): Promise<InvoiceApplicationVO> {
  const response = await request({
    url: `${BASE_URL}/application/${idPath(id)}`,
    method: 'put',
    data: buildApplicationBody(payload)
  })
  return unwrapResponse<InvoiceApplicationVO>(response)
}

export async function submitInvoiceApplication(
  id: string,
  payload: { version: number }
): Promise<InvoiceApplicationVO> {
  const response = await request({
    url: `${BASE_URL}/application/${idPath(id)}/submit`,
    method: 'post',
    data: { version: payload.version }
  })
  return unwrapResponse<InvoiceApplicationVO>(response)
}

export async function approveInvoiceApplication(
  id: string,
  payload: InvoiceApplicationApprovePayload
): Promise<InvoiceApplicationVO> {
  const response = await request({
    url: `${BASE_URL}/application/${idPath(id)}/approve`,
    method: 'post',
    data: {
      approvalComment: trimToNull(payload.approvalComment),
      approverEmployeeId: trimToNull(payload.approverEmployeeId),
      version: payload.version
    }
  })
  return unwrapResponse<InvoiceApplicationVO>(response)
}

export async function rejectInvoiceApplication(
  id: string,
  payload: InvoiceApplicationRejectPayload
): Promise<InvoiceApplicationVO> {
  const reason = (payload.rejectReason ?? '').trim()
  if (!reason) {
    throw new Error('驳回原因不能为空')
  }
  const response = await request({
    url: `${BASE_URL}/application/${idPath(id)}/reject`,
    method: 'post',
    data: {
      rejectReason: reason,
      approverEmployeeId: trimToNull(payload.approverEmployeeId),
      version: payload.version
    }
  })
  return unwrapResponse<InvoiceApplicationVO>(response)
}

/* ==================== ERP 发票同步（只读） ==================== */

export async function listInvoiceSyncs(query: InvoiceSyncQuery): Promise<PageResult<InvoiceSyncVO>> {
  const response = await request({
    url: `${BASE_URL}/sync/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      applicationId: optionalIdParam(query.applicationId),
      contractId: optionalIdParam(query.contractId),
      customerId: optionalIdParam(query.customerId),
      invoiceNumber: trimToUndefined(query.invoiceNumber),
      invoiceCode: trimToUndefined(query.invoiceCode),
      invoiceType: trimToUndefined(query.invoiceType),
      invoiceDirection: trimToUndefined(query.invoiceDirection),
      invoiceStatus: trimToUndefined(query.invoiceStatus),
      syncStatus: trimToUndefined(query.syncStatus),
      sourceSystem: trimToUndefined(query.sourceSystem),
      erpDocumentId: trimToUndefined(query.erpDocumentId),
      erpDocumentCode: trimToUndefined(query.erpDocumentCode),
      originalErpInvoiceId: trimToUndefined(query.originalErpInvoiceId),
      redErpInvoiceId: trimToUndefined(query.redErpInvoiceId),
      ownerEmployeeId: optionalIdParam(query.ownerEmployeeId),
      invoiceDateFrom: trimToUndefined(query.invoiceDateFrom),
      invoiceDateTo: trimToUndefined(query.invoiceDateTo)
    }
  })
  return normalizePage<InvoiceSyncVO>(unwrapResponse<unknown>(response))
}

/* ==================== ERP 发票业务关联（只读） ==================== */

export async function listInvoiceRelations(
  query: InvoiceRelationQuery
): Promise<PageResult<InvoiceRelationSyncVO>> {
  const response = await request({
    url: `${BASE_URL}/relation/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: trimToUndefined(query.keyword),
      invoiceSyncId: optionalIdParam(query.invoiceSyncId),
      erpInvoiceId: trimToUndefined(query.erpInvoiceId),
      erpInvoiceItemId: trimToUndefined(query.erpInvoiceItemId),
      erpReceivableId: trimToUndefined(query.erpReceivableId),
      erpReceivableItemId: trimToUndefined(query.erpReceivableItemId),
      erpDocumentId: trimToUndefined(query.erpDocumentId),
      contractId: optionalIdParam(query.contractId),
      receivablePlanId: optionalIdParam(query.receivablePlanId),
      customerId: optionalIdParam(query.customerId),
      syncStatus: trimToUndefined(query.syncStatus),
      sourceSystem: trimToUndefined(query.sourceSystem),
      bizType: trimToUndefined(query.bizType),
      ownerEmployeeId: optionalIdParam(query.ownerEmployeeId)
    }
  })
  return normalizePage<InvoiceRelationSyncVO>(unwrapResponse<unknown>(response))
}

/* ==================== 本模块选项封装（客户 / 合同 / ERP 发票） ==================== */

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

/** 客户下拉：真实接口 GET /crm/customer/list（需 crm:customer:list，失败时返回空集合由页面降级）。 */
export async function listInvoiceCustomerOptions(keyword?: string): Promise<CrmCustomerOption[]> {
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

/** 客户开票资料（真实接口 GET /crm/customer/{id}），失败返回 null。 */
export async function getInvoiceCustomerBrief(customerId: string): Promise<CrmCustomerOption | null> {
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
export async function listInvoiceContractOptions(params?: {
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

function toSyncOption(row: unknown): InvoiceSyncOption | null {
  if (!isRecord(row)) return null
  const record = row as Partial<InvoiceSyncVO>
  const id = toId(record.id)
  if (!id) return null
  const invoiceNumber = strOrNull(record.invoiceNumber)
  const erpDocumentCode = strOrNull(record.erpDocumentCode)
  const customerNameSnapshot = strOrNull(record.customerNameSnapshot)
  const totalAmount = decOrNull(record.totalAmount)
  const invoiceDate = strOrNull(record.invoiceDate)
  const parts = [
    invoiceNumber ? `发票号 ${invoiceNumber}` : erpDocumentCode ? `单据 ${erpDocumentCode}` : id,
    customerNameSnapshot ?? '',
    invoiceDate ? invoiceDate.slice(0, 10) : ''
  ].filter((part) => part !== '')
  return {
    id,
    label: parts.join(' / '),
    erpDocumentId: strOrNull(record.erpDocumentId),
    erpDocumentCode,
    invoiceNumber,
    invoiceCode: strOrNull(record.invoiceCode),
    customerId: toId(record.customerId),
    customerNameSnapshot,
    totalAmount,
    currencyCode: strOrNull(record.currencyCode),
    invoiceDate,
    invoiceStatus: strOrNull(record.invoiceStatus)
  }
}

/** 红字申请可选原发票：取 ERP 发票同步列表（GET /crm/invoice/sync/list，只读）。 */
export async function listInvoiceSyncOptions(keyword?: string): Promise<InvoiceSyncOption[]> {
  try {
    const response = await request({
      url: `${BASE_URL}/sync/list`,
      method: 'get',
      headers: SILENT_HEADERS,
      params: {
        pageNum: 1,
        pageSize: 50,
        keyword: trimToUndefined(keyword)
      }
    })
    const page = normalizePage<unknown>(unwrapResponse<unknown>(response))
    return page.rows.map(toSyncOption).filter((item): item is InvoiceSyncOption => item !== null)
  } catch {
    return []
  }
}
