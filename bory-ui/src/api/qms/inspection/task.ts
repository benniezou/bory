import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { InspectionTask, TaskCreateDTO, TaskDetail, TaskQueryParams } from '@/types/api/qms'

/** 查询检验任务分页列表 */
export function listTask(query: TaskQueryParams): Promise<TableDataInfo<InspectionTask[]>> {
  return request({ url: '/qms/task/list', method: 'get', params: query })
}

/** 查询检验任务详情（含明细项与执行单） */
export function getTask(id: string): Promise<AjaxResult<TaskDetail>> {
  return request({ url: '/qms/task/' + id, method: 'get' })
}

/** 创建检验任务 */
export function addTask(data: TaskCreateDTO): Promise<AjaxResult> {
  return request({ url: '/qms/task', method: 'post', data })
}

/** 指派检验员 */
export function assignTask(id: string, assigneeId: string): Promise<AjaxResult> {
  return request({ url: '/qms/task/' + id + '/assign', method: 'post', params: { assigneeId } })
}

/** 取消检验任务 */
export function cancelTask(id: string, reason?: string): Promise<AjaxResult> {
  return request({ url: '/qms/task/' + id + '/cancel', method: 'post', params: { reason } })
}

/** 项目关联/改绑请求（A04：changeReason 必填 ≤500，approvalNo 可选） */
export interface TaskProjectLinkRequest {
  projectId: string
  changeReason: string
  approvalNo?: string
}

/** 关联/改绑检验任务到项目（bind/rebind 任一权限） */
export function linkTaskProject(id: string, data: TaskProjectLinkRequest): Promise<AjaxResult<string>> {
  return request({ url: `/qms/task/${id}/project`, method: 'put', data })
}

/** 解除检验任务项目关联（reason 必填） */
export function unlinkTaskProject(id: string, reason: string): Promise<AjaxResult> {
  return request({ url: `/qms/task/${id}/project`, method: 'delete', params: { reason } })
}

/** 从上游生产工单继承项目（仅 productionOrderId 上游，不接受项目ID；changeReason 必填） */
export function inheritTaskProject(id: string, changeReason: string): Promise<AjaxResult<string>> {
  return request({ url: `/qms/task/${id}/project/inherit`, method: 'post', data: { changeReason } })
}
