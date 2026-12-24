import type { PageDomain } from '../../common'

/* ==================== 岗位（hr_position） ==================== */

export interface Position {
  id: string
  companyId?: string
  /** 岗位编码（修改时服务端沿用原值） */
  positionCode: string
  positionName: string
  positionFullName: string | null
  sortOrder: number | null
  jobCategoryId: string | null
  jobId: string | null
  jobLevelId: string | null
  jobGradeId: string | null
  description: string | null
  /** 任职资格文本 */
  qualificationRequired: string | null
  /** ACTIVE/INACTIVE */
  status: string
  remark: string | null
  gmtCreate?: string
  gmtModified?: string
}

/** 岗位分页查询参数 */
export interface PositionQuery extends PageDomain {
  positionCode?: string
  positionName?: string
  jobCategoryId?: string
  jobId?: string
  jobGradeId?: string
  status?: string
}

/** 岗位新增/修改入参 */
export interface PositionSaveDTO {
  id?: string
  positionCode: string
  positionName: string
  positionFullName?: string | null
  sortOrder?: number | null
  jobCategoryId?: string | null
  jobId?: string | null
  jobLevelId?: string | null
  jobGradeId?: string | null
  description?: string | null
  qualificationRequired?: string | null
  status?: string | null
  remark?: string | null
}
