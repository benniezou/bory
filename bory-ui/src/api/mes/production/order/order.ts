import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type {
  MoCompleteForm,
  MoPickForm,
  MoReleaseResult,
  ProductionOrder,
  ProductionOrderMrpTrace,
  ProductionOrderQueryParams,
  ProductionOrderStateLog,
  ProductionWorkReport,
} from '@/types/api/mes/production/order/order'

/** 车间负荷汇总出参（GET /production/order/workshop-load） */
export interface WorkshopLoad {
  workshopSiteId?: string
  workshopSiteCode?: string
  workshopSiteName?: string
  moCount?: number
  openMoCount?: number
  planQty?: number
  completedQty?: number
  scrapQty?: number
  finishRate?: number
}

/** 查询生产工单分页列表 */
export function listMo(query: ProductionOrderQueryParams): Promise<TableDataInfo<ProductionOrder[]>> {
  return request({ url: '/production/order/list', method: 'get', params: query })
}

/** 查询工单详情（主档 + 用料行含未领量 + 报工记录） */
export function getMo(id: string): Promise<AjaxResult<ProductionOrder>> {
  return request({ url: '/production/order/' + id, method: 'get' })
}

/** 新建草稿工单（未传用料行时按默认 BOM 展开，返回新工单ID） */
export function addMo(data: ProductionOrder): Promise<AjaxResult<string>> {
  return request({ url: '/production/order', method: 'post', data })
}

/** 修改草稿工单 */
export function updateMo(data: ProductionOrder): Promise<AjaxResult> {
  return request({ url: '/production/order', method: 'put', data })
}

/** 批量删除草稿工单 */
export function delMo(ids: string | string[]): Promise<AjaxResult> {
  return request({ url: '/production/order/' + ids, method: 'delete' })
}

/** 下达工单并按发料仓库 FIFO 锁料，返回齐套结论与缺口建议；可重复调用补锁 */
export function releaseMo(id: string, warehouseSiteId?: string): Promise<AjaxResult<MoReleaseResult>> {
  return request({
    url: '/production/order/release/' + id,
    method: 'put',
    params: warehouseSiteId ? { warehouseSiteId } : {},
  })
}

/** 生产领料：按发料仓库分组生成出库单并立即过账，返回出库单号列表 */
export function pickMo(data: MoPickForm): Promise<AjaxResult<string[]>> {
  return request({ url: '/production/order/pick', method: 'post', data })
}

/** 工序报工：追加报工记录并推进工单为生产中 */
export function reportMo(data: ProductionWorkReport): Promise<AjaxResult<ProductionWorkReport>> {
  return request({ url: '/production/order/report', method: 'post', data })
}

/** 完工入库：生成入库单并走完提交→审核→过账，返回入库单ID */
export function completeMo(data: MoCompleteForm): Promise<AjaxResult<string>> {
  return request({ url: '/production/order/complete', method: 'post', data })
}

/** 作废工单：释放有效预占并忽略本单 MRP 建议 */
export function cancelMo(id: string): Promise<AjaxResult> {
  return request({ url: '/production/order/cancel/' + id, method: 'put' })
}

/** 车间负荷汇总（按计划日期区间过滤） */
export function getWorkshopLoad(params?: {
  workshopSiteId?: string
  beginDate?: string
  endDate?: string
}): Promise<AjaxResult<WorkshopLoad[]>> {
  return request({ url: '/production/order/workshop-load', method: 'get', params })
}

/** 工单 MRP 溯源：来源建议明细、父工单链与直接子工单 */
export function getMoTrace(id: string): Promise<AjaxResult<ProductionOrderMrpTrace>> {
  return request({ url: `/production/order/${id}/trace`, method: 'get' })
}

/** 工单状态流转日志（倒序，含 MRP 重算触发标记） */
export function getMoStateLogs(id: string): Promise<AjaxResult<ProductionOrderStateLog[]>> {
  return request({ url: `/production/order/${id}/state-logs`, method: 'get' })
}

/** 项目关联/改绑请求（A04：changeReason 必填 ≤500，approvalNo 可选；ON_HOLD 项目改绑须带审批号） */
export interface ProjectLinkChangeRequest {
  projectId: string
  changeReason: string
  approvalNo?: string
}

/** 关联/改绑生产工单到项目（bind/rebind 任一权限；REBIND 级联子工单树） */
export function linkMoProject(id: string, data: ProjectLinkChangeRequest): Promise<AjaxResult<string>> {
  return request({ url: `/production/order/${id}/project`, method: 'put', data })
}

/** 解除生产工单项目关联（reason 必填；子工单不联动） */
export function unlinkMoProject(id: string, reason: string): Promise<AjaxResult> {
  return request({ url: `/production/order/${id}/project`, method: 'delete', params: { reason } })
}
