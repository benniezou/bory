/**
 * 统一业务编码引擎 —— 类型定义
 * 与后端 bory-system/com.bory.system.number 的实体/DTO/枚举一一对应。
 */

/** 编码规则（sys_number_rule） */
export interface SysNumberRule {
  id?: string;
  ruleCode: string;
  ruleName: string;
  businessType: string;
  version?: number;
  priority: number;
  /** 适用条件 JSON 字符串：{"operator":"AND","conditions":[{"field":"purchaseType","operator":"EQ","value":"RAW"}]} */
  conditionConfig?: string;
  /** NEVER / DAILY / MONTHLY / YEARLY */
  resetType: string;
  /** GLOBAL / COMPANY / SITE / CATEGORY / CUSTOM */
  sequenceScope: string;
  /** 自定义流水范围字段 JSON：{"fields":["companyCode","purchaseType"]} */
  scopeFields?: string;
  sequenceStart: number;
  sequenceStep: number;
  sequenceLength: number;
  sequenceMax?: number | null;
  /** ERROR / EXPAND */
  overflowPolicy: string;
  effectiveTime?: string | null;
  expireTime?: string | null;
  /** 0 草稿 / 1 启用 / 2 停用 */
  status?: number;
  remark?: string;
  createTime?: string;
  updateTime?: string;
}

/** 规则片段（sys_number_rule_segment） */
export interface SysNumberRuleSegment {
  id?: string;
  ruleId?: string;
  segmentCode: string;
  segmentName: string;
  /** FIXED / SEPARATOR / DATE / COMPANY / SITE / DEPARTMENT / CATEGORY / FIELD / MAPPING / SEQUENCE */
  segmentType: string;
  segmentValue?: string | null;
  sourceField?: string | null;
  formatPattern?: string | null;
  /** 映射字典 JSON：{"RAW":"RAW","EQUIPMENT":"EQP"} */
  mappingConfig?: string | null;
  segmentOrder: number;
  enabled: number;
  remark?: string;
}

/** 规则保存/校验请求体（rule + segments） */
export interface NumberRuleDesign {
  rule: SysNumberRule;
  segments: SysNumberRuleSegment[];
}

/** 预览请求：设计器预览带 rule+segments；已保存规则预览只带 ruleCode */
export interface NumberPreviewRequest {
  ruleCode?: string;
  rule?: SysNumberRule;
  segments?: SysNumberRuleSegment[];
  context?: Record<string, unknown>;
}

/** 生成日志（sys_number_log） */
export interface SysNumberLog {
  id?: string;
  ruleId: string;
  ruleCode: string;
  ruleVersion: number;
  businessType: string;
  businessId?: string | null;
  businessCode: string;
  sequenceValue?: number | null;
  sequenceKey?: string | null;
  periodKey?: string | null;
  contextSnapshot?: string | null;
  createTime?: string;
}

/** 业务字段目录项 */
export interface NumberFieldOption {
  field: string;
  label: string;
  description?: string;
  /** 是否可用于条件匹配 */
  conditionField: boolean;
  /** 是否可用于流水范围 */
  scopeField: boolean;
}

/** 通用枚举项（片段类型 / 日期格式 / 重置周期 / 流水范围 / 规则状态） */
export interface NumberOption {
  code?: string;
  value?: string;
  label: string;
  description?: string;
}

/** 条件配置结构（前端组织 conditionConfig 时使用） */
export interface NumberCondition {
  field: string;
  operator: 'EQ' | 'NE' | 'IN' | 'NOT_IN' | 'IS_NULL' | 'NOT_NULL';
  value?: unknown;
}

export interface NumberConditionConfig {
  operator: 'AND';
  conditions: NumberCondition[];
}

/** 统计结果（GET /log/statistics） */
export interface NumberLogStat {
  businessType: string;
  ruleCode?: string;
  total: number;
}

/** 规则状态常量（与后端 NumberRuleStatus 一致） */
export const RULE_STATUS = {
  DRAFT: 0,
  ENABLED: 1,
  DISABLED: 2
} as const;
