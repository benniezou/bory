/**
 * ESOP 异常处理中心 API（FE-06，挂载菜单 mes/esop/exception/index）
 *
 * 后端载体：bory-admin MesEsopIssueController，/mes/esop/exception/*
 * 权限码：mes:esop:exception:list|add|assign|process|review|resume|close
 *
 * 结构纪律（对齐设计稿 U01/U02/U03）：
 * - mes_esop_issue 只承载 SOP 文件缺陷类（issueType 四值）+ 阻断控制；
 *   设备/模具/安全等专业异常在页面侧只展示"引用跳转占位"，不落本表、不塞四值类型。
 * - 主状态四态 OPEN/ACKED/FIXING/CLOSED，子状态九态细化（subStatus 单列）。
 * - close 硬前置：fixedVersionId 必填且复核已通过（服务端二次校验）。
 * - reopen 复用 resume 权限（后端同一端点 /reopen；L1/L2 阻断解除复核与已关闭重开均走此口）。
 *
 * 类型定义随本文件导出（types/api/mes/esop 不在本次允许新建范围内）。
 */
import type { AjaxResult, TableDataInfo } from '@/types/api/common'
import request from '@/utils/request'

/** 主状态（基线四态） */
export type EsopIssueStatus = 'OPEN' | 'ACKED' | 'FIXING' | 'CLOSED'

/** 子状态（九态细化，U02；服务端关闭时另落 CLOSED 值，字典外展示需兜底） */
export type EsopIssueSubStatus =
  | 'REPORTED'
  | 'PENDING_ASSIGNMENT'
  | 'ASSIGNED'
  | 'PROCESSING'
  | 'PENDING_REVIEW'
  | 'RESOLVED'
  | 'PENDING_RESUME'
  | 'REJECTED'
  | 'REOPENED'
  | 'CLOSED'

/** SOP 缺陷类型四值（mes_esop_issue.issue_type，专表语义不变） */
export type EsopIssueType = 'CONTENT_ERROR' | 'NOT_MATCH_REALITY' | 'MISSING_STEP' | 'UNCLEAR'

/** 阻断级别（一期仅 L1/L2；L3/L4 无载体 FE-G49） */
export type EsopBlockingLevel = 'L1' | 'L2' | 'L3' | 'L4'

/** 严重程度（U08：不得由严重程度推导处理权限/阻断范围） */
export type EsopIssueSeverity = 'HIGH' | 'MEDIUM' | 'LOW'

/** 异常记录（服务端 Long 序列化为字符串） */
export interface MesEsopIssue {
  id: string
  issueNo: string
  issueType: EsopIssueType
  issueStatus: EsopIssueStatus
  subStatus: EsopIssueSubStatus
  severity: EsopIssueSeverity
  sopId?: string
  sopVersionId?: string
  reportId?: string
  operationSeq?: number
  executionStepId?: string
  blockingLevel?: EsopBlockingLevel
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
  /** SOP 责任人回填（登记时 sop_master.owner_user_id 跨域只读快照，U04 默认处理人口径） */
  ownerUserId?: string
  version?: number
  remark?: string
  createTime?: string
}

/** 列表查询参数（后端按实体字段等值过滤） */
export interface EsopIssueQuery {
  pageNum?: number
  pageSize?: number
  issueNo?: string
  issueType?: EsopIssueType
  issueStatus?: EsopIssueStatus
  subStatus?: EsopIssueSubStatus
  severity?: EsopIssueSeverity
  blockingLevel?: EsopBlockingLevel
  sopId?: string
  reportId?: string
  handlerUserId?: string
}

/** 登记表单（POST 体，对应 EsopIssueDTO 登记字段） */
export interface EsopIssueRegisterForm {
  issueType: EsopIssueType
  sopId?: string
  sopVersionId?: string
  reportId?: string
  operationSeq?: number
  executionStepId?: string
  blockingLevel?: EsopBlockingLevel
  issueDesc: string
}

/** 流转动作公共载荷 */
export interface EsopIssueActionForm {
  issueId: string
  /** 分派/改派 */
  handlerUserId?: string
  reassignReason?: string
  /** 处理：根因+措施必填（不能只改状态） */
  rootCause?: string
  actionTaken?: string
  /** 复核意见；服务端约定：以 REJECT 开头视为驳回（回 PROCESSING） */
  reviewComment?: string
  /** 关闭硬前置：整改后发布的新版本 ID（U03） */
  fixedVersionId?: string
  /** 关闭决策变体（U02）：FIXED 缺省有效关闭（fixedVersionId 硬前置）/ REJECTED 无效关闭（免版本、closeReason 必填） */
  closeDecision?: 'FIXED' | 'REJECTED'
  /** 无效关闭理由（closeDecision=REJECTED 必填，服务端落 remark 留痕） */
  closeReason?: string
  /** 重开理由（必填） */
  reopenReason?: string
}

/** 处置时间线节点（GET /{issueId}/history；单轮重建：多轮细节见 note，无留痕环节 time/operator 为空） */
export interface EsopIssueHistoryNode {
  /** 节点码 REPORTED/ASSIGNED/REASSIGNED/PROCESSING/REVIEW/CLOSE/REOPEN */
  node?: string
  nodeName?: string
  /** 是否已发生（留痕字段有值即 true） */
  done?: boolean
  time?: string
  operatorId?: string
  /** 说明/理由（改派理由、复核意见、关闭/无效关闭理由、留痕缺口说明） */
  note?: string
}

/** CanResume 核验单项（三值：true 满足 / false 不满足 / null 无载体不可判定，reason 服务端注明） */
export interface EsopResumeCheckItem {
  key: string
  pass?: boolean | null
  reason?: string
}

/** CanResume 核验视图（POST /{issueId}/resume-check；放行动作仍走 /reopen + resume 权限） */
export interface EsopResumeCheckResult {
  issueId?: string
  issueStatus?: string
  subStatus?: string
  /** 关联执行当前状态（无关联执行为 null） */
  execStatus?: string
  items?: EsopResumeCheckItem[]
  /** 三值汇总：全真才 true；存在 false 即 false；无 false 但有 null 为 null（不得仅凭本视图放行） */
  canResume?: boolean | null
}

/** 异常分页列表（mes:esop:exception:list） */
export function listEsopIssue(query: EsopIssueQuery): Promise<TableDataInfo<MesEsopIssue>> {
  return request({ url: '/mes/esop/exception/list', method: 'get', params: query })
}

/** 异常详情（mes:esop:exception:list） */
export function getEsopIssue(issueId: string): Promise<AjaxResult<MesEsopIssue>> {
  return request({ url: '/mes/esop/exception/' + issueId, method: 'get' })
}

/** 处置时间线（mes:esop:exception:list；从实体留痕字段单轮重建，多轮细节以 note 说明为准 FE-T51） */
export function getEsopIssueHistory(issueId: string): Promise<AjaxResult<EsopIssueHistoryNode[]>> {
  return request({ url: '/mes/esop/exception/' + issueId + '/history', method: 'get' })
}

/** CanResume 四项核验（mes:esop:exception:resume；只读不写状态。无载体项 pass=null 如实返回，前端不得仅凭本视图自动放行） */
export function resumeCheckEsopIssue(issueId: string): Promise<AjaxResult<EsopResumeCheckResult>> {
  return request({ url: '/mes/esop/exception/' + issueId + '/resume-check', method: 'post' })
}

/** 登记（服务端同源判重：executionStepId+issueType+未关闭；发号 ESOP_ISSUE） */
export function registerEsopIssue(data: EsopIssueRegisterForm): Promise<AjaxResult<string>> {
  return request({ url: '/mes/esop/exception', method: 'post', data })
}

/** 分派/改派（改派须填理由，服务端留痕 reassignBy/Time） */
export function assignEsopIssue(data: EsopIssueActionForm): Promise<AjaxResult> {
  return request({ url: '/mes/esop/exception/assign', method: 'post', data })
}

/** 处理结果提交（rootCause+actionTaken 必填，ACKED/OPEN→FIXING/PROCESSING） */
export function processEsopIssue(data: EsopIssueActionForm): Promise<AjaxResult> {
  return request({ url: '/mes/esop/exception/process', method: 'post', data })
}

/** 专业复核（服务端硬校验：复核人≠处理人；REJECT 前缀驳回回 PROCESSING） */
export function reviewEsopIssue(data: EsopIssueActionForm): Promise<AjaxResult> {
  return request({ url: '/mes/esop/exception/review', method: 'post', data })
}

/** 关闭（FIXED 缺省：fixedVersionId 硬前置 + 子态 RESOLVED；REJECTED 无效关闭：免版本、closeReason 必填 U02/U03；resume 与 close 分权） */
export function closeEsopIssue(data: EsopIssueActionForm): Promise<AjaxResult> {
  return request({ url: '/mes/esop/exception/close', method: 'post', data })
}

/** 重开 / L1L2 阻断解除复核（仅 CLOSED 可重开；reopenCount+1 不修改原历史） */
export function reopenEsopIssue(data: EsopIssueActionForm): Promise<AjaxResult> {
  return request({ url: '/mes/esop/exception/reopen', method: 'post', data })
}
