import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'

// ==================== 类型（对齐 EsopMatchRequestDTO / EsopMatchResultVO / MesEsopMatch） ====================
// 雪花 ID 后端以字符串序列化，前端禁止 Number() 转换（Z10 快照内存字符串同理）。

/** 匹配请求载荷（test/execute 共用；match_mode 由端点决定，不可由请求指定——Z05/Z11） */
export interface EsopMatchRequest {
  /** 幂等键：正式匹配必填（同键重放零写）；模拟缺省服务端生成一次性键 */
  requestKey?: string
  /** 报工单主键：给出时服务端按报工单九要素只读补全上下文（Z08，不回写订单） */
  reportId?: string
  moId?: string
  moNo?: string
  productId?: string
  productCode?: string
  operationSeq?: number
  operationName?: string
  workstationSiteId?: string
  equipmentCode?: string
  /** 具体模具 ID 二期载体（Y07），一期界面置灰不提交 */
  moldId?: string
  moldUsageId?: string
  moldTypeCode?: string
  equipmentTypeCode?: string
  bomId?: string
  bomVersion?: string
  operatorId?: string
  /** 匹配基准时刻（必需，区间判定用）；缺省=当前时间 */
  contextTime?: string
  /** ORDER_DESIGN/MANUAL（缺省按 reportId 有无推导）；REPLAY 仅回放视图出现 */
  contextSource?: string
  /** 指定规则行链版本重算（仅 TEST 模拟生效：候选集限定为该具体行，含非 ACTIVE 行预演；FORMAL 忽略并提示） */
  applicabilityRowId?: string
}

/** 单维度结构化判定（EsopMatchResultVO.DimensionResultVO；§8.5 分维三值，随快照持久化透出，不重算） */
export interface EsopMatchDimensionResult {
  /** 维度名（product/operation/bom/equipmentType/equipment/moldType/mold/workstation…） */
  dimension?: string
  /** 上下文输入值（快照口径，缺省 null=缺失；雪花 ID 字符串化） */
  inputValue?: string
  /** 规则声明值（同口径字符串） */
  ruleValue?: string
  /** 匹配方式 EXACT/ANY（mes_esop_match_mode） */
  matchMode?: string
  /** 判定三值 MATCH/NO_MATCH/NOT_REQUIRED（§8.5） */
  matchState?: string
  /** 判定说明（缺失≠通配、灰显维度防御出局等） */
  description?: string
}

/** 命中规则引用（EsopMatchResultVO.RuleRefVO；历史解释不重查当前规则，M12） */
export interface EsopMatchRuleRef {
  applicabilityId?: string
  applicabilityCode?: string
  /** 主命中规则标识（同 SOP 同版本归并后保留全部命中 + 一条主规则，M07） */
  primary?: boolean
  rulePriority?: number
  /** 该规则行的逐维度结构化判定（自 rule_snapshot evaluation 段回读，回放恒等） */
  dimensionResults?: EsopMatchDimensionResult[]
}

/** 候选行（裁决四态互斥 + 兜底/归并/安全必需正交标记——Z01，不做互斥六值、无 SUPERSEDED Z02） */
export interface EsopMatchCandidate {
  matchItemId?: string
  sopId?: string
  sopVersionId?: string
  sopCode?: string
  sopName?: string
  versionNo?: string
  /** SELECTED/VERSION_CONFLICT/MISSING/REJECTED（字典 mes_esop_candidate_status） */
  candidateStatus?: string
  /** 兜底命中（G02 显式标记，非独立裁决态） */
  fallbackFlag?: boolean
  /** 同 SOP 同版本多规则归并为一条（M07） */
  duplicateMergedFlag?: boolean
  /** 安全/必需属性：是 SOP 自身属性，不是匹配结果（默认与其他 SOP 一同展示，M06） */
  safetyMandatoryFlag?: boolean
  matchedRuleCount?: number
  matchReason?: string
  /** 精确度解释指标（非跨 SOP 竞争分，Y01/FE-T14） */
  specificityScore?: number
  primaryApplicabilityId?: string
  primaryApplicabilityCode?: string
  hitRules?: EsopMatchRuleRef[]
  /** 候选级逐维度结构化判定（主命中规则口径；历史行无该段时回落 matchReason 文本） */
  dimensionResults?: EsopMatchDimensionResult[]
  /** SOP 版本快照引用（结果侧） */
  snapshotId?: string
  contentHash?: string
}

/** 匹配返回结构（§10.3 固化：幂等键/三计数/快照三件套/错误码——Z06/Z09/Z10） */
export interface EsopMatchResult {
  matchId?: string
  /** SUCCESS/EMPTY/CONFLICT/INCOMPLETE_CONTEXT/ERROR（基线五态 Z04） */
  matchStatus?: string
  requestKey?: string
  /** FORMAL/TEST：模拟与正式落库隔离的展示口径（FE-G21） */
  matchMode?: string
  /** 算法版本（如 ESOP_MATCH_V1）——与规则行链版本是两个概念（Z09） */
  matchRuleVersion?: string
  contextSource?: string
  contextTime?: string
  /** 上下文快照原文（九要素） */
  inputSnapshot?: string
  snapshotHash?: string
  snapshotSchemaVersion?: string
  snapshotTime?: string
  candidates?: EsopMatchCandidate[]
  /** 选中集（candidateStatus=SELECTED） */
  selectedSops?: EsopMatchCandidate[]
  /** 冲突集（VERSION_CONFLICT，首期 OBSERVE 只提示不阻断，Z03/M13） */
  conflicts?: EsopMatchCandidate[]
  explanations?: string[]
  candidateCount?: number
  selectedCount?: number
  conflictCount?: number
  errorCode?: string
  errorMessage?: string
}

/** 匹配历史主记录行（mes_esop_match，GET /mes/esop/match/history） */
export interface EsopMatchRecord {
  id?: string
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
  bomVersion?: string
  operatorId?: string
  contextTime?: string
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
  gmtCreate?: string
  createBy?: string
}

export interface EsopMatchHistoryQuery {
  pageNum?: number
  pageSize?: number
  reportId?: string
  moNo?: string
  productCode?: string
  matchStatus?: string
  matchMode?: string
  requestKey?: string
}

// ==================== 接口（权限以 MesEsopMatchController 为准；test 与 execute 必须分权，Z11） ====================

/** 匹配模拟（mes:esop:match:test；服务端生成一次性键，不占现场幂等空间，不产生执行/签收/证据 Z05/FE-T19） */
export function testMatch(data: EsopMatchRequest): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/test', method: 'post', data })
}

/** 正式匹配（mes:esop:match:execute；requestKey 幂等落库，同键重放零写，空结果也落主记录） */
export function executeMatch(data: EsopMatchRequest): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/execute', method: 'post', data })
}

/** 历史回放（FE-03 §七 POST /mes/esop/match/replay；mes:esop:match:replay；只读 rule_snapshot 恒等重建，绝不重算——与"重算"严格区分 Z06） */
export function replayMatch(matchId: string): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/replay', method: 'post', data: { matchId } })
}

/**
 * 匹配逐维解释（只读；权限 mes:esop:match:query or mes:esop:match:replay，后端 @ss 双码 or）。
 * 按已落库快照重渲染结构化逐维判定，返回同 EsopMatchResultVO 口径，不重算。
 */
export function getMatchExplanation(matchId: string): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/' + matchId + '/explanation', method: 'get' })
}

/** 匹配明细（mes:esop:match:query；候选 + 命中规则引用） */
export function getMatchDetail(matchId: string): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/' + matchId, method: 'get' })
}

/** 全部候选（含未入选；mes:esop:match:query or replay；FE-03 §七） */
export function getMatchCandidates(matchId: string): Promise<AjaxResult<EsopMatchCandidate[]>> {
  return request({ url: '/mes/esop/match/' + matchId + '/candidates', method: 'get' })
}

/** 匹配快照只读回放（mes:esop:match:query or replay；FE-03 §七） */
export function getMatchSnapshot(matchId: string): Promise<AjaxResult<EsopMatchResult>> {
  return request({ url: '/mes/esop/match/' + matchId + '/snapshot', method: 'get' })
}

/** 匹配历史分页（mes:esop:match:history；只读，不 join 现行规则） */
export function listMatchHistory(query: EsopMatchHistoryQuery): Promise<TableDataInfo<EsopMatchRecord>> {
  return request({ url: '/mes/esop/match/history', method: 'get', params: query })
}
