import type { PageDomain } from '../../common'

/* ==================== 职务类别（hr_job_category） ==================== */

export interface JobCategory {
  id: string
  companyId?: string
  /** 职务类别编码（修改时服务端沿用原值） */
  categoryCode: string
  categoryName: string
  sortOrder: number | null
  /** ACTIVE/INACTIVE */
  status: string
  remark: string | null
  gmtCreate?: string
  gmtModified?: string
}

/** 职务类别分页查询参数 */
export interface JobCategoryQuery extends PageDomain {
  categoryCode?: string
  categoryName?: string
  status?: string
}

/** 职务类别新增/修改入参 */
export interface JobCategorySaveDTO {
  id?: string
  categoryCode: string
  categoryName: string
  sortOrder?: number | null
  status?: string | null
  remark?: string | null
}
