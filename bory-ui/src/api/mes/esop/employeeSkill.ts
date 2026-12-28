/**
 * 生产人员/员工资格只读接口（FE-04 现场工作台身份矩阵与资格回显）
 *
 * - GET /production/employee/list：作业员工下拉（仅启用档案；权限 production:employee:list 或
 *   FE-04 页面权限别名 mes:esop:execution:list）
 * - GET /production/employee/skill/list：按人员档案 ID（prod_employee.id）平铺查询技能/资质行
 *   （权限 production:employee:query 或 mes:esop:execution:list）
 *
 * 后端载体：bory-admin ProdEmployeeController（/production/employee 组下）。技能明细的 employee_id
 * 是 prod_employee.id，不是 sys_user.user_id；页面下拉值必须使用人员档案 ID，避免资格回显查空。
 * FE-04 四表分离：查看≠签收≠培训≠资格，本接口仅只读展示资格行。
 *
 * 说明：api/production/* 不在本次允许改动范围内，按任务边界收敛到本文件封装。
 */
import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'

/** 生产人员档案选项（prod_employee；雪花 ID 字符串化） */
export interface ProdEmployeeOption {
  id?: string
  /** 人员档案编码 PE-YYYYMM-XXXXX（页面「工号」展示） */
  empCode?: string
  /** 姓名快照（建档时取 sys_user 中文名称） */
  empName?: string
  /** 关联系统用户ID（sys_user.user_id；仅用于匹配当前登录人默认档案） */
  userId?: string
  jobType?: string
  /** 状态：ENABLED 启用 / DISABLED 停用 */
  status?: string
}

/** 技能/资质行（ProdEmployeeSkill；雪花 ID 字符串化，valid_until 空=长期有效） */
export interface ProdEmployeeSkill {
  id?: string
  employeeId?: string
  /** 明细类型：SKILL 技能 / QUALIFICATION 资质 */
  skillType?: string
  skillName?: string
  certNo?: string
  /** 生效起（yyyy-MM-dd，可空） */
  validFrom?: string
  /** 有效期至（yyyy-MM-dd，空=长期有效） */
  validUntil?: string
  /** 状态：ENABLED 有效 / DISABLED 停用 */
  status?: string
  createTime?: string
  updateTime?: string
}

/** 启用中的生产人员档案下拉（作业员工选择；返回 prod_employee.id 作为后续资格查询与执行归属） */
export function listProdEmployeeOptions(query?: { pageNum?: number; pageSize?: number; status?: string }): Promise<TableDataInfo<ProdEmployeeOption[]>> {
  return request({ url: '/production/employee/list', method: 'get', params: query })
}

/** 员工资格只读列表（employeeId 为 prod_employee.id；activeOnly=true 仅启用行；缺省含停用行以留痕） */
export function listEmployeeSkills(employeeId: string, activeOnly = false): Promise<AjaxResult<ProdEmployeeSkill[]>> {
  return request({ url: '/production/employee/skill/list', method: 'get', params: { employeeId, activeOnly } })
}
