import type { PageDomain } from '../../common'
import type { Extension, ExtensionSaveDTO } from './extension'

/* ==================== 员工主档（hr_employee，全局人员主档，出参一律 EmployeeVo） ==================== */

/** 人员类别：正式工无前缀 / 劳务工 L / 合约工 H / 宝妈 X */
export type EmployeeCategory = 'EMPLOYEE' | 'LABOR' | 'CONTRACT' | 'MOM'

/** 员工出参 VO（无账号字段、无证件号/银行账号原文，仅掩码；详情含 extension） */
export interface EmployeeVo {
  id: string
  /** 全局唯一工号（类别前缀 + yyyyMM + 3 位月流水，正式工无前缀） */
  code: string
  /** 自然编号（全局唯一对账键，可空） */
  naturalNo: string | null
  employeeName: string
  nameEn: string | null
  personCategory: EmployeeCategory
  gender: string | null
  birthday: string | null
  mobile: string | null
  email: string | null
  /** 照片附件 ID（统一文件中心 fileId，雪花 ID 字符串） */
  photoAttachmentId: string | null
  ownerId: string | null
  idType: string | null
  /** 证件号掩码 */
  idNoMasked: string | null
  nationality: string | null
  /** ACTIVE/INACTIVE */
  employeeStatus: string
  remark: string | null
  createTime: string
  /** 扩展信息（仅详情接口返回，列表为 null） */
  extension?: Extension | null
}

/** 员工分页查询参数 */
export interface EmployeeQuery extends PageDomain {
  code?: string
  employeeName?: string
  personCategory?: string
  employeeStatus?: string
}

/** 员工新增/修改内嵌扩展信息（employeeId 由服务端注入） */
export type EmployeeExtensionInput = Omit<ExtensionSaveDTO, 'employeeId'>

/** 员工新增/修改入参（工号由服务端按 personCategory 全局取号） */
export interface EmployeeSaveDTO {
  /** 修改时必填，新增时忽略 */
  id?: string
  naturalNo?: string | null
  employeeName: string
  nameEn?: string | null
  personCategory: EmployeeCategory
  gender?: string | null
  birthday?: string | null
  mobile?: string | null
  email?: string | null
  idType?: string | null
  /** 证件号（修改时为空表示不修改证件相关列） */
  idNo?: string | null
  nationality?: string | null
  /** 照片附件 ID（空表示不绑定/解绑） */
  photoAttachmentId?: string | null
  /** ACTIVE/INACTIVE */
  employeeStatus?: string
  remark?: string | null
  /** 扩展信息（随员工主档同事务保存；空字段表示清空，idNo/bank 为空保留原值） */
  extension?: EmployeeExtensionInput | null
}
