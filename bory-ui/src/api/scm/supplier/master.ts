import request from '@/utils/request'
import type { AjaxResult, TableDataInfo } from '@/types'
import type {
  ScmSupplierMaster,
  ScmSupplierMasterDetail,
  ScmSupplierMasterQuery,
} from '@/types/api/scm/supplier/master'

// ==================== SCM G01 供应商主档 ====================

/** 分页查询 SCM 供应商主档 */
export function listScmSupplierMaster(
  query: ScmSupplierMasterQuery,
): Promise<TableDataInfo<ScmSupplierMaster>> {
  return request({ url: '/scm/supplier/master/list', method: 'get', params: query })
}

/** 查询 SCM 供应商主档详情（含分类关系） */
export function getScmSupplierMaster(id: string): Promise<AjaxResult<ScmSupplierMasterDetail>> {
  return request({ url: '/scm/supplier/master/' + id, method: 'get' })
}
