import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { EmployeeQuery, EmployeeSaveDTO, EmployeeVo } from '@/types/api/hrm'

/** 查询员工分页列表（仅主档摘要，出参 EmployeeVo：无账号字段、证件号仅掩码、不含扩展信息） */
export function listEmployee(query: EmployeeQuery): Promise<TableDataInfo<EmployeeVo[]>> {
  return request({ url: '/hrm/employee/list', method: 'get', params: query })
}

/** 查询员工详情（EmployeeVo，含扩展信息 extension；证件号/银行账号仅掩码） */
export function getEmployee(id: string): Promise<AjaxResult<EmployeeVo>> {
  return request({ url: '/hrm/employee/' + id, method: 'get' })
}

/** 新增员工（工号服务端按 personCategory 全局取号，扩展信息随主档同事务保存） */
export function addEmployee(data: EmployeeSaveDTO): Promise<AjaxResult<EmployeeVo>> {
  return request({ url: '/hrm/employee', method: 'post', data })
}

/** 修改员工（人员类别禁改；证件号/银行账号为空表示保留原值） */
export function updateEmployee(data: EmployeeSaveDTO): Promise<AjaxResult<EmployeeVo>> {
  return request({ url: '/hrm/employee', method: 'put', data })
}

/** 删除员工（逻辑删除） */
export function delEmployee(id: string): Promise<AjaxResult> {
  return request({ url: '/hrm/employee/' + id, method: 'delete' })
}
