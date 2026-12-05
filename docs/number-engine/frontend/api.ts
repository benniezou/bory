/**
 * 统一业务编码引擎 —— API 封装
 * 依赖 RuoYi-Vue3 前端工程的 utils/request（axios 实例，自动带 token 与错误提示）。
 * 接入：把本文件放到 src/api/system/number.ts（或同层目录），页面中 import 使用。
 */
import request from '@/utils/request';
import type {
  NumberLogStat,
  NumberOption,
  NumberPreviewRequest,
  NumberRuleDesign,
  NumberFieldOption,
  SysNumberLog,
  SysNumberRule,
  SysNumberRuleSegment
} from './types';

// ---------------------------------------------------------------------------
// 规则管理
// ---------------------------------------------------------------------------

/** 规则分页查询 */
export function listRule(params: Record<string, unknown>) {
  return request({
    url: '/system/number/rule/list',
    method: 'get',
    params
  });
}

/** 规则详情（返回 data 为 rule，segments 在 data.segments） */
export function getRule(id: string) {
  return request({
    url: `/system/number/rule/${id}`,
    method: 'get'
  });
}

/** 规则版本列表 */
export function listVersions(ruleCode: string) {
  return request({
    url: `/system/number/rule/versions/${ruleCode}`,
    method: 'get'
  });
}

/** 片段列表 */
export function listSegments(ruleId: string) {
  return request({
    url: `/system/number/rule/segments/${ruleId}`,
    method: 'get'
  });
}

/** 新增草稿 */
export function addRule(data: NumberRuleDesign) {
  return request({
    url: '/system/number/rule',
    method: 'post',
    data
  });
}

/** 修改草稿（仅 status=0） */
export function updateRule(data: NumberRuleDesign) {
  return request({
    url: '/system/number/rule',
    method: 'put',
    data
  });
}

/** 删除草稿（逻辑删除） */
export function delRule(id: string) {
  return request({
    url: `/system/number/rule/${id}`,
    method: 'delete'
  });
}

/** 复制为新版本草稿，返回新规则 id */
export function copyRule(id: string) {
  return request({
    url: `/system/number/rule/copy/${id}`,
    method: 'post'
  });
}

/** 校验规则（不落库） */
export function validateRule(data: NumberRuleDesign) {
  return request({
    url: '/system/number/rule/validate',
    method: 'post',
    data
  });
}

/** 编码预览（不消耗流水） */
export function previewNumber(data: NumberPreviewRequest) {
  return request({
    url: '/system/number/rule/preview',
    method: 'post',
    data
  });
}

/** 发布草稿（启用并停用同族旧版本） */
export function publishRule(id: string) {
  return request({
    url: `/system/number/rule/publish/${id}`,
    method: 'post'
  });
}

/** 停用启用中的规则 */
export function disableRule(id: string) {
  return request({
    url: `/system/number/rule/disable/${id}`,
    method: 'post'
  });
}

// ---------------------------------------------------------------------------
// 生成日志
// ---------------------------------------------------------------------------

/** 日志分页（支持 businessType / ruleCode / businessCode / beginTime / endTime） */
export function listLog(params: Record<string, unknown>) {
  return request({
    url: '/system/number/log/list',
    method: 'get',
    params
  });
}

/** 日志详情 */
export function getLog(id: string) {
  return request({
    url: `/system/number/log/${id}`,
    method: 'get'
  });
}

/** 按业务查编码历史 */
export function listLogByBusiness(businessType: string, businessId: string) {
  return request({
    url: `/system/number/log/business/${businessType}/${businessId}`,
    method: 'get'
  });
}

/** 生成统计 */
export function getLogStatistics(params?: Record<string, unknown>) {
  return request<NumberLogStat[]>({
    url: '/system/number/log/statistics',
    method: 'get',
    params
  });
}

// ---------------------------------------------------------------------------
// 字段目录与枚举（只读，前端所有下拉的唯一来源）
// ---------------------------------------------------------------------------

/** 业务可用字段 */
export function listFields(businessType?: string) {
  return request<NumberFieldOption[]>({
    url: '/system/number/field/list',
    method: 'get',
    params: { businessType }
  });
}

/** 有哪些业务类型（从字段目录聚合） */
export function listBusinessTypes() {
  return request<NumberOption[]>({
    url: '/system/number/field/business',
    method: 'get'
  });
}

/** 片段类型 */
export function getSegmentTypes() {
  return request<NumberOption[]>({
    url: '/system/number/field/segment-types',
    method: 'get'
  });
}

/** 日期格式 */
export function getDateFormats() {
  return request<NumberOption[]>({
    url: '/system/number/field/date-formats',
    method: 'get'
  });
}

/** 重置周期 */
export function getResetTypes() {
  return request<NumberOption[]>({
    url: '/system/number/field/reset-types',
    method: 'get'
  });
}

/** 流水范围 */
export function getSequenceScopes() {
  return request<NumberOption[]>({
    url: '/system/number/field/sequence-scopes',
    method: 'get'
  });
}

/** 规则状态 */
export function getRuleStatuses() {
  return request<NumberOption[]>({
    url: '/system/number/field/rule-statuses',
    method: 'get'
  });
}

// 说明：预览/生成的语义边界
// - previewNumber 仅模拟，不消耗流水、不写日志，可频繁调用；
// - 正式生成 generate 不经 HTTP 暴露，只能由业务服务端调用，前端无对应接口。
export type { SysNumberLog, SysNumberRule, SysNumberRuleSegment };
