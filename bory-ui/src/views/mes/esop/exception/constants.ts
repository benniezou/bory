/**
 * FE-06 异常处理中心静态口径（对齐设计稿 §一/§二/§四/§五/§六/§八）
 *
 * 纪律：
 * - U01：九类来源中仅 SOP 文件缺陷三类落 mes_esop_issue；其余为"引用跳转"，不复制专业处置内容。
 * - FE-G52：SOP 二级分类 → issue_type 四值映射显式定义，禁止前端自猜。
 * - U06：三族分策（匹配类 OBSERVE / 执行类按门禁 / 安全类立即阻断）写在这里仅供展示口径，
 *   实际阻断行为由后端规则决定，不由前端判断。
 * - U08：严重程度与处理权限正交——本文件不为任何等级配置动作权限。
 */
import type { EsopIssueSubStatus, EsopIssueType } from '@/api/mes/esop/issue'

/** 流转动作模式（详情抽屉与动作弹窗共用；close=FIXED 有效关闭，closeRejected=REJECTED 无效关闭） */
export type EsopActionMode = 'assign' | 'process' | 'review' | 'close' | 'closeRejected' | 'reopen'

/** 九类来源 × 15 项二级分类（§二全量保留） */
export interface EsopSourceCategory {
  /** 一级来源 */
  family: string
  /** 二级分类编码 */
  code: string
  /** 二级分类名称 */
  name: string
  /** 默认严重程度（仅默认展示，不推导权限，U08） */
  defaultSeverity: 'HIGH' | 'MEDIUM' | 'LOW'
  /** 专业归口 */
  owner: string
  /** 承载：ISSUE=落 mes_esop_issue；REF=专业单据引用跳转（不落本表，U01） */
  carrier: 'ISSUE' | 'REF'
  /** carrier=ISSUE 时映射到的 issue_type 四值（FE-G52 显式映射） */
  issueType?: EsopIssueType
  /** carrier=REF 时的目标模块（前端占位路由，待各专业页面落地） */
  refModule?: string
}

export const ESOP_SOURCE_CATEGORIES: EsopSourceCategory[] = [
  { family: 'SOP', code: 'SOP_MISSING', name: 'SOP 缺失', defaultSeverity: 'HIGH', owner: '技术/工艺', carrier: 'ISSUE', issueType: 'MISSING_STEP' },
  { family: 'SOP', code: 'SOP_NOT_APPLICABLE', name: 'SOP 不适用', defaultSeverity: 'HIGH', owner: '技术/工艺', carrier: 'ISSUE', issueType: 'NOT_MATCH_REALITY' },
  { family: 'SOP', code: 'SOP_CONTENT_ERROR', name: 'SOP 内容错误', defaultSeverity: 'HIGH', owner: '技术/工艺', carrier: 'ISSUE', issueType: 'CONTENT_ERROR' },
  { family: 'MATCH', code: 'MATCH_CONFLICT', name: '匹配规则冲突', defaultSeverity: 'HIGH', owner: 'ESOP 规则管理', carrier: 'REF', refModule: 'ESOP 规则配置（FE-02）' },
  { family: 'MATCH', code: 'MATCH_NO_RESULT', name: '匹配无结果', defaultSeverity: 'HIGH', owner: 'ESOP 规则管理', carrier: 'REF', refModule: 'ESOP 规则配置（FE-02）' },
  { family: 'MATCH', code: 'SOP_VERSION_INVALID', name: 'SOP 版本失效', defaultSeverity: 'HIGH', owner: 'ESOP 规则管理', carrier: 'REF', refModule: 'SOP 版本管理（FE-01）' },
  { family: 'PARAMETER', code: 'PARAMETER_OUT_OF_RANGE', name: '参数超限', defaultSeverity: 'HIGH', owner: '质量/工艺', carrier: 'REF', refModule: 'QMS 不合格/工艺处置' },
  { family: 'PARAMETER', code: 'PARAMETER_MISSING', name: '参数缺失', defaultSeverity: 'MEDIUM', owner: '质量/工艺', carrier: 'REF', refModule: 'QMS 不合格/工艺处置' },
  { family: 'EQUIPMENT', code: 'EQUIPMENT_ABNORMAL', name: '设备异常', defaultSeverity: 'HIGH', owner: '设备管理', carrier: 'REF', refModule: 'EAM 维修单' },
  { family: 'MOLD', code: 'MOLD_ABNORMAL', name: '模具异常', defaultSeverity: 'HIGH', owner: 'EAM/模具维修', carrier: 'REF', refModule: 'EAM 模具维修单' },
  { family: 'SAFETY', code: 'SAFETY_RISK', name: '安全异常', defaultSeverity: 'HIGH', owner: '安全责任部门', carrier: 'REF', refModule: '安全专业单据' },
  { family: 'EXECUTION', code: 'STEP_EXECUTION_FAILED', name: '步骤执行失败', defaultSeverity: 'MEDIUM', owner: '技术/工艺', carrier: 'REF', refModule: 'MES 执行（FE-05）' },
  { family: 'EVIDENCE', code: 'EVIDENCE_MISSING', name: '证据缺失', defaultSeverity: 'MEDIUM', owner: '质量', carrier: 'REF', refModule: 'DMS 证据引用' },
  { family: 'SYSTEM', code: 'NETWORK_EXCEPTION', name: '网络异常', defaultSeverity: 'MEDIUM', owner: '信息部门', carrier: 'REF', refModule: '运维工单' },
  { family: 'SYSTEM', code: 'DATA_SYNC_FAILURE', name: '数据同步失败', defaultSeverity: 'HIGH', owner: '信息部门', carrier: 'REF', refModule: '运维工单' },
]

/** 一级来源族清单（筛选器/表单分组用） */
export const ESOP_SOURCE_FAMILIES = ['SOP', 'MATCH', 'PARAMETER', 'EQUIPMENT', 'MOLD', 'SAFETY', 'EXECUTION', 'EVIDENCE', 'SYSTEM']

/** 主状态四态 × 子状态九态映射矩阵（§四，U02：九态为子状态，主状态收敛四态） */
export const SUB_TO_MAIN: Record<EsopIssueSubStatus, string> = {
  REPORTED: 'OPEN',
  PENDING_ASSIGNMENT: 'OPEN',
  ASSIGNED: 'ACKED',
  PROCESSING: 'FIXING',
  PENDING_REVIEW: 'FIXING',
  RESOLVED: 'FIXING',
  PENDING_RESUME: 'FIXING',
  REJECTED: 'CLOSED',
  REOPENED: 'OPEN',
  // 服务端 close 动作将子态置 CLOSED（字典九态之外的兜底值）
  CLOSED: 'CLOSED',
}

/** 主状态 → 可选子状态（筛选矩阵渲染，行=主状态） */
export const MAIN_STATUS_FILTER_MATRIX: { main: string; mainLabel: string; subs: EsopIssueSubStatus[] }[] = [
  { main: 'OPEN', mainLabel: '待受理', subs: ['REPORTED', 'PENDING_ASSIGNMENT', 'REOPENED'] },
  { main: 'ACKED', mainLabel: '已受理', subs: ['ASSIGNED'] },
  { main: 'FIXING', mainLabel: '处理中', subs: ['PROCESSING', 'PENDING_REVIEW', 'RESOLVED', 'PENDING_RESUME'] },
  { main: 'CLOSED', mainLabel: '已关闭', subs: ['CLOSED', 'REJECTED'] },
]

/** 八行专业责任分派矩阵（§六全量保留；仅展示口径，实际分派以后端数据为准） */
export const DISPATCH_MATRIX: { category: string; dept: string; resumeConfirm: string }[] = [
  { category: 'SOP 内容错误', dept: '技术 / 工艺', resumeConfirm: '技术授权人员' },
  { category: 'SOP 缺失', dept: '技术 / 工艺', resumeConfirm: '新版本批准发布后' },
  { category: '匹配规则错误', dept: 'ESOP 管理责任人', resumeConfirm: '规则验证及发布' },
  { category: '参数异常', dept: '质量 / 工艺', resumeConfirm: '对应专业授权人员' },
  { category: '设备异常', dept: '设备管理', resumeConfirm: '设备专业人员' },
  { category: '模具异常', dept: 'EAM / 模具维修', resumeConfirm: 'EAM 专业验收' },
  { category: '安全异常', dept: '安全责任部门', resumeConfirm: '安全专业授权人员' },
  { category: '网络 / 同步异常', dept: '信息部门', resumeConfirm: '数据一致性校验' },
]

/** 四级阻断 × 三族分策（§五） */
export const BLOCKING_LEVELS: {
  level: 'L1' | 'L2' | 'L3' | 'L4'
  scope: string
  example: string
  impact: string
  supported: boolean
}[] = [
  { level: 'L1', scope: '当前步骤', example: '一般参数缺失', impact: '本执行单', supported: true },
  { level: 'L2', scope: '当前作业', example: '作业指导书不适用', impact: '本执行单', supported: true },
  { level: 'L3', scope: '指定设备或模具', example: '设备 / 模具异常', impact: '跨工单（同设备其他作业）', supported: false },
  { level: 'L4', scope: '指定生产范围', example: '严重安全 / 质量风险', impact: '跨工单跨设备', supported: false },
]

/** 三族分策（U06/M13：OBSERVE 只约束匹配类，安全类立即阻断不受豁免） */
export const FAMILY_POLICIES: { family: string; policy: string; basis: string }[] = [
  { family: '匹配类（MATCH_* / 版本失效）', policy: 'OBSERVE：提示追踪，不阻断生产', basis: 'M13 首期策略' },
  { family: '执行类（参数超限 / 证据缺失 / 步骤失败）', policy: '按门禁规则阻断该步骤或作业', basis: 'FE-05 CanFinish' },
  { family: '安全类（SAFETY_RISK）', policy: '立即阻断，不受 OBSERVE 豁免', basis: 'C05 缺失≠豁免 + 专业否决' },
]

/** CanResume 四项（§八公式；POST /{issueId}/resume-check 已上线，单项三值如实渲染，pass=null 为无载体不可判定） */
export const CAN_RESUME_ITEMS: { key: string; name: string; desc: string }[] = [
  { key: 'professionalApproved', name: 'ProfessionalApproved', desc: '对应专业负责人确认处理结果；SOP_MISSING/CONTENT_ERROR 以整改后新版本已发布为准（U03 同链）' },
  { key: 'requiredEvidenceComplete', name: 'RequiredEvidenceComplete', desc: '必需处理证据已完成（证据走 DMS 引用，不复制）' },
  { key: 'blockingConditionsCleared', name: 'BlockingConditionsCleared', desc: '原有阻断条件全部解除（L1/L2 现场控制；L3/L4 跨域门禁待 FE-G49 载体）' },
  { key: 'contextRevalidated', name: 'ContextRevalidated', desc: '重新校验订单/工序/设备/模具/工位；SOP 版本变化须重新匹配生成新快照，不覆盖旧快照（U11）' },
]

/** 恢复/关闭分权说明（U10：处理完成 ≠ 允许恢复） */
export const RESUME_CLOSE_NOTE =
  'resume 与 close 分权：复核通过（RESOLVED）只代表处理完成；解除阻断放行生产须独立 resume 核验，关闭须另行挂整改后新版本 ID。' +
  '生产协调可催办，不得替代技术/质量/设备/安全专业的风险解除确认（U09）。'

/** 同源幂等键说明（U07/FE-G51：服务端按 执行步骤+类型+未关闭 判重） */
export const IDEMPOTENT_KEY_NOTE =
  '同源重复上报幂等键：执行步骤ID + 异常类型 + 未关闭状态。同一组合已存在未关闭异常时服务端拒绝重复登记并回显原异常编号；关闭后允许再报（重开建新记录并关联原异常）。'

/** SOP 类默认处理人口径（U04） */
export const DEFAULT_HANDLER_NOTE =
  '默认处理人应取 sop_master.owner_user_id（SOP 责任人）。列表/详情 VO 已回填 ownerUserId（登记时跨域只读快照）：' +
  '分派弹窗默认预填该责任人，可改选他人；改派仍须留痕理由。'
