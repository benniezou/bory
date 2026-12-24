import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { JobGrade, JobGradeQuery, JobGradeSaveDTO } from '@/types/api/hrm'

/** 查询职等分页列表 */
export function listJobGrade(query: JobGradeQuery): Promise<TableDataInfo<JobGrade[]>> {
  return request({ url: '/hrm/job-grade/list', method: 'get', params: query })
}

/** 查询职等详情 */
export function getJobGrade(id: string): Promise<AjaxResult<JobGrade>> {
  return request({ url: '/hrm/job-grade/' + id, method: 'get' })
}

/** 新增职等 */
export function addJobGrade(data: JobGradeSaveDTO): Promise<AjaxResult<JobGrade>> {
  return request({ url: '/hrm/job-grade', method: 'post', data })
}

/** 修改职等（gradeCode 服务端沿用原值） */
export function updateJobGrade(data: JobGradeSaveDTO): Promise<AjaxResult<JobGrade>> {
  return request({ url: '/hrm/job-grade', method: 'put', data })
}

/** 删除职等（逻辑删除） */
export function delJobGrade(id: string): Promise<AjaxResult> {
  return request({ url: '/hrm/job-grade/' + id, method: 'delete' })
}
