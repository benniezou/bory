/**
 * CRM-02 客户跟进类型（对齐 CrmFollowupController / CrmFollowupDtos / VO）。
 *
 * 约定：所有 *Id 字段为 string（后端 Long 全局序列化为字符串）；
 * 计划/活动写请求的 version 来自详情 VO，编辑必须回传（后端乐观锁）。
 */

import type { CrmPageQuery } from './customer'

/** 跟进计划分页查询（CrmFollowupDtos.PlanQuery） */
export interface CrmFollowupPlanQuery extends CrmPageQuery {
  keyword?: string
  planNo?: string
  planTitle?: string
  customerId?: string
  contactId?: string
  ownerEmployeeId?: string
  planType?: string
  priority?: string
  planStatus?: string
  sourceActivityId?: string
  /** 1=仅逾期（PENDING/IN_PROGRESS 且计划时间早于当前） */
  overdue?: number
  plannedStartFrom?: string
  plannedStartTo?: string
}

/** 跟进计划 VO（CrmFollowupPlanVO） */
export interface CrmFollowupPlanVO {
  id: string
  planNo: string
  companyId?: string | null
  deptId?: string | null
  ownerEmployeeId?: string | null
  customerId: string
  customerName?: string | null
  contactId?: string | null
  sourceActivityId?: string | null
  planType?: string | null
  planTitle: string
  plannedStartAt?: string | null
  plannedEndAt?: string | null
  remindEnabled?: number | null
  remindAt?: string | null
  priority?: string | null
  planContent?: string | null
  planStatus?: string | null
  startedAt?: string | null
  completedAt?: string | null
  cancelledAt?: string | null
  cancelReason?: string | null
  remarks?: string | null
  overdue?: boolean | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  version?: number | null
}

/** 跟进计划保存请求（CrmFollowupDtos.PlanSaveRequest） */
export interface CrmFollowupPlanSaveRequest {
  customerId: string
  contactId?: string | null
  ownerEmployeeId: string
  deptId?: string | null
  sourceActivityId?: string | null
  planType: string
  planTitle: string
  plannedStartAt: string
  plannedEndAt?: string | null
  remindEnabled?: number | null
  remindAt?: string | null
  priority?: string | null
  planContent?: string | null
  remarks?: string | null
  version?: number | null
}

/** 计划完成请求（CrmFollowupDtos.PlanCompleteRequest）：activityId 与 activity 二选一 */
export interface CrmFollowupPlanCompleteRequest {
  activityId?: string | null
  activity?: CrmActivitySaveRequest | null
}

/** 计划取消请求（CrmFollowupDtos.PlanCancelRequest） */
export interface CrmFollowupPlanCancelRequest {
  cancelReason: string
}

/** 客户活动分页查询（CrmFollowupDtos.ActivityQuery） */
export interface CrmActivityQuery extends CrmPageQuery {
  keyword?: string
  activityNo?: string
  subject?: string
  customerId?: string
  followupPlanId?: string
  contactId?: string
  ownerEmployeeId?: string
  activityType?: string
  activityDirection?: string
  activityStatus?: string
  activityStartFrom?: string
  activityStartTo?: string
}

/** 活动参与联系人 VO（CrmActivityContactVO） */
export interface CrmActivityContactVO {
  id: string
  activityId?: string | null
  contactId: string
  participantRole?: string | null
  isPrimary?: number | null
}

/** 活动参与员工 VO（CrmActivityEmployeeVO） */
export interface CrmActivityEmployeeVO {
  id: string
  activityId?: string | null
  employeeId: string
  participantRole?: string | null
}

/** 客户活动 VO（CrmCustomerActivityVO） */
export interface CrmCustomerActivityVO {
  id: string
  activityNo: string
  companyId?: string | null
  deptId?: string | null
  ownerEmployeeId?: string | null
  customerId: string
  customerName?: string | null
  followupPlanId?: string | null
  activityType?: string | null
  activityDirection?: string | null
  subject: string
  activityStartAt?: string | null
  activityEndAt?: string | null
  durationMinutes?: number | null
  activityLocation?: string | null
  activityContent?: string | null
  activityResult?: string | null
  nextAction?: string | null
  nextFollowupAt?: string | null
  activityStatus?: string | null
  voidReason?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  version?: number | null
  contacts?: CrmActivityContactVO[] | null
  employees?: CrmActivityEmployeeVO[] | null
}

/** 活动参与联系人入参（CrmFollowupDtos.ActivityContactInput） */
export interface CrmActivityContactInput {
  contactId: string
  participantRole?: string | null
  isPrimary?: number | null
}

/** 活动参与员工入参（CrmFollowupDtos.ActivityEmployeeInput） */
export interface CrmActivityEmployeeInput {
  employeeId: string
  participantRole?: string | null
}

/** 活动保存请求（CrmFollowupDtos.ActivitySaveRequest） */
export interface CrmActivitySaveRequest {
  customerId: string
  followupPlanId?: string | null
  ownerEmployeeId?: string | null
  deptId?: string | null
  activityType: string
  activityDirection?: string | null
  subject: string
  activityStartAt: string
  activityEndAt?: string | null
  durationMinutes?: number | null
  activityLocation?: string | null
  activityContent: string
  activityResult?: string | null
  nextAction?: string | null
  nextFollowupAt?: string | null
  contacts?: CrmActivityContactInput[] | null
  employees?: CrmActivityEmployeeInput[] | null
  version?: number | null
}

/** 活动作废请求（CrmFollowupDtos.VoidRequest） */
export interface CrmActivityVoidRequest {
  voidReason: string
}

/** 时间线项（CrmTimelineItemVO）：PLAN 对应 plan，ACTIVITY 对应 activity */
export interface CrmTimelineItemVO {
  itemType: 'PLAN' | 'ACTIVITY' | string
  occurredAt?: string | null
  plan?: CrmFollowupPlanVO | null
  activity?: CrmCustomerActivityVO | null
}
