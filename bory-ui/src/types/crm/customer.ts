/**
 * CRM-01 客户管理类型（对齐 CrmCustomerController / CrmCustomerDtos / CrmCustomerVO）。
 *
 * 约定：Snowflake 主键与所有 *Id 字段一律 string（后端 Jackson 全局将 Long 序列化为字符串），
 * 前端不做 Number() 强转；时间字段为后端 `yyyy-MM-dd HH:mm:ss` / `yyyy-MM-dd` 文本。
 */

export type CrmId = string

/** 通用分页查询参数（TableDataInfo：pageNum / pageSize） */
export interface CrmPageQuery {
  pageNum: number
  pageSize: number
}

/** 客户分页查询（CrmCustomerDtos.Query） */
export interface CrmCustomerQuery extends CrmPageQuery {
  keyword?: string
  customerName?: string
  customerCode?: string
  customerType?: string
  customerSource?: string
  customerCategory?: string
  customerLevel?: string
  customerStatus?: string
  ownerEmployeeId?: string
  isKeyCustomer?: number
}

/** 客户详情/列表 VO（CrmCustomerVO） */
export interface CrmCustomerVO {
  id: string
  customerCode: string
  customerName: string
  customerShortName?: string | null
  customerType?: string | null
  customerSource?: string | null
  customerCategory?: string | null
  customerLevel?: string | null
  industryCode?: string | null
  parentCustomerId?: string | null
  countryCode?: string | null
  website?: string | null
  mainPhone?: string | null
  mainEmail?: string | null
  taxpayerNo?: string | null
  registrationNo?: string | null
  legalRepresentative?: string | null
  companyId?: string | null
  deptId?: string | null
  ownerEmployeeId?: string | null
  /** DECIMAL(20,6)，Jackson 默认按数值输出，兼容字符串 */
  creditLimit?: number | string | null
  creditCurrencyCode?: string | null
  paymentTermCode?: string | null
  customerStatus?: string | null
  statusChangedAt?: string | null
  statusReason?: string | null
  isKeyCustomer?: number | null
  firstBusinessDate?: string | null
  lastActivityAt?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  /** 乐观锁版本号，编辑/更新必须回传 */
  version?: number | null
}

/** 客户保存请求（CrmCustomerDtos.SaveRequest） */
export interface CrmCustomerSaveRequest {
  customerName: string
  customerShortName?: string | null
  customerType?: string | null
  customerSource?: string | null
  customerCategory?: string | null
  customerLevel?: string | null
  industryCode?: string | null
  parentCustomerId?: string | null
  countryCode?: string | null
  website?: string | null
  mainPhone?: string | null
  mainEmail?: string | null
  taxpayerNo?: string | null
  registrationNo?: string | null
  legalRepresentative?: string | null
  deptId?: string | null
  ownerEmployeeId?: string | null
  creditLimit?: number | null
  creditCurrencyCode?: string | null
  paymentTermCode?: string | null
  isKeyCustomer?: number | null
  firstBusinessDate?: string | null
  remarks?: string | null
  version?: number | null
}

/** 客户状态变更请求（CrmCustomerDtos.StatusRequest） */
export interface CrmCustomerStatusRequest {
  customerStatus: string
  statusReason: string
}

/** 客户联系人 VO（CrmCustomerContactVO） */
export interface CrmCustomerContactVO {
  id: string
  companyId?: string | null
  customerId: string
  contactName: string
  departmentName?: string | null
  positionName?: string | null
  mobile?: string | null
  telephone?: string | null
  email?: string | null
  wechatOrMessaging?: string | null
  decisionRole?: string | null
  preferredContactMethod?: string | null
  isPrimary?: number | null
  contactStatus?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 联系人保存请求（CrmCustomerDtos.ContactSaveRequest） */
export interface CrmCustomerContactSaveRequest {
  contactName: string
  departmentName?: string | null
  positionName?: string | null
  mobile?: string | null
  telephone?: string | null
  email?: string | null
  wechatOrMessaging?: string | null
  decisionRole?: string | null
  preferredContactMethod?: string | null
  isPrimary?: number | null
  contactStatus?: string | null
  remarks?: string | null
}

/** 客户地址 VO（CrmCustomerAddressVO） */
export interface CrmCustomerAddressVO {
  id: string
  companyId?: string | null
  customerId: string
  addressName: string
  addressType: string
  countryCode?: string | null
  province?: string | null
  city?: string | null
  district?: string | null
  postalCode?: string | null
  addressLine: string
  contactName?: string | null
  contactPhone?: string | null
  isDefault?: number | null
  addressStatus?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 地址保存请求（CrmCustomerDtos.AddressSaveRequest） */
export interface CrmCustomerAddressSaveRequest {
  addressName: string
  addressType: string
  countryCode?: string | null
  province?: string | null
  city?: string | null
  district?: string | null
  postalCode?: string | null
  addressLine: string
  contactName?: string | null
  contactPhone?: string | null
  isDefault?: number | null
  addressStatus?: string | null
  remarks?: string | null
}

/** 客户远程搜索选项（/crm/customer/list 的轻量映射） */
export interface CrmCustomerOption {
  id: string
  label: string
  customerName: string
  customerCode?: string
}
