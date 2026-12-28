/**
 * FE-07 历史追溯与版本回放 —— API 封装（仅新建文件，勿与 site.ts 重复导入）
 *
 * 后端端点（逐一核对自 bory-admin / bory-sop 控制器，只读引用，不改后端）：
 * - GET  /mes/esop/execution/list        MesEsopExecutionController#list    服务端生效过滤：matchItemId/reportId/employeeId/sopId/execStatus
 * - GET  /mes/esop/execution/{id}        #getInfo                           返回 EsopExecutionProgressVO（主记录+步骤+可完成判定）
 * - GET  /mes/esop/execution/{id}/steps  #steps                             MesEsopExecutionStep 列表（一步一行=最终裁决）
 * - GET  /mes/esop/evidence/execution/{id} MesEsopEvidenceController#listByExecution 证据关联（含绑定失败/作废）
 * - GET  /mes/esop/match/history         MesEsopMatchController#history     服务端生效过滤：reportId/operationSeq/productId/matchStatus/matchMode/requestKey
 * - POST /mes/esop/match/replay          #replay                            视图 A：只读原始快照，恒等于当时（Z06，FE-03 §七）
 * - GET  /mes/esop/match/{id}/explanation #explanation                       逐维解释（权限 query or replay，快照重渲染不重算）
 * - GET  /mes/esop/execution/{id}/steps/{stepId}/submits #stepSubmits        步骤追加式提交明细（只读，execution:list 复用）
 * - POST /mes/esop/match/test            #test                              视图 B 近似重算载体（现行规则行+快照输入，TEST 模式不落正式记录）
 * - GET  /mes/esop/exception/list        MesEsopIssueController#list        生效过滤：issueType/issueStatus/sopId/reportId/handlerUserId/executionStepId
 * - GET  /mes/esop/exception/{id}        #getInfo
 * - GET  /sop/standard/{id}              SopStandardController#getInfo      SOP 主档只读
 * - GET  /sop/standard/version/{id}      #getVersion                        版本档案只读
 * - GET  /sop/standard/version/{id}/content #getVersionContent              版本内容快照（H02：不回退最新版）
 *
 * 明确无端点（前端不臆造，落数据缺口占位）：
 * - 参数多次测量明细（FE-G38/39）；历史标准上下限取数端点（K08）
 * - 按历史 match_rule_version 重算（视图 B 只能用现行规则 → K02/FE-G59 已警示）
 * - 版本差异查看（FE-G07/G64）；恢复确认记录（FE-G49）
 */
import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { EsopMatchDimensionResult } from './esopMatch'

// ==================== 类型（id 均为字符串：后端 ToStringSerializer） ====================

/** 执行主记录（mes_esop_execution） */
export interface EsopExecutionRow {
  id: string
  matchItemId: string
  employeeId: string
  reportId: string
  operationSeq?: number
  sopId: string
  sopVersionId: string
  workstationSiteId?: string
  equipmentCode?: string
  moldId?: string
  /** 执行轴四值 IN_PROGRESS/COMPLETED/ABORTED/SUSPENDED（K04，未完成≠失败） */
  execStatus: string
  startTime?: string
  completeTime?: string
  completionRate?: number
  stepSnapshotHash?: string
  contextSource?: string
  version?: number
}

/** 执行步骤（最终裁决行；多次提交明细无端点） */
export interface EsopStepRow {
  id: string
  executionId: string
  sopStepId: string
  stepNo?: number
  progressStatus?: string
  resultStatus?: string
  skipReason?: string
  warnAckBy?: string
  warnAckTime?: string
  warnAckReason?: string
  paramCode?: string
  measuredValue?: string
  unit?: string
  paramCheckResult?: string
  operatorId?: string
  startTime?: string
  finishTime?: string
  stepSnapshotHash?: string
  requiredFlag?: number
}

/** 执行进度 VO（详情接口 data） */
export interface EsopProgress {
  executionId: string
  execStatus: string
  sopId: string
  sopVersionId: string
  completionRate?: number
  requiredStepTotal?: number
  requiredStepDone?: number
  stepTotal?: number
  stepDone?: number
  safetyPendingCount?: number
  evidencePendingCount?: number
  canFinish?: boolean
  blockedReason?: string
  execution?: EsopExecutionRow
  steps?: EsopStepRow[]
}

/** 证据关联（K06：不可用是正常业务态；K07：哈希可举证） */
export interface EsopEvidenceRow {
  id: string
  executionId: string
  executionStepId?: string
  matchItemId?: string
  employeeId?: string
  moId?: string
  operationSeq?: number
  sopVersionId?: string
  takenAt?: string
  uploadedBy?: string
  uploadedAt?: string
  fileId?: string
  fileVersionId?: string
  fileHash?: string
  evidenceSource?: string
  reviewStatus?: string
  bindStatus?: string
  voidedFlag?: number
  voidedBy?: string
  voidedTime?: string
  voidReason?: string
  description?: string
}

/** 匹配主记录（history 行） */
export interface EsopMatchRow {
  id: string
  requestKey?: string
  matchMode?: string
  matchStatus?: string
  matchRuleVersion?: string
  reportId?: string
  operationSeq?: number
  moNo?: string
  productId?: string
  productCode?: string
  workstationSiteId?: string
  equipmentCode?: string
  moldId?: string
  contextSource?: string
  contextSnapshot?: string
  snapshotHash?: string
  snapshotSchemaVersion?: string
  snapshotTime?: string
  candidateCount?: number
  selectedCount?: number
  conflictCount?: number
  errorCode?: string
  errorMessage?: string
}

/** 匹配结果 VO（replay/detail/test 共用；视图 A 数据源） */
export interface EsopReplayResult {
  matchId: string
  matchStatus: string
  requestKey?: string
  matchMode?: string
  matchRuleVersion?: string
  contextSource?: string
  contextTime?: string
  inputSnapshot?: string
  snapshotHash?: string
  snapshotSchemaVersion?: string
  snapshotTime?: string
  candidateCount?: number
  selectedCount?: number
  conflictCount?: number
  errorCode?: string
  errorMessage?: string
  candidates?: EsopReplayCandidate[]
  selectedSops?: EsopReplayCandidate[]
  conflicts?: EsopReplayCandidate[]
  explanations?: string[]
}

export interface EsopReplayCandidate {
  matchItemId: string
  sopId: string
  sopVersionId: string
  sopCode?: string
  sopName?: string
  versionNo?: string
  candidateStatus?: string
  fallbackFlag?: boolean
  duplicateMergedFlag?: boolean
  safetyMandatoryFlag?: boolean
  matchedRuleCount?: number
  matchReason?: string
  specificityScore?: number
  primaryApplicabilityCode?: string
  hitRules?: Array<{
    applicabilityCode?: string
    primary?: boolean
    rulePriority?: number
    /** 该规则行逐维度结构化判定（快照 evaluation 段回读，历史不重查 M12） */
    dimensionResults?: EsopMatchDimensionResult[]
  }>
  /** 候选级逐维度结构化判定（回放恒等；历史行无该段回落 matchReason） */
  dimensionResults?: EsopMatchDimensionResult[]
}

/** 异常记录（FE-07-07；处理历史/恢复确认落点 FE-G47/G49） */
export interface EsopIssueRow {
  id: string
  issueNo?: string
  issueType?: string
  issueStatus?: string
  subStatus?: string
  severity?: string
  sopId?: string
  sopVersionId?: string
  reportId?: string
  operationSeq?: number
  executionStepId?: string
  blockingLevel?: string
  issueDesc?: string
  reporterId?: string
  handlerUserId?: string
  reassignReason?: string
  reassignBy?: string
  reassignTime?: string
  rootCause?: string
  actionTaken?: string
  handledBy?: string
  handledTime?: string
  reviewerId?: string
  reviewTime?: string
  reviewComment?: string
  fixedVersionId?: string
  closedBy?: string
  closedTime?: string
  reopenCount?: number
}

/** 视图 B 重算请求（复用现行 match/test DTO，输入取自快照） */
export interface ReplayMatchTestRequest {
  reportId?: string
  productId?: string
  productCode?: string
  operationSeq?: number
  workstationSiteId?: string
  equipmentCode?: string
  moldId?: string
  bomId?: string
  bomVersion?: string
  contextTime?: string
  contextSource?: string
}

// ==================== 执行侧（权限 mes:esop:execution:list 或 FE-07 聚合只读 mes:esop:replay:query） ====================

export interface ReplayExecutionQuery {
  pageNum?: number
  pageSize?: number
  matchItemId?: string
  reportId?: string
  employeeId?: string
  sopId?: string
  execStatus?: string
}

/** 历史执行记录分页（FE-07-01；仅上述五字段服务端生效） */
export function replayListExecutions(query: ReplayExecutionQuery): Promise<TableDataInfo<EsopExecutionRow>> {
  return request({ url: '/mes/esop/execution/list', method: 'get', params: query })
}

/** 执行详情六 Tab 总览（FE-07-02） */
export function replayGetExecution(executionId: string): Promise<AjaxResult<EsopProgress>> {
  return request({ url: '/mes/esop/execution/' + executionId, method: 'get' })
}

/** 步骤追溯列表（FE-07-05；一步一行=最终裁决） */
export function replayListSteps(executionId: string): Promise<AjaxResult<EsopStepRow[]>> {
  return request({ url: '/mes/esop/execution/' + executionId + '/steps', method: 'get' })
}

/** 证据追溯列表（FE-07-06；权限同为 execution:list 或 replay:query） */
export function replayListEvidence(executionId: string): Promise<AjaxResult<EsopEvidenceRow[]>> {
  return request({ url: '/mes/esop/evidence/execution/' + executionId, method: 'get' })
}

// ==================== 匹配回放（v1 权限 match:replay / history / test 或 FE-07 别名 replay:query / replay:simulate） ====================

/** 匹配历史分页（订单/产品维度入口；服务端生效过滤见文件头） */
export function replayListMatchHistory(
  query: { pageNum?: number; pageSize?: number; reportId?: string; operationSeq?: number; productId?: string; matchStatus?: string; matchMode?: string; requestKey?: string },
): Promise<TableDataInfo<EsopMatchRow>> {
  return request({ url: '/mes/esop/match/history', method: 'get', params: query })
}

/** 视图 A：只读原始快照回放（FE-03 §七 POST /mes/esop/match/replay；不重算，恒等于当时） */
export function replayMatchSnapshot(matchId: string): Promise<AjaxResult<EsopReplayResult>> {
  return request({ url: '/mes/esop/match/replay', method: 'post', data: { matchId } })
}

/** 匹配详情（同快照读，用于六 Tab 内嵌） */
export function replayMatchDetail(matchId: string): Promise<AjaxResult<EsopReplayResult>> {
  return request({ url: '/mes/esop/match/' + matchId, method: 'get' })
}

/**
 * 视图 B：近似重算诊断（TEST 模式，不落正式记录、不改执行事实）。
 * 注意：走现行规则行链与现行主数据引用 → 必须展示"主数据无历史版本，结果为近似"警示（K02/FE-G59）。
 */
export function replaySimulateMatch(data: ReplayMatchTestRequest): Promise<AjaxResult<EsopReplayResult>> {
  return request({ url: '/mes/esop/match/test', method: 'post', data })
}

// ==================== 异常追溯（mes:esop:exception:list 或 replay:query） ====================

export function replayListIssues(
  query: { pageNum?: number; pageSize?: number; issueType?: string; issueStatus?: string; sopId?: string; reportId?: string; handlerUserId?: string; executionStepId?: string },
): Promise<TableDataInfo<EsopIssueRow>> {
  return request({ url: '/mes/esop/exception/list', method: 'get', params: query })
}

export function replayGetIssue(issueId: string): Promise<AjaxResult<EsopIssueRow>> {
  return request({ url: '/mes/esop/exception/' + issueId, method: 'get' })
}

// ==================== SOP 版本只读引用（H02 不回退最新版；v1 sop:standard 权限或 replay:query） ====================

export function replayGetSopStandard(sopId: string): Promise<AjaxResult<Record<string, unknown>>> {
  return request({ url: '/sop/standard/' + sopId, method: 'get' })
}

export function replayGetSopVersion(versionId: string): Promise<AjaxResult<Record<string, unknown>>> {
  return request({ url: '/sop/standard/version/' + versionId, method: 'get' })
}

export function replayGetSopVersionContent(versionId: string): Promise<AjaxResult<Record<string, unknown>>> {
  return request({ url: '/sop/standard/version/' + versionId + '/content', method: 'get' })
}
