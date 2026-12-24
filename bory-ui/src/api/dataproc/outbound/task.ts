import request from '@/utils/request'
import type { AjaxResult, TableDataInfo } from '@/types'
import type {
  OutboundAttempt,
  OutboundExecuteResult,
  OutboundStats,
  OutboundSubmitForm,
  OutboundTask,
  OutboundTaskQueryParams
} from '@/types/api/dataproc/outbound/task'

// 查询外呼任务列表
export function listTask(query: OutboundTaskQueryParams): Promise<TableDataInfo<OutboundTask>> {
  return request({
    url: '/outbound/task/list',
    method: 'get',
    params: query
  })
}

// 查询外呼任务详情
export function getTask(taskId: number | string): Promise<AjaxResult<OutboundTask>> {
  return request({
    url: '/outbound/task/' + taskId,
    method: 'get'
  })
}

// 查询外呼尝试轨迹
export function listAttempt(taskId: number | string): Promise<AjaxResult<OutboundAttempt[]>> {
  return request({
    url: '/outbound/task/' + taskId + '/attempts',
    method: 'get'
  })
}

// 查询状态分布
export function getStats(tenantId?: string): Promise<AjaxResult<OutboundStats>> {
  return request({
    url: '/outbound/task/stats',
    method: 'get',
    params: { tenantId: tenantId }
  })
}

// 手工投递一条异步外呼（运维补发）
export function submitTask(data: OutboundSubmitForm): Promise<AjaxResult<{ taskId: string, status: string }>> {
  return request({
    url: '/outbound/task/submit',
    method: 'post',
    data: data
  })
}

// 立即执行一次（同步）
export function executeTask(taskId: number | string): Promise<AjaxResult<OutboundExecuteResult>> {
  return request({
    url: '/outbound/task/' + taskId + '/execute',
    method: 'post'
  })
}

// 人工重推（仅终态可重推）
export function replayTask(taskId: number | string): Promise<AjaxResult> {
  return request({
    url: '/outbound/task/' + taskId + '/replay',
    method: 'post'
  })
}

// 取消任务（在途不可取消）
export function cancelTask(taskId: number | string): Promise<AjaxResult> {
  return request({
    url: '/outbound/task/' + taskId + '/cancel',
    method: 'post'
  })
}
