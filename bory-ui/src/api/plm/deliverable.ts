import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type {
  DeliverableHandoverForm,
  DeliverableVersion,
  DeliverableVersionReviewForm,
  DeliverableVersionSaveForm,
  DeliverableWaiveForm,
  ProjectDeliverable,
  ProjectDeliverableDeliverForm,
  ProjectDeliverableForm,
  ProjectDeliverableQuery,
  ProjectDeliverableReviewForm,
  ProjectLinkChange,
  ProjectPhaseOption,
  TaskDeliverableLink,
  TaskDeliverableLinkForm,
} from '@/types/api/plm/deliverable'

/** 交付物分页列表（按交付物编号升序） */
export function listDeliverable(query: ProjectDeliverableQuery): Promise<TableDataInfo<ProjectDeliverable>> {
  return request({ url: '/pm/deliverable/list', method: 'get', params: query })
}

/** 交付物详情 */
export function getDeliverable(id: string): Promise<AjaxResult<ProjectDeliverable>> {
  return request({ url: '/pm/deliverable/' + id, method: 'get' })
}

/** 新增交付物（编号服务端发号，交付状态固定 PLANNED；返回交付物ID） */
export function addDeliverable(data: ProjectDeliverableForm): Promise<AjaxResult<string>> {
  return request({ url: '/pm/deliverable', method: 'post', data })
}

/** 修改交付物（需回传 version；交付状态不可在此修改） */
export function updateDeliverable(data: ProjectDeliverableForm): Promise<AjaxResult> {
  return request({ url: '/pm/deliverable', method: 'put', data })
}

/** 删除交付物（已交付/已验收服务端拒绝） */
export function delDeliverable(ids: string | string[]): Promise<AjaxResult> {
  return request({ url: '/pm/deliverable/' + ids, method: 'delete' })
}

/** 审核交付物（APPROVED/REJECTED，驳回原因前端必填；需回传 version） */
export function reviewDeliverable(id: string, data: ProjectDeliverableReviewForm): Promise<AjaxResult> {
  return request({ url: '/pm/deliverable/' + id + '/review', method: 'post', data })
}

/** 交付确认（仅审核状态 APPROVED 可交付；服务端写 DELIVERED 与实际交付时间） */
export function deliverDeliverable(id: string, data: ProjectDeliverableDeliverForm): Promise<AjaxResult> {
  return request({ url: '/pm/deliverable/' + id + '/deliver', method: 'post', data })
}

/** 交付物版本链（倒序） */
export function listDeliverableVersions(id: string): Promise<AjaxResult<DeliverableVersion[]>> {
  return request({ url: `/pm/deliverable/${id}/versions`, method: 'get' })
}

/** 创建交付物版本（不可覆盖；返回版本ID） */
export function createDeliverableVersion(id: string, data: DeliverableVersionSaveForm): Promise<AjaxResult<string>> {
  return request({ url: `/pm/deliverable/${id}/version`, method: 'post', data })
}

/** 提交版本审核（DRAFT→SUBMITTED） */
export function submitDeliverableVersion(versionId: string): Promise<AjaxResult> {
  return request({ url: `/pm/deliverable/version/${versionId}/submit`, method: 'post' })
}

/** 版本评审（ACCEPT / REJECT，意见必填） */
export function reviewDeliverableVersion(versionId: string, data: DeliverableVersionReviewForm): Promise<AjaxResult> {
  return request({ url: `/pm/deliverable/version/${versionId}/review`, method: 'post', data })
}

/** 撤回版本（SUBMITTED/UNDER_REVIEW/REJECTED→WITHDRAWN） */
export function withdrawDeliverableVersion(versionId: string): Promise<AjaxResult> {
  return request({ url: `/pm/deliverable/version/${versionId}/withdraw`, method: 'post' })
}

/** 交付物豁免（reason 必填，需回传 version；已移交不可豁免） */
export function waiveDeliverable(id: string, data: DeliverableWaiveForm): Promise<AjaxResult> {
  return request({ url: `/pm/deliverable/${id}/waive`, method: 'post', data })
}

/** 交付物移交确认（冻结 ACCEPTED 版本并置交付状态 HANDOVER） */
export function handoverDeliverable(id: string, data?: DeliverableHandoverForm): Promise<AjaxResult> {
  return request({ url: `/pm/deliverable/${id}/handover`, method: 'post', data })
}

/** 任务关联的交付物关系列表 */
export function listTaskDeliverableLinks(taskId: string): Promise<AjaxResult<TaskDeliverableLink[]>> {
  return request({ url: `/pm/task/${taskId}/deliverables`, method: 'get' })
}

/** 建立任务-交付物关系（返回关系ID） */
export function addTaskDeliverableLink(taskId: string, data: TaskDeliverableLinkForm): Promise<AjaxResult<string>> {
  return request({ url: `/pm/task/${taskId}/deliverables`, method: 'post', data })
}

/** 解除任务-交付物关系 */
export function delTaskDeliverableLink(taskId: string, linkId: string): Promise<AjaxResult> {
  return request({ url: `/pm/task/${taskId}/deliverables/${linkId}`, method: 'delete' })
}

/** 交付物关联的任务关系列表（六页签「任务关系」） */
export function listDeliverableTaskLinks(deliverableId: string): Promise<AjaxResult<TaskDeliverableLink[]>> {
  return request({ url: `/pm/deliverable/${deliverableId}/task-links`, method: 'get' })
}

/** 项目关联变更留痕（A04：MES/QMS/EAM 主单关联项目历史，只读） */
export function listProjectLinkChanges(projectId: string): Promise<AjaxResult<ProjectLinkChange[]>> {
  return request({ url: `/pm/project/${projectId}/link-changes`, method: 'get' })
}

/**
 * 项目阶段下拉（复用阶段台账 GET /pm/phase/project/{projectId}，权限 pm:project:query）
 * 仅用于交付物「所属阶段」选择与列表阶段名映射。
 */
export function listProjectPhase(projectId: string): Promise<AjaxResult<ProjectPhaseOption[]>> {
  return request({ url: '/pm/phase/project/' + projectId, method: 'get' })
}
