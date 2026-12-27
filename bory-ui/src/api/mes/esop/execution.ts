/**
 * FE-05 作业步骤执行接口封装（对应后端 MesEsopExecutionController，/mes/esop/execution）
 *
 * 分权纪律：
 * - execution:submit   常规动作 START/SUBMIT（结果仅 PASS/PARTIAL/FAIL；服务端拒绝 WARN_ACK/SKIP）
 * - execution:ack-authorize  授权放行 WARN_ACK / 跳过 SKIP 必须走 /step/authorize（suspend/abort 同权）
 * - execution:list     进度与步骤查询
 *
 * 铁律：执行记录只读挂报工（report_id+operation_seq），任何操作不回写产量。
 */
import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'

// ---------------- 类型（ID 均为 string，后端 ToStringSerializer） ----------------

/** 执行主记录（mes_esop_execution；exec_status 四值） */
export interface MesEsopExecution {
  id?: string
  /** Q7 可空留痕（补录行无匹配项） */
  matchItemId?: string
  employeeId?: string
  reportId?: string
  operationSeq?: number
  sopId?: string
  /** 冻结的实际使用版本 */
  sopVersionId?: string
  workstationSiteId?: string
  equipmentCode?: string
  moldId?: string
  /** IN_PROGRESS/COMPLETED/ABORTED/SUSPENDED */
  execStatus?: string
  startTime?: string
  completeTime?: string
  /** 完成率：分母取快照锁定版本的必需步骤（V09，换版不改历史分母） */
  completionRate?: number
  stepSnapshotHash?: string
  /** WORKSTATION/MANUAL_SUPPLEMENT 等 */
  contextSource?: string
  version?: number
  createTime?: string
}

/** 执行步骤（mes_esop_execution_step；进度轴与结果轴两轴并存不合并，FE-05 V01） */
export interface MesEsopExecutionStep {
  id?: string
  executionId?: string
  /** 冻结版本的 sop_step.id */
  sopStepId?: string
  stepNo?: number
  /** 进度轴：PENDING/IN_PROGRESS/SUBMITTED（表达"做到哪了"） */
  progressStatus?: string
  /** 结果轴：PASS/PARTIAL/WARN_ACK/FAIL/SKIPPED（表达"结果如何裁决"） */
  resultStatus?: string
  skipReason?: string
  /** 授权放行留痕（WARN_ACK 由 authorize 端点写入） */
  warnAckBy?: string
  warnAckTime?: string
  warnAckReason?: string
  // ---- 参数（闭区间 L≤x≤U 后端终判，前端只展示范围不判定） ----
  paramCode?: string
  /** 最终实测值（原始多次值在追加明细 mes_esop_execution_step_detail） */
  measuredValue?: string
  unit?: string
  /** PASS/FAIL（后端终判） */
  paramCheckResult?: string
  operatorId?: string
  startTime?: string
  finishTime?: string
  stepSnapshotHash?: string
  /** 必需步骤标记（完成率分母成员；非必需不进分母） */
  requiredFlag?: number
  version?: number
  createTime?: string
  remark?: string
}

/** 执行进度（EsopExecutionProgressVO；完成率与 CanFinish 正交——100% 但安全关键异常未解除仍不可完成） */
export interface EsopExecutionProgress {
  executionId?: string
  execStatus?: string
  sopId?: string
  sopVersionId?: string
  completionRate?: number
  requiredStepTotal?: number
  requiredStepDone?: number
  stepTotal?: number
  stepDone?: number
  /** 安全关键未完成数（>0 时 canFinish=false） */
  safetyPendingCount?: number
  /** 必需证据缺口数（证据缺失不得置 PASS） */
  evidencePendingCount?: number
  canFinish?: boolean
  blockedReason?: string
  execution?: MesEsopExecution
  steps?: MesEsopExecutionStep[]
}

/** 步骤提交载荷（EsopStepSubmitDTO；每次提交追加明细，主行只留最终裁决，H04 原始值不覆盖） */
export interface EsopStepSubmit {
  executionStepId: string
  /** START（进入 IN_PROGRESS）/ SUBMIT（最终裁决）/ SKIP（仅非安全关键，须授权端点） */
  action: string
  /** 实测值（字符串提交，后端按精度原值判定） */
  measuredValue?: string
  /** 常规端点仅 PASS/PARTIAL/FAIL；WARN_ACK/SKIP 走 authorize */
  resultStatus?: string
  skipReason?: string
  /** confirm_required 步骤须 true；警告确认放行结果轴记 WARN_ACK */
  confirmFlag?: boolean
  warnAckReason?: string
  /** 随提交关联的证据 id（可空，可后补） */
  evidenceId?: string
  /** 阅读时长秒（must_read 步骤累计，可空） */
  readingSeconds?: number
  /** 采集/提交时刻（缺省服务端当前时间）yyyy-MM-dd HH:mm:ss */
  submittedAt?: string
}

/** 步骤追加式提交明细（mes_esop_execution_step_detail；一步全部提交按时间升序，原始值不覆盖 H04） */
export interface MesEsopExecutionStepDetail {
  id?: string
  executionStepId?: string
  /** 第几次提交（1..n 追加） */
  submissionNo?: number
  /** 当次实测值（原值留存） */
  measuredValue?: string
  unit?: string
  /** 当次参数校验结果 PASS/FAIL（后端终判） */
  paramCheckResult?: string
  /** 当次结果轴（PASS/PARTIAL/WARN_ACK/FAIL/SKIPPED/START 留痕） */
  resultStatus?: string
  operatorId?: string
  submittedAt?: string
  /** 随提交关联的证据 id */
  evidenceId?: string
  version?: number
  createTime?: string
}

export interface EsopExecutionQuery {
  pageNum?: number
  pageSize?: number
  reportId?: string
  employeeId?: string
  sopId?: string
  execStatus?: string
}

// ---------------- 接口 ----------------

/** 从选中候选开执行（步骤按版本快照冻结；uk(match_item_id, employee_id) 天然幂等，重开返回既有执行） */
export function openEsopExecution(matchItemId: string, employeeId: string): Promise<AjaxResult<MesEsopExecution>> {
  return request({ url: '/mes/esop/execution/open', method: 'post', params: { matchItemId, employeeId } })
}

/** 执行进度（只展示后端算出的进度，前端不自算，W13） */
export function getEsopExecutionProgress(executionId: string): Promise<AjaxResult<EsopExecutionProgress>> {
  return request({ url: '/mes/esop/execution/' + executionId, method: 'get' })
}

/** 执行分页列表 */
export function listEsopExecution(query: EsopExecutionQuery): Promise<TableDataInfo<MesEsopExecution>> {
  return request({ url: '/mes/esop/execution/list', method: 'get', params: query })
}

/** 步骤清单（两轴状态 + 参数 + 授权留痕） */
export function listExecutionSteps(executionId: string): Promise<AjaxResult<MesEsopExecutionStep[]>> {
  return request({ url: '/mes/esop/execution/' + executionId + '/steps', method: 'get' })
}

/** 步骤追加式提交明细时间线（FE-07 K01/H04：只读，复用 execution:list 权限；步骤不属于该执行即拒绝） */
export function listStepSubmits(executionId: string, stepId: string): Promise<AjaxResult<MesEsopExecutionStepDetail[]>> {
  return request({ url: '/mes/esop/execution/' + executionId + '/steps/' + stepId + '/submits', method: 'get' })
}

/** 常规步骤提交（START/SUBMIT；携带 WARN_ACK/SKIP 会被服务端拒绝并提示走 authorize） */
export function submitExecutionStep(data: EsopStepSubmit): Promise<AjaxResult<MesEsopExecutionStep>> {
  return request({ url: '/mes/esop/execution/step/submit', method: 'post', data })
}

/** 授权放行（WARN_ACK）/ 授权跳过（SKIP→SKIPPED）；专业归口分权，安全关键步骤服务端二次拒绝 */
export function authorizeExecutionStep(data: EsopStepSubmit): Promise<AjaxResult<MesEsopExecutionStep>> {
  return request({ url: '/mes/esop/execution/step/authorize', method: 'post', data })
}

/** 完成判定（必需步骤全完成 + 安全关键正交否决通过；后端确认，前端不自算合格） */
export function finishEsopExecution(executionId: string): Promise<AjaxResult<MesEsopExecution>> {
  return request({ url: '/mes/esop/execution/' + executionId + '/finish', method: 'post' })
}

/** 挂起（对应异常场景：设备/模具异常暂停，主记录 SUSPENDED） */
export function suspendEsopExecution(executionId: string, reason?: string): Promise<AjaxResult> {
  return request({ url: '/mes/esop/execution/' + executionId + '/suspend', method: 'post', params: { reason } })
}

/** 恢复执行 */
export function resumeEsopExecution(executionId: string): Promise<AjaxResult> {
  return request({ url: '/mes/esop/execution/' + executionId + '/resume', method: 'post' })
}

/** 终止执行 */
export function abortEsopExecution(executionId: string, reason?: string): Promise<AjaxResult> {
  return request({ url: '/mes/esop/execution/' + executionId + '/abort', method: 'post', params: { reason } })
}
