import type { PageDomain } from '../../common'

/** SCM G02 供应商地点分页查询参数（supplierId 必填） */
export interface ScmSupplierSiteQuery extends PageDomain {
  supplierId?: string
  keyword?: string
  status?: string
  usageCode?: string
}

/** 地点用途选择项 */
export interface ScmSupplierSiteUsageSelection {
  usageCode: string
  isPrimary?: number
}

/** SCM G02 供应商地点保存请求 */
export interface ScmSupplierSiteSaveRequest {
  supplierId?: string
  siteName: string
  countryCode?: string
  province?: string
  city?: string
  district?: string
  address?: string
  longitude?: number
  latitude?: number
  contactName?: string
  contactPhone?: string
  status?: string
  usages?: ScmSupplierSiteUsageSelection[]
  version?: number
  changeReason?: string
}

/** 供应商地点用途（当前/历史） */
export interface ScmSupplierSiteUsage {
  id?: string
  supplierSiteId?: string
  usageCode?: string
  isPrimary?: number
  isCurrent?: number
  effectiveAt?: string
  expireAt?: string
  createdAt?: string
}

/** SCM G02 供应商地点 */
export interface ScmSupplierSite {
  id?: string
  supplierId?: string
  siteCode?: string
  siteName?: string
  countryCode?: string
  province?: string
  city?: string
  district?: string
  address?: string
  longitude?: number
  latitude?: number
  contactName?: string
  contactPhone?: string
  status?: string
  currentVersionId?: string
  version?: number
  createdAt?: string
  updatedAt?: string
  usages?: ScmSupplierSiteUsage[]
}

/** 供应商地点版本历史 */
export interface ScmSupplierSiteVersion {
  id?: string
  supplierSiteId?: string
  versionNo?: number
  changeReason?: string
  siteSnapshot?: string
  snapshotSchemaVersion?: number
  snapshotDigest?: string
  effectiveAt?: string
  createdAt?: string
}
