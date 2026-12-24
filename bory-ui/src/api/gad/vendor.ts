import request from '@/utils/request'

import { createUnavailableSelectorLoader } from '@/api/gad/common/selector'
import type { GadRemoteSelectLoader } from '@/composables/gad/useRemoteSelect'
import {
  normalizeGadPage,
  normalizeGadRows,
  unwrapGadResponse
} from '@/utils/gad/response'
import type {
  GadId,
  VendorCategoryOption,
  VendorContractPage,
  VendorCreateRequest,
  VendorDetail,
  VendorHistoryItem,
  VendorHistoryPage,
  VendorPage,
  VendorQuery,
  VendorStatusHistoryPage,
  VendorUpdateRequest
} from '@/types/gad/vendor'
import {
  isVendorStatusBackendFiltered,
  pickVendorStatusChanges,
  toVendorStatusHistoryItem
} from '@/utils/gad/vendor-history'

/**
 * GAD 行政服务商档案 API（GAD-FE-04.4.7.2）。
 *
 * 路径口径与现有 GAD 模块保持一致：`/gad/base/{资源}`、权限 `gad:base:provider:*`。
 * 规格稿的 `/gad/v1/gad01/vendors` 是建议路径，本期后端还没有对应 Controller，
 * 这里不把建议路径冒充已实现接口：改动只发生在本文件，页面不需要跟着改。
 *
 * 供应商选择接口尚未接入，`gadSupplierSelectorLoader` 显式抛错而不是返回假选项；
 * 组件会把错误显示成「接口未接入」，不会让用户以为搜不到数据。
 */

const BASE_URL = '/gad/base/provider'

export const VENDOR_API_BASE = BASE_URL

function idPath(id: GadId): string {
  return encodeURIComponent(id)
}

export async function listVendors(
  query: VendorQuery
): Promise<VendorPage> {
  const response = await request({
    url: `${BASE_URL}/list`,
    method: 'get',
    params: { ...query}
  })
  return normalizeGadPage(unwrapGadResponse<unknown>(response))
}

export async function getVendor(
  id: GadId
): Promise<VendorDetail> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'get',
    params: {  }
  })
  return unwrapGadResponse<VendorDetail>(response)
}

export async function createVendor(
  data: VendorCreateRequest
): Promise<GadId> {
  const response = await request({
    url: BASE_URL,
    method: 'post',
    data: { ...data}
  })
  return unwrapGadResponse<GadId>(response)
}

export async function updateVendor(
  id: GadId,
  data: VendorUpdateRequest
): Promise<void> {
  await request({
    url: `${BASE_URL}/${idPath(id)}`,
    method: 'put',
    params: {  },
    data
  })
}

/**
 * 状态动作已迁到 `api/gad/vendor-action.ts`
 * （`/actions/check` + `/actions` 统一入口，前端只提交 actionCode + reason + 幂等键）。
 *
 * 旧的 `/actions/activate|suspend|close` 三个分叉路径在此删除：
 * 两套路径并存会让后端实现与权限审计出现两套口径。
 */

export async function listVendorHistory(
  id: GadId,
  params: { pageNum: number; pageSize: number }
): Promise<VendorHistoryPage> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/histories`,
    method: 'get',
    params: { ...params}
  })
  return normalizeGadPage(unwrapGadResponse<unknown>(response))
}

/**
 * 关联合同（只读）。
 *
 * 合同由 GAD 合同模块维护，服务商档案只做聚合查询，不在这里创建或修改合同。
 * 合同模块 Controller 落地后需要确认这里的聚合路径。
 */
export async function listVendorContracts(
  id: GadId,
  params: { pageNum: number; pageSize: number }
): Promise<VendorContractPage> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/contracts`,
    method: 'get',
    params: { ...params}
  })
  return normalizeGadPage(unwrapGadResponse<unknown>(response))
}

/**
 * 状态变更历史。
 *
 * 规格要求 `/status-history` 独立端点，但后端目前只有 `/histories`。
 * 这里不虚构端点：请求 `/histories` 附 `historyType=STATUS` 作为过滤约定，
 * 后端支持即为服务端过滤；未支持时前端兜底过滤，并把 `backendFiltered=false`
 * 交给页面标注「按当前页过滤统计」，避免翻页出现越翻越空。
 */
export async function listVendorStatusHistory(
  id: GadId,
  params: { pageNum: number; pageSize: number }
): Promise<VendorStatusHistoryPage> {
  const response = await request({
    url: `${BASE_URL}/${idPath(id)}/histories`,
    method: 'get',
    params: {
      pageNum: params.pageNum,
      pageSize: params.pageSize,
      historyType: 'STATUS'
    }
  })
  const page = normalizeGadPage<VendorHistoryItem>(unwrapGadResponse<unknown>(response))
  const backendFiltered = isVendorStatusBackendFiltered(page.rows)

  if (backendFiltered) {
    return {
      rows: page.rows.map(toVendorStatusHistoryItem),
      total: page.total,
      backendFiltered
    }
  }

  const rows = pickVendorStatusChanges(page.rows).map(toVendorStatusHistoryItem)
  return {
    rows,
    total: rows.length,
    backendFiltered
  }
}

/**
 * 供应商选择器：数据由供应商模块提供。
 *
 * 当前供应商模块没有公开的选择接口（见 `api/gad/common/selector.ts`），
 * 这里给一个显式失败的 loader，表单侧注入后用户看到的是「接口未接入」，
 * 不会出现「搜了没结果」这种误导。
 *
 * 选择接口落地后把本常量改成 true，并在这里换成真实 loader；
 * 表单会自动从「临时供应商 ID 输入」切回远程选择器，不需要改模板结构。
 */
export const SUPPLIER_SELECTOR_AVAILABLE = false

export const gadSupplierSelectorLoader: GadRemoteSelectLoader =
  createUnavailableSelectorLoader('供应商')

/**
 * 服务商分类选项。
 *
 * `gad_service_provider.service_category` 是必填编码列，分类字典目前没有独立接口，
 * 这里按本模块自己的 Controller 口径预留；返回空数组或报错时，
 * 表单回退到「直接填写分类编码」，不把表单初始化卡死（SP-FORM-05）。
 */
export async function listVendorCategoryOptions(params: {
  
} = {}): Promise<VendorCategoryOption[]> {
  const response = await request({
    url: `${BASE_URL}/category-options`,
    method: 'get',
    params: {  }
  })
  return normalizeGadRows<VendorCategoryOption>(unwrapGadResponse<unknown>(response))
}
