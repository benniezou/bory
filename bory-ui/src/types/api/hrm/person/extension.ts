/* ==================== 员工扩展信息（hr_employee_extension，独立一员工一行，出参仅掩码） ==================== */

/** 员工扩展信息出参（详情随员工主档一起返回；列表为 null） */
export interface Extension {
  /** 所属员工 ID（雪花 ID 字符串） */
  employeeId: string
  idType: string | null
  /** 证件号掩码 */
  idNoMasked: string | null
  idExpireDate: string | null
  nationality: string | null
  maritalStatus: string | null
  lunarBirthDate: string | null
  ethnicity: string | null
  politicalStatus: string | null
  nativePlace: string | null
  householdType: string | null
  householdAddress: string | null
  postalCode: string | null
  residencePostalCode: string | null
  address: string | null
  officePhone: string | null
  homePhone: string | null
  enterDate: string | null
  residenceExpireDate: string | null
  healthStatus: string | null
  diseaseHistory: string | null
  personalityTraits: string | null
  characterTest: string | null
  interest: string | null
  hobbies: string | null
  educationLevel: string | null
  graduateSchool: string | null
  major: string | null
  emergencyContact: string | null
  emergencyPhone: string | null
  bankName: string | null
  /** 银行账号掩码 */
  bankAccountMasked: string | null
  remark: string | null
}

/** 员工扩展信息保存入参（全量字段提交；idNo/bankAccountEncrypted 为空表示保留原值） */
export interface ExtensionSaveDTO {
  employeeId: string
  idType?: string | null
  idNo?: string | null
  idExpireDate?: string | null
  nationality?: string | null
  maritalStatus?: string | null
  lunarBirthDate?: string | null
  ethnicity?: string | null
  politicalStatus?: string | null
  nativePlace?: string | null
  householdType?: string | null
  householdAddress?: string | null
  postalCode?: string | null
  residencePostalCode?: string | null
  address?: string | null
  officePhone?: string | null
  homePhone?: string | null
  enterDate?: string | null
  residenceExpireDate?: string | null
  healthStatus?: string | null
  diseaseHistory?: string | null
  personalityTraits?: string | null
  characterTest?: string | null
  interest?: string | null
  hobbies?: string | null
  educationLevel?: string | null
  graduateSchool?: string | null
  major?: string | null
  emergencyContact?: string | null
  emergencyPhone?: string | null
  bankAccountEncrypted?: string | null
  bankName?: string | null
  remark?: string | null
}
