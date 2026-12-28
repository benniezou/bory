import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'

// ==================== 类型（对齐后端 MesEsopApplicability / EsopRuleCheckVO / MesEsopMatchItemRule） ====================
// 雪花 ID 后端以字符串序列化（ToStringSerializer），前端一律按 string 处理，禁止 Number() 转换。

/** ESOP 适用规则行（mes_esop_applicability，行链不可变 Y10：编辑=revise 追加新行） */
export interface EsopRule {
  id?: string
  /** 规则编号（编码中心 ESOP_RULE 发号，只读；同 code 多行=行链） */
  applicabilityCode?: string
  /** 链内序号 */
  versionSeq?: number
  /** DRAFT/ACTIVE/INACTIVE/STALE（字典 mes_esop_rule_status） */
  ruleStatus?: string
  ruleName?: string
  /** 指向 SOP（Y08 必填：规则无指向即无意义） */
  sopId?: string
  /** 空=跟随 SOP 当前有效版本（Q6 采用值）；非空=绑死该版本 */
  sopVersionId?: string

  // ===== 12 维度条件（EXACT 时值非空、ANY 时值必须为空——CHECK 成对，Y05） =====
  productId?: string
  productMatchMode?: string
  /** 产品系列：一期无载体（FE-G12），UI 置灰恒 ANY */
  productSeriesId?: string
  productSeriesMatchMode?: string
  /** 产品类别：一期无载体（FE-G12），UI 置灰恒 ANY */
  productCategoryId?: string
  productCategoryMatchMode?: string
  /** 工序：一期文本锚点 seq+name（Y06，无工序主档） */
  operationSeq?: number
  operationName?: string
  operationMatchMode?: string
  /** 二期切 mes_operation_master 锚点 */
  operationId?: string
  bomVersion?: string
  bomMatchMode?: string
  /** 路线/路线版本：一期恒空恒 ANY 且控件置灰（Y04/M04） */
  routingId?: string
  routingVersionId?: string
  routingMatchMode?: string
  equipmentTypeCode?: string
  equipmentTypeMatchMode?: string
  equipmentCode?: string
  equipmentMatchMode?: string
  moldTypeCode?: string
  moldTypeMatchMode?: string
  /** 指定模具：二期载体（Y07），一期置灰 */
  moldId?: string
  moldMatchMode?: string
  workstationSiteId?: string
  workstationMatchMode?: string

  /** 生效区间起点（含） */
  effectiveTime?: string
  /** 生效区间终点（不含）；空=无预设结束（Y11 左闭右开） */
  expireTime?: string
  /** 仅同 SOP 同版本归并排序用（Y01/M09），不做跨 SOP 淘汰 */
  priority?: number
  /** 行链换版原因（revise 关旧建新必填，M11） */
  changeReason?: string
  /** 乐观锁 */
  version?: number
  createBy?: string
  gmtCreate?: string
  updateBy?: string
  gmtModified?: string
  remark?: string
}

/** 列表查询参数（GET /mes/esop/rule/list 以实体字段透传，另带分页） */
export interface EsopRuleQuery {
  pageNum?: number
  pageSize?: number
  applicabilityCode?: string
  ruleName?: string
  ruleStatus?: string
  sopId?: string
  productId?: string
  operationSeq?: number
  operationName?: string
  equipmentCode?: string
  moldTypeCode?: string
}

/** 发布前静态预检结果（EsopRuleCheckVO；Y12 静态预检 ≠ 运行时判定，首期 OBSERVE） */
export interface EsopRuleCheckResult {
  pass?: boolean
  /** 阻断项（存在则 publish 被服务端拒绝） */
  errors?: string[]
  /** 观察项（不阻断，进解释） */
  warnings?: string[]
}

/** 规则历史命中引用（mes_esop_match_item_rule 追加引用，M12 解释不重查当前规则） */
export interface EsopRuleHitRef {
  id?: string
  matchItemId?: string
  applicabilityId?: string
  applicabilityCode?: string
  isPrimary?: number
  rulePriority?: number
  specificityScore?: number
  ruleSnapshot?: string
  snapshotHash?: string
  snapshotSchemaVersion?: string
  snapshotTime?: string
}

/** SOP 主档精简选项（跨模块只读引用，复用 GET /sop/standard/list） */
export interface SopOption {
  id?: string
  sopCode?: string
  sopName?: string
  /** 主档状态（与版本状态分列，不得互推） */
  status?: string
  /** 1=安全类 SOP（缺失须单独告警，非豁免） */
  safetyFlag?: number
  /** SOP 当前有效版本 ID（跟随策略展示用） */
  currentEffectiveVersionId?: string
}

/** SOP 版本精简选项（复用 GET /sop/standard/{id}/versions） */
export interface SopVersionOption {
  id?: string
  sopId?: string
  versionNo?: string
  /** DRAFT/REVIEWING/SCHEDULED/EFFECTIVE/SUSPENDED/SUPERSEDED/RETIRED */
  versionStatus?: string
  effectiveTime?: string
  expireTime?: string
}

// ==================== 接口（权限码以 MesEsopRuleController 为准） ====================

/** 规则分页列表（mes:esop:rule:list） */
export function listRule(query: EsopRuleQuery): Promise<TableDataInfo<EsopRule>> {
  return request({ url: '/mes/esop/rule/list', method: 'get', params: query })
}

/** 规则详情（mes:esop:rule:query） */
export function getRule(ruleId: string): Promise<AjaxResult<EsopRule>> {
  return request({ url: '/mes/esop/rule/' + ruleId, method: 'get' })
}

/** 新建规则：发号 ESOP_RULE、初始 DRAFT、versionSeq=1（mes:esop:rule:add） */
export function addRule(data: EsopRule): Promise<AjaxResult<string>> {
  return request({ url: '/mes/esop/rule', method: 'post', data })
}

/** 修订=关旧行+追加新 DRAFT 行（同事务、区间不重叠；行链不可变，无原位更新端点）（mes:esop:rule:edit） */
export function reviseRule(baseRuleId: string, changes: EsopRule): Promise<AjaxResult<string>> {
  return request({ url: '/mes/esop/rule/' + baseRuleId, method: 'put', data: changes })
}

/** 发布前静态预检（mes:esop:rule:check） */
export function checkRule(ruleId: string): Promise<AjaxResult<EsopRuleCheckResult>> {
  return request({ url: '/mes/esop/rule/' + ruleId + '/check', method: 'post' })
}

/** 发布（DRAFT→ACTIVE，关旧建新链路的服务端动作）（mes:esop:rule:publish） */
export function publishRule(ruleId: string): Promise<AjaxResult> {
  return request({ url: '/mes/esop/rule/' + ruleId + '/publish', method: 'post' })
}

/** 停用（ACTIVE→INACTIVE，关区间）（mes:esop:rule:disable） */
export function disableRule(ruleId: string): Promise<AjaxResult> {
  return request({ url: '/mes/esop/rule/' + ruleId + '/disable', method: 'post' })
}

/** 行链版本历史：同 applicabilityCode 全版本（FE-02 §八路径；非独立版本表 Y10）（mes:esop:rule:version） */
export function listRuleVersions(applicabilityCode: string): Promise<AjaxResult<EsopRule[]>> {
  return request({ url: '/mes/esop/rule/' + encodeURIComponent(applicabilityCode) + '/versions', method: 'get' })
}

/** 规则历史命中反查（match_item_rule 追加引用，只读）（mes:esop:rule:query） */
export function listRuleHits(ruleId: string): Promise<AjaxResult<EsopRuleHitRef[]>> {
  return request({ url: '/mes/esop/rule/' + ruleId + '/hits', method: 'get' })
}

// ==================== 跨模块只读引用（SOP 选择，Y08 规则必须指向具体 SOP） ====================

/** SOP 主档下拉（复用 bory-sop GET /sop/standard/list，权限 sop:standard:list 或 FE-02 页面别名 mes:esop:rule:list；仅取选择所需字段） */
export function listSopOptions(query?: {
  pageNum?: number
  pageSize?: number
  sopCode?: string
  sopName?: string
  status?: string
}): Promise<TableDataInfo<SopOption>> {
  return request({ url: '/sop/standard/list', method: 'get', params: { pageSize: 200, ...query } })
}

/** 某 SOP 的版本列表（复用 GET /sop/standard/{id}/versions，权限 sop:standard:list 或 mes:esop:rule:list；绑定版本策略时选择，仅 EFFECTIVE 可作有效指向） */
export function listSopVersions(sopId: string): Promise<AjaxResult<SopVersionOption[]>> {
  return request({ url: '/sop/standard/' + sopId + '/versions', method: 'get' })
}

/** 单个 SOP 主档（复用 GET /sop/standard/{id}，权限 sop:standard:query 或 mes:esop:rule:list；编辑回显时补全名称） */
export function getSopOption(sopId: string): Promise<AjaxResult<SopOption>> {
  return request({ url: '/sop/standard/' + sopId, method: 'get' })
}
