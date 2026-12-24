import type { PageDomain } from '../../common'

/* ==================== 分类工号序列（hr_employee_no_sequence） ==================== */

/** 工号序列（按序列类型 + 流水期间唯一，currentValue 不开放编辑，只能由取号推进） */
export interface NoSequence {
  id: string
  /** 序列类型（EMPLOYEE/LABOR/CONTRACT/MOM/EMPLOYMENT） */
  numberType: string
  /** 流水期间 yyyyMM（员工类别按月重置；EMPLOYMENT 为空串不分期） */
  numberPeriod: string
  /** 号段前缀（正式工可为空串） */
  numberPrefix: string
  currentValue: number
  numberWidth: number
  /** ACTIVE/INACTIVE */
  status: string
  updateTime: string | null
}

/** 工号序列分页查询参数 */
export interface NoSequenceQuery extends PageDomain {
  numberType?: string
  numberPeriod?: string
  status?: string
}

/** 工号序列修改入参（稀疏补丁：仅改前缀/宽度/状态） */
export interface NoSequenceUpdateDTO {
  id: string
  numberPrefix: string
  numberWidth: number
  status?: string | null
}
