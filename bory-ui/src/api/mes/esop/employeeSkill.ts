/**
 * 员工资格只读接口（GET /production/employee/skill/list，权限 production:employee:query）
 *
 * 后端载体：bory-admin ProdEmployeeController#skillList（/production/resource 组下），
 * 与 /production/employee/{id}/skills 同服务同权限，供无档案上下文的页面按 employeeId 直查
 * （FE-04 四表分离中"资格"回显载体：查看≠签收≠培训≠资格，本接口仅只读展示资格行）。
 *
 * 说明：api/production/* 不在本次允许改动范围内，按任务边界收敛到本文件封装。
 */
import type { AjaxResult } from '@/types'
import request from '@/utils/request'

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

/** 员工资格只读列表（activeOnly=true 仅启用行；缺省含停用行以留痕） */
export function listEmployeeSkills(employeeId: string, activeOnly = false): Promise<AjaxResult<ProdEmployeeSkill[]>> {
  return request({ url: '/production/employee/skill/list', method: 'get', params: { employeeId, activeOnly } })
}
