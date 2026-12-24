import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type {
  MpsCalcResult,
  MpsLine,
  MpsLineSave,
  MpsMergeRequest,
  MpsPlan,
  MpsPlanQueryParams,
  MpsSplitRequest,
} from '@/types/api/pmc/plan/mps'

/** 计划分页列表（计划号/名称模糊，状态精确），带行数与净需求合计 */
export function listMpsPlan(query: MpsPlanQueryParams): Promise<TableDataInfo<MpsPlan[]>> {
  return request({ url: '/pmc/mps/list', method: 'get', params: query })
}

/** 计划详情（含行汇总） */
export function getMpsPlan(id: string): Promise<AjaxResult<MpsPlan>> {
  return request({ url: '/pmc/mps/' + id, method: 'get' })
}

/** 新建计划：计划号由编码中心发号，状态恒为 DRAFT */
export function addMpsPlan(data: MpsPlan): Promise<AjaxResult<MpsPlan>> {
  return request({ url: '/pmc/mps', method: 'post', data })
}

/** 修改计划：仅 DRAFT，改名称/期间类型/展望期/备注；改期间口径后须重算 */
export function updateMpsPlan(data: MpsPlan): Promise<AjaxResult> {
  return request({ url: '/pmc/mps', method: 'put', data })
}

/** 删除计划：仅 DRAFT 且无已排程/已建单行，连带清理明细行与 pegging 关系 */
export function delMpsPlan(ids: string | string[]): Promise<AjaxResult> {
  return request({ url: '/pmc/mps/' + ids, method: 'delete' })
}

/** 净需求运算：按期间切桶、扣共享供应池、写 pegging 关系（重算幂等） */
export function calcMpsPlan(id: string): Promise<AjaxResult<MpsCalcResult>> {
  return request({ url: '/pmc/mps/' + id + '/calc', method: 'post' })
}

/** 计划明细行（含每行 pegging 的需求单号） */
export function listMpsLines(id: string): Promise<AjaxResult<MpsLine[]>> {
  return request({ url: '/pmc/mps/' + id + '/lines', method: 'get' })
}

/** 改行：仅 DRAFT 行，允许改计划生产数量（≥ 0）与备注 */
export function updateMpsLine(data: MpsLineSave): Promise<AjaxResult> {
  return request({ url: '/pmc/mps/line', method: 'put', data })
}

/** 审核：计划与行 DRAFT → APPROVED，要求至少一行计划数量 > 0 */
export function approveMpsPlan(id: string): Promise<AjaxResult> {
  return request({ url: '/pmc/mps/' + id + '/approve', method: 'put' })
}

/** 下达：计划 APPROVED → RELEASED，明细行状态不动，排程仍按行 APPROVED 取数 */
export function releaseMpsPlan(id: string): Promise<AjaxResult> {
  return request({ url: '/pmc/mps/' + id + '/release', method: 'put' })
}

/** 关闭：计划 RELEASED → CLOSED，要求无未建单行、无未建单排程任务 */
export function closeMpsPlan(id: string): Promise<AjaxResult> {
  return request({ url: '/pmc/mps/' + id + '/close', method: 'put' })
}

/** 取消：DRAFT/APPROVED/RELEASED → CANCELLED，释放 pegging 并回落需求行状态；原因选填 */
export function cancelMpsPlan(id: string, reason?: string): Promise<AjaxResult> {
  return request({ url: '/pmc/mps/' + id + '/cancel', method: 'put', params: { reason } })
}

/** 拆分：仅 DRAFT 计划，把所选草稿行迁入新发号的 DRAFT 计划，返回新建计划 */
export function splitMpsPlan(id: string, data: MpsSplitRequest): Promise<AjaxResult<MpsPlan>> {
  return request({ url: '/pmc/mps/' + id + '/split', method: 'post', data })
}

/** 合并：仅 DRAFT 计划之间，把来源计划的草稿行并入目标计划（来源迁空后删除） */
export function mergeMpsPlan(id: string, data: MpsMergeRequest): Promise<AjaxResult> {
  return request({ url: '/pmc/mps/' + id + '/merge', method: 'put', data })
}
