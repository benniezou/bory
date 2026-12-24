import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { Job, JobQuery, JobSaveDTO } from '@/types/api/hrm'

/** 查询职务分页列表 */
export function listJob(query: JobQuery): Promise<TableDataInfo<Job[]>> {
  return request({ url: '/hrm/job/list', method: 'get', params: query })
}

/** 查询职务详情 */
export function getJob(id: string): Promise<AjaxResult<Job>> {
  return request({ url: '/hrm/job/' + id, method: 'get' })
}

/** 新增职务 */
export function addJob(data: JobSaveDTO): Promise<AjaxResult<Job>> {
  return request({ url: '/hrm/job', method: 'post', data })
}

/** 修改职务（jobCode 服务端沿用原值） */
export function updateJob(data: JobSaveDTO): Promise<AjaxResult<Job>> {
  return request({ url: '/hrm/job', method: 'put', data })
}

/** 删除职务（逻辑删除） */
export function delJob(id: string): Promise<AjaxResult> {
  return request({ url: '/hrm/job/' + id, method: 'delete' })
}
