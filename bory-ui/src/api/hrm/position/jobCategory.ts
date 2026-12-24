import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { JobCategory, JobCategoryQuery, JobCategorySaveDTO } from '@/types/api/hrm'

/** 查询职务类别分页列表 */
export function listJobCategory(query: JobCategoryQuery): Promise<TableDataInfo<JobCategory[]>> {
  return request({ url: '/hrm/job-category/list', method: 'get', params: query })
}

/** 查询职务类别详情 */
export function getJobCategory(id: string): Promise<AjaxResult<JobCategory>> {
  return request({ url: '/hrm/job-category/' + id, method: 'get' })
}

/** 新增职务类别 */
export function addJobCategory(data: JobCategorySaveDTO): Promise<AjaxResult<JobCategory>> {
  return request({ url: '/hrm/job-category', method: 'post', data })
}

/** 修改职务类别（categoryCode 服务端沿用原值） */
export function updateJobCategory(data: JobCategorySaveDTO): Promise<AjaxResult<JobCategory>> {
  return request({ url: '/hrm/job-category', method: 'put', data })
}

/** 删除职务类别（逻辑删除） */
export function delJobCategory(id: string): Promise<AjaxResult> {
  return request({ url: '/hrm/job-category/' + id, method: 'delete' })
}
