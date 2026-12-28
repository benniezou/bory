import type { BaseEntity, PageDomain } from '../common'

/**
 * 项目交付物（表 pm_project_deliverable）
 *
 * 交付要求与交付版本分开：主档保留存量审核/交付字段，
 * 版本记录见 DeliverableVersion（/pm/deliverable/{id}/versions）。
 */
export interface ProjectDeliverable extends BaseEntity {
  id?: string
  projectId?: string
  /** 所属阶段（须属于同一项目） */
  phaseId?: string
  /** 交付物编号（服务端发号） */
  deliverableCode?: string
  deliverableName?: string
  /** 交付物类型：字典 erp_pm_deliverable_type（空则 DOCUMENT） */
  deliverableType?: string
  /** 成果权威归属：NATIVE / REFERENCE（字典 erp_pm_deliverable_source_type） */
  sourceType?: string
  /** 权威模块（REFERENCE 必填） */
  authorityModule?: string
  /** 权威对象主键（REFERENCE 必填，字符串承载） */
  authorityObjectId?: string
  /** 引用的权威版本号快照（REFERENCE 必填） */
  authorityVersion?: string
  /** 交付物归口部门 */
  ownerDeptId?: string
  /** 必需性：1必需 / 0可选 */
  requiredFlag?: number
  /** 是否需验收：1是 / 0否 */
  acceptRequired?: number
  /** 关联产品 */
  productId?: string
  /** 展示排序 */
  sortNo?: number
  /** SOP 版本行ID（仅成果为 SOP） */
  sopVersionId?: string
  /** 项目文件中心文件ID */
  fileId?: string
  /** 交付物业务版本（字符串，如 A/1.0，非乐观锁版本） */
  versionNo?: string
  /** 责任人用户ID，可跨部门 */
  ownerUserId?: string
  /** 审核状态：字典 erp_pm_deliverable_review_status */
  reviewStatus?: string
  /** 交付状态：字典 erp_pm_delivery_status */
  deliveryStatus?: string
  /** 实际交付时间 */
  deliveredAt?: string
  /** 更新者姓名 */
  updateByName?: string
  /** 乐观锁版本号（编辑/审核/交付必传） */
  version?: number
}

/** 交付物分页查询参数（服务端仅消费以下字段） */
export interface ProjectDeliverableQuery extends PageDomain {
  projectId?: string
  phaseId?: string
  deliverableType?: string
  sourceType?: string
  reviewStatus?: string
  deliveryStatus?: string
  /** 交付物编号（模糊） */
  deliverableCode?: string
  /** 交付物名称（模糊） */
  deliverableName?: string
}

/**
 * 交付物新增/编辑表单
 *
 * 新增时交付状态只能为 PLANNED（服务端强制，可不传）；
 * 审核状态由审核动作推进，前端不在保存时提交。
 */
export interface ProjectDeliverableForm {
  /** 编辑时必填 */
  id?: string
  /** 编辑时必填（乐观锁） */
  version?: number
  /** 新增时必填 */
  projectId?: string
  phaseId?: string
  deliverableName?: string
  deliverableType?: string
  sourceType?: string
  authorityModule?: string
  authorityObjectId?: string
  authorityVersion?: string
  ownerDeptId?: string
  requiredFlag?: number
  acceptRequired?: number
  productId?: string
  sortNo?: number
  sopVersionId?: string
  fileId?: string
  versionNo?: string
  ownerUserId?: string
  remark?: string
}

/** 交付物审核表单（驳回原因前端必填） */
export interface ProjectDeliverableReviewForm {
  /** 必填（乐观锁） */
  version?: number
  /** APPROVED/REJECTED */
  reviewStatus?: string
  /** 审核意见，服务端写入交付物备注 */
  remark?: string
}

/** 交付物交付确认表单 */
export interface ProjectDeliverableDeliverForm {
  /** 必填（乐观锁） */
  version?: number
  remark?: string
}

/** 阶段下拉项（复用 pm_project_phase，仅本页展示/选择用） */
export interface ProjectPhaseOption {
  id?: string
  projectId?: string
  phaseCode?: string
  phaseName?: string
  phaseOrder?: number
}

/** 交付物版本审核六态（SUPERSEDED 为派生展示，不落库） */
export type DeliverableVersionStatus = 'DRAFT' | 'SUBMITTED' | 'UNDER_REVIEW' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN'

/** 交付物版本记录（表 pm_deliverable_version） */
export interface DeliverableVersion extends BaseEntity {
  id?: string
  deliverableId?: string
  /** PM 业务版本号，如 V1.0 */
  versionNo?: string
  /** NATIVE / REFERENCE */
  sourceType?: string
  /** NATIVE 必须：DMS 文件ID */
  fileId?: string
  /** NATIVE 必须：DMS 文件版本ID */
  fileVersionId?: string
  /** NATIVE 必须：内容校验摘要 */
  contentHash?: string
  /** REFERENCE 必须：权威对象ID */
  authorityObjectId?: string
  /** REFERENCE 必须：权威版本号 */
  authorityVersion?: string
  /** 六态之一 */
  submitStatus?: DeliverableVersionStatus | string
  submittedBy?: string
  submittedAt?: string
  /** ACCEPT / REJECT */
  reviewResult?: string
  reviewOpinion?: string
  reviewerUserId?: string
  reviewedAt?: string
  /** 冻结标记：0/1 */
  frozenFlag?: number
  frozenAt?: string
  updateByName?: string
  remark?: string
  version?: number
}

/** 创建交付物版本表单（不可覆盖，错绑需通过纠正流程另建版本） */
export interface DeliverableVersionSaveForm {
  versionNo: string
  sourceType?: string
  fileId?: string
  fileVersionId?: string
  contentHash?: string
  authorityObjectId?: string
  authorityVersion?: string
  remark?: string
}

/** 版本审核表单（opinion 必填） */
export interface DeliverableVersionReviewForm {
  /** ACCEPT / REJECT */
  result: string
  opinion: string
}

/** 交付物豁免表单（reason 必填，version 乐观锁必填） */
export interface DeliverableWaiveForm {
  reason: string
  version?: number
}

/** 交付物移交表单 */
export interface DeliverableHandoverForm {
  version?: number
  remark?: string
}

/** 任务关联用途四值 */
export type TaskDeliverableRelationType = 'PRODUCES' | 'CONTRIBUTES' | 'USES' | 'VERIFIES'

/** 任务-交付物关系（表 pm_task_deliverable） */
export interface TaskDeliverableLink extends BaseEntity {
  id?: string
  taskId?: string
  deliverableId?: string
  relationType?: TaskDeliverableRelationType | string
  /** 主关系：1 时要求 PRODUCES 且同一交付物不得已有其他主关系 */
  primaryFlag?: number
  linkedBy?: string
  linkedAt?: string
  updateByName?: string
  remark?: string
  version?: number
}

/** 建立任务-交付物关系表单 */
export interface TaskDeliverableLinkForm {
  deliverableId: string
  relationType: TaskDeliverableRelationType | string
  primaryFlag?: number
  remark?: string
}

/** 项目关联变更记录（bus_project_link_change，A04 通用留痕） */
export interface ProjectLinkChange {
  id?: string
  /** MES_ORDER / QMS_TASK / EAM_REPAIR */
  bizType?: string
  bizId?: string
  bizNo?: string
  oldProjectId?: string
  newProjectId?: string
  /** BIND / REBIND / UNBIND */
  changeType?: string
  changeReason?: string
  operatorId?: string
  operatorName?: string
  changeTime?: string
  /** MANUAL / SYSTEM */
  source?: string
  approvalNo?: string
  extPayload?: string
}
