import request from '@/utils/request'
import type { AjaxResult, TableDataInfo } from '@/types'
import type {
  ScmSupplierSite,
  ScmSupplierSiteQuery,
  ScmSupplierSiteSaveRequest,
  ScmSupplierSiteUsage,
  ScmSupplierSiteVersion,
} from '@/types/api/scm/supplier/site'

// ==================== SCM G02 供应商地点 ====================

/** 分页查询供应商地点（supplierId 必填） */
export function listScmSupplierSite(
  query: ScmSupplierSiteQuery,
): Promise<TableDataInfo<ScmSupplierSite>> {
  return request({ url: '/scm/supplier/site/list', method: 'get', params: query })
}

/** 查询供应商地点详情（含当前用途） */
export function getScmSupplierSite(siteId: string): Promise<AjaxResult<ScmSupplierSite>> {
  return request({ url: '/scm/supplier/site/' + siteId, method: 'get' })
}

/** 查询供应商地点版本历史 */
export function listScmSupplierSiteVersions(
  siteId: string,
): Promise<AjaxResult<ScmSupplierSiteVersion[]>> {
  return request({ url: '/scm/supplier/site/' + siteId + '/versions', method: 'get' })
}

/** 查询供应商地点用途（includeHistory=true 返回历史用途） */
export function listScmSupplierSiteUsages(
  siteId: string,
  includeHistory = false,
): Promise<AjaxResult<ScmSupplierSiteUsage[]>> {
  return request({
    url: '/scm/supplier/site/' + siteId + '/usages',
    method: 'get',
    params: { includeHistory },
  })
}

/** 新增供应商地点（地点编码由后端生成） */
export function addScmSupplierSite(
  data: ScmSupplierSiteSaveRequest,
): Promise<AjaxResult<ScmSupplierSite>> {
  return request({ url: '/scm/supplier/site', method: 'post', data })
}

/** 修改供应商地点（必须携带 version 乐观锁） */
export function updateScmSupplierSite(
  siteId: string,
  data: ScmSupplierSiteSaveRequest,
): Promise<AjaxResult<ScmSupplierSite>> {
  return request({ url: '/scm/supplier/site/' + siteId, method: 'put', data })
}
