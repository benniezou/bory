/**
 * FE-04 现场 ESOP 展示工作台 —— 站点侧接口封装
 *
 * 覆盖三块：
 * 1. 正式匹配（POST /mes/esop/match/execute，携 request_key，W09：重新匹配一律新键新记录，不覆盖历史）
 * 2. SOP 版本内容只读引用（GET /sop/standard/version/{versionId}/content，W08：按匹配快照指定版本取，
 *    权限归 sop:standard，本文件只做 URL 引用，不动 api/sop 模块）
 * 3. 查看上报 / 签收（POST /sop/read/view、POST /sop/read/ack，W04：employee 一律服务端登录态，
 *    请求体自报无效；四表分离：查看≠签收≠培训≠资格）
 * 4. 现场异常登记（POST /mes/esop/exception 落 mes_esop_issue 四值类型；设备异常转 EAM 只留跳转，W11）
 */
import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'

// ---------------- 类型（字段 camelCase，与后端 ToStringSerializer 对齐，ID 一律 string） ----------------

/** 正式/模拟匹配请求载荷（对应 EsopMatchRequestDTO） */
export interface EsopMatchRequest {
  /** 幂等键：调用方生成，同一逻辑请求重试不变；重新匹配换新键（W09） */
  requestKey: string
  reportId?: string
  moId?: string
  moNo?: string
  productId?: string
  productCode?: string
  operationSeq?: number
  operationName?: string
  workstationSiteId?: string
  equipmentCode?: string
  moldId?: string
  moldUsageId?: string
  /** Q9 一期判定输入 */
  moldTypeCode?: string
  equipmentTypeCode?: string
  bomId?: string
  bomVersion?: string
  operatorId?: string
  /** 匹配基准时刻 yyyy-MM-dd HH:mm:ss，缺省=当前 */
  contextTime?: string
  /** ORDER_DESIGN/MANUAL（缺省按 reportId 有无推导） */
  contextSource?: string
}

/** 命中规则引用（EsopMatchResultVO.RuleRefVO） */
export interface EsopRuleRef {
  applicabilityId?: string
  applicabilityCode?: string
  primary?: boolean
  rulePriority?: number
}

/** 候选行（EsopMatchResultVO.CandidateVO） */
export interface EsopCandidate {
  matchItemId?: string
  sopId?: string
  /** MISSING 行为空 */
  sopVersionId?: string
  sopCode?: string
  sopName?: string
  versionNo?: string
  /** SELECTED/VERSION_CONFLICT/MISSING/REJECTED（四态不合成六值） */
  candidateStatus?: string
  /** 兜底命中（G02，正交标记） */
  fallbackFlag?: boolean
  duplicateMergedFlag?: boolean
  /** 安全必需标记（正交；集合面板常驻高亮） */
  safetyMandatoryFlag?: boolean
  matchedRuleCount?: number
  matchReason?: string
  /** 仅作解释指标，不是跨 SOP 竞争分（M09） */
  specificityScore?: number
  primaryApplicabilityId?: string
  primaryApplicabilityCode?: string
  hitRules?: EsopRuleRef[]
}

/** 匹配结果（EsopMatchResultVO） */
export interface EsopMatchResult {
  matchId?: string
  /** SUCCESS/EMPTY/CONFLICT/INCOMPLETE_CONTEXT/ERROR（五态） */
  matchStatus?: string
  requestKey?: string
  matchMode?: string
  matchRuleVersion?: string
  contextSource?: string
  contextTime?: string
  snapshotHash?: string
  snapshotSchemaVersion?: string
  snapshotTime?: string
  candidates?: EsopCandidate[]
  selectedSops?: EsopCandidate[]
  conflicts?: EsopCandidate[]
  explanations?: string[]
  candidateCount?: number
  selectedCount?: number
  conflictCount?: number
  errorCode?: string
  errorMessage?: string
}

/** SOP 版本内容快照（SopContentSnapshot；content 为 JSON 字符串，含 steps/medias） */
export interface SopContentSnapshot {
  id?: string
  contentHash?: string
  content?: string
  snapshotSchemaVersion?: string
  byteSize?: number
  generatedBy?: string
}

/** 快照内的步骤（结构对齐 sop_step；载体按快照 JSON 解析，做好空值容错） */
export interface SopSnapshotStep {
  id?: string
  versionId?: string
  stepGroup?: string
  stepNo?: number
  stepTitle?: string
  /** 步骤类型 READ/CONFIRM/PARAMETER/PHOTO/INSPECTION（FE-G37 载体待冻结，可空） */
  stepType?: string
  contentText?: string
  warningText?: string
  mustRead?: number
  confirmRequired?: number
  evidenceRequired?: number
  safetyCriticalFlag?: number
  paramCode?: string
  paramName?: string
  lowerLimit?: number
  upperLimit?: number
  unit?: string
  precisionScale?: number
  tolerance?: string
}

/** 快照内的资料（IMAGE/VIDEO/PDF，走 DMS 引用，视频绑定具体版本） */
export interface SopSnapshotMedia {
  id?: string
  versionId?: string
  fileId?: string
  fileVersionId?: string
  fileHash?: string
  mediaKind?: string
  mediaRole?: string
  sortNo?: number
  title?: string
  relatedStepId?: string
}

/** 内容快照解析结果 */
export interface SopVersionContent {
  version?: Record<string, unknown> & { versionNo?: string; sopCode?: string; sopName?: string }
  steps: SopSnapshotStep[]
  medias: SopSnapshotMedia[]
}

/** 查看上报（SopViewRequest；员工身份取服务端登录态，请求体自报无效） */
export interface SopViewReport {
  versionId: string
  channel?: string
  workstationSiteId?: string
  moId?: string
  operationSeq?: number
}

/** 签收请求（SopAckRequest） */
export interface SopAckRequest {
  versionId: string
  channel?: string
}

/** 我的签收记录（sop_read_ack，与查看/培训/资格四表分离） */
export interface SopReadAck {
  id?: string
  employeeId?: string
  sopId?: string
  sopVersionId?: string
  versionNo?: string
  ackStatus?: string
  ackChannel?: string
  ackTime?: string
  expireTime?: string
}

/** 现场异常登记（EsopIssueDTO 的登记子集；issue_type 四值 W11） */
export interface EsopIssueRegister {
  /** CONTENT_ERROR/NOT_MATCH_REALITY/MISSING_STEP/UNCLEAR */
  issueType: string
  sopId?: string
  sopVersionId?: string
  reportId?: string
  operationSeq?: number
  executionStepId?: string
  /** 阻断层级（L1/L2 等，按字典 mes_esop_blocking_level） */
  blockingLevel?: string
  issueDesc: string
}

/** 异常列表行（MesEsopIssue 摘要字段） */
export interface EsopIssueRow {
  id?: string
  issueNo?: string
  issueType?: string
  issueStatus?: string
  sopId?: string
  sopVersionId?: string
  issueDesc?: string
  handlerUserId?: string
  createTime?: string
}

// ---------------- request_key 生成 ----------------

/** 生成现场匹配幂等键（W09：每次"重新匹配"都是新键新记录，不覆盖旧快照） */
export function newRequestKey(prefix = 'WS'): string {
  const rnd =
    typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
      ? crypto.randomUUID().replace(/-/g, '')
      : Math.random().toString(36).slice(2) + Date.now().toString(36)
  return `${prefix}-${Date.now()}-${rnd}`.slice(0, 128)
}

// ---------------- 接口 ----------------

/** 正式匹配（FORMAL：request_key 幂等落库，同键重放零写；权限 mes:esop:match:execute） */
export function executeEsopMatch(data: EsopMatchRequest): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/execute', method: 'post', data })
}

/** 匹配明细（候选 + 命中规则引用；权限 mes:esop:match:query） */
export function getEsopMatchDetail(matchId: string): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/' + matchId, method: 'get' })
}

/** 历史回放（FE-03 §七 POST /mes/esop/match/replay；只读快照恒等，绝不重算 Z06；权限 mes:esop:match:replay） */
export function replayEsopMatch(matchId: string): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/replay', method: 'post', data: { matchId } })
}

/**
 * SOP 版本内容（W08：按匹配快照指定的版本取，不是按 sopId 取当前最新版）。
 * 权限 sop:standard:version，URL 引用 bory-sop 侧 SopStandardController。
 */
export function getSopVersionContent(versionId: string): Promise<AjaxResult<SopContentSnapshot>> {
  return request({ url: '/sop/standard/version/' + versionId + '/content', method: 'get' })
}

/** 把内容快照的 content JSON 解析为 steps/medias（前端只展示，不做任何判定） */
export function parseSopContent(snapshot?: SopContentSnapshot | null): SopVersionContent {
  const empty: SopVersionContent = { steps: [], medias: [] }
  if (!snapshot || !snapshot.content) return empty
  try {
    const parsed = JSON.parse(snapshot.content) as Record<string, unknown>
    const version = (parsed.version as SopVersionContent['version']) || undefined
    const steps = Array.isArray(parsed.steps) ? (parsed.steps as SopSnapshotStep[]) : []
    const medias = Array.isArray(parsed.medias) ? (parsed.medias as SopSnapshotMedia[]) : []
    return { version, steps, medias }
  } catch {
    return empty
  }
}

/** 查看上报（G09 按日聚合，不逐条写翻页明细；浏览不需要身份，但记录主体需已登录态，FE-G30 口径待裁定） */
export function reportSopView(data: SopViewReport): Promise<AjaxResult> {
  return request({ url: '/sop/read/view', method: 'post', data })
}

/** 版本签收（sop:read:ack；查看≠签收≠完成，签收过期按 G08 异步口径由后端处理） */
export function ackSopVersion(data: SopAckRequest): Promise<AjaxResult> {
  return request({ url: '/sop/read/ack', method: 'post', data })
}

/** 我的签收清单（含 PENDING/EXPIRED 态展示；EXPIRED 由后端异步分批置位） */
export function listMySopAcks(query: { ackStatus?: string; pageNum?: number; pageSize?: number }): Promise<TableDataInfo<SopReadAck>> {
  return request({ url: '/sop/read/my/acks', method: 'get', params: query })
}

/** 现场异常登记（落 mes_esop_issue，四值类型；权限 mes:esop:exception:add） */
export function addEsopIssue(data: EsopIssueRegister): Promise<AjaxResult<string>> {
  return request({ url: '/mes/esop/exception', method: 'post', data })
}

/** 现场异常列表（只读，供工作台回显本人提交记录；权限 mes:esop:exception:list） */
export function listEsopIssues(query: { issueStatus?: string; sopId?: string; pageNum?: number; pageSize?: number }): Promise<TableDataInfo<EsopIssueRow>> {
  return request({ url: '/mes/esop/exception/list', method: 'get', params: query })
}
