/**
 * FE-08 统计分析与管理看板 —— API 封装
 *
 * 后端统计端点已合入（MesEsopDashboardController，/mes/esop/dashboard 五端点）：
 * - GET /summary            核心指标卡（EsopDashboardSummaryVO，perm dashboard:view）
 * - GET /execution/metrics  四率同屏 R_s/R_e/R_c/R_m（EsopExecutionMetricsVO，team 维度 UNSUPPORTED FE-G74）
 * - GET /execution/trend    执行按日趋势两条线（EsopExecutionTrendVO，BI01 时间轴=执行 start_time）
 * - GET /issue/metrics      异常七项+分类分布+时长分桶（EsopIssueMetricsVO，复发两步序 J05/FE-G73）
 * - GET /coverage           覆盖缺口清单（EsopCoverageGapVO 自含分页；NOT_APPLICABLE 一期不产出 J08）
 * 类型逐字段对照 bory-mes .../domain/vo/Esop*VO 与 dto/EsopDashboardQueryDTO 磁盘实况定义：
 * - Long 主键（GapRow.productId / sopIds）后端 ToStringSerializer → string；
 * - 比率字段 BigDecimal 可为 null（分母≤0 或 SOP 端口缺席的降级），null≠0，视图须渲染为「—」并注记原因；
 * - 口径注记（statAxisNote/caliberNote/*CaliberNote/unsupportedFilterNotes/asOfTime 等）必须上屏（BI01~BI10）。
 *
 * 兼容保留：既有分页列表 total 计数函数仍用于「正式/模拟匹配次数」对照行——匹配次数无统计端点，
 * 属服务端计数而非前端聚合臆算；其余比率/趋势/分组已改走真统计端点，不再由前端拼装。
 * 防失真纪律（BI01~BI10）在视图层落实：每张卡标注时间轴类型与取数时刻，模拟记录（matchMode=TEST）
 * 不进入任何执行类计数（BI03 服务端已排除，标注依赖 FE-G21）。
 */
import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { EsopExecutionRow, EsopIssueRow, EsopMatchRow } from './replay'

/** 以分页 total 取满足条件的记录数（服务端计数口径，非前端聚合） */
function countByTotal<T>(url: string, params: Record<string, unknown>): Promise<number> {
  return request({ url, method: 'get', params: { pageNum: 1, pageSize: 1, ...params } }).then(
    (res: TableDataInfo<T>) => Number(res.total) || 0,
  )
}

/** 执行记录数（可按执行状态过滤）。口径=正式 ESOP 执行主记录数；后端兼容 dashboard:query 计数别名 */
export function dashCountExecutions(execStatus?: string): Promise<number> {
  return countByTotal<EsopExecutionRow>('/mes/esop/execution/list', execStatus ? { execStatus } : {})
}

/** 某 SOP 相关执行数（口径提示：execution:sopId 服务端生效） */
export function dashCountExecutionsBySop(sopId: string): Promise<number> {
  return countByTotal<EsopExecutionRow>('/mes/esop/execution/list', { sopId })
}

/** 正式匹配请求数（matchMode=FORMAL，模拟/回放零进入；BI03；后端兼容 dashboard:query 计数别名） */
export function dashCountFormalMatches(): Promise<number> {
  return countByTotal<EsopMatchRow>('/mes/esop/match/history', { matchMode: 'FORMAL' })
}

/** 模拟匹配请求数（用于口径核对行，不进正式统计；后端兼容 dashboard:query 计数别名） */
export function dashCountTestMatches(): Promise<number> {
  return countByTotal<EsopMatchRow>('/mes/esop/match/history', { matchMode: 'TEST' })
}

/** 异常单数（可按主状态/类型过滤）。口径=异常单条数，非"发生异常的执行记录数"；后端兼容 dashboard:query 计数别名 */
export function dashCountIssues(filter: { issueStatus?: string; issueType?: string; sopId?: string }): Promise<number> {
  return countByTotal<EsopIssueRow>('/mes/esop/exception/list', filter)
}

/** 未关闭异常数 = OPEN + ACKED + FIXING 三次服务端计数求和（时点指标，视图须标注取数时刻） */
export async function dashCountOpenIssues(): Promise<number> {
  const [open, acked, fixing] = await Promise.all([
    dashCountIssues({ issueStatus: 'OPEN' }),
    dashCountIssues({ issueStatus: 'ACKED' }),
    dashCountIssues({ issueStatus: 'FIXING' }),
  ])
  return open + acked + fixing
}

/** 看板一次刷新所需的全部服务端计数 */
export interface DashCounters {
  fetchedAt: string
  execTotal: number
  execCompleted: number
  execInProgress: number
  execAborted: number
  execSuspended: number
  formalMatches: number
  testMatches: number
  issueTotal: number
  openIssues: number
  issueByType: Record<string, number>
}

export async function dashboardFetchCounters(): Promise<DashCounters> {
  const types = ['CONTENT_ERROR', 'NOT_MATCH_REALITY', 'MISSING_STEP', 'UNCLEAR']
  const [execTotal, execCompleted, execInProgress, execAborted, execSuspended, formalMatches, testMatches, issueTotal, openIssues, ...byType] =
    await Promise.all([
      dashCountExecutions(),
      dashCountExecutions('COMPLETED'),
      dashCountExecutions('IN_PROGRESS'),
      dashCountExecutions('ABORTED'),
      dashCountExecutions('SUSPENDED'),
      dashCountFormalMatches(),
      dashCountTestMatches(),
      dashCountIssues({}),
      dashCountOpenIssues(),
      ...types.map((t) => dashCountIssues({ issueType: t })),
    ])
  const issueByType: Record<string, number> = {}
  types.forEach((t, i) => (issueByType[t] = byType[i]))
  return {
    fetchedAt: new Date().toISOString(),
    execTotal,
    execCompleted,
    execInProgress,
    execAborted,
    execSuspended,
    formalMatches,
    testMatches,
    issueTotal,
    openIssues,
    issueByType,
  }
}

// ==================================================================
// FE-08 真统计端点（/mes/esop/dashboard/**，后端已合入 main）
// 类型逐字段对照 EsopDashboardSummaryVO / EsopExecutionMetricsVO /
// EsopExecutionTrendVO / EsopIssueMetricsVO / EsopCoverageGapVO。
// 比率为 number | null：null=降级不可算（分母≤0 或 SOP 端口缺席），≠0，视图必须区分渲染。
// ==================================================================

/** 看板查询参数（对照 EsopDashboardQueryDTO；Long 主键按 string 传参） */
export interface EsopDashboardQueryParams {
  /** 统计时间轴起 yyyy-MM-dd（执行域=start_time，异常域=create_time，BI01 各端点响应明示） */
  dateFrom?: string
  /** 统计时间轴止 yyyy-MM-dd（含当日） */
  dateTo?: string
  /** 产品系列——一期无落值载体，传入仅回 limitationNote（视图灰显） */
  productSeriesId?: string
  productId?: string
  /** 工序编码——一期锚点是 seq，编码无映射载体，传入仅回 limitationNote（视图灰显） */
  operationCode?: string
  /** 工序序号（一期可生效锚点） */
  operationSeq?: number
  /** 设备编码（非设备 ID） */
  equipmentCode?: string
  moldId?: string
  /** 工位（workstation_site_id，非编码） */
  stationSiteId?: string
  /** SOP 分类——分类主档在 SOP 侧，本模块无列，传入仅回 limitationNote（视图灰显） */
  sopCategory?: string
  /** 分组维度 product/operation/equipment/mold/team/sopVersion（team 一期 UNSUPPORTED FE-G74） */
  dimension?: string
  /** 超期判定阈值小时——SLA 无权威载体，后端默认 72h 临时口径，可覆盖 */
  overdueHours?: number
  pageNum?: number
  pageSize?: number
}

/** GET /summary → EsopDashboardSummaryVO */
export interface EsopDashboardSummary {
  /** 取数时刻（unclosedIssueCount 等时点指标的 as-of）yyyy-MM-dd HH:mm:ss */
  asOfTime?: string
  /** BI01 时间轴口径声明（上屏） */
  statAxisNote?: string
  /** BI02/BI04 分母与 ABORTED 口径（上屏） */
  caliberNote?: string
  /** 正式 ESOP 执行记录数（TEST 模拟已排除，BI03） */
  executionCount?: number
  completedExecutionCount?: number
  abortedExecutionCount?: number
  inProgressExecutionCount?: number
  suspendedExecutionCount?: number
  /** 已完成/可统计执行（%，ABORTED 不算完成 BI04；null=分母为 0） */
  completionRate?: number | null
  /** 发生异常的执行记录数（≠异常单数） */
  exceptionExecutionCount?: number
  /** R_e（%，不是产品不良率；null=分母为 0） */
  exceptionRate?: number | null
  requiredStepTotal?: number
  requiredStepDone?: number
  /** R_s（%，分母=执行时快照必需步骤 BI05/V09；null=分母为 0） */
  requiredStepCompletionRate?: number | null
  /** 未关闭异常数（时点指标，配 asOfTime） */
  unclosedIssueCount?: number
  /** 已配规则场景覆盖（%，非正式覆盖率 J01/FE-G69，必须带 coverageLimitationNote 上屏） */
  configuredScenarioCoverage?: number | null
  coveredScenarioCount?: number
  configuredScenarioCount?: number
  /** 固定 CONFIGURED_SCENARIOS_ONLY：一期仅已配规则场景可算 */
  coverageCaliber?: string
  /** 口径局限声明（无批准应覆盖清单；上屏，不得显示成正式覆盖率） */
  coverageLimitationNote?: string
  /** 传入但一期无载体的筛选项说明（上屏） */
  unsupportedFilterNotes?: string[]
  /** 其他口径备注（SOP 端口缺席致 R_c/R_m/版本判定降级等；上屏） */
  notes?: string[]
}

/** GET /execution/metrics → EsopExecutionMetricsVO.MetricRow（单维度值四率行） */
export interface EsopExecutionMetricRow {
  /** 维度值（product/mold/sopVersion 为 Long 字符串；operation 为 seq；equipment 为编码） */
  dimValue?: string
  executionCount?: number
  completedCount?: number
  exceptionExecutionCount?: number
  requiredStepTotal?: number
  requiredStepDone?: number
  /** R_s（%） */
  requiredStepCompletionRate?: number | null
  /** R_e（%） */
  exceptionRate?: number | null
  /** 实际执行的安全关键步骤数（R_c 分母）——端口缺席时 null */
  safetyExecutedSteps?: number | null
  /** 发生异常的安全关键步骤数（R_c 分子） */
  safetyAbnormalSteps?: number | null
  /** R_c（%）——SOP 端口缺席时 null（降级≠0） */
  safetyCriticalAbnormalRate?: number | null
  /** 应执行的安全关键步骤数（R_m 分母） */
  safetyPlannedSteps?: number | null
  /** 应执行未执行的安全关键步骤数（R_m 分子） */
  safetyNotExecutedSteps?: number | null
  /** R_m（%）——SOP 端口缺席时 null */
  safetyCriticalMissRate?: number | null
  /** 该行安全关键是否可判定（端口缺席/版本悬空=false → rc/rm=null） */
  safetyJudgable?: boolean | null
}

/** GET /execution/metrics → EsopExecutionMetricsVO */
export interface EsopExecutionMetrics {
  /** 本次分组维度 product/operation/equipment/mold/team/sopVersion */
  dimension?: string
  /** 维度是否支持（team=false，FE-G74） */
  dimensionSupported?: boolean | null
  /** UNSUPPORTED 原因（上屏） */
  dimensionUnsupportedReason?: string
  /** R_c/R_m 同屏硬约束标记（恒 true，前端缺一即报错 J03） */
  mustShowTogether?: boolean | null
  asOfTime?: string
  /** BI01 时间轴口径（上屏） */
  statAxisNote?: string
  /** BI03/BI04/BI05 口径（上屏） */
  caliberNote?: string
  /** 降级说明（SOP 端口缺席等；上屏） */
  notes?: string[]
  rows?: EsopExecutionMetricRow[]
}

/** GET /execution/trend → EsopExecutionTrendVO.TrendDay */
export interface EsopExecutionTrendDay {
  /** yyyy-MM-dd */
  statDate?: string
  executionCount?: number
  completedCount?: number
  exceptionCount?: number
}

/** GET /execution/trend → EsopExecutionTrendVO */
export interface EsopExecutionTrend {
  dateFrom?: string
  dateTo?: string
  /** BI01 时间轴=执行发生时间（start_time），上屏 */
  statAxisNote?: string
  /** BI03/BI04 口径，上屏 */
  caliberNote?: string
  days?: EsopExecutionTrendDay[]
}

/** GET /issue/metrics → EsopIssueMetricsVO.TypeCount（分类计数行） */
export interface EsopIssueTypeCount {
  issueType?: string
  cnt?: number
}

/** GET /issue/metrics → EsopIssueMetricsVO.DurationDistribution（左闭右开分桶） */
export interface EsopIssueDurationDistribution {
  bucket0To4h?: number
  bucket4To24h?: number
  bucket1To3d?: number
  bucketOver3d?: number
  /** 样本=handled_time 非空的单（上屏） */
  caliberNote?: string
}

/** GET /issue/metrics → EsopIssueMetricsVO */
export interface EsopIssueMetrics {
  asOfTime?: string
  /** BI01 时间轴=异常上报发生时间（create_time），上屏 */
  statAxisNote?: string
  /** 异常总数（时间窗内，单量口径） */
  issueTotal?: number
  /** 严重异常数（severity IN HIGH/CRITICAL） */
  seriousCount?: number
  /** 复发异常数（两步序结果，非重复上报；J05/FE-G73） */
  recurrenceCount?: number
  /** 平均处理时长（小时），仅已处理单；null=无样本 */
  avgHandleHours?: number | null
  /** 均值样本量（§五规则①：均值须与严重度/样本量同屏） */
  avgHandleHoursSampleCount?: number
  /** 均值取数时刻与样本口径（上屏） */
  avgHandleHoursNote?: string
  /** 超期未关闭数（72h 临时口径，见 overdueCaliberNote） */
  overdueUnclosedCount?: number
  /** 实际使用的超期阈值小时 */
  overdueHoursUsed?: number
  /** 72h 临时口径声明（上屏） */
  overdueCaliberNote?: string
  /** 阻断次数（blocking_level L1/L2 开单数；解除/阻断事件无独立载体 FE-G49） */
  blockCount?: number
  /** 恢复次数——一期无恢复事件表，恒 null（渲染「—（恢复事件载体未建）」） */
  resumeCount?: number | null
  /** 恢复口径声明（上屏） */
  resumeCaliberNote?: string
  /** 待恢复（PENDING_RESUME）单数——resume 无载体时的现状代理指标 */
  pendingResumeCount?: number
  /** 去重口径（第一步，上屏） */
  dedupCaliberNote?: string
  /** 复发口径（第二步六要素，上屏；两步序不可合并） */
  recurrenceCaliberNote?: string
  /** 异常分类分布（一期载体=四类型；其余族无表 FE-G47） */
  categoryDistribution?: EsopIssueTypeCount[]
  /** 处理时长分桶（0-4h/4-24h/1-3d/>3d） */
  handleDurationDistribution?: EsopIssueDurationDistribution | null
  notes?: string[]
}

/** GET /coverage → EsopCoverageGapVO.GapRow（单场景行；Long 主键已字符串化） */
export interface EsopCoverageGapRow {
  productId?: string
  operationSeq?: number
  equipmentCode?: string
  /** COVERED/PARTIAL/INVALID/CONFLICT/NOT_COVERED（一期无 NOT_APPLICABLE，J08） */
  coverageStatus?: string
  /** 场景 ACTIVE 且在区间的规则数（分母侧规模） */
  ruleCount?: number
  /** 版本可判定且当前有效的规则数（J06） */
  effectiveRuleCount?: number
  /** 场景内出现的 SOP（引用列，跳转带上下文 BI08） */
  sopIds?: string[]
  /** 判定依据摘要（端口缺席/版本悬空等降级说明落此，逐行上屏） */
  note?: string
}

/**
 * GET /coverage → EsopCoverageGapVO（注意：分页元数据在 data 内自含，
 * 非 TableDataInfo——控制器 success(vo) 包装，rows/total 与口径注记同层）。
 */
export interface EsopCoverageGapPage {
  total?: number
  pageNum?: number
  pageSize?: number
  asOfTime?: string
  /** 场景粒度（产品×工序×设备 FE-G78）与分母口径声明（上屏） */
  caliberNote?: string
  /** 不产出 NOT_APPLICABLE 的声明（J08，图例处上屏） */
  notApplicableNote?: string
  /** 版本状态判定降级说明（上屏） */
  notes?: string[]
  rows?: EsopCoverageGapRow[]
}

/** 核心指标卡（含全部口径注记字段；perm mes:esop:dashboard:view） */
export function getEsopDashboardSummary(params?: EsopDashboardQueryParams): Promise<AjaxResult<EsopDashboardSummary>> {
  return request({ url: '/mes/esop/dashboard/summary', method: 'get', params })
}

/** 四率同屏（R_s/R_e/R_c/R_m，dimension 必带；perm query） */
export function getEsopExecutionMetrics(params?: EsopDashboardQueryParams): Promise<AjaxResult<EsopExecutionMetrics>> {
  return request({ url: '/mes/esop/dashboard/execution/metrics', method: 'get', params })
}

/** 执行按日趋势（完成/异常两条线；仅支持 dateFrom/dateTo/productId/operationSeq/equipmentCode/moldId/stationSiteId） */
export function getEsopExecutionTrend(params?: EsopDashboardQueryParams): Promise<AjaxResult<EsopExecutionTrend>> {
  return request({ url: '/mes/esop/dashboard/execution/trend', method: 'get', params })
}

/** 异常七项+分类分布+时长分桶（仅支持 dateFrom/dateTo/productId/operationSeq/equipmentCode/moldId/overdueHours） */
export function getEsopIssueMetrics(params?: EsopDashboardQueryParams): Promise<AjaxResult<EsopIssueMetrics>> {
  return request({ url: '/mes/esop/dashboard/issue/metrics', method: 'get', params })
}

/** 覆盖缺口清单（分页；仅支持 dateFrom/dateTo/productId/operationSeq/equipmentCode + pageNum/pageSize） */
export function getEsopCoverageGaps(params?: EsopDashboardQueryParams): Promise<AjaxResult<EsopCoverageGapPage>> {
  return request({ url: '/mes/esop/dashboard/coverage', method: 'get', params })
}
