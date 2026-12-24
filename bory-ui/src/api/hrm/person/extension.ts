import type { AjaxResult } from '@/types'
import request from '@/utils/request'
import type { Extension, ExtensionSaveDTO } from '@/types/api/hrm'

/** 查询员工扩展信息（独立表 hr_employee_extension，不存在时 data 为 null） */
export function getEmployeeExtension(employeeId: string): Promise<AjaxResult<Extension | null>> {
  return request({ url: '/hrm/employee-extension/' + employeeId, method: 'get' })
}

/** 保存员工扩展信息（全量更新；证件号/银行账号为空保留原值） */
export function saveEmployeeExtension(data: ExtensionSaveDTO): Promise<AjaxResult<Extension>> {
  return request({ url: '/hrm/employee-extension', method: 'put', data })
}
