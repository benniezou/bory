import request from '@/utils/request'
import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  ContractActivatePayload,
  ContractApprovePayload,
  ContractChangeApplyPayload,
  ContractChangeCreatePayload,
  ContractChangeVO,
  ContractCreatePayload,
  ContractDetailVO,
  ContractFromQuoteVersionPayload,
  ContractItemInput,
  ContractQuery,
  ContractQuoteVersionVO,
  ContractRejectPayload,
  ContractSubmitPayload,
  ContractUpdatePayload,
  ContractVO,
  CrmContractLineOption
} from '@/types/crm/contract'

export {
  listQuoteCustomerContacts,
  quoteCustomerSelectorLoader,
  resolveEmployeeName,
  resolveEmployeeNames
} from './quote'

/**
 * CRM-04 销售合同 API（基路径 `/crm/contract`，对应 CrmContractController，09.6 §4）。
 *
 * - 列表/详情：GET /crm/contract/list、GET /crm/contract/{id}
 * - 创建/修改：POST /crm/contract、POST /crm/contract/from-quote-version、PUT /crm/contract/{id}
 * - 审批动作：submit / approve / reject / activate
 * - 合同变更：GET /crm/contract/{id}/changes、POST /crm/contract/{id}/change、
 *   POST /crm/contract/change/{changeId}/apply
 *
 * 请求/响应统一走 @/utils/request + unwrapResponse/normalizePage/normalizeRows；
 * 写请求由 request 拦截器自动附加 X-No-Duplicate-Submit；ID 一律保持字符串，禁止 Number() 强转。
 */

const BASE_URL = '/crm/contract'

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

function optionalNumber(value?: number | null): number | null {
  if (value === null || value === undefined) return null
  return Number.isFinite(value) ? value : null
}

function buildContractItemRequests(items: ContractItemInput[] | undefined): Array<Record<string, unknown>> {
  return (items || []).map((item, index) => ({
    lineNo: item.lineNo ?? index + 1,
    productId: optionalId(item.productId),
    productCode: (item.productCode || '').trim(),
    productName: (item.productName || '').trim(),
    specification: textOrNull(item.specification),
    unitCode: (item.unitCode || '').trim(),
    quantity: decimalOrNull(item.quantity),
    unitPrice: decimalOrNull(item.unitPrice),
    discountRate: decimalOrNull(item.discountRate),
    taxRate: decimalOrNull(item.taxRate),
    deliveryDate: textOrNull(item.deliveryDate),
    remarks: textOrNull(item.remarks)
  }))
}

/* ==================== 列表 / 详情 ==================== */

/** 合同分页列表（GET /crm/contract/list） */
export async function listContracts(query: ContractQuery): Promise<PageResult<ContractVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: textOrNull(query.keyword) ?? undefined,
      contractNo: textOrNull(query.contractNo) ?? undefined,
      contractName: textOrNull(query.contractName) ?? undefined,
      contractType: query.contractType || undefined,
      contractStatus: query.contractStatus || undefined,
      customerId: optionalId(query.customerId) ?? undefined,
      contactId: optionalId(query.contactId) ?? undefined,
      ownerEmployeeId: optionalId(query.ownerEmployeeId) ?? undefined,
      deptId: optionalId(query.deptId) ?? undefined,
      sourceQuoteId: optionalId(query.sourceQuoteId) ?? undefined,
      sourceQuoteVersionId: optionalId(query.sourceQuoteVersionId) ?? undefined,
      currencyCode: query.currencyCode || undefined
    }
  })
  return normalizePage<ContractVO>(unwrapResponse<unknown>(response))
}

/** 销售下单可用的有效合约行选项（GET /crm/contract/line-options，仅返回剩余额度 > 0 的行） */
export async function listCrmContractLineOptions(
  customerId: IdValue,
  materialId?: IdValue
): Promise<CrmContractLineOption[]> {
  const response = await request({
    url: `${BASE_URL}/line-options`,
    method: 'get',
    params: {
      customerId: optionalId(customerId) ?? undefined,
      materialId: optionalId(materialId) ?? undefined
    }
  })
  return normalizeRows<CrmContractLineOption>(unwrapResponse<unknown>(response))
}

/** 合同详情（GET /crm/contract/{id}，CrmContractDetailVO 扁平结构） */
function normalizeContractDetail(value: unknown): ContractDetailVO {
  const data = (value && typeof value === 'object' ? value : {}) as Partial<ContractDetailVO>
  const header = data as ContractVO
  return {
    ...header,
    id: data.id !== undefined && data.id !== null ? String(data.id) : '',
    items: Array.isArray(data.items) ? data.items : [],
    approvals: Array.isArray(data.approvals) ? data.approvals : [],
    changes: Array.isArray(data.changes) ? data.changes : [],
    sourceQuoteVersion:
      data.sourceQuoteVersion && typeof data.sourceQuoteVersion === 'object'
        ? data.sourceQuoteVersion
        : null
  }
}

export async function getContract(id: IdValue): Promise<ContractDetailVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get'
  })
  return normalizeContractDetail(unwrapResponse<unknown>(response))
}

/* ==================== 创建 / 修改 ==================== */

/** 直接创建合同（POST /crm/contract） */
export async function createContract(data: ContractCreatePayload): Promise<ContractDetailVO> {
  const response = await request({
    url: `${BASE_URL}`,
    method: 'post',
    data: {
      customerId: optionalId(data.customerId),
      contactId: optionalId(data.contactId),
      contractName: (data.contractName || '').trim(),
      contractType: textOrNull(data.contractType),
      deptId: optionalId(data.deptId),
      ownerEmployeeId: optionalId(data.ownerEmployeeId),
      sellerNameSnapshot: textOrNull(data.sellerNameSnapshot),
      currencyCode: (data.currencyCode || '').trim(),
      exchangeRate: decimalOrNull(data.exchangeRate),
      taxIncluded: nullableFlag(data.taxIncluded),
      signedDate: textOrNull(data.signedDate),
      effectiveDate: textOrNull(data.effectiveDate),
      expiryDate: textOrNull(data.expiryDate),
      deliveryDate: textOrNull(data.deliveryDate),
      paymentTerms: textOrNull(data.paymentTerms),
      deliveryTerms: textOrNull(data.deliveryTerms),
      warrantyTerms: textOrNull(data.warrantyTerms),
      otherTerms: textOrNull(data.otherTerms),
      remarks: textOrNull(data.remarks),
      items: buildContractItemRequests(data.items)
    }
  })
  return normalizeContractDetail(unwrapResponse<unknown>(response))
}

/** 从报价版本创建合同（POST /crm/contract/from-quote-version） */
export async function createContractFromQuoteVersion(
  data: ContractFromQuoteVersionPayload
): Promise<ContractDetailVO> {
  const sourceQuoteVersionId = optionalId(data.sourceQuoteVersionId)
  if (!sourceQuoteVersionId) {
    throw new Error('来源报价版本 ID 不能为空')
  }
  const body: Record<string, unknown> = {
    sourceQuoteVersionId,
    customerId: optionalId(data.customerId),
    contactId: optionalId(data.contactId),
    contractName: (data.contractName || '').trim(),
    contractType: textOrNull(data.contractType),
    deptId: optionalId(data.deptId),
    ownerEmployeeId: optionalId(data.ownerEmployeeId),
    sellerNameSnapshot: textOrNull(data.sellerNameSnapshot),
    signedDate: textOrNull(data.signedDate),
    effectiveDate: textOrNull(data.effectiveDate),
    expiryDate: textOrNull(data.expiryDate),
    deliveryDate: textOrNull(data.deliveryDate),
    paymentTerms: textOrNull(data.paymentTerms),
    deliveryTerms: textOrNull(data.deliveryTerms),
    warrantyTerms: textOrNull(data.warrantyTerms),
    otherTerms: textOrNull(data.otherTerms),
    remarks: textOrNull(data.remarks)
  }
  if (Array.isArray(data.items) && data.items.length > 0) {
    body.items = data.items.map((item) => ({
      sourceQuoteItemId: optionalId(item.sourceQuoteItemId),
      quantity: decimalOrNull(item.quantity),
      deliveryDate: textOrNull(item.deliveryDate),
      remarks: textOrNull(item.remarks)
    }))
  }
  const response = await request({
    url: `${BASE_URL}/from-quote-version`,
    method: 'post',
    data: body
  })
  return normalizeContractDetail(unwrapResponse<unknown>(response))
}

/** 修改合同草稿（PUT /crm/contract/{id}，携带乐观锁 version） */
export async function updateContract(
  id: IdValue,
  data: ContractUpdatePayload
): Promise<ContractDetailVO> {
  if (data.version === null || data.version === undefined) {
    throw new Error('合同乐观锁 version 缺失，请刷新后重试')
  }
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: {
      version: data.version,
      customerId: optionalId(data.customerId),
      contactId: optionalId(data.contactId),
      sourceQuoteId: optionalId(data.sourceQuoteId),
      sourceQuoteVersionId: optionalId(data.sourceQuoteVersionId),
      contractName: (data.contractName || '').trim(),
      contractType: textOrNull(data.contractType),
      deptId: optionalId(data.deptId),
      ownerEmployeeId: optionalId(data.ownerEmployeeId),
      sellerNameSnapshot: textOrNull(data.sellerNameSnapshot),
      currencyCode: (data.currencyCode || '').trim(),
      exchangeRate: decimalOrNull(data.exchangeRate),
      taxIncluded: nullableFlag(data.taxIncluded),
      signedDate: textOrNull(data.signedDate),
      effectiveDate: textOrNull(data.effectiveDate),
      expiryDate: textOrNull(data.expiryDate),
      deliveryDate: textOrNull(data.deliveryDate),
      paymentTerms: textOrNull(data.paymentTerms),
      deliveryTerms: textOrNull(data.deliveryTerms),
      warrantyTerms: textOrNull(data.warrantyTerms),
      otherTerms: textOrNull(data.otherTerms),
      remarks: textOrNull(data.remarks),
      items: buildContractItemRequests(data.items)
    }
  })
  return normalizeContractDetail(unwrapResponse<unknown>(response))
}

/* ==================== 审批动作 ==================== */

/** 提交审批（POST /crm/contract/{id}/submit） */
export async function submitContract(id: IdValue, data: ContractSubmitPayload): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/submit`,
    method: 'post',
    data: {
      comment: textOrNull(data.comment),
      version: optionalNumber(data.version)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 审批通过（POST /crm/contract/{id}/approve） */
export async function approveContract(id: IdValue, data: ContractApprovePayload): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/approve`,
    method: 'post',
    data: {
      approverEmployeeId: optionalId(data.approverEmployeeId),
      comment: textOrNull(data.comment),
      version: optionalNumber(data.version)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 驳回（POST /crm/contract/{id}/reject）：驳回原因必填 */
export async function rejectContract(id: IdValue, data: ContractRejectPayload): Promise<void> {
  const rejectReason = textOrNull(data.rejectReason)
  if (!rejectReason) {
    throw new Error('驳回原因不能为空')
  }
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/reject`,
    method: 'post',
    data: {
      rejectReason,
      approverEmployeeId: optionalId(data.approverEmployeeId),
      version: optionalNumber(data.version)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 合同生效（POST /crm/contract/{id}/activate）：后端校验审批/签署/附件，失败原因由页面展示 */
export async function activateContract(id: IdValue, data: ContractActivatePayload): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/activate`,
    method: 'post',
    data: {
      signedContractFileId: optionalId(data.signedContractFileId),
      signedDate: textOrNull(data.signedDate),
      signedAt: textOrNull(data.signedAt),
      effectiveDate: textOrNull(data.effectiveDate),
      version: optionalNumber(data.version)
    }
  })
  unwrapResponse<unknown>(response)
}

/* ==================== 合同变更 ==================== */

/** 合同变更历史（GET /crm/contract/{id}/changes，CrmContractChangeVO 含 items） */
export async function listContractChanges(id: IdValue): Promise<ContractChangeVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/changes`,
    method: 'get'
  })
  return normalizeRows<ContractChangeVO>(unwrapResponse<unknown>(response))
}

/** 查询报价版本可转合同额度（GET /crm/contract/quote-version/{versionId}/availability） */
export async function getQuoteVersionAvailability(
  versionId: IdValue
): Promise<ContractQuoteVersionVO> {
  const response = await request({
    url: `${BASE_URL}/quote-version/${idPath(versionId)}/availability`,
    method: 'get'
  })
  const data = unwrapResponse<ContractQuoteVersionVO | null>(response)
  if (!data || typeof data !== 'object') {
    return { quoteVersionId: String(versionId) }
  }
  return {
    quoteVersionId: data.quoteVersionId ?? String(versionId),
    quoteId: data.quoteId ?? null,
    quoteNo: data.quoteNo ?? null,
    versionNo: data.versionNo ?? null,
    versionCode: data.versionCode ?? null,
    versionStatus: data.versionStatus ?? null,
    customerId: data.customerId ?? null,
    customerNameSnapshot: data.customerNameSnapshot ?? null,
    currencyCode: data.currencyCode ?? null,
    taxIncluded: data.taxIncluded ?? null,
    totalAmount: data.totalAmount ?? null,
    occupiedAmount: data.occupiedAmount ?? null,
    remainingAmount: data.remainingAmount ?? null,
    validFrom: data.validFrom ?? null,
    validUntil: data.validUntil ?? null
  }
}

/** 发起合同变更（POST /crm/contract/{id}/change） */
export async function createContractChange(
  id: IdValue,
  data: ContractChangeCreatePayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/change`,
    method: 'post',
    data: {
      version: optionalNumber(data.version),
      changeType: data.changeType,
      changeTitle: (data.changeTitle || '').trim(),
      changeReason: (data.changeReason || '').trim(),
      newCurrencyCode: textOrNull(data.newCurrencyCode),
      effectiveDate: textOrNull(data.effectiveDate),
      remarks: textOrNull(data.remarks),
      items: (data.items || []).map((item) => ({
        changeAction: item.changeAction,
        contractItemId: optionalId(item.contractItemId),
        newProductId: optionalId(item.newProductId),
        newProductCode: textOrNull(item.newProductCode),
        newProductName: textOrNull(item.newProductName),
        newSpecification: textOrNull(item.newSpecification),
        newUnitCode: textOrNull(item.newUnitCode),
        newQuantity: decimalOrNull(item.newQuantity),
        newUnitPrice: decimalOrNull(item.newUnitPrice),
        newDiscountRate: decimalOrNull(item.newDiscountRate),
        newTaxRate: decimalOrNull(item.newTaxRate),
        newDeliveryDate: textOrNull(item.newDeliveryDate),
        remarks: textOrNull(item.remarks)
      }))
    }
  })
  unwrapResponse<unknown>(response)
}

/** 提交变更审批（POST /crm/contract/change/{changeId}/submit）：version 为变更单乐观锁 */
export async function submitContractChange(
  changeId: IdValue,
  data: ContractSubmitPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/change/${idPath(changeId)}/submit`,
    method: 'post',
    data: {
      comment: textOrNull(data.comment),
      version: optionalNumber(data.version)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 审批通过合同变更（POST /crm/contract/change/{changeId}/approve） */
export async function approveContractChange(
  changeId: IdValue,
  data: ContractApprovePayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/change/${idPath(changeId)}/approve`,
    method: 'post',
    data: {
      approverEmployeeId: optionalId(data.approverEmployeeId),
      comment: textOrNull(data.comment),
      version: optionalNumber(data.version)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 驳回合同变更（POST /crm/contract/change/{changeId}/reject）：驳回原因必填 */
export async function rejectContractChange(
  changeId: IdValue,
  data: ContractRejectPayload
): Promise<void> {
  const rejectReason = textOrNull(data.rejectReason)
  if (!rejectReason) {
    throw new Error('驳回原因不能为空')
  }
  const response = await request({
    url: `${BASE_URL}/change/${idPath(changeId)}/reject`,
    method: 'post',
    data: {
      rejectReason,
      approverEmployeeId: optionalId(data.approverEmployeeId),
      version: optionalNumber(data.version)
    }
  })
  unwrapResponse<unknown>(response)
}

/** 应用合同变更（POST /crm/contract/change/{changeId}/apply） */
export async function applyContractChange(
  changeId: IdValue,
  data: ContractChangeApplyPayload
): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/change/${idPath(changeId)}/apply`,
    method: 'post',
    data: {
      version: optionalNumber(data.version),
      contractVersion: optionalNumber(data.contractVersion),
      changeVersion: optionalNumber(data.changeVersion)
    }
  })
  unwrapResponse<unknown>(response)
}
