import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  SupplierBankAccountUpsertPayload,
  SupplierBankAccountVO,
  SupplierContactUpsertPayload,
  SupplierContactVO,
  SupplierOptionVO,
  SupplierQuery,
  SupplierStatusPayload,
  SupplierUpsertPayload,
  SupplierVO
} from '@/types/gad/supplier'

/**
 * GAD 行政管理 - 独立供应商主档 API（`/gad/base/supplier`）。
 *
 * - 完全独立于 ERP 供应商表与接口，主档、联系人、银行账户全部在 GAD 域；
 * - 供应商编码由后端自动生成，新增/修改不提交 supplierCode；
 * - 联系人默认返回脱敏手机号/邮箱，明文查看需 `contact:unmask` 权限并落敏感读审计；
 * - 银行账户只写账号明文，出参仅含末四位掩码，编辑时账号留空表示沿用原账号；
 * - 所有写接口强制校验 Idempotency-Key，每次调用生成新 UUID。
 */

const BASE_URL = '/gad/base/supplier'

type Id = string | number

function idPath(id: Id): string {
  return encodeURIComponent(String(id))
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `gad-sup-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idempotentHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

function normalizeMaterialCategories(values?: string[] | null): string[] | null {
  if (!values || values.length === 0) return null
  const cleaned = values.map((item) => String(item ?? '').trim()).filter((item) => item !== '')
  return cleaned.length > 0 ? cleaned : null
}

function supplierBody(data: SupplierUpsertPayload): Record<string, unknown> {
  return {
    supplierName: data.supplierName.trim(),
    shortName: trimToNull(data.shortName),
    supplierType: trimToNull(data.supplierType),
    supplierLevel: trimToNull(data.supplierLevel),
    creditCode: trimToNull(data.creditCode),
    companyStatus: trimToNull(data.companyStatus),
    establishedDate: trimToNull(data.establishedDate),
    registeredCapital: trimToNull(data.registeredCapital),
    registeredCapitalCurrency: trimToNull(data.registeredCapitalCurrency),
    regAddress: trimToNull(data.regAddress),
    officeAddress: trimToNull(data.officeAddress),
    website: trimToNull(data.website),
    zipCode: trimToNull(data.zipCode),
    countryCode: trimToNull(data.countryCode),
    taxpayerId: trimToNull(data.taxpayerId),
    taxpayerType: trimToNull(data.taxpayerType),
    settlementCurrency: trimToNull(data.settlementCurrency),
    paymentTerms: trimToNull(data.paymentTerms),
    freightPay: trimToNull(data.freightPay),
    transportMode: trimToNull(data.transportMode),
    tradeTerms: trimToNull(data.tradeTerms),
    materialCategories: normalizeMaterialCategories(data.materialCategories),
    coreProductsDesc: trimToNull(data.coreProductsDesc),
    deliveryLeadTime: data.deliveryLeadTime ?? null,
    remark: trimToNull(data.remark)
  }
}

function contactBody(data: SupplierContactUpsertPayload): Record<string, unknown> {
  return {
    contactName: data.contactName.trim(),
    contactPosition: trimToNull(data.contactPosition),
    contactRole: trimToNull(data.contactRole),
    departmentName: trimToNull(data.departmentName),
    phone: trimToNull(data.phone),
    mobile: trimToNull(data.mobile),
    email: trimToNull(data.email),
    fax: trimToNull(data.fax),
    isPrimary: data.isPrimary ?? 0,
    contactStatus: trimToNull(data.contactStatus),
    remark: trimToNull(data.remark)
  }
}

function bankBody(data: SupplierBankAccountUpsertPayload): Record<string, unknown> {
  return {
    accountName: data.accountName.trim(),
    bankName: data.bankName.trim(),
    bankBranch: trimToNull(data.bankBranch),
    bankAccountNo: trimToNull(data.bankAccountNo),
    bankCode: trimToNull(data.bankCode),
    currency: trimToNull(data.currency),
    isDefault: data.isDefault ?? 0,
    accountStatus: trimToNull(data.accountStatus),
    remark: trimToNull(data.remark)
  }
}

// ---------------------------------------------------------------- 主档

export async function listSuppliers(query: SupplierQuery): Promise<PageResult<SupplierVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      supplierCode: trimToNull(query.supplierCode) || undefined,
      supplierName: trimToNull(query.supplierName) || undefined,
      shortName: trimToNull(query.shortName) || undefined,
      creditCode: trimToNull(query.creditCode) || undefined,
      supplierType: trimToNull(query.supplierType) || undefined,
      supplierLevel: trimToNull(query.supplierLevel) || undefined,
      status: trimToNull(query.status) || undefined,
      keyword: trimToNull(query.keyword) || undefined
    }
  })
  return normalizePage<SupplierVO>(unwrapResponse<unknown>(response))
}

export async function listSupplierOptions(): Promise<SupplierOptionVO[]> {
  const response = await request({
    url: `${BASE_URL}/options`,
    method: 'get'
  })
  return normalizeRows<SupplierOptionVO>(unwrapResponse<unknown>(response))
}

export async function getSupplier(id: Id): Promise<SupplierVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get'
  })
  return unwrapResponse<SupplierVO>(response)
}

export async function createSupplier(data: SupplierUpsertPayload): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: supplierBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateSupplier(id: Id, data: SupplierUpsertPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    data: supplierBody(data),
    headers: idempotentHeaders()
  })
}

export async function changeSupplierStatus(id: Id, data: SupplierStatusPayload): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}/status`,
    method: 'post',
    data: {
      targetStatus: String(data.targetStatus ?? '').trim(),
      reason: trimToNull(data.reason)
    },
    headers: idempotentHeaders()
  })
}

export async function deleteSupplier(id: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'delete',
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 联系人（默认掩码）

export async function listSupplierContacts(
  supplierId: Id,
  unmask = false
): Promise<SupplierContactVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(supplierId)}/contacts`,
    method: 'get',
    params: { unmask: unmask ? 1 : 0 }
  })
  return normalizeRows<SupplierContactVO>(unwrapResponse<unknown>(response))
}

export async function getSupplierContact(
  supplierId: Id,
  contactId: Id,
  unmask = false
): Promise<SupplierContactVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(supplierId)}/contacts/${idPath(contactId)}`,
    method: 'get',
    params: { unmask: unmask ? 1 : 0 }
  })
  return unwrapResponse<SupplierContactVO>(response)
}

export async function createSupplierContact(
  supplierId: Id,
  data: SupplierContactUpsertPayload
): Promise<string> {
  const response = await request({
    url: `${BASE_URL}/${idPath(supplierId)}/contacts`,
    method: 'post',
    data: contactBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateSupplierContact(
  supplierId: Id,
  contactId: Id,
  data: SupplierContactUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(supplierId)}/contacts/${idPath(contactId)}`,
    method: 'put',
    data: contactBody(data),
    headers: idempotentHeaders()
  })
}

export async function deleteSupplierContact(supplierId: Id, contactId: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(supplierId)}/contacts/${idPath(contactId)}`,
    method: 'delete',
    headers: idempotentHeaders()
  })
}

// ---------------------------------------------------------------- 银行账户（仅末四位掩码）

export async function listSupplierBankAccounts(supplierId: Id): Promise<SupplierBankAccountVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(supplierId)}/bank-accounts`,
    method: 'get'
  })
  return normalizeRows<SupplierBankAccountVO>(unwrapResponse<unknown>(response))
}

export async function createSupplierBankAccount(
  supplierId: Id,
  data: SupplierBankAccountUpsertPayload
): Promise<string> {
  const response = await request({
    url: `${BASE_URL}/${idPath(supplierId)}/bank-accounts`,
    method: 'post',
    data: bankBody(data),
    headers: idempotentHeaders()
  })
  return unwrapResponse<string>(response)
}

export async function updateSupplierBankAccount(
  supplierId: Id,
  accountId: Id,
  data: SupplierBankAccountUpsertPayload
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(supplierId)}/bank-accounts/${idPath(accountId)}`,
    method: 'put',
    data: bankBody(data),
    headers: idempotentHeaders()
  })
}

export async function deleteSupplierBankAccount(supplierId: Id, accountId: Id): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(supplierId)}/bank-accounts/${idPath(accountId)}`,
    method: 'delete',
    headers: idempotentHeaders()
  })
}

export async function changeDefaultSupplierBankAccount(
  supplierId: Id,
  accountId: Id
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(supplierId)}/bank-accounts/${idPath(accountId)}/default`,
    method: 'post',
    headers: idempotentHeaders()
  })
}
