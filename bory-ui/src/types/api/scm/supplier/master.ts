import type { PageDomain } from '../../common'

/** SCM G01 供应商主档分页查询参数 */
export interface ScmSupplierMasterQuery extends PageDomain {
  keyword?: string
  supplierCode?: string
  supplierName?: string
  admissionStatus?: string
  cooperationStatus?: string
  riskLevel?: string
  managementLevelCode?: string
  categoryId?: string
  categoryDimension?: string
}

/** SCM G01 供应商主档（后端 SupplierVO，Long 主键序列化为字符串） */
export interface ScmSupplierMaster {
  id?: string
  supplierCode?: string
  supplierName?: string
  supplierNameEn?: string
  supplierShortName?: string
  registrationCountryCode?: string
  registrationType?: string
  hasRegistrationNo?: boolean
  legalRepresentative?: string
  registeredAddress?: string
  businessAddress?: string
  establishmentDate?: string
  registeredCapital?: number
  registeredCapitalCurrency?: string
  businessScope?: string
  admissionStatus?: string
  cooperationStatus?: string
  riskLevel?: string
  managementLevelCode?: string
  managementLevelChangeId?: string
  managementLevelUpdatedAt?: string
  currentProfileVersionId?: string
  profileVersion?: number
  supplierStatus?: string
  remark?: string
  createdBy?: string
  createdAt?: string
  updatedBy?: string
  updatedAt?: string
}

/** 供应商分类关系（详情接口附带） */
export interface ScmSupplierCategoryRel {
  id?: string
  categoryId?: string
  categoryCode?: string
  categoryName?: string
  categoryDimension?: string
  isPrimary?: number
  effectiveAt?: string
}

/** 供应商主档详情响应 */
export interface ScmSupplierMasterDetail {
  supplier?: ScmSupplierMaster
  categories?: ScmSupplierCategoryRel[]
}
