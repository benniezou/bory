import type { AjaxResult, TableDataInfo } from '@/types'
import request from '@/utils/request'
import type { SopTrainingRecord } from './types'

/**
 * 培训记录（对齐 SopTrainingController，/sop/training）
 * 登记归口 sop:standard:edit、查询归口 sop:standard:list（后端自裁决策）；
 * recordedBy/recordedTime 服务端注入，前端不传；培训结果与签收互不写。
 */

/** 培训记录分页（query 为 SopTrainingRecord 字段） */
export function listTraining(query?: Partial<SopTrainingRecord> & { pageNum?: number; pageSize?: number }): Promise<TableDataInfo<SopTrainingRecord>> {
  return request({ url: '/sop/training/list', method: 'get', params: query })
}

/** 登记培训记录（返回记录ID） */
export function addTraining(data: SopTrainingRecord): Promise<AjaxResult<string>> {
  return request({ url: '/sop/training', method: 'post', data })
}
