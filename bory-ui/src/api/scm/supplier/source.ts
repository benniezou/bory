import request from '@/utils/request'
import type { AjaxResult, TableDataInfo } from '@/types'
import type {
  ScmSupplierSource,
  ScmSupplierSourceQuery,
  ScmSupplierSourceRelation,
  ScmSupplierSourceRelationQuery,
  ScmSupplierSourceRelationSaveRequest,
  ScmSupplierSourceSaveRequest,
  ScmSupplierSourceSite,
  ScmSupplierSourceSiteQuery,
  ScmSupplierSourceSiteSaveRequest,
  ScmSupplierSourceSiteVersion,
  ScmSupplierSourceVersion,
} from '@/types/api/scm/supplier/source'

// ==================== SCM G03 生产来源主体 ====================

/** 分页查询生产来源主体 */
export function listScmSupplierSource(
  query: ScmSupplierSourceQuery,
): Promise<TableDataInfo<ScmSupplierSource>> {
  return request({ url: '/scm/supplier/source/list', method: 'get', params: query })
}

/** 查询生产来源主体详情 */
export function getScmSupplierSource(sourceId: string): Promise<AjaxResult<ScmSupplierSource>> {
  return request({ url: '/scm/supplier/source/' + sourceId, method: 'get' })
}

/** 查询生产来源主体版本历史 */
export function listScmSupplierSourceVersions(
  sourceId: string,
): Promise<AjaxResult<ScmSupplierSourceVersion[]>> {
  return request({ url: '/scm/supplier/source/' + sourceId + '/versions', method: 'get' })
}

/** 新增生产来源主体（编码由后端生成） */
export function addScmSupplierSource(
  data: ScmSupplierSourceSaveRequest,
): Promise<AjaxResult<ScmSupplierSource>> {
  return request({ url: '/scm/supplier/source', method: 'post', data })
}

/** 修改生产来源主体（必须携带 version 乐观锁） */
export function updateScmSupplierSource(
  sourceId: string,
  data: ScmSupplierSourceSaveRequest,
): Promise<AjaxResult<ScmSupplierSource>> {
  return request({ url: '/scm/supplier/source/' + sourceId, method: 'put', data })
}

// ==================== SCM G03 供应商与生产来源关系 ====================

/** 查询关系列表（不分页，supplierId/sourceId 至少一项） */
export function listScmSupplierSourceRelation(
  query: ScmSupplierSourceRelationQuery,
): Promise<AjaxResult<ScmSupplierSourceRelation[]>> {
  return request({ url: '/scm/supplier/source/rel/list', method: 'get', params: query })
}

/** 查询关系详情 */
export function getScmSupplierSourceRelation(
  relId: string,
): Promise<AjaxResult<ScmSupplierSourceRelation>> {
  return request({ url: '/scm/supplier/source/rel/' + relId, method: 'get' })
}

/** 查询关系版本历史（同一供应商+来源+关系类型的全部版本） */
export function listScmSupplierSourceRelationHistory(
  relId: string,
): Promise<AjaxResult<ScmSupplierSourceRelation[]>> {
  return request({ url: '/scm/supplier/source/rel/' + relId + '/history', method: 'get' })
}

/** 新增关系 */
export function addScmSupplierSourceRelation(
  data: ScmSupplierSourceRelationSaveRequest,
): Promise<AjaxResult<ScmSupplierSourceRelation>> {
  return request({ url: '/scm/supplier/source/rel', method: 'post', data })
}

/** 修改关系（必须携带 versionNo 乐观锁，归属不可变更） */
export function updateScmSupplierSourceRelation(
  relId: string,
  data: ScmSupplierSourceRelationSaveRequest,
): Promise<AjaxResult<ScmSupplierSourceRelation>> {
  return request({ url: '/scm/supplier/source/rel/' + relId, method: 'put', data })
}

// ==================== SCM G03 生产地点 ====================

/** 分页查询生产地点（sourceId 必填） */
export function listScmSupplierSourceSite(
  query: ScmSupplierSourceSiteQuery,
): Promise<TableDataInfo<ScmSupplierSourceSite>> {
  return request({ url: '/scm/supplier/source/site/list', method: 'get', params: query })
}

/** 查询生产地点详情 */
export function getScmSupplierSourceSite(
  siteId: string,
): Promise<AjaxResult<ScmSupplierSourceSite>> {
  return request({ url: '/scm/supplier/source/site/' + siteId, method: 'get' })
}

/** 查询生产地点版本历史 */
export function listScmSupplierSourceSiteVersions(
  siteId: string,
): Promise<AjaxResult<ScmSupplierSourceSiteVersion[]>> {
  return request({ url: '/scm/supplier/source/site/' + siteId + '/versions', method: 'get' })
}

/** 新增生产地点（编码由后端生成） */
export function addScmSupplierSourceSite(
  data: ScmSupplierSourceSiteSaveRequest,
): Promise<AjaxResult<ScmSupplierSourceSite>> {
  return request({ url: '/scm/supplier/source/site', method: 'post', data })
}

/** 修改生产地点（必须携带 version 乐观锁） */
export function updateScmSupplierSourceSite(
  siteId: string,
  data: ScmSupplierSourceSiteSaveRequest,
): Promise<AjaxResult<ScmSupplierSourceSite>> {
  return request({ url: '/scm/supplier/source/site/' + siteId, method: 'put', data })
}
