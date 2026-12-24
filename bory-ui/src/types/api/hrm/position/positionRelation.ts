import type { PageDomain } from '../../common'

/* ==================== 岗位上下级关系（hr_position_relation） ==================== */

export interface PositionRelation {
  id: string
  companyId?: string
  parentPositionId: string
  childPositionId: string
  /** 默认 REPORT_TO */
  relationType: string
  effectiveStartDate: string
  effectiveEndDate: string | null
  /** ACTIVE/INACTIVE */
  status: string
  remark: string | null
  gmtCreate?: string
  gmtModified?: string
}

/** 岗位上下级关系分页查询参数 */
export interface PositionRelationQuery extends PageDomain {
  parentPositionId?: string
  childPositionId?: string
  relationType?: string
  status?: string
}

/** 岗位上下级关系新增/修改入参（修改时上下级/类型/生效开始日由服务端冻结） */
export interface PositionRelationSaveDTO {
  id?: string
  parentPositionId: string
  childPositionId: string
  relationType?: string
  effectiveStartDate: string
  effectiveEndDate?: string | null
  status?: string | null
  remark?: string | null
}
