import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type {
  ProjectTask,
  ProjectTaskActionForm,
  ProjectTaskDependency,
  ProjectTaskDependencyForm,
  ProjectTaskDetail,
  ProjectTaskForm,
  ProjectTaskQuery,
  TaskSopBindForm,
  TaskSopBinding,
  TaskSopFreezeForm,
  TaskSopSupersedeForm,
} from '@/types/api/plm/task'

/** 任务分页列表 */
export function listTask(query: ProjectTaskQuery): Promise<TableDataInfo<ProjectTask>> {
  return request({ url: '/pm/task/list', method: 'get', params: query })
}

/** 项目下全部任务（用于甘特/树/依赖选择，不分页） */
export function listProjectTasks(projectId: string): Promise<AjaxResult<ProjectTask[]>> {
  return request({ url: '/pm/task/project/' + projectId, method: 'get' })
}

/** 任务详情（含成员/依赖/履历） */
export function getTask(id: string): Promise<AjaxResult<ProjectTaskDetail>> {
  return request({ url: '/pm/task/' + id, method: 'get' })
}

/** 新增任务（返回任务ID；成员随表单整体提交） */
export function addTask(data: ProjectTaskForm): Promise<AjaxResult<string>> {
  return request({ url: '/pm/task', method: 'post', data })
}

/** 修改任务（需回传 version；成员整体替换） */
export function updateTask(data: ProjectTaskForm): Promise<AjaxResult> {
  return request({ url: '/pm/task', method: 'put', data })
}

/** 删除任务（仅待开始/已取消） */
export function delTask(ids: string | string[]): Promise<AjaxResult> {
  return request({ url: '/pm/task/' + ids, method: 'delete' })
}

/** 任务动作（START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/CANCEL） */
export function taskAction(id: string, data: ProjectTaskActionForm): Promise<AjaxResult> {
  return request({ url: '/pm/task/' + id + '/action', method: 'post', data })
}

/** 项目任务依赖列表 */
export function listTaskDependencies(projectId: string): Promise<AjaxResult<ProjectTaskDependency[]>> {
  return request({ url: '/pm/task/dependency/list', method: 'get', params: { projectId } })
}

/** 新增任务依赖（服务端做环检测） */
export function addTaskDependency(data: ProjectTaskDependencyForm): Promise<AjaxResult<string>> {
  return request({ url: '/pm/task/dependency', method: 'post', data })
}

/** 删除任务依赖 */
export function delTaskDependency(id: string): Promise<AjaxResult> {
  return request({ url: '/pm/task/dependency/' + id, method: 'delete' })
}

/** 任务成员责任状态变更（COMPLETED/WITHDRAWN） */
export function updateTaskMemberStatus(
  taskId: string,
  memberId: string,
  memberStatus: string,
  remark?: string,
): Promise<AjaxResult> {
  return request({
    url: '/pm/task/' + taskId + '/member/' + memberId + '/status',
    method: 'put',
    params: { memberStatus, remark },
  })
}

/** 任务-SOP 绑定列表（默认 ACTIVE；includeHistory=true 含 RELEASED/SUPERSEDED 留痕） */
export function listTaskSopBindings(taskId: string, includeHistory = false): Promise<AjaxResult<TaskSopBinding[]>> {
  return request({ url: `/pm/task/${taskId}/sop-bindings`, method: 'get', params: { includeHistory } })
}

/** 绑定 SOP（返回绑定ID） */
export function bindTaskSop(taskId: string, data: TaskSopBindForm): Promise<AjaxResult<string>> {
  return request({ url: `/pm/task/${taskId}/sop-bindings`, method: 'post', data })
}

/** 释放 SOP 绑定（ACTIVE→RELEASED 留痕） */
export function releaseTaskSop(taskId: string, bindingId: string, reason?: string): Promise<AjaxResult> {
  return request({ url: `/pm/task/${taskId}/sop-bindings/${bindingId}`, method: 'delete', params: { reason } })
}

/** 换版（旧行 SUPERSEDED + 新 ACTIVE 行，返回新绑定ID） */
export function supersedeTaskSop(taskId: string, bindingId: string, data: TaskSopSupersedeForm): Promise<AjaxResult<string>> {
  return request({ url: `/pm/task/${taskId}/sop-bindings/${bindingId}/supersede`, method: 'post', data })
}

/** 基线冻结（写冻版信息，返回冻结条数） */
export function freezeTaskSop(taskId: string, data?: TaskSopFreezeForm): Promise<AjaxResult<number>> {
  return request({ url: `/pm/task/${taskId}/sop-bindings/freeze`, method: 'post', data })
}
