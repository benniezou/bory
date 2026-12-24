import type { PageDomain } from '../../common'

/* ==================== 职务（hr_job） ==================== */

export interface Job {
  id: string
  companyId?: string
  /** 职务编码（修改时服务端沿用原值） */
  jobCode: string
  jobName: string
  jobCategoryId: string
  sortOrder: number | null
  /** ACTIVE/INACTIVE */
  status: string
  remark: string | null
  gmtCreate?: string
  gmtModified?: string
}

/** 职务分页查询参数 */
export interface JobQuery extends PageDomain {
  jobCode?: string
  jobName?: string
  jobCategoryId?: string
  status?: string
}

/** 职务新增/修改入参 */
export interface JobSaveDTO {
  id?: string
  jobCode: string
  jobName: string
  jobCategoryId: string
  sortOrder?: number | null
  status?: string | null
  remark?: string | null
}
