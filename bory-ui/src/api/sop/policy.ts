import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { SopPolicyForm, SopReviewPolicy, SopReviewPolicyStage } from './types'

/**
 * 审核策略配置（对齐 SopPolicyController，/sop/policy）
 * 三层解析：分类+风险精确 → 分类通配 → DEFAULT 默认策略（必须存在）。
 * DEFAULT 由种子预置且保留编码不可新建；策略变更只影响后续提交（在审轮次消费冻结快照）。
 * 权限归口 sop:standard 系列（后端自裁决策）。
 */

/** 策略分页列表 */
export function listPolicy(query?: { pageNum?: number; pageSize?: number }): Promise<TableDataInfo<SopReviewPolicy>> {
  return request({ url: '/sop/policy/list', method: 'get', params: query })
}

/** 策略阶段列表（GET /sop/policy/{id} → data 为阶段数组） */
export function listPolicyStages(policyId: string): Promise<AjaxResult<SopReviewPolicyStage[]>> {
  return request({ url: '/sop/policy/' + policyId, method: 'get' })
}

/** 新增策略（复合表单 {policy, stages}） */
export function addPolicy(data: SopPolicyForm): Promise<AjaxResult<string>> {
  return request({ url: '/sop/policy', method: 'post', data })
}

/** 修改策略（复合表单） */
export function updatePolicy(data: SopPolicyForm): Promise<AjaxResult> {
  return request({ url: '/sop/policy', method: 'put', data })
}
