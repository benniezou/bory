import request from '@/utils/request'
import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  CrmAnalysisContractQuery,
  CrmAnalysisContractVO,
  CrmAnalysisCustomerQuery,
  CrmAnalysisCustomerVO,
  CrmAnalysisInvoiceQuery,
  CrmAnalysisInvoiceVO,
  CrmAnalysisOverviewVO,
  CrmAnalysisQuery,
  CrmAnalysisReceivableQuery,
  CrmAnalysisReceivableVO,
  CrmAnalysisSalesVO,
  CrmAnalysisServiceQuery,
  CrmAnalysisServiceVO
} from '@/types/crm/analysis'

/**
 * CRM-09 经营分析 API（只读统计查询，基路径 `/crm/analysis`，对应 CrmAnalysisController）。
 *
 * - GET /crm/analysis/overview  经营驾驶舱概览（AjaxResult）
 * - GET /crm/analysis/customer  客户分析（TableDataInfo 分页）
 * - GET /crm/analysis/sales     销售分析（AjaxResult：月度/负责人/客户分组）
 * - GET /crm/analysis/contract  合同分析（AjaxResult：状态分布 + 客户排行）
 * - GET /crm/analysis/receivable 应收分析（AjaxResult：按客户/按月份）
 * - GET /crm/analysis/invoice   发票分析（AjaxResult：申请/ERP 状态分布）
 * - GET /crm/analysis/service   服务分析（AjaxResult：状态/类型/问题分类/满意度分布）
 *
 * 全部为只读 GET，不触发写请求；查询参数 beginDate/endDate 为 yyyy-MM-dd，
 * customerId/ownerEmployeeId/deptId 等 ID 保持字符串透传（Long 由后端反序列化）。
 */

const BASE_URL = '/crm/analysis'

type IdValue = string | number

function cleanText(value?: string | null): string | undefined {
  if (value === null || value === undefined) return undefined
  const trimmed = String(value).trim()
  return trimmed === '' ? undefined : trimmed
}

function cleanId(value?: IdValue | null): string | undefined {
  if (value === null || value === undefined) return undefined
  const text = String(value).trim()
  return text === '' ? undefined : text
}

function cleanPositiveInt(value: number | undefined, fallback: number): number {
  if (value === undefined || value === null) return fallback
  const num = Number(value)
  if (!Number.isFinite(num) || num < 1) return fallback
  return Math.floor(num)
}

function buildCommonParams(query: CrmAnalysisQuery): Record<string, unknown> {
  return {
    beginDate: cleanText(query.beginDate),
    endDate: cleanText(query.endDate),
    customerId: cleanId(query.customerId),
    ownerEmployeeId: cleanId(query.ownerEmployeeId),
    deptId: cleanId(query.deptId)
  }
}

function asRecord<T extends object>(value: unknown): T {
  if (value && typeof value === 'object' && !Array.isArray(value)) {
    return value as T
  }
  return {} as T
}

/** 经营概览（GET /crm/analysis/overview） */
export async function getAnalysisOverview(query: CrmAnalysisQuery): Promise<CrmAnalysisOverviewVO> {
  const response = await request({
    url: `${BASE_URL}/overview`,
    method: 'get',
    params: buildCommonParams(query)
  })
  return asRecord<CrmAnalysisOverviewVO>(unwrapResponse<unknown>(response))
}

/** 客户分析分页（GET /crm/analysis/customer） */
export async function listAnalysisCustomers(
  query: CrmAnalysisCustomerQuery
): Promise<PageResult<CrmAnalysisCustomerVO>> {
  const response = await request({
    url: `${BASE_URL}/customer`,
    method: 'get',
    params: {
      ...buildCommonParams(query),
      customerStatus: cleanText(query.customerStatus),
      pageNum: cleanPositiveInt(query.pageNum, 1),
      pageSize: cleanPositiveInt(query.pageSize, 10)
    }
  })
  return normalizePage<CrmAnalysisCustomerVO>(unwrapResponse<unknown>(response))
}

/** 销售分析（GET /crm/analysis/sales） */
export async function getAnalysisSales(query: CrmAnalysisQuery): Promise<CrmAnalysisSalesVO> {
  const response = await request({
    url: `${BASE_URL}/sales`,
    method: 'get',
    params: buildCommonParams(query)
  })
  return asRecord<CrmAnalysisSalesVO>(unwrapResponse<unknown>(response))
}

/** 合同分析（GET /crm/analysis/contract） */
export async function getAnalysisContract(
  query: CrmAnalysisContractQuery
): Promise<CrmAnalysisContractVO> {
  const response = await request({
    url: `${BASE_URL}/contract`,
    method: 'get',
    params: {
      ...buildCommonParams(query),
      contractStatus: cleanText(query.contractStatus)
    }
  })
  return asRecord<CrmAnalysisContractVO>(unwrapResponse<unknown>(response))
}

/** 应收分析（GET /crm/analysis/receivable） */
export async function getAnalysisReceivable(
  query: CrmAnalysisReceivableQuery
): Promise<CrmAnalysisReceivableVO> {
  const response = await request({
    url: `${BASE_URL}/receivable`,
    method: 'get',
    params: {
      ...buildCommonParams(query),
      contractId: cleanId(query.contractId),
      planStatus: cleanText(query.planStatus),
      paymentStatus: cleanText(query.paymentStatus)
    }
  })
  return asRecord<CrmAnalysisReceivableVO>(unwrapResponse<unknown>(response))
}

/** 发票分析（GET /crm/analysis/invoice） */
export async function getAnalysisInvoice(
  query: CrmAnalysisInvoiceQuery
): Promise<CrmAnalysisInvoiceVO> {
  const response = await request({
    url: `${BASE_URL}/invoice`,
    method: 'get',
    params: {
      ...buildCommonParams(query),
      applicationStatus: cleanText(query.applicationStatus)
    }
  })
  return asRecord<CrmAnalysisInvoiceVO>(unwrapResponse<unknown>(response))
}

/** 服务分析（GET /crm/analysis/service） */
export async function getAnalysisService(
  query: CrmAnalysisServiceQuery
): Promise<CrmAnalysisServiceVO> {
  const response = await request({
    url: `${BASE_URL}/service`,
    method: 'get',
    params: {
      ...buildCommonParams(query),
      ticketStatus: cleanText(query.ticketStatus),
      ticketType: cleanText(query.ticketType),
      problemCategory: cleanText(query.problemCategory)
    }
  })
  return asRecord<CrmAnalysisServiceVO>(unwrapResponse<unknown>(response))
}
