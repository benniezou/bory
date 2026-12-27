import type { AjaxResult } from '@/types'
import request from '@/utils/request'
import type { SopCategory } from './types'

/**
 * SOP 分类目录（对齐 SopCategoryController，/sop/category）
 * 多级树：接口返回平铺列表，树结构由前端按 parentId 组装。
 */

/** 分类平铺列表（权限 sop:standard:list） */
export function listCategory(query?: Partial<SopCategory>): Promise<AjaxResult<SopCategory[]>> {
  return request({ url: '/sop/category/list', method: 'get', params: query })
}

/** 分类详情 */
export function getCategory(id: string): Promise<AjaxResult<SopCategory>> {
  return request({ url: '/sop/category/' + id, method: 'get' })
}

/** 新增分类（同父同名 Service 层防护） */
export function addCategory(data: SopCategory): Promise<AjaxResult<string>> {
  return request({ url: '/sop/category', method: 'post', data })
}

/** 修改分类（需回传 version 乐观锁） */
export function updateCategory(data: SopCategory): Promise<AjaxResult> {
  return request({ url: '/sop/category', method: 'put', data })
}

/** 删除分类（逻辑删除） */
export function delCategory(id: string): Promise<AjaxResult> {
  return request({ url: '/sop/category/' + id, method: 'delete' })
}
