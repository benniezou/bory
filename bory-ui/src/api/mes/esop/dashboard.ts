/**
 * FE-08 统计分析与管理看板 —— API 封装
 *
 * 现实约束：后端【没有任何统计/聚合端点】（ESOP 五控制器 + SOP 控制器逐一核对）。
 * 本文件只做一类被允许server-side 支撑的取数：用既有分页列表接口的 total 字段取"满足条件的记录数"，
 * 每取一个数 = 一次带过滤的分页查询（pageSize=1，只读 total，不拉明细、不在前端对 rows 做聚合臆算）。
 *
 * 因此看板中：
 * - 可行指标（按"记录数"口径）：执行次数 / 各执行状态数 / 异常单数（按类型、按主状态）/ 正式匹配次数
 * - 数据缺口指标（无端点，占位卡呈现，不在本文件出现）：
 *   覆盖率及其全部分子分母（FE-G69 清单无载体）、必需步骤完成率 Rs、关键步骤异常率 Rc、
 *   安全关键步骤遗漏率 Rm、参数不合格率、执行/异常趋势、处理时长分布、复发识别、版本对比、
 *   按产品/工序/设备/模具/班组/SOP 版本的分组聚合、未关闭异常（跨三态合并可用本文件多次计数求和，属服务端计数非前端臆算）。
 *
 * 防失真纪律（BI01~BI10）在视图层落实：每张卡标注时间轴类型与取数时刻，模拟记录（matchMode=TEST）
 * 不进入任何执行类计数（BI03 以 execution 表天然只含正式执行为近似口径，标注依赖 FE-G21）。
 */
import type { TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { EsopExecutionRow, EsopIssueRow, EsopMatchRow } from './replay'

/** 以分页 total 取满足条件的记录数（服务端计数口径，非前端聚合） */
function countByTotal<T>(url: string, params: Record<string, unknown>): Promise<number> {
  return request({ url, method: 'get', params: { pageNum: 1, pageSize: 1, ...params } }).then(
    (res: TableDataInfo<T>) => Number(res.total) || 0,
  )
}

/** 执行记录数（可按执行状态过滤）。口径=正式 ESOP 执行主记录数 */
export function dashCountExecutions(execStatus?: string): Promise<number> {
  return countByTotal<EsopExecutionRow>('/mes/esop/execution/list', execStatus ? { execStatus } : {})
}

/** 某 SOP 相关执行数（口径提示：execution:sopId 服务端生效） */
export function dashCountExecutionsBySop(sopId: string): Promise<number> {
  return countByTotal<EsopExecutionRow>('/mes/esop/execution/list', { sopId })
}

/** 正式匹配请求数（matchMode=FORMAL，模拟/回放零进入；BI03） */
export function dashCountFormalMatches(): Promise<number> {
  return countByTotal<EsopMatchRow>('/mes/esop/match/history', { matchMode: 'FORMAL' })
}

/** 模拟匹配请求数（用于口径核对行，不进正式统计） */
export function dashCountTestMatches(): Promise<number> {
  return countByTotal<EsopMatchRow>('/mes/esop/match/history', { matchMode: 'TEST' })
}

/** 异常单数（可按主状态/类型过滤）。口径=异常单条数，非"发生异常的执行记录数" */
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
