import {
  SERVICE_PROBLEM_CATEGORY_OPTIONS,
  SERVICE_SATISFACTION_LEVEL_OPTIONS,
  SERVICE_TICKET_STATUS_OPTIONS,
  SERVICE_TICKET_TYPE_OPTIONS
} from './service'

/**
 * CRM-09 经营分析类型（只读统计）。
 *
 * 对齐真实后端 `CrmAnalysisController`（基路径 `/crm/analysis`）与
 * `bory-crm` 的 `CrmAnalysisDtos` / `CrmAnalysis*VO`：
 * - 查询日期为 `beginDate` / `endDate`（yyyy-MM-dd），公共维度：customerId / ownerEmployeeId / deptId；
 * - 后端 Long 序列化为字符串、BigDecimal 为数值，前端统一用宽松类型 + 安全渲染；
 * - 所有字段均按可选处理，后端返回缺省/空结构时页面不崩溃、不造数。
 */

/** 数值类字段的宽松类型（Long 以字符串返回，BigDecimal 以数值返回） */
export type AnalysisNumberValue = string | number | null | undefined

export type AnalysisTabKey =
  | 'customer'
  | 'sales'
  | 'contract'
  | 'receivable'
  | 'invoice'
  | 'service'

/* ==================== 查询参数 ==================== */

/** 通用分析查询参数（对应 CrmAnalysisDtos.AnalysisQuery） */
export interface CrmAnalysisQuery {
  /** yyyy-MM-dd */
  beginDate?: string
  /** yyyy-MM-dd */
  endDate?: string
  customerId?: string
  ownerEmployeeId?: string
  deptId?: string
}

/** CrmAnalysisDtos.CustomerQuery */
export interface CrmAnalysisCustomerQuery extends CrmAnalysisQuery {
  customerStatus?: string
  pageNum?: number
  pageSize?: number
}

/** CrmAnalysisDtos.ContractQuery */
export interface CrmAnalysisContractQuery extends CrmAnalysisQuery {
  contractStatus?: string
}

/** CrmAnalysisDtos.ReceivableQuery */
export interface CrmAnalysisReceivableQuery extends CrmAnalysisQuery {
  contractId?: string
  planStatus?: string
  paymentStatus?: string
}

/** CrmAnalysisDtos.InvoiceQuery */
export interface CrmAnalysisInvoiceQuery extends CrmAnalysisQuery {
  applicationStatus?: string
}

/** CrmAnalysisDtos.ServiceQuery */
export interface CrmAnalysisServiceQuery extends CrmAnalysisQuery {
  ticketStatus?: string
  ticketType?: string
  problemCategory?: string
}

/* ==================== 响应 VO ==================== */

/** 对应 CrmAnalysisOverviewVO（GET /crm/analysis/overview） */
export interface CrmAnalysisOverviewVO {
  totalCustomerCount?: AnalysisNumberValue
  activeCustomerCount?: AnalysisNumberValue
  newCustomerCount?: AnalysisNumberValue
  followupPlanCount?: AnalysisNumberValue
  pendingFollowupPlanCount?: AnalysisNumberValue
  activityCount?: AnalysisNumberValue
  quoteCount?: AnalysisNumberValue
  confirmedQuoteCount?: AnalysisNumberValue
  confirmedQuoteAmount?: AnalysisNumberValue
  contractCount?: AnalysisNumberValue
  activeContractCount?: AnalysisNumberValue
  activeContractAmount?: AnalysisNumberValue
  receivablePlanAmount?: AnalysisNumberValue
  declaredPaymentAmount?: AnalysisNumberValue
  receivedAmount?: AnalysisNumberValue
  overdueReceivableAmount?: AnalysisNumberValue
  invoiceApplicationCount?: AnalysisNumberValue
  invoiceApplicationAmount?: AnalysisNumberValue
  erpInvoiceAmount?: AnalysisNumberValue
  serviceTicketCount?: AnalysisNumberValue
  openServiceTicketCount?: AnalysisNumberValue
}

/** 对应 CrmAnalysisCustomerVO（GET /crm/analysis/customer，分页行） */
export interface CrmAnalysisCustomerVO {
  customerId?: string | number | null
  customerCode?: string | null
  customerName?: string | null
  customerType?: string | null
  customerCategory?: string | null
  customerLevel?: string | null
  customerStatus?: string | null
  isKeyCustomer?: AnalysisNumberValue
  ownerEmployeeId?: string | number | null
  deptId?: string | number | null
  createTime?: string | null
  followupPlanCount?: AnalysisNumberValue
  activityCount?: AnalysisNumberValue
  quoteCount?: AnalysisNumberValue
  confirmedQuoteAmount?: AnalysisNumberValue
  contractCount?: AnalysisNumberValue
  activeContractAmount?: AnalysisNumberValue
  receivablePlanAmount?: AnalysisNumberValue
  declaredPaymentAmount?: AnalysisNumberValue
  receivedAmount?: AnalysisNumberValue
  overdueReceivableAmount?: AnalysisNumberValue
  invoiceApplicationCount?: AnalysisNumberValue
  invoiceAmount?: AnalysisNumberValue
  serviceTicketCount?: AnalysisNumberValue
  openServiceTicketCount?: AnalysisNumberValue
}

/** 对应 CrmAnalysisSalesGroupVO */
export interface CrmAnalysisSalesGroupVO {
  groupKey?: string | null
  groupName?: string | null
  quoteCount?: AnalysisNumberValue
  confirmedQuoteCount?: AnalysisNumberValue
  confirmedQuoteAmount?: AnalysisNumberValue
  contractCount?: AnalysisNumberValue
  contractAmount?: AnalysisNumberValue
}

/** 对应 CrmAnalysisSalesVO（GET /crm/analysis/sales） */
export interface CrmAnalysisSalesVO {
  quoteCount?: AnalysisNumberValue
  confirmedQuoteCount?: AnalysisNumberValue
  confirmedQuoteAmount?: AnalysisNumberValue
  contractCount?: AnalysisNumberValue
  contractAmount?: AnalysisNumberValue
  monthly?: CrmAnalysisSalesGroupVO[]
  byOwner?: CrmAnalysisSalesGroupVO[]
  byCustomer?: CrmAnalysisSalesGroupVO[]
}

/** 对应 CrmAnalysisDistributionVO（状态 / 分类 / 满意度分布项） */
export interface CrmAnalysisDistributionVO {
  code?: string | null
  count?: AnalysisNumberValue
  amount?: AnalysisNumberValue
}

/** 对应 CrmAnalysisCustomerRankVO（合同分析客户排行） */
export interface CrmAnalysisCustomerRankVO {
  customerId?: string | number | null
  customerName?: string | null
  contractCount?: AnalysisNumberValue
  totalAmount?: AnalysisNumberValue
  activeAmount?: AnalysisNumberValue
}

/** 对应 CrmAnalysisContractVO（GET /crm/analysis/contract） */
export interface CrmAnalysisContractVO {
  contractCount?: AnalysisNumberValue
  totalAmount?: AnalysisNumberValue
  activeContractAmount?: AnalysisNumberValue
  changeCount?: AnalysisNumberValue
  statusDistribution?: CrmAnalysisDistributionVO[]
  customerRanking?: CrmAnalysisCustomerRankVO[]
}

/** 对应 CrmAnalysisReceivableRowVO（按客户 / 按月份行） */
export interface CrmAnalysisReceivableRowVO {
  customerId?: string | number | null
  customerName?: string | null
  month?: string | null
  planAmount?: AnalysisNumberValue
  overdueAmount?: AnalysisNumberValue
  declaredPaymentAmount?: AnalysisNumberValue
  confirmedPaymentAmount?: AnalysisNumberValue
}

/** 对应 CrmAnalysisReceivableVO（GET /crm/analysis/receivable） */
export interface CrmAnalysisReceivableVO {
  planAmount?: AnalysisNumberValue
  overdueAmount?: AnalysisNumberValue
  declaredPaymentAmount?: AnalysisNumberValue
  confirmedPaymentAmount?: AnalysisNumberValue
  byCustomer?: CrmAnalysisReceivableRowVO[]
  byMonth?: CrmAnalysisReceivableRowVO[]
}

/** 对应 CrmAnalysisInvoiceVO（GET /crm/analysis/invoice） */
export interface CrmAnalysisInvoiceVO {
  applicationCount?: AnalysisNumberValue
  applicationAmount?: AnalysisNumberValue
  approvedCount?: AnalysisNumberValue
  approvedAmount?: AnalysisNumberValue
  erpInvoiceCount?: AnalysisNumberValue
  erpInvoiceAmount?: AnalysisNumberValue
  applicationStatusDistribution?: CrmAnalysisDistributionVO[]
  erpStatusDistribution?: CrmAnalysisDistributionVO[]
}

/** 对应 CrmAnalysisServiceVO（GET /crm/analysis/service） */
export interface CrmAnalysisServiceVO {
  ticketCount?: AnalysisNumberValue
  openTicketCount?: AnalysisNumberValue
  closedCount?: AnalysisNumberValue
  qualityIssueCount?: AnalysisNumberValue
  feedbackCount?: AnalysisNumberValue
  avgSatisfactionScore?: AnalysisNumberValue
  statusDistribution?: CrmAnalysisDistributionVO[]
  ticketTypeDistribution?: CrmAnalysisDistributionVO[]
  problemCategoryDistribution?: CrmAnalysisDistributionVO[]
  satisfactionDistribution?: CrmAnalysisDistributionVO[]
}

/* ==================== 本地字典 fallback ==================== */

export interface AnalysisOption {
  value: string
  label: string
}

/** 客户状态（crm_customer_status 固定枚举） */
export const ANALYSIS_CUSTOMER_STATUS_OPTIONS: AnalysisOption[] = [
  { value: 'ACTIVE', label: '正常' },
  { value: 'INACTIVE', label: '停用' }
]

/** 客户类型（crm_customer_type 固定枚举） */
export const ANALYSIS_CUSTOMER_TYPE_OPTIONS: AnalysisOption[] = [
  { value: 'ENTERPRISE', label: '企业' },
  { value: 'INDIVIDUAL', label: '个人' },
  { value: 'GOVERNMENT', label: '政府/事业单位' },
  { value: 'OTHER', label: '其他' }
]

/** 客户分类（crm_customer_category 初始化基线，可扩展） */
export const ANALYSIS_CUSTOMER_CATEGORY_OPTIONS: AnalysisOption[] = [
  { value: 'MANUFACTURING', label: '制造业' },
  { value: 'TECHNOLOGY', label: '科技业' },
  { value: 'TRADE', label: '贸易业' },
  { value: 'SERVICE', label: '服务业' },
  { value: 'OTHER', label: '其他' }
]

/** 客户等级（crm_customer_level 初始化基线） */
export const ANALYSIS_CUSTOMER_LEVEL_OPTIONS: AnalysisOption[] = [
  { value: 'A', label: 'A级-核心' },
  { value: 'B', label: 'B级-重点' },
  { value: 'C', label: 'C级-普通' },
  { value: 'D', label: 'D级-潜在' }
]

/** 合同状态（crm_contract_status 固定枚举） */
export const ANALYSIS_CONTRACT_STATUS_OPTIONS: AnalysisOption[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING_APPROVAL', label: '待审批' },
  { value: 'APPROVED', label: '已审批' },
  { value: 'PENDING_SIGNATURE', label: '待签署' },
  { value: 'ACTIVE', label: '生效中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'TERMINATED', label: '已终止' },
  { value: 'CANCELLED', label: '已取消' },
  { value: 'EXPIRED', label: '已过期' }
]

/** 开票申请状态（crm_invoice_application_status 固定枚举） */
export const ANALYSIS_INVOICE_APPLICATION_STATUS_OPTIONS: AnalysisOption[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'SUBMITTED', label: '已提交' },
  { value: 'APPROVED', label: '已批准' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CANCELLED', label: '已取消' }
]

/** ERP 实际发票状态（crm_invoice_status 固定枚举） */
export const ANALYSIS_INVOICE_ERP_STATUS_OPTIONS: AnalysisOption[] = [
  { value: 'ISSUED', label: '已开具' },
  { value: 'RED_ISSUED', label: '已红冲' },
  { value: 'VOIDED', label: '已作废' },
  { value: 'CANCELLED', label: '已取消' }
]

/** 服务工单状态 / 类型分布回退选项（与 CrmServiceConstants 一致） */
export const ANALYSIS_SERVICE_STATUS_OPTIONS: AnalysisOption[] = SERVICE_TICKET_STATUS_OPTIONS
export const ANALYSIS_SERVICE_TYPE_OPTIONS: AnalysisOption[] = SERVICE_TICKET_TYPE_OPTIONS

/** 问题分类分布回退选项（后端对空值 COALESCE 为 UNKNOWN） */
export const ANALYSIS_PROBLEM_CATEGORY_OPTIONS: AnalysisOption[] = [
  ...SERVICE_PROBLEM_CATEGORY_OPTIONS,
  { value: 'UNKNOWN', label: '未填写' }
]

/** 满意度分布回退选项（后端对空值 COALESCE 为 UNKNOWN） */
export const ANALYSIS_SATISFACTION_LEVEL_OPTIONS: AnalysisOption[] = [
  ...SERVICE_SATISFACTION_LEVEL_OPTIONS,
  { value: 'UNKNOWN', label: '未评价' }
]

/**
 * 字典优先取文案；字典未命中/未加载时回退本地固定枚举；仍未知则原样显示 code。
 */
export function analysisDictLabel(
  dictItems: Array<{ label?: string; value?: string }> | undefined,
  fallbackOptions: AnalysisOption[],
  value?: string | null
): string {
  if (value === null || value === undefined || value === '') return '—'
  const code = String(value)
  const hit = (dictItems || []).find((item) => item && String(item.value) === code)
  if (hit?.label) return String(hit.label)
  const fallback = fallbackOptions.find((item) => item.value === code)
  return fallback ? fallback.label : code
}

/** 安全转数值：非法或空值按 0 处理（仅用于图表数值坐标，不做金额重算） */
export function analysisToNumber(value: AnalysisNumberValue): number {
  if (value === null || value === undefined || value === '') return 0
  const num = Number(value)
  return Number.isFinite(num) ? num : 0
}
