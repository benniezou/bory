import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type {
  PositionRelation,
  PositionRelationQuery,
  PositionRelationSaveDTO
} from '@/types/api/hrm'

/** 查询岗位上下级关系分页列表 */
export function listPositionRelation(
  query: PositionRelationQuery
): Promise<TableDataInfo<PositionRelation[]>> {
  return request({ url: '/hrm/position-relation/list', method: 'get', params: query })
}

/** 查询涉及指定岗位的全部上下级关系 */
export function listPositionRelationByPosition(
  positionId: string
): Promise<AjaxResult<PositionRelation[]>> {
  return request({ url: '/hrm/position-relation/by-position/' + positionId, method: 'get' })
}

/** 查询岗位上下级关系详情 */
export function getPositionRelation(id: string): Promise<AjaxResult<PositionRelation>> {
  return request({ url: '/hrm/position-relation/' + id, method: 'get' })
}

/** 新增岗位上下级关系 */
export function addPositionRelation(
  data: PositionRelationSaveDTO
): Promise<AjaxResult<PositionRelation>> {
  return request({ url: '/hrm/position-relation', method: 'post', data })
}

/** 修改岗位上下级关系（上下级/类型/生效开始日服务端冻结） */
export function updatePositionRelation(
  data: PositionRelationSaveDTO
): Promise<AjaxResult<PositionRelation>> {
  return request({ url: '/hrm/position-relation', method: 'put', data })
}

/** 删除岗位上下级关系（逻辑删除） */
export function delPositionRelation(id: string): Promise<AjaxResult> {
  return request({ url: '/hrm/position-relation/' + id, method: 'delete' })
}
