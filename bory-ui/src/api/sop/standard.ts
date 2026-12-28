import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type {
  SopContentSnapshot,
  SopMaster,
  SopMedia,
  SopNewVersionRequest,
  SopPublishRequest,
  SopPublishResultVO,
  SopReview,
  SopReviewDecision,
  SopResumeRequest,
  SopRetireRequest,
  SopStandardQuery,
  SopStandardRow,
  SopStep,
  SopSuspendRequest,
  SopVersion,
  SopVersionDetailVO,
  SopVersionMetaRequest,
} from './types'

/**
 * SOP 标准中心主接口（对齐 SopStandardController，/sop/standard）
 *
 * I3 口径：不存在通用状态更新入口。状态迁移只走 submit/review/publish/suspend/resume/retire
 * 命令端点（后端二次校验），PUT 仅承接 DRAFT 内容编辑。前端按钮显隐只是体验，不构成安全控制。
 */

/** 某 SOP 的适用关系只读视图（跨域只读 mes_esop_applicability，X04；写路径在 ESOP 规则管理） */
export interface SopApplicabilityRow {
  id?: string
  applicabilityCode?: string
  versionSeq?: number
  ruleStatus?: string
  ruleName?: string
  sopVersionId?: string
  productId?: string
  productMatchMode?: string
  operationSeq?: number
  operationName?: string
  operationMatchMode?: string
  bomVersion?: string
  bomMatchMode?: string
  equipmentTypeCode?: string
  equipmentTypeMatchMode?: string
  equipmentCode?: string
  equipmentMatchMode?: string
  moldTypeCode?: string
  moldTypeMatchMode?: string
  workstationSiteId?: string
  workstationMatchMode?: string
  effectiveTime?: string
  expireTime?: string
  priority?: number
}

/** 某 SOP 的适用关系只读列表（GET /mes/esop/applicability?sopId=；sop:standard:query or mes:esop:rule:list） */
export function listApplicabilityBySop(sopId: string): Promise<AjaxResult<SopApplicabilityRow[]>> {
  return request({ url: '/mes/esop/applicability', method: 'get', params: { sopId } })
}

/** 分页列表（TableDataInfo<SopStandardVO>：主档状态与当前有效版本状态分列，X09） */
export function listStandard(query: SopStandardQuery): Promise<TableDataInfo<SopStandardRow>> {
  return request({ url: '/sop/standard/list', method: 'get', params: query })
}

/** 主档详情（sop:standard:query） */
export function getStandard(id: string): Promise<AjaxResult<SopMaster>> {
  return request({ url: '/sop/standard/' + id, method: 'get' })
}

/** 新建主档（编号 code_rule 后端生成、前端不传；同时创建 V1.0 草稿版本；返回主档ID） */
export function addStandard(data: SopMaster): Promise<AjaxResult<string>> {
  return request({ url: '/sop/standard', method: 'post', data })
}

/** 修改主档（需回传 version 乐观锁；sopCode/status 服务端拒绝修改） */
export function updateStandard(data: SopMaster): Promise<AjaxResult> {
  return request({ url: '/sop/standard', method: 'put', data })
}

/** 主档启停/归档（ACTIVE/DISABLED/ARCHIVED，与版本状态互不表达） */
export function changeStandardStatus(id: string, status: string): Promise<AjaxResult> {
  return request({ url: '/sop/standard/' + id + '/status', method: 'put', params: { status } })
}

// ---------------- 版本 ----------------

/** 版本时间线（按 versionSeq 倒序） */
export function listVersions(sopId: string): Promise<AjaxResult<SopVersion[]>> {
  return request({ url: '/sop/standard/' + sopId + '/versions', method: 'get' })
}

/** 基于历史/当前版本创建新草稿（copyContent=true 复制步骤与资料；返回新版本ID） */
export function createVersion(sopId: string, data: SopNewVersionRequest): Promise<AjaxResult<string>> {
  return request({ url: '/sop/standard/' + sopId + '/version', method: 'post', data })
}

/** 版本详情（含步骤/资料/审核记录/当前阶段/轮次/策略快照） */
export function getVersionDetail(versionId: string): Promise<AjaxResult<SopVersionDetailVO>> {
  return request({ url: '/sop/standard/version/' + versionId, method: 'get' })
}

/** 草稿步骤全量保存（仅 DRAFT，服务端守卫；全量替换语义） */
export function saveSteps(versionId: string, steps: SopStep[]): Promise<AjaxResult> {
  return request({ url: '/sop/standard/version/' + versionId + '/steps', method: 'put', data: steps })
}

/** 草稿资料全量保存（仅 DRAFT；每条必须携带 DMS fileId，媒体只存引用 X06） */
export function saveMedias(versionId: string, medias: SopMedia[]): Promise<AjaxResult> {
  return request({ url: '/sop/standard/version/' + versionId + '/medias', method: 'put', data: medias })
}

/**
 * 草稿版本属性写入口（PUT /sop/standard/version/{versionId}，body：effectiveTime/expireTime/changeReason）。
 * 仅 DRAFT 可改（服务端守卫）；送审必填 effective_time 的唯一写入口（sop:standard:edit）。
 */
export function updateVersionMeta(versionId: string, data: SopVersionMetaRequest): Promise<AjaxResult> {
  return request({ url: '/sop/standard/version/' + versionId, method: 'put', data })
}

// ---------------- 状态机命令（I3：无通用状态 UPDATE） ----------------

/** 提交审核 DRAFT→REVIEWING（服务端固化策略快照+内容快照；审核人≠提交人） */
export function submitVersion(versionId: string): Promise<AjaxResult> {
  return request({ url: '/sop/standard/' + versionId + '/submit', method: 'post' })
}

/** 审核决策（APPROVED/REJECTED/RETURNED；驳回/退回版本回 DRAFT，是结论不是状态 X01） */
export function reviewVersion(versionId: string, data: SopReviewDecision): Promise<AjaxResult> {
  return request({ url: '/sop/standard/' + versionId + '/review', method: 'post', data })
}

/** 发布（全部阶段通过后；后端行锁主档 + I1/I2 校验；返回 EFFECTIVE 或 SCHEDULED） */
export function publishVersion(versionId: string, data?: SopPublishRequest): Promise<AjaxResult<SopPublishResultVO>> {
  return request({ url: '/sop/standard/' + versionId + '/publish', method: 'post', data })
}

/** 紧急暂停（任意活跃态→SUSPENDED；原因必填；G07 双情形判定输入） */
export function suspendVersion(versionId: string, data: SopSuspendRequest): Promise<AjaxResult> {
  return request({ url: '/sop/standard/' + versionId + '/suspend', method: 'post', data })
}

/** 恢复（SUSENDED→EFFECTIVE/SCHEDULED；须确认进入新一轮审核，内容错误类暂停禁止恢复） */
export function resumeVersion(versionId: string, data: SopResumeRequest): Promise<AjaxResult> {
  return request({ url: '/sop/standard/' + versionId + '/resume', method: 'post', data })
}

/** 废止（→RETIRED 不可回；原因必填；不物理删除） */
export function retireVersion(versionId: string, data: SopRetireRequest): Promise<AjaxResult> {
  return request({ url: '/sop/standard/' + versionId + '/retire', method: 'post', data })
}

// ---------------- 只读回放 ----------------

/** 版本内容快照（sop:standard:version；按快照还原，不读当前最新内容） */
export function getVersionContent(versionId: string): Promise<AjaxResult<SopContentSnapshot>> {
  return request({ url: '/sop/standard/version/' + versionId + '/content', method: 'get' })
}

/** 审核记录（全程追加，含轮次/阶段/人/结论/策略快照） */
export function listVersionReviews(versionId: string): Promise<AjaxResult<SopReview[]>> {
  return request({ url: '/sop/standard/version/' + versionId + '/reviews', method: 'get' })
}
