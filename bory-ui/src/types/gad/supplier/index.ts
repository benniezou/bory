import type { TagType } from '@/utils/gad/common/display'

/** GAD 行政管理 - 独立供应商主档类型契约（对应 `/gad/base/supplier`，不复用 ERP 供应商）。 */

export type SupplierStatus = 'ACTIVE' | 'DISABLED'

export type ContactRole = 'PURCHASE' | 'QUALITY' | 'FINANCE' | 'SALES' | 'GENERAL' | 'OTHER'

export interface SupplierQuery {
  pageNum: number
  pageSize: number
  supplierCode?: string
  supplierName?: string
  shortName?: string
  creditCode?: string
  supplierType?: string
  supplierLevel?: string
  status?: string
  keyword?: string
}

export interface SupplierVO {
  id: string
  supplierCode?: string | null
  supplierName?: string | null
  shortName?: string | null
  supplierType?: string | null
  supplierLevel?: string | null
  creditCode?: string | null
  companyStatus?: string | null
  establishedDate?: string | null
  registeredCapital?: string | null
  registeredCapitalCurrency?: string | null
  regAddress?: string | null
  officeAddress?: string | null
  website?: string | null
  zipCode?: string | null
  countryCode?: string | null
  taxpayerId?: string | null
  taxpayerType?: string | null
  settlementCurrency?: string | null
  paymentTerms?: string | null
  freightPay?: string | null
  transportMode?: string | null
  tradeTerms?: string | null
  materialCategories?: string[] | null
  coreProductsDesc?: string | null
  deliveryLeadTime?: number | null
  status?: string | null
  remark?: string | null
  createdBy?: string | null
  createdAt?: string | null
  updatedBy?: string | null
  updatedAt?: string | null
}

export interface SupplierOptionVO {
  id: string
  supplierCode?: string | null
  supplierName?: string | null
  shortName?: string | null
}

/** 供应商编码由后端自动生成，表单不提交 supplierCode / status。 */
export interface SupplierUpsertPayload {
  supplierName: string
  shortName?: string | null
  supplierType?: string | null
  supplierLevel?: string | null
  creditCode?: string | null
  companyStatus?: string | null
  establishedDate?: string | null
  registeredCapital?: string | null
  registeredCapitalCurrency?: string | null
  regAddress?: string | null
  officeAddress?: string | null
  website?: string | null
  zipCode?: string | null
  countryCode?: string | null
  taxpayerId?: string | null
  taxpayerType?: string | null
  settlementCurrency?: string | null
  paymentTerms?: string | null
  freightPay?: string | null
  transportMode?: string | null
  tradeTerms?: string | null
  materialCategories?: string[] | null
  coreProductsDesc?: string | null
  deliveryLeadTime?: number | null
  remark?: string | null
}

export interface SupplierStatusPayload {
  targetStatus: SupplierStatus | string
  reason?: string | null
}

export interface SupplierContactVO {
  id: string
  supplierId?: string | null
  contactName?: string | null
  contactPosition?: string | null
  contactRole?: string | null
  departmentName?: string | null
  phone?: string | null
  mobile?: string | null
  email?: string | null
  fax?: string | null
  isPrimary?: number | null
  contactStatus?: string | null
  remark?: string | null
  createdBy?: string | null
  createdAt?: string | null
  updatedBy?: string | null
  updatedAt?: string | null
}

export interface SupplierContactUpsertPayload {
  contactName: string
  contactPosition?: string | null
  contactRole?: string | null
  departmentName?: string | null
  phone?: string | null
  mobile?: string | null
  email?: string | null
  fax?: string | null
  isPrimary?: number | null
  contactStatus?: string | null
  remark?: string | null
}

export interface SupplierBankAccountVO {
  id: string
  supplierId?: string | null
  accountName?: string | null
  bankName?: string | null
  bankBranch?: string | null
  bankAccountMasked?: string | null
  bankAccountLast4?: string | null
  bankCode?: string | null
  currency?: string | null
  isDefault?: number | null
  accountStatus?: string | null
  remark?: string | null
  createdBy?: string | null
  createdAt?: string | null
  updatedBy?: string | null
  updatedAt?: string | null
}

/** 银行账号明文仅提交写入，接口出参只返回末四位掩码。 */
export interface SupplierBankAccountUpsertPayload {
  accountName: string
  bankName: string
  bankBranch?: string | null
  bankAccountNo?: string | null
  bankCode?: string | null
  currency?: string | null
  isDefault?: number | null
  accountStatus?: string | null
  remark?: string | null
}

export const SUPPLIER_STATUS_OPTIONS: Array<{ value: SupplierStatus; label: string }> = [
  { value: 'ACTIVE', label: '启用' },
  { value: 'DISABLED', label: '停用' }
]

export const SUPPLIER_TYPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'PRODUCTION', label: '生产物料' },
  { value: 'TRADE', label: '贸易/经销' },
  { value: 'SERVICE', label: '服务类' },
  { value: 'LOGISTICS', label: '物流运输' },
  { value: 'OTHER', label: '其他' }
]

export const SUPPLIER_LEVEL_OPTIONS = ['A', 'B', 'C', 'D'].map((value) => ({ value, label: value }))

export const TAXPAYER_TYPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'GENERAL', label: '一般纳税人' },
  { value: 'SMALL_SCALE', label: '小规模纳税人' },
  { value: 'OTHER', label: '其他' }
]

export const TRADE_TERMS_OPTIONS = ['EXW', 'FOB', 'CIF', 'DDP'].map((value) => ({ value, label: value }))

export const CURRENCY_OPTIONS = ['CNY', 'USD', 'EUR', 'HKD', 'JPY', 'GBP'].map((value) => ({
  value,
  label: value
}))

export const COUNTRY_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ROC', label: '中国大陆（ROC）' },
  { value: 'HKG', label: '中国香港（HKG）' },
  { value: 'TWN', label: '中国台湾（TWN）' },
  { value: 'MAC', label: '中国澳门（MAC）' },
  { value: 'SGP', label: '新加坡（SGP）' },
  { value: 'USA', label: '美国（USA）' },
  { value: 'JPN', label: '日本（JPN）' },
  { value: 'DEU', label: '德国（DEU）' },
  { value: 'GBR', label: '英国（GBR）' }
]

export const CONTACT_ROLE_OPTIONS: Array<{ value: ContactRole; label: string }> = [
  { value: 'PURCHASE', label: '采购' },
  { value: 'QUALITY', label: '质量' },
  { value: 'FINANCE', label: '财务' },
  { value: 'SALES', label: '销售' },
  { value: 'GENERAL', label: '综合' },
  { value: 'OTHER', label: '其他' }
]

export function supplierStatusLabel(value?: string | null): string {
  if (!value) return '—'
  return SUPPLIER_STATUS_OPTIONS.find((item) => item.value === value)?.label ?? value
}

export function supplierStatusTagType(value?: string | null): TagType {
  if (value === 'ACTIVE') return 'success'
  if (value === 'DISABLED') return 'warning'
  return 'info'
}

export function supplierTypeLabel(value?: string | null): string {
  if (!value) return '—'
  return SUPPLIER_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? value
}

export function taxpayerTypeLabel(value?: string | null): string {
  if (!value) return '—'
  return TAXPAYER_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? value
}

export function contactRoleLabel(value?: string | null): string {
  if (!value) return '—'
  return CONTACT_ROLE_OPTIONS.find((item) => item.value === value)?.label ?? value
}

export function contactStatusTagType(value?: string | null): TagType {
  if (value === 'ACTIVE') return 'success'
  if (value === 'DISABLED') return 'warning'
  return 'info'
}

export function bankAccountStatusTagType(value?: string | null): TagType {
  if (value === 'ACTIVE') return 'success'
  if (value === 'DISABLED') return 'warning'
  return 'info'
}

export function maskBankAccount(last4?: string | null): string {
  return last4 ? `**** **** ${last4}` : '—'
}

export function formatMoney(value?: string | null, currency?: string | null): string {
  if (value === null || value === undefined || value === '') return '—'
  const amount = Number(value)
  if (!Number.isFinite(amount)) return String(value)
  const text = amount.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  return currency ? `${text} ${currency}` : text
}
