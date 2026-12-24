import type { LabeledOption, TagType } from '../site/shared'
import { trimToUndefined, upperOrUndefined } from '../site/shared'

export type { TagType }
export { trimToUndefined, upperOrUndefined }

export const sourceTypeOptions: LabeledOption[] = [
  { label: '供应商自有', value: 'SUPPLIER_SELF' },
  { label: '第三方制造商', value: 'THIRD_PARTY_MANUFACTURER' },
  { label: '授权制造商', value: 'AUTHORIZED_MANUFACTURER' },
  { label: '其他', value: 'OTHER' },
]

export const verificationStatusOptions: LabeledOption[] = [
  { label: '未验证', value: 'UNVERIFIED', tagType: 'info' },
  { label: '验证中', value: 'PENDING', tagType: 'warning' },
  { label: '已验证', value: 'VERIFIED', tagType: 'success' },
  { label: '已驳回', value: 'REJECTED', tagType: 'danger' },
]

export const cooperationStatusOptions: LabeledOption[] = [
  { label: '待合作', value: 'PENDING', tagType: 'info' },
  { label: '生效', value: 'ACTIVE', tagType: 'success' },
  { label: '暂停', value: 'SUSPENDED', tagType: 'warning' },
  { label: '已终止', value: 'TERMINATED', tagType: 'danger' },
]

export const sourceCreateCooperationOptions: LabeledOption[] = [
  { label: '待合作', value: 'PENDING', tagType: 'info' },
  { label: '生效', value: 'ACTIVE', tagType: 'success' },
]

export const relationshipTypeOptions: LabeledOption[] = [
  { label: '自主生产', value: 'SELF_MANUFACTURING' },
  { label: '授权经销', value: 'AUTHORIZED_DISTRIBUTION' },
  { label: '委托加工', value: 'CONTRACT_MANUFACTURING' },
  { label: '采购来源', value: 'PROCUREMENT_SOURCE' },
  { label: '其他', value: 'OTHER' },
]

export const relationshipStatusOptions: LabeledOption[] = [
  { label: '待生效', value: 'PENDING', tagType: 'info' },
  { label: '生效', value: 'ACTIVE', tagType: 'success' },
  { label: '暂停', value: 'SUSPENDED', tagType: 'warning' },
  { label: '已终止', value: 'TERMINATED', tagType: 'danger' },
  { label: '已失效', value: 'EXPIRED', tagType: 'info' },
]

export const relationshipCreateStatusOptions: LabeledOption[] = [
  { label: '待生效', value: 'PENDING', tagType: 'info' },
  { label: '生效', value: 'ACTIVE', tagType: 'success' },
]

export const sourceSiteStatusOptions: LabeledOption[] = [
  { label: '草稿', value: 'DRAFT', tagType: 'info' },
  { label: '待审核', value: 'PENDING_REVIEW', tagType: 'warning' },
  { label: '启用', value: 'ACTIVE', tagType: 'success' },
  { label: '暂停', value: 'SUSPENDED', tagType: 'warning' },
  { label: '已关闭', value: 'CLOSED', tagType: 'danger' },
]

export const sourceSiteCreateStatusOptions: LabeledOption[] = [
  { label: '草稿', value: 'DRAFT', tagType: 'info' },
  { label: '待审核', value: 'PENDING_REVIEW', tagType: 'warning' },
  { label: '启用', value: 'ACTIVE', tagType: 'success' },
]

/** 验证状态流转（与后端 ScmSupplierSourceConstants 保持一致） */
export const verificationTransitions: Record<string, string[]> = {
  UNVERIFIED: ['UNVERIFIED', 'PENDING', 'VERIFIED', 'REJECTED'],
  PENDING: ['PENDING', 'UNVERIFIED', 'VERIFIED', 'REJECTED'],
  VERIFIED: ['VERIFIED', 'PENDING', 'REJECTED'],
  REJECTED: ['REJECTED', 'PENDING', 'UNVERIFIED'],
}

/** 合作状态流转 */
export const cooperationTransitions: Record<string, string[]> = {
  PENDING: ['PENDING', 'ACTIVE', 'TERMINATED'],
  ACTIVE: ['ACTIVE', 'SUSPENDED', 'TERMINATED'],
  SUSPENDED: ['SUSPENDED', 'ACTIVE', 'TERMINATED'],
  TERMINATED: ['TERMINATED'],
}

/** 关系状态流转 */
export const relationshipTransitions: Record<string, string[]> = {
  PENDING: ['PENDING', 'ACTIVE', 'TERMINATED'],
  ACTIVE: ['ACTIVE', 'SUSPENDED', 'TERMINATED', 'EXPIRED'],
  SUSPENDED: ['SUSPENDED', 'ACTIVE', 'TERMINATED', 'EXPIRED'],
  TERMINATED: ['TERMINATED'],
  EXPIRED: ['EXPIRED'],
}

export const relationshipTerminalStatuses = ['TERMINATED', 'EXPIRED']

/** 生产地点状态流转（与 G02 地点一致） */
export const sourceSiteStatusTransitions: Record<string, string[]> = {
  DRAFT: ['DRAFT', 'PENDING_REVIEW', 'ACTIVE', 'CLOSED'],
  PENDING_REVIEW: ['PENDING_REVIEW', 'DRAFT', 'ACTIVE', 'CLOSED'],
  ACTIVE: ['ACTIVE', 'SUSPENDED', 'CLOSED'],
  SUSPENDED: ['SUSPENDED', 'ACTIVE', 'CLOSED'],
  CLOSED: ['CLOSED'],
}

function labelOf(options: LabeledOption[], value?: string): string {
  return options.find((item) => item.value === value)?.label || value || '-'
}

function tagTypeOf(options: LabeledOption[], value?: string): TagType {
  return options.find((item) => item.value === value)?.tagType || 'info'
}

export function sourceTypeLabel(value?: string): string {
  return labelOf(sourceTypeOptions, value)
}

export function verificationStatusLabel(value?: string): string {
  return labelOf(verificationStatusOptions, value)
}

export function verificationStatusTagType(value?: string): TagType {
  return tagTypeOf(verificationStatusOptions, value)
}

export function cooperationStatusLabel(value?: string): string {
  return labelOf(cooperationStatusOptions, value)
}

export function cooperationStatusTagType(value?: string): TagType {
  return tagTypeOf(cooperationStatusOptions, value)
}

export function relationshipTypeLabel(value?: string): string {
  return labelOf(relationshipTypeOptions, value)
}

export function relationshipStatusLabel(value?: string): string {
  return labelOf(relationshipStatusOptions, value)
}

export function relationshipStatusTagType(value?: string): TagType {
  return tagTypeOf(relationshipStatusOptions, value)
}

export function sourceSiteStatusLabel(value?: string): string {
  return labelOf(sourceSiteStatusOptions, value)
}

export function sourceSiteStatusTagType(value?: string): TagType {
  return tagTypeOf(sourceSiteStatusOptions, value)
}

/** 编辑态按当前值过滤合法流转选项 */
export function optionsForTransition(
  options: LabeledOption[],
  transitions: Record<string, string[]>,
  currentValue?: string,
): LabeledOption[] {
  if (!currentValue) return options
  const allowed = transitions[currentValue] || [currentValue]
  return options.filter((item) => allowed.includes(item.value))
}
