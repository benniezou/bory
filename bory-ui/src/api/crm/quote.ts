import request from '@/utils/request'
import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import { getEmployee } from '@/api/hrm/person/employee'
import type { PageResult } from '@/types/gad/common/api'
import type { Id, SelectOption, SelectQuery } from '@/types/gad/common/selector'
import type { RemoteSelectLoader } from '@/composables/gad/common/useRemoteSelect'
import type {
  QuoteConfirmPayload,
  QuoteConvertibleVO,
  QuoteCreatePayload,
  QuoteCustomerContactVO,
  QuoteCustomerRow,
  QuoteDetailVO,
  QuoteItemInput,
  QuoteQuery,
  QuoteRejectPayload,
  QuoteSourceContractVO,
  QuoteSubmitPayload,
  QuoteVersionCreatePayload,
  QuoteVersionFields,
  QuoteVersionUpdatePayload,
  QuoteVO
} from '@/types/crm/quote'

/**
 * CRM-03 销售报价 API（基路径 `/crm/quote`，对应 CrmQuoteController，09.6 §3）。
 *
 * - 列表/详情：GET /crm/quote/list、GET /crm/quote/{id}
 * - 创建/版本：POST /crm/quote、POST /crm/quote/{id}/version、PUT /crm/quote/version/{versionId}
 * - 版本动作：submit / confirm / reject
 * - 转合同：GET /crm/quote/version/{versionId}/convertible、GET /crm/quote/version/{versionId}/contracts
 * - 客户选择器与联系人数据源在本文件内自行封装（GET /crm/customer/list、/{id}、/{id}/contacts），
 *   不依赖其他并行 CRM 模块文件。
 *
 * 请求/响应统一走 @/utils/request + unwrapResponse/normalizePage/normalizeRows；
 * 写请求由 request 拦截器自动附加 X-No-Duplicate-Submit；ID 一律保持字符串，禁止 Number() 强转。
 */

const BASE_URL = '/crm/quote'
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

/** 数值/金额入参保留字符串原样提交（不 Number() 强转，避免精度丢失）；空值为 null */
function decimalOrNull(value?: string | number | null): string | null {
  if (value === null || value === undefined) return null
  const text = String(value).trim()
  return text === '' ? null : text
}

function nullableFlag(value?: number | null): number | null {
  if (value === null || value === undefined) return null
  return value === 1 ? 1 : 0
}

function buildItemInputs(items: QuoteItemInput[] | undefined): Array<Record<string, unknown>> {
  return (items || []).map((item, index) => ({
    lineNo: item.lineNo ?? index + 1,
    sortOrder: item.sortOrder ?? index + 1,
    productId: optionalId(item.productId),
    productCode: (item.productCode || '').trim(),
    productName: (item.productName || '').trim(),
    specification: textOrNull(item.specification),
    unitCode: (item.unitCode || '').trim(),
    quantity: decimalOrNull(item.quantity),
    unitPrice: decimalOrNull(item.unitPrice),
    discountRate: decimalOrNull(item.discountRate),
    taxRate: decimalOrNull(item.taxRate),
    remarks: textOrNull(item.remarks)
  }))
}

type VersionFieldsInput = Partial<Omit<QuoteVersionFields, 'currencyCode'>> & {
  currencyCode?: string | null
}

function buildVersionFields(data: VersionFieldsInput): Record<string, unknown> {
  return {
    currencyCode: textOrNull(data.currencyCode),
    exchangeRate: decimalOrNull(data.exchangeRate),
    taxIncluded: nullableFlag(data.taxIncluded),
    validFrom: textOrNull(data.validFrom),
    validUntil: textOrNull(data.validUntil),
    shippingAddressSnapshot: textOrNull(data.shippingAddressSnapshot),
    paymentTerms: textOrNull(data.paymentTerms),
    deliveryTerms: textOrNull(data.deliveryTerms),
    deliveryDate: textOrNull(data.deliveryDate),
    warrantyTerms: textOrNull(data.warrantyTerms),
    otherTerms: textOrNull(data.otherTerms),
    revisionReason: textOrNull(data.revisionReason),
    quoteFileId: optionalId(data.quoteFileId),
    sendMethod: textOrNull(data.sendMethod),
    sendRemark: textOrNull(data.sendRemark)
  }
}

/* ==================== 列表 / 详情 ==================== */

/** 报价分页列表（GET /crm/quote/list） */
export async function listQuotes(query: QuoteQuery): Promise<PageResult<QuoteVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: textOrNull(query.keyword) ?? undefined,
      quoteNo: textOrNull(query.quoteNo) ?? undefined,
      customerId: optionalId(query.customerId) ?? undefined,
      customerName: textOrNull(query.customerName) ?? undefined,
      ownerEmployeeId: optionalId(query.ownerEmployeeId) ?? undefined,
      deptId: optionalId(query.deptId) ?? undefined,
      quoteStatus: query.quoteStatus || undefined,
      versionStatus: query.versionStatus || undefined,
      createTimeFrom: textOrNull(query.createTimeFrom) ?? undefined,
      createTimeTo: textOrNull(query.createTimeTo) ?? undefined
    }
  })
  return normalizePage<QuoteVO>(unwrapResponse<unknown>(response))
}

function normalizeQuoteDetail(value: unknown): QuoteDetailVO {
  const data = (value && typeof value === 'object' ? value : null) as Partial<QuoteDetailVO> | null
  const quote = data?.quote && typeof data.quote === 'object' ? data.quote : null
  const versions = Array.isArray(data?.versions) ? data.versions : []
  const currentVersion =
    data?.currentVersion && typeof data.currentVersion === 'object' ? data.currentVersion : null
  const selectedVersion =
    data?.selectedVersion && typeof data.selectedVersion === 'object' ? data.selectedVersion : null
  const approvals = Array.isArray(data?.approvals) ? data.approvals : []
  return {
    quote,
    versions,
    currentVersion,
    selectedVersion,
    approvals
  }
}

/** 创建/新版本接口的返回形态兼容：详情 VO 或单个 QuoteVO */
function normalizeQuoteMutationResult(value: unknown): QuoteDetailVO {
  if (value && typeof value === 'object') {
    const record = value as Record<string, unknown>
    if ('quote' in record || Array.isArray(record.versions)) {
      return normalizeQuoteDetail(value)
    }
    if ('id' in record) {
      return {
        quote: value as QuoteVO,
        versions: [],
        currentVersion: null,
        selectedVersion: null,
        approvals: []
      }
    }
  }
  return normalizeQuoteDetail(null)
}

/**
 * 报价详情（GET /crm/quote/{id}）。
 * 传 versionId 时后端返回 selectedVersion（指定版本及其明细），否则默认当前版本。
 */
export async function getQuote(id: IdValue, versionId?: IdValue | null): Promise<QuoteDetailVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: versionId === null || versionId === undefined ? undefined : { versionId: optionalId(versionId) ?? undefined }
  })
  return normalizeQuoteDetail(unwrapResponse<unknown>(response))
}

/* ==================== 创建 / 版本 ==================== */

/** 创建报价（POST /crm/quote，同时创建 V1 草稿版本与明细） */
export async function createQuote(data: QuoteCreatePayload): Promise<QuoteDetailVO> {
  const response = await request({
    url: `${BASE_URL}`,
    method: 'post',
    data: {
      customerId: optionalId(data.customerId),
      contactId: optionalId(data.contactId),
      ownerEmployeeId: optionalId(data.ownerEmployeeId),
      deptId: optionalId(data.deptId),
      sourceActivityId: optionalId(data.sourceActivityId),
      ...buildVersionFields(data),
      currencyCode: (data.currencyCode || '').trim(),
      remarks: textOrNull(data.remarks),
      items: buildItemInputs(data.items)
    }
  })
  return normalizeQuoteMutationResult(unwrapResponse<unknown>(response))
}

/** 基于现有报价创建新草稿版本（POST /crm/quote/{id}/version）：空字段由后端复制当前版本 */
export async function createQuoteVersion(
  quoteId: IdValue,
  data: QuoteVersionCreatePayload
): Promise<QuoteDetailVO> {
  const body: Record<string, unknown> = {
    ...buildVersionFields(data)
  }
  if (Array.isArray(data.items)) {
    body.items = buildItemInputs(data.items)
  }
  const response = await request({
    url: `${BASE_URL}/${idPath(quoteId)}/version`,
    method: 'post',
    data: body
  })
  return normalizeQuoteMutationResult(unwrapResponse<unknown>(response))
}

/** 修改草稿版本（PUT /crm/quote/version/{versionId}，全量替换版本内容与明细，携带乐观锁 version） */
export async function updateQuoteVersion(
  versionId: IdValue,
  data: QuoteVersionUpdatePayload
): Promise<QuoteDetailVO> {
  if (data.version === null || data.version === undefined) {
    throw new Error('版本乐观锁 version 缺失，请刷新后重试')
  }
  const response = await request({
    url: `${BASE_URL}/version/${idPath(versionId)}`,
    method: 'put',
    data: {
      ...buildVersionFields(data),
      currencyCode: (data.currencyCode || '').trim(),
      items: buildItemInputs(data.items),
      version: data.version
    }
  })
  return normalizeQuoteMutationResult(unwrapResponse<unknown>(response))
}

/* ==================== 版本动作 ==================== */

/** 提交报价版本（POST /crm/quote/version/{versionId}/submit） */
export async function submitQuoteVersion(
  versionId: IdValue,
  data: QuoteSubmitPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/version/${idPath(versionId)}/submit`,
    method: 'post',
    data: {
      approvalComment: textOrNull(data.approvalComment)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 客户确认（POST /crm/quote/version/{versionId}/confirm） */
export async function confirmQuoteVersion(
  versionId: IdValue,
  data: QuoteConfirmPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/version/${idPath(versionId)}/confirm`,
    method: 'post',
    data: {
      remark: textOrNull(data.remark)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 拒绝报价（POST /crm/quote/version/{versionId}/reject）：拒绝原因必填 */
export async function rejectQuoteVersion(
  versionId: IdValue,
  data: QuoteRejectPayload
): Promise<void> {
  const reason = textOrNull(data.reason)
  if (!reason) {
    throw new Error('拒绝原因不能为空')
  }
  const response = await request({
    url: `${BASE_URL}/version/${idPath(versionId)}/reject`,
    method: 'post',
    data: { reason }
  })
  unwrapResponse<unknown>(response)
}

/* ==================== 可转金额 / 来源合同 ==================== */

/** 查询版本剩余可转合同金额（GET /crm/quote/version/{versionId}/convertible） */
export async function getQuoteVersionConvertible(versionId: IdValue): Promise<QuoteConvertibleVO> {
  const response = await request({
    url: `${BASE_URL}/version/${idPath(versionId)}/convertible`,
    method: 'get'
  })
  const data = unwrapResponse<QuoteConvertibleVO | null>(response)
  if (!data || typeof data !== 'object') {
    return {
      versionId: String(versionId),
      quoteId: null,
      companyId: null,
      currencyCode: null,
      versionStatus: null,
      confirmedAmount: null,
      occupiedAmount: null,
      remainingAmount: null
    }
  }
  return {
    versionId: data.versionId ?? String(versionId),
    quoteId: data.quoteId ?? null,
    companyId: data.companyId ?? null,
    currencyCode: data.currencyCode ?? null,
    versionStatus: data.versionStatus ?? null,
    confirmedAmount: data.confirmedAmount ?? null,
    occupiedAmount: data.occupiedAmount ?? null,
    remainingAmount: data.remainingAmount ?? null
  }
}

/** 查询报价版本来源合同（GET /crm/quote/version/{versionId}/contracts） */
export async function listQuoteVersionContracts(versionId: IdValue): Promise<QuoteSourceContractVO[]> {
  const response = await request({
    url: `${BASE_URL}/version/${idPath(versionId)}/contracts`,
    method: 'get'
  })
  return normalizeRows<QuoteSourceContractVO>(unwrapResponse<unknown>(response))
}

/* ==================== 客户选择器 / 联系人（本模块自封装，仅用 /crm/customer） ==================== */

function mapCustomerOption(row: QuoteCustomerRow): SelectOption | null {
  if (row.id === undefined || row.id === null) return null
  const id = String(row.id)
  const name = row.customerName || id
  const code = row.customerCode || ''
  return {
    id,
    label: code ? `${code} - ${name}` : name,
    code: code || undefined,
    status: row.customerStatus ?? undefined,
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
  return normalizeRows<QuoteCustomerRow>(unwrapResponse<unknown>(response))
    .map(mapCustomerOption)
    .filter((item): item is SelectOption => item !== null)
}

async function loadCustomerSelected(id: Id, signal?: AbortSignal): Promise<SelectOption | null> {
  try {
    const response = await request({
      url: `${CUSTOMER_BASE_URL}/${encodeURIComponent(String(id))}`,
      method: 'get',
      signal
    })
    const data = unwrapResponse<QuoteCustomerRow | null>(response)
    if (!data || typeof data !== 'object' || data.id === undefined || data.id === null) return null
    return mapCustomerOption(data)
  } catch {
    return null
  }
}

/** 报价/合同模块客户远程选择器 loader：搜索 /crm/customer/list，回显 /crm/customer/{id} */
export const quoteCustomerSelectorLoader: RemoteSelectLoader = {
  search: (query, signal) => searchCustomerOptions(query, signal),
  loadSelected: (id, signal) => loadCustomerSelected(id, signal)
}

/** 客户联系人列表（GET /crm/customer/{id}/contacts） */
export async function listQuoteCustomerContacts(
  customerId: IdValue
): Promise<QuoteCustomerContactVO[]> {
  const response = await request({
    url: `${CUSTOMER_BASE_URL}/${idPath(customerId)}/contacts`,
    method: 'get'
  })
  return normalizeRows<QuoteCustomerContactVO>(unwrapResponse<unknown>(response))
}

/* ==================== 员工姓名回填（负责人/审批人展示，带缓存） ==================== */

const employeeNameCache = new Map<string, string>()

/** 解析员工姓名（GET /hrm/employee/{id}），失败返回 null，不抛异常 */
export async function resolveEmployeeName(employeeId?: string | null): Promise<string | null> {
  const id = optionalId(employeeId)
  if (!id) return null
  const cached = employeeNameCache.get(id)
  if (cached) return cached
  try {
    const result = await getEmployee(id)
    const employee = unwrapResponse<{ employeeName?: string | null } | null>(result)
    const name = employee?.employeeName ? String(employee.employeeName) : null
    if (name) {
      employeeNameCache.set(id, name)
    }
    return name
  } catch {
    return null
  }
}

/** 批量解析员工姓名，返回 { [employeeId]: name } 映射 */
export async function resolveEmployeeNames(
  ids: Array<string | null | undefined>
): Promise<Record<string, string>> {
  const uniqueIds = Array.from(
    new Set(ids.map((id) => optionalId(id)).filter((id): id is string => id !== null))
  )
  const result: Record<string, string> = {}
  await Promise.all(
    uniqueIds.map(async (id) => {
      const name = await resolveEmployeeName(id)
      if (name) result[id] = name
    })
  )
  return result
}
