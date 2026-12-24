import type { PageDomain } from '../../common'

/** SCM G03 生产来源主体分页查询参数 */
export interface ScmSupplierSourceQuery extends PageDomain {
  keyword?: string
  sourceType?: string
  verificationStatus?: string
  cooperationStatus?: string
}

/** SCM G03 生产来源主体保存请求 */
export interface ScmSupplierSourceSaveRequest {
  sourceName: string
  sourceType: string
  registrationCountryCode?: string
  registrationNo?: string
  legalRepresentative?: string
  registeredAddress?: string
  verificationStatus?: string
  cooperationStatus?: string
  version?: number
  changeReason?: string
}

/** SCM G03 生产来源主体（后端不返回明文 registrationNo） */
export interface ScmSupplierSource {
  id?: string
  sourceCode?: string
  sourceName?: string
  sourceType?: string
  registrationCountryCode?: string
  hasRegistrationNo?: boolean
  legalRepresentative?: string
  registeredAddress?: string
  verificationStatus?: string
  cooperationStatus?: string
  currentVersionId?: string
  version?: number
  createdAt?: string
  updatedAt?: string
}

/** 生产来源主体版本历史 */
export interface ScmSupplierSourceVersion {
  id?: string
  sourceId?: string
  versionNo?: number
  changeReason?: string
  sourceSnapshot?: string
  snapshotSchemaVersion?: number
  snapshotDigest?: string
  effectiveAt?: string
  createdAt?: string
}

/** 供应商-生产来源关系查询参数（supplierId/sourceId 至少一项） */
export interface ScmSupplierSourceRelationQuery {
  supplierId?: string
  sourceId?: string
  relationshipType?: string
  relationshipStatus?: string
  verificationStatus?: string
  includeHistory?: boolean
}

/** 供应商-生产来源关系保存请求 */
export interface ScmSupplierSourceRelationSaveRequest {
  supplierId?: string
  sourceId?: string
  relationshipType: string
  authorizationNo?: string
  authorizationFileId?: string
  verificationStatus?: string
  relationshipStatus?: string
  effectiveAt?: string
  expireAt?: string
  versionNo?: number
}

/** 供应商-生产来源关系 */
export interface ScmSupplierSourceRelation {
  id?: string
  supplierId?: string
  sourceId?: string
  relationshipType?: string
  authorizationNo?: string
  authorizationFileId?: string
  verificationStatus?: string
  relationshipStatus?: string
  effectiveAt?: string
  expireAt?: string
  isCurrent?: number
  versionNo?: number
  createdAt?: string
}

/** SCM G03 生产地点分页查询参数（sourceId 必填） */
export interface ScmSupplierSourceSiteQuery extends PageDomain {
  sourceId?: string
  keyword?: string
  siteStatus?: string
  verificationStatus?: string
}

/** SCM G03 生产地点保存请求 */
export interface ScmSupplierSourceSiteSaveRequest {
  sourceId?: string
  sourceSiteName: string
  countryCode?: string
  province?: string
  city?: string
  address?: string
  productionScope?: string
  verificationStatus?: string
  siteStatus?: string
  version?: number
  changeReason?: string
}

/** SCM G03 生产地点 */
export interface ScmSupplierSourceSite {
  id?: string
  sourceId?: string
  sourceSiteCode?: string
  sourceSiteName?: string
  countryCode?: string
  province?: string
  city?: string
  address?: string
  productionScope?: string
  verificationStatus?: string
  siteStatus?: string
  currentVersionId?: string
  version?: number
  createdAt?: string
}

/** 生产地点版本历史 */
export interface ScmSupplierSourceSiteVersion {
  id?: string
  sourceSiteId?: string
  versionNo?: number
  changeReason?: string
  siteSnapshot?: string
  snapshotSchemaVersion?: number
  snapshotDigest?: string
  effectiveAt?: string
  createdAt?: string
}
