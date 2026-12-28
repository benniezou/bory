import type { AjaxResult } from '@/types'
import request from '@/utils/request'

/** 项目关联/改绑请求（A04：EAM 仅显式关联无继承） */
export interface RepairProjectLinkRequest {
  projectId: string
  changeReason: string
  approvalNo?: string
}

/** 维修工单项目关联/改绑（权限 eam:repair:project:bind / rebind，服务端二次收口） */
export function linkRepairProject(id: string, data: RepairProjectLinkRequest): Promise<AjaxResult<string>> {
  return request({ url: `/eam/repair/${id}/project`, method: 'put', data })
}

/** 维修工单项目解绑（权限 eam:repair:project:unbind，原因必填） */
export function unlinkRepairProject(id: string, reason: string): Promise<AjaxResult> {
  return request({ url: `/eam/repair/${id}/project`, method: 'delete', params: { reason } })
}
