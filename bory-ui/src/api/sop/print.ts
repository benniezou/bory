import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { SopPrintIssue, SopPrintIssueRequest, SopPrintRecoverRequest } from './types'

/**
 * 受控打印台账（对齐 SopPrintController，/sop/print）
 * 唯一权限串 sop:print:issue；仅当前 EFFECTIVE 版本可发放；
 * 回收/遗失仅允许 ISSUED 行，追加留痕不改内容列。
 */

/** 发放台账分页（query 为 SopPrintIssue 字段） */
export function listPrintIssues(query?: Partial<SopPrintIssue> & { pageNum?: number; pageSize?: number }): Promise<TableDataInfo<SopPrintIssue>> {
  return request({ url: '/sop/print/list', method: 'get', params: query })
}

/** 发放（versionId/copyNo/issuedTo 必填；领用即带水印） */
export function issuePrint(data: SopPrintIssueRequest): Promise<AjaxResult<SopPrintIssue>> {
  return request({ url: '/sop/print/issue', method: 'post', data })
}

/** 回收 / 挂失（markLost=true 时 reason 必填） */
export function recoverPrint(id: string, data: SopPrintRecoverRequest): Promise<AjaxResult> {
  return request({ url: '/sop/print/' + id + '/recover', method: 'post', data })
}
