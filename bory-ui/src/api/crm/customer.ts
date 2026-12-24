import request from '@/utils/request'

import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type {
  CrmCustomerAddressSaveRequest,
  CrmCustomerAddressVO,
  CrmCustomerContactSaveRequest,
  CrmCustomerContactVO,
  CrmCustomerOption,
  CrmCustomerQuery,
  CrmCustomerSaveRequest,
  CrmCustomerStatusRequest,
  CrmCustomerVO
} from '@/types/crm/customer'
import type { PageResult } from '@/types/gad/common/api'
import type { Customer } from '@/types/api/erp/customer/info'

/**
 * CRM-01 客户 API（CrmCustomerController，基路径 `/crm/customer`）。
 *
 * - 读：`crm:customer:list`（list / 详情 / 联系人 / 地址）；
 * - 新增：`crm:customer:add`（POST `/crm/customer`）；
 * - 编辑（含联系人、地址维护）：`crm:customer:edit`；
 * - 状态变更：`crm:customer:status`（真实 Controller 为 PUT `/{id}/status`）；
 * - 后端未提供删除接口，因此不封装删除。
 */

const BASE_URL = '/crm/customer'

type Id = string | number

function idPath(id: Id, label = 'ID'): string {
  const text = valueToText(id)
  if (text === '') {
    throw new Error(`${label}不能为空`)
  }
  return encodeURIComponent(text)
}

function valueToText(value: Id | null | undefined): string {
  if (value === null || value === undefined) return ''
  return String(value).trim()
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

function nullableVersion(value?: number | null): number | null {
  const num = nullableNumber(value)
  return num === null ? null : Math.trunc(num)
}

/** 客户分页列表（GET `/crm/customer/list`） */
export async function listCustomers(query: CrmCustomerQuery): Promise<PageResult<CrmCustomerVO>> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword?.trim() || undefined,
      customerName: query.customerName?.trim() || undefined,
      customerCode: query.customerCode?.trim() || undefined,
      customerType: query.customerType?.trim() || undefined,
      customerSource: query.customerSource?.trim() || undefined,
      customerCategory: query.customerCategory?.trim() || undefined,
      customerLevel: query.customerLevel?.trim() || undefined,
      customerStatus: query.customerStatus?.trim() || undefined,
      ownerEmployeeId: valueToText(query.ownerEmployeeId) || undefined,
      isKeyCustomer: query.isKeyCustomer === undefined ? undefined : nullableFlag(query.isKeyCustomer) ?? undefined
    }
  })
  return normalizePage<CrmCustomerVO>(unwrapResponse<unknown>(response))
}

/** 客户详情（GET `/crm/customer/{id}`） */
export async function getCustomer(id: Id): Promise<CrmCustomerVO> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id, '客户ID')}`,
    method: 'get'
  })
  return unwrapResponse<CrmCustomerVO>(response)
}

function buildCustomerBody(data: CrmCustomerSaveRequest): Record<string, unknown> {
  return {
    customerName: requiredText(data.customerName, '客户名称'),
    customerShortName: textOrNull(data.customerShortName),
    customerType: textOrNull(data.customerType),
    customerSource: textOrNull(data.customerSource),
    customerCategory: textOrNull(data.customerCategory),
    customerLevel: textOrNull(data.customerLevel),
    industryCode: textOrNull(data.industryCode),
    parentCustomerId: idOrNull(data.parentCustomerId),
    countryCode: textOrNull(data.countryCode),
    website: textOrNull(data.website),
    mainPhone: textOrNull(data.mainPhone),
    mainEmail: textOrNull(data.mainEmail),
    taxpayerNo: textOrNull(data.taxpayerNo),
    registrationNo: textOrNull(data.registrationNo),
    legalRepresentative: textOrNull(data.legalRepresentative),
    deptId: idOrNull(data.deptId),
    ownerEmployeeId: idOrNull(data.ownerEmployeeId),
    creditLimit: nullableNumber(data.creditLimit),
    creditCurrencyCode: textOrNull(data.creditCurrencyCode),
    paymentTermCode: textOrNull(data.paymentTermCode),
    isKeyCustomer: nullableFlag(data.isKeyCustomer),
    firstBusinessDate: textOrNull(data.firstBusinessDate),
    remarks: textOrNull(data.remarks),
    version: nullableVersion(data.version)
  }
}

/** 新增客户（POST `/crm/customer`，返回新客户 ID） */
export async function createCustomer(data: CrmCustomerSaveRequest): Promise<string> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: buildCustomerBody(data)
  })
  const created = unwrapResponse<unknown>(response)
  return created === null || created === undefined ? '' : String(created)
}

/** 编辑客户（PUT `/crm/customer/{id}`，必须携带 version） */
export async function updateCustomer(id: Id, data: CrmCustomerSaveRequest): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id, '客户ID')}`,
    method: 'put',
    data: buildCustomerBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 客户状态变更（PUT `/crm/customer/{id}/status`，原因必填） */
export async function changeCustomerStatus(id: Id, data: CrmCustomerStatusRequest): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id, '客户ID')}/status`,
    method: 'put',
    data: {
      customerStatus: requiredText(data.customerStatus, '目标状态').toUpperCase(),
      statusReason: requiredText(data.statusReason, '状态变更原因')
    }
  })
  unwrapResponse<unknown>(response)
}

/** 客户联系人列表（GET `/crm/customer/{id}/contacts`，主联系人优先） */
export async function listCustomerContacts(customerId: Id): Promise<CrmCustomerContactVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(customerId, '客户ID')}/contacts`,
    method: 'get'
  })
  return normalizeRows<CrmCustomerContactVO>(unwrapResponse<unknown>(response))
}

function buildContactBody(data: CrmCustomerContactSaveRequest): Record<string, unknown> {
  return {
    contactName: requiredText(data.contactName, '联系人姓名'),
    departmentName: textOrNull(data.departmentName),
    positionName: textOrNull(data.positionName),
    mobile: textOrNull(data.mobile),
    telephone: textOrNull(data.telephone),
    email: textOrNull(data.email),
    wechatOrMessaging: textOrNull(data.wechatOrMessaging),
    decisionRole: textOrNull(data.decisionRole),
    preferredContactMethod: textOrNull(data.preferredContactMethod),
    isPrimary: nullableFlag(data.isPrimary),
    contactStatus: textOrNull(data.contactStatus),
    remarks: textOrNull(data.remarks)
  }
}

/** 新增联系人（POST `/crm/customer/{id}/contacts`） */
export async function addCustomerContact(customerId: Id, data: CrmCustomerContactSaveRequest): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(customerId, '客户ID')}/contacts`,
    method: 'post',
    data: buildContactBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 编辑联系人（PUT `/crm/customer/contact/{contactId}`） */
export async function updateCustomerContact(contactId: Id, data: CrmCustomerContactSaveRequest): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/contact/${idPath(contactId, '联系人ID')}`,
    method: 'put',
    data: buildContactBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 客户地址列表（GET `/crm/customer/{id}/addresses`，默认地址优先） */
export async function listCustomerAddresses(customerId: Id): Promise<CrmCustomerAddressVO[]> {
  const response = await request({
    url: `${BASE_URL}/${idPath(customerId, '客户ID')}/addresses`,
    method: 'get'
  })
  return normalizeRows<CrmCustomerAddressVO>(unwrapResponse<unknown>(response))
}

function buildAddressBody(data: CrmCustomerAddressSaveRequest): Record<string, unknown> {
  return {
    addressName: requiredText(data.addressName, '地址名称'),
    addressType: requiredText(data.addressType, '地址类型'),
    countryCode: textOrNull(data.countryCode),
    province: textOrNull(data.province),
    city: textOrNull(data.city),
    district: textOrNull(data.district),
    postalCode: textOrNull(data.postalCode),
    addressLine: requiredText(data.addressLine, '详细地址'),
    contactName: textOrNull(data.contactName),
    contactPhone: textOrNull(data.contactPhone),
    isDefault: nullableFlag(data.isDefault),
    addressStatus: textOrNull(data.addressStatus),
    remarks: textOrNull(data.remarks)
  }
}

/** 新增地址（POST `/crm/customer/{id}/addresses`） */
export async function addCustomerAddress(customerId: Id, data: CrmCustomerAddressSaveRequest): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/${idPath(customerId, '客户ID')}/addresses`,
    method: 'post',
    data: buildAddressBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 编辑地址（PUT `/crm/customer/address/{addressId}`） */
export async function updateCustomerAddress(addressId: Id, data: CrmCustomerAddressSaveRequest): Promise<void> {
  const response = await request({
    url: `${BASE_URL}/address/${idPath(addressId, '地址ID')}`,
    method: 'put',
    data: buildAddressBody(data)
  })
  unwrapResponse<unknown>(response)
}

/** 客户远程搜索（供本模块下拉使用，GET `/crm/customer/list`） */
export async function loadCustomerOptions(keyword?: string, pageSize = 20): Promise<CrmCustomerOption[]> {
  const page = await listCustomers({
    pageNum: 1,
    pageSize,
    keyword: keyword?.trim() || undefined
  })
  return page.rows.map((row) => {
    const name = row.customerName ?? ''
    const code = row.customerCode ?? ''
    return {
      id: String(row.id),
      customerName: name,
      customerCode: code,
      label: code ? `${code} - ${name}` : name
    }
  })
}

/**
 * 销售下单等旧 ERP 页面的客户选择器（GET `/crm/customer/options`）。
 * 返回结构兼容旧 Customer 字段，ID 保持字符串。
 */
export async function listCustomerSelectorOptions(keyword?: string): Promise<Customer[]> {
  const response = await request({
    url: `${BASE_URL}/options`,
    method: 'get',
    params: { keyword: keyword?.trim() || undefined }
  })
  const rows = normalizeRows<Record<string, unknown>>(unwrapResponse<unknown>(response))
  const text = (value: unknown): string | undefined =>
    value === null || value === undefined ? undefined : String(value)
  const num = (value: unknown): number | undefined => {
    if (value === null || value === undefined || value === '') return undefined
    const parsed = Number(value)
    return Number.isFinite(parsed) ? parsed : undefined
  }
  return rows.map((row) => ({
    id: text(row.id),
    customerCode: text(row.customerCode) ?? '',
    customerName: text(row.customerName) ?? '',
    shortName: text(row.shortName) ?? '',
    customerType: text(row.customerType),
    customerLevel: text(row.customerLevel),
    industry: text(row.industry),
    creditCode: text(row.creditCode),
    invoiceTitle: text(row.invoiceTitle),
    taxRate: num(row.taxRate),
    creditLimit: num(row.creditLimit),
    paymentTerm: text(row.paymentTerm) ?? '',
    currency: text(row.currency) ?? '',
    defaultWarehouseSiteId: text(row.defaultWarehouseSiteId),
    isAlsoSupplier: text(row.isAlsoSupplier),
    linkedSupplierId: text(row.linkedSupplierId),
    status: text(row.status)
  }))
}
