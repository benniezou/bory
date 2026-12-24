import type { TagType } from '@/utils/gad/common/display'

/**
 * CRM-03 销售报价类型定义。
 *
 * 已对齐后端真实代码（bory-crm quote/dto/CrmQuoteDtos.java、quote/vo/*.java）：
 * - 查询 CrmQuoteDtos.Query；创建 CreateRequest；新版本 VersionCreateRequest；
 *   修改草稿 VersionUpdateRequest；提交 SubmitRequest；确认 ConfirmRequest；拒绝 RejectRequest。
 * - 列表/基本信息 CrmQuoteVO；版本 CrmQuoteVersionVO（含 items）；明细 CrmQuoteItemVO；
 *   审批 CrmQuoteApprovalVO；详情 CrmQuoteDetailVO；可转金额 CrmQuoteConvertibleVO；
 *   来源合同 CrmQuoteSourceContractVO。
 *
 * Long 主键统一 string（后端 Jackson 将包装 Long 序列化为 JSON 字符串）；
 * 金额列服务端按 BigDecimal 计算，前端仅做本地预览，最终以服务端返回为准。
 */

export type QuoteTagType = TagType | 'primary'

export interface QuoteOption {
  value: string
  label: string
}

/* ==================== 查询（CrmQuoteDtos.Query） ==================== */

/** 报价分页查询参数（分页由 pageNum/pageSize 承载） */
export interface QuoteQuery {
  pageNum: number
  pageSize: number
  /** 模糊关键字（报价编号等，由后端解释） */
  keyword?: string
  quoteNo?: string
  customerId?: string
  customerName?: string
  ownerEmployeeId?: string
  deptId?: string
  /** 字典 crm_quote_status：DRAFT/ACTIVE/CLOSED */
  quoteStatus?: string
  /** 字典 crm_quote_version_status：当前版本状态过滤 */
  versionStatus?: string
  /** yyyy-MM-dd HH:mm:ss */
  createTimeFrom?: string
  /** yyyy-MM-dd HH:mm:ss */
  createTimeTo?: string
}

/* ==================== VO（真实后端 VO 对齐） ==================== */

/** 报价主表列表/基本信息（CrmQuoteVO） */
export interface QuoteVO {
  id: string
  quoteNo?: string | null
  companyId?: string | null
  deptId?: string | null
  ownerEmployeeId?: string | null
  customerId?: string | null
  customerName?: string | null
  contactId?: string | null
  currentVersionNo?: number | null
  /** 字典 crm_quote_status：DRAFT/ACTIVE/CLOSED */
  quoteStatus?: string | null
  sourceActivityId?: string | null
  convertContractTime?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  /** 乐观锁版本号 */
  version?: number | null
  /** 当前（最新）版本摘要 */
  currentVersionId?: string | null
  currentVersionCode?: string | null
  /** 字典 crm_quote_version_status */
  currentVersionStatus?: string | null
  /** 字典 crm_quote_customer_feedback */
  currentCustomerFeedback?: string | null
  /** 字典 crm_quote_approval_status */
  currentApprovalStatus?: string | null
  currentCurrencyCode?: string | null
  currentTotalAmount?: string | number | null
  currentValidUntil?: string | null
}

/** 报价明细（CrmQuoteItemVO），金额由服务端计算 */
export interface QuoteItemVO {
  id?: string
  companyId?: string | null
  quoteId?: string | null
  quoteVersionId?: string | null
  lineNo?: number | null
  sortOrder?: number | null
  productId?: string | null
  productCode?: string | null
  productName?: string | null
  specification?: string | null
  unitCode?: string | null
  quantity?: string | number | null
  unitPrice?: string | number | null
  /** 折扣系数：1 表示无折扣，0.9 表示九折 */
  discountRate?: string | number | null
  discountAmount?: string | number | null
  /** 税率（小数形式，如 0.13） */
  taxRate?: string | number | null
  untaxedAmount?: string | number | null
  taxAmount?: string | number | null
  totalAmount?: string | number | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 报价审批记录（CrmQuoteApprovalVO） */
export interface QuoteApprovalVO {
  id?: string
  companyId?: string | null
  quoteId?: string | null
  quoteVersionId?: string | null
  approvalRound?: number | null
  /** 字典 crm_approval_action：SUBMIT/APPROVE/REJECT/WITHDRAW */
  approvalAction?: string | null
  approvalLevel?: number | null
  approverEmployeeId?: string | null
  approvalAt?: string | null
  approvalComment?: string | null
  createBy?: string | null
  createTime?: string | null
}

/** 报价版本（CrmQuoteVersionVO，含明细 items） */
export interface QuoteVersionVO {
  id: string
  companyId?: string | null
  quoteId?: string | null
  versionNo?: number | null
  versionCode?: string | null
  currencyCode?: string | null
  exchangeRate?: string | number | null
  /** 是否含税报价：0 否，1 是 */
  taxIncluded?: number | null
  subtotalAmount?: string | number | null
  discountAmount?: string | number | null
  untaxedAmount?: string | number | null
  taxAmount?: string | number | null
  totalAmount?: string | number | null
  validFrom?: string | null
  validUntil?: string | null
  customerNameSnapshot?: string | null
  contactNameSnapshot?: string | null
  contactPhoneSnapshot?: string | null
  contactEmailSnapshot?: string | null
  shippingAddressSnapshot?: string | null
  paymentTerms?: string | null
  deliveryTerms?: string | null
  deliveryDate?: string | null
  warrantyTerms?: string | null
  otherTerms?: string | null
  quoteFileId?: string | null
  /** 字典 crm_send_method */
  sendMethod?: string | null
  sendRemark?: string | null
  /** 字典 crm_quote_customer_feedback：NOT_SENT/PENDING/ACCEPTED/REJECTED/REVISION_REQUESTED */
  customerFeedback?: string | null
  /** 字典 crm_quote_approval_status：NOT_REQUIRED/PENDING/APPROVED/REJECTED */
  approvalStatus?: string | null
  /** 字典 crm_quote_version_status：DRAFT/SUBMITTED/CONFIRMED/REJECTED/EXPIRED */
  versionStatus?: string | null
  submittedAt?: string | null
  approvedAt?: string | null
  sentAt?: string | null
  confirmedAt?: string | null
  revisionReason?: string | null
  customerFeedbackRemark?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  /** 乐观锁版本号 */
  version?: number | null
  /** 版本明细 */
  items?: QuoteItemVO[]
}

/** 报价详情（CrmQuoteDetailVO：主档 + 全部版本 + 当前版本 + 指定版本 + 审批记录） */
export interface QuoteDetailVO {
  quote: QuoteVO | null
  versions: QuoteVersionVO[]
  currentVersion: QuoteVersionVO | null
  selectedVersion: QuoteVersionVO | null
  approvals: QuoteApprovalVO[]
}

/* ==================== 请求体（CrmQuoteDtos 对齐） ==================== */

/** 报价明细输入（ItemInput；金额列由服务端计算，前端只提交数量/单价/折扣系数/税率） */
export interface QuoteItemInput {
  lineNo?: number
  sortOrder?: number
  productId?: string | null
  productCode: string
  productName: string
  specification?: string | null
  unitCode: string
  quantity: string | number
  unitPrice: string | number
  discountRate?: string | number | null
  taxRate?: string | number | null
  remarks?: string | null
}

/** 报价版本公共字段（CreateRequest / VersionCreateRequest / VersionUpdateRequest 共用） */
export interface QuoteVersionFields {
  currencyCode: string
  exchangeRate?: string | number | null
  taxIncluded?: number | null
  /** yyyy-MM-dd */
  validFrom?: string | null
  /** yyyy-MM-dd */
  validUntil?: string | null
  shippingAddressSnapshot?: string | null
  paymentTerms?: string | null
  deliveryTerms?: string | null
  /** yyyy-MM-dd */
  deliveryDate?: string | null
  warrantyTerms?: string | null
  otherTerms?: string | null
  revisionReason?: string | null
  quoteFileId?: string | null
  sendMethod?: string | null
  sendRemark?: string | null
}

/** 创建报价（POST /crm/quote，CreateRequest）：主表字段 + V1 版本条款 + 明细 */
export interface QuoteCreatePayload extends QuoteVersionFields {
  customerId: string
  contactId?: string | null
  ownerEmployeeId: string
  deptId?: string | null
  sourceActivityId?: string | null
  remarks?: string | null
  items: QuoteItemInput[]
}

/** 创建新版本（POST /crm/quote/{id}/version，VersionCreateRequest）：字段为空时后端复制来源版本 */
export interface QuoteVersionCreatePayload {
  currencyCode?: string | null
  exchangeRate?: string | number | null
  taxIncluded?: number | null
  validFrom?: string | null
  validUntil?: string | null
  shippingAddressSnapshot?: string | null
  paymentTerms?: string | null
  deliveryTerms?: string | null
  deliveryDate?: string | null
  warrantyTerms?: string | null
  otherTerms?: string | null
  revisionReason?: string | null
  quoteFileId?: string | null
  sendMethod?: string | null
  sendRemark?: string | null
  items?: QuoteItemInput[]
}

/** 修改草稿版本（PUT /crm/quote/version/{versionId}，VersionUpdateRequest，携带乐观锁 version） */
export interface QuoteVersionUpdatePayload extends QuoteVersionFields {
  items: QuoteItemInput[]
  version: number
}

/** 提交报价版本（POST /crm/quote/version/{versionId}/submit，SubmitRequest） */
export interface QuoteSubmitPayload {
  approvalComment?: string | null
}

/** 客户确认（POST /crm/quote/version/{versionId}/confirm，ConfirmRequest） */
export interface QuoteConfirmPayload {
  remark?: string | null
}

/** 拒绝报价（POST /crm/quote/version/{versionId}/reject，RejectRequest）：拒绝原因必填 */
export interface QuoteRejectPayload {
  reason: string
}

/* ==================== 可转金额 / 来源合同 ==================== */

/** 剩余可转合同金额（GET /crm/quote/version/{versionId}/convertible，CrmQuoteConvertibleVO） */
export interface QuoteConvertibleVO {
  versionId?: string | null
  quoteId?: string | null
  companyId?: string | null
  currencyCode?: string | null
  versionStatus?: string | null
  /** 报价版本已确认总金额 */
  confirmedAmount?: string | number | null
  /** 已转合同占用金额 */
  occupiedAmount?: string | number | null
  /** 剩余可转金额 */
  remainingAmount?: string | number | null
}

/** 来源合同摘要（GET /crm/quote/version/{versionId}/contracts，CrmQuoteSourceContractVO） */
export interface QuoteSourceContractVO {
  id?: string
  contractNo?: string | null
  contractName?: string | null
  contractStatus?: string | null
  currencyCode?: string | null
  taxIncluded?: number | null
  originalAmount?: string | number | null
  currentAmount?: string | number | null
  signedDate?: string | null
  effectiveDate?: string | null
  expiryDate?: string | null
  createTime?: string | null
}

/* ==================== 客户 / 联系人（本模块选择器数据） ==================== */

/** /crm/customer/list 与 /crm/customer/{id} 返回行的展示子集 */
export interface QuoteCustomerRow {
  id?: string | number
  customerCode?: string | null
  customerName?: string | null
  customerShortName?: string | null
  customerStatus?: string | null
}

/** 客户联系人（GET /crm/customer/{id}/contacts） */
export interface QuoteCustomerContactVO {
  id: string
  customerId?: string | null
  contactName?: string | null
  departmentName?: string | null
  positionName?: string | null
  mobile?: string | null
  telephone?: string | null
  email?: string | null
  isPrimary?: number | null
  contactStatus?: string | null
}

/* ==================== 本地字典 fallback ==================== */

export const QUOTE_STATUS_OPTIONS: QuoteOption[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'ACTIVE', label: '生效' },
  { value: 'CLOSED', label: '已关闭' }
]

export const QUOTE_VERSION_STATUS_OPTIONS: QuoteOption[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'SUBMITTED', label: '已提交' },
  { value: 'CONFIRMED', label: '已确认' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'EXPIRED', label: '已过期' }
]

export const QUOTE_CUSTOMER_FEEDBACK_OPTIONS: QuoteOption[] = [
  { value: 'NOT_SENT', label: '未发送' },
  { value: 'PENDING', label: '待反馈' },
  { value: 'ACCEPTED', label: '已接受' },
  { value: 'REJECTED', label: '已拒绝' },
  { value: 'REVISION_REQUESTED', label: '要求修改' }
]

export const QUOTE_APPROVAL_STATUS_OPTIONS: QuoteOption[] = [
  { value: 'NOT_REQUIRED', label: '无需审批' },
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' }
]

export const QUOTE_APPROVAL_ACTION_OPTIONS: QuoteOption[] = [
  { value: 'SUBMIT', label: '提交' },
  { value: 'APPROVE', label: '批准' },
  { value: 'REJECT', label: '驳回' },
  { value: 'WITHDRAW', label: '撤回' }
]

export const QUOTE_SEND_METHOD_OPTIONS: QuoteOption[] = [
  { value: 'EMAIL', label: '邮件' },
  { value: 'FAX', label: '传真' },
  { value: 'WECHAT', label: '微信' },
  { value: 'OTHER', label: '其他' }
]

export const QUOTE_CURRENCY_OPTIONS: QuoteOption[] = ['CNY', 'USD', 'EUR', 'HKD', 'JPY', 'GBP'].map(
  (value) => ({ value, label: value })
)

export const QUOTE_TAX_INCLUDED_OPTIONS: QuoteOption[] = [
  { value: '1', label: '含税' },
  { value: '0', label: '不含税' }
]

const QUOTE_FALLBACK_LABEL_MAPS: Record<string, Record<string, string>> = {
  crm_quote_status: toLabelMap(QUOTE_STATUS_OPTIONS),
  crm_quote_version_status: toLabelMap(QUOTE_VERSION_STATUS_OPTIONS),
  crm_quote_customer_feedback: toLabelMap(QUOTE_CUSTOMER_FEEDBACK_OPTIONS),
  crm_quote_approval_status: toLabelMap(QUOTE_APPROVAL_STATUS_OPTIONS),
  crm_approval_action: toLabelMap(QUOTE_APPROVAL_ACTION_OPTIONS),
  crm_send_method: toLabelMap(QUOTE_SEND_METHOD_OPTIONS)
}

function toLabelMap(options: QuoteOption[]): Record<string, string> {
  const map: Record<string, string> = {}
  options.forEach((item) => {
    map[item.value] = item.label
  })
  return map
}

/**
 * 字典优先：传入 useDict 取回的字典项（label/value），为空或未命中时回退到本地固定枚举。
 */
export function quoteDictLabel(
  dictItems: Array<{ label?: string; value?: string }> | undefined,
  dictType: string,
  value?: string | null
): string {
  if (!value) return '—'
  const hit = (dictItems || []).find((item) => item.value === value)
  if (hit?.label) return hit.label
  return QUOTE_FALLBACK_LABEL_MAPS[dictType]?.[value] || value
}

export function quoteStatusTagType(status?: string | null): QuoteTagType {
  switch (status) {
    case 'ACTIVE':
      return 'success'
    case 'CLOSED':
      return 'warning'
    case 'DRAFT':
    default:
      return 'info'
  }
}

export function quoteVersionStatusTagType(status?: string | null): QuoteTagType {
  switch (status) {
    case 'SUBMITTED':
      return 'primary'
    case 'CONFIRMED':
      return 'success'
    case 'REJECTED':
      return 'danger'
    case 'EXPIRED':
      return 'warning'
    case 'DRAFT':
    default:
      return 'info'
  }
}

export function quoteCustomerFeedbackTagType(feedback?: string | null): QuoteTagType {
  switch (feedback) {
    case 'ACCEPTED':
      return 'success'
    case 'REJECTED':
      return 'danger'
    case 'PENDING':
    case 'REVISION_REQUESTED':
      return 'warning'
    case 'NOT_SENT':
    default:
      return 'info'
  }
}

export function quoteApprovalStatusTagType(status?: string | null): QuoteTagType {
  switch (status) {
    case 'APPROVED':
      return 'success'
    case 'REJECTED':
      return 'danger'
    case 'PENDING':
      return 'warning'
    case 'NOT_REQUIRED':
    default:
      return 'info'
  }
}

export function quoteApprovalActionTagType(action?: string | null): QuoteTagType {
  switch (action) {
    case 'APPROVE':
      return 'success'
    case 'REJECT':
      return 'danger'
    case 'WITHDRAW':
      return 'warning'
    case 'SUBMIT':
      return 'primary'
    default:
      return 'info'
  }
}

/* ==================== 状态口径（服务端校验为准，前端仅控制动作显隐） ==================== */

export type QuoteVersionActionCode = 'EDIT' | 'SUBMIT' | 'CONFIRM' | 'REJECT' | 'CONVERT'

/** 各版本动作允许的 versionStatus（与 09.6 + DDL 状态口径一致，最终由后端校验） */
export const QUOTE_VERSION_ACTION_ALLOWED_FROM: Record<QuoteVersionActionCode, string[]> = {
  EDIT: ['DRAFT'],
  SUBMIT: ['DRAFT'],
  CONFIRM: ['SUBMITTED'],
  REJECT: ['SUBMITTED'],
  CONVERT: ['CONFIRMED']
}

export function quoteVersionActionsForStatus(status?: string | null): QuoteVersionActionCode[] {
  if (!status) return []
  return (Object.keys(QUOTE_VERSION_ACTION_ALLOWED_FROM) as QuoteVersionActionCode[]).filter(
    (action) => QUOTE_VERSION_ACTION_ALLOWED_FROM[action].includes(status)
  )
}
