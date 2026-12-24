import type { PageDomain } from '../../common'

/* ==================== 职等（hr_job_grade） ==================== */

export interface JobGrade {
  id: string
  companyId?: string
  /** 职等编码（修改时服务端沿用原值） */
  gradeCode: string
  gradeName: string
  gradeRank: number | null
  /** ACTIVE/INACTIVE */
  status: string
  remark: string | null
  gmtCreate?: string
  gmtModified?: string
}

/** 职等分页查询参数 */
export interface JobGradeQuery extends PageDomain {
  gradeCode?: string
  gradeName?: string
  status?: string
}

/** 职等新增/修改入参 */
export interface JobGradeSaveDTO {
  id?: string
  gradeCode: string
  gradeName: string
  gradeRank?: number | null
  status?: string | null
  remark?: string | null
}
