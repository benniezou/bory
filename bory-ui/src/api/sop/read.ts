import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { SopAckRequest, SopReadAck, SopReadRecord, SopViewRequest } from './types'

/**
 * 员工阅读与签收（对齐 SopReadController，/sop/read）
 * W04：员工身份一律取服务端登录态，请求体自报无效。
 */

/** 阅读上报（isAuthenticated 即可；仅 EFFECTIVE 版本可记录；返回阅读记录） */
export function reportView(data: SopViewRequest): Promise<AjaxResult<SopReadRecord>> {
  return request({ url: '/sop/read/view', method: 'post', data })
}

/** 版本签收（sop:read:ack；仅 EFFECTIVE；PENDING→ACKED，过期拒绝） */
export function ackVersion(data: SopAckRequest): Promise<AjaxResult<SopReadAck>> {
  return request({ url: '/sop/read/ack', method: 'post', data })
}

/** 我的签收（登录态过滤，可按 ackStatus 筛选） */
export function listMyAcks(query?: { ackStatus?: string; pageNum?: number; pageSize?: number }): Promise<TableDataInfo<SopReadAck>> {
  return request({ url: '/sop/read/my/acks', method: 'get', params: query })
}

/** 阅读记录（管理侧，sop:standard:list；query 为 SopReadRecord 字段） */
export function listReadRecords(query?: Partial<SopReadRecord> & { pageNum?: number; pageSize?: number }): Promise<TableDataInfo<SopReadRecord>> {
  return request({ url: '/sop/read/records', method: 'get', params: query })
}

/** 版本未签收清单（PENDING；管理侧盯未签收） */
export function listPendingAcks(
  versionId: string,
  query?: { pageNum?: number; pageSize?: number },
): Promise<TableDataInfo<SopReadAck>> {
  return request({ url: '/sop/read/version/' + versionId + '/pending', method: 'get', params: query })
}
