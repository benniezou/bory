import type { BaseEntity, PageDomain } from '../common'

/** 项目任务（表 pm_project_task） */
export interface ProjectTask extends BaseEntity {
  id?: string
  projectId?: string
  phaseId?: string
  parentTaskId?: string
  taskNo?: string
  taskName?: string
  /** 字典 erp_pm_task_type */
  taskType?: string
  description?: string
  ownerUserId?: string
  plannedStartAt?: string
  plannedEndAt?: string
  actualStartAt?: string
  actualEndAt?: string
  estimatedHours?: number
  actualHours?: number
  weight?: number
  progressPercent?: number
  /** 字典 erp_pm_task_status */
  status?: string
  blockedReason?: string
  completedRemark?: string
  sortOrder?: number
  updateByName?: string
  version?: number
}

/** 任务分页查询参数（服务端仅消费以下字段） */
export interface ProjectTaskQuery extends PageDomain {
  projectId?: string
  phaseId?: string
  status?: string
  taskType?: string
  ownerUserId?: string
  taskNo?: string
  taskName?: string
}

/** 任务共同责任人/协作人（表 pm_project_task_member） */
export interface ProjectTaskMember extends BaseEntity {
  id?: string
  projectId?: string
  taskId?: string
  userId?: string
  /** RESPONSIBLE/COLLABORATOR（字典 erp_pm_task_member_role） */
  roleCode?: string
  /** 是否主联系人：同一任务最多一人 */
  isPrimary?: number
  responsibility?: string
  assignedBy?: string
  assignedAt?: string
  /** 字典 erp_pm_task_member_status */
  memberStatus?: string
  completedAt?: string
}

/** 任务成员保存项（随任务新增/修改整体提交） */
export interface ProjectTaskMemberForm {
  userId?: string
  /** RESPONSIBLE/COLLABORATOR */
  roleCode?: string
  isPrimary?: number
  responsibility?: string
}

/** 任务新增/修改表单 */
export interface ProjectTaskForm {
  id?: string
  version?: number
  projectId?: string
  phaseId?: string
  parentTaskId?: string
  taskName?: string
  taskType?: string
  description?: string
  ownerUserId?: string
  plannedStartAt?: string
  plannedEndAt?: string
  estimatedHours?: number
  weight?: number
  sortOrder?: number
  members?: ProjectTaskMemberForm[]
}

/** 任务动作表单（START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/CANCEL） */
export interface ProjectTaskActionForm {
  action: string
  progressPercent?: number
  blockedReason?: string
  completedRemark?: string
  remark?: string
}

/** 任务依赖（表 pm_project_task_dependency） */
export interface ProjectTaskDependency extends BaseEntity {
  id?: string
  projectId?: string
  predecessorTaskId?: string
  successorTaskId?: string
  /** 字典 erp_pm_task_dependency_type */
  dependencyType?: string
  lagDays?: number
}

/** 任务依赖新增表单 */
export interface ProjectTaskDependencyForm {
  projectId?: string
  predecessorTaskId?: string
  successorTaskId?: string
  dependencyType?: string
  lagDays?: number
}

/** 任务执行履历 */
export interface ProjectTaskLog {
  id?: string
  projectId?: string
  taskId?: string
  /** CREATE/START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/ASSIGN/EDIT */
  actionCode?: string
  fromStatus?: string
  toStatus?: string
  fromProgress?: number
  toProgress?: number
  actionRemark?: string
  operatorUserId?: string
  operatedAt?: string
  traceId?: string
}

/** 任务详情（含成员、依赖、履历） */
export interface ProjectTaskDetail {
  task?: ProjectTask
  members?: ProjectTaskMember[]
  dependencies?: ProjectTaskDependency[]
  logs?: ProjectTaskLog[]
}

/** 任务-SOP 版本绑定（表 pm_task_sop_binding，换版/释放留痕不物理删） */
export interface TaskSopBinding extends BaseEntity {
  id?: string
  taskId?: string
  sopId?: string
  sopVersionId?: string
  /** 绑定用途 */
  bindingPurpose?: string
  /** 是否必需：0/1 */
  requiredFlag?: number
  /** 是否需确认：0/1 */
  ackRequired?: number
  bindingReason?: string
  /** ACTIVE / RELEASED / SUPERSEDED */
  bindingStatus?: string
  frozenAt?: string
  frozenBy?: string
  updateByName?: string
  remark?: string
  version?: number
}

/** 任务-SOP 绑定表单 */
export interface TaskSopBindForm {
  sopId: string
  sopVersionId?: string
  bindingPurpose?: string
  requiredFlag?: number
  ackRequired?: number
  bindingReason?: string
}

/** 任务-SOP 换版表单 */
export interface TaskSopSupersedeForm {
  newSopVersionId: string
  newSopId?: string
  reason: string
}

/** 任务-SOP 基线冻结表单 */
export interface TaskSopFreezeForm {
  sopVersionId?: string
  remark?: string
}
