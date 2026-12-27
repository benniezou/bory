/** replay 组件内部共享类型（对齐后端快照 JSON 解析结构，空值容错） */

export interface EsopSnapshotContent {
  version?: Record<string, unknown>
  contentHash?: string
  steps: Array<Record<string, any>>
  medias: Array<Record<string, any>>
}

/** 当时标准（来自版本内容快照参数定义，K08 唯一合法取数源） */
export interface HistoricalParamStd {
  paramCode: string
  paramName?: string
  lowerLimit?: number | null
  upperLimit?: number | null
  unit?: string
}
