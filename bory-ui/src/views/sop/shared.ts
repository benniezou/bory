/**
 * SOP 前端共享口径（FE-01）
 *
 * 说明：状态枚举一律后端下发，本文件只做「展示级」按钮可用性（文档 §2.2 按钮矩阵），
 * 最终校验以后端为准（前端隐藏不构成安全控制）。
 */
import type { SopCategory, SopStandardRow } from '@/api/sop/types'

/** 版本七态（X01 基线口径，仅用于说明文案与排序展示，状态判定以后端为准） */
export const VERSION_STATUS_ORDER = [
  'DRAFT',
  'REVIEWING',
  'SCHEDULED',
  'EFFECTIVE',
  'SUSPENDED',
  'SUPERSEDED',
  'RETIRED',
] as const

/** 列表行按钮可用性（§2.2 矩阵，按“存在草稿版本”判定 DRAFT 列）——仅展示级 */
export function rowActions(row: SopStandardRow) {
  const hasDraft = !!row.draftVersionId
  return {
    /** 编辑主档：仅 DRAFT 阶段（内容冻结后不可） */
    canEditMaster: hasDraft,
    /** 内容维护：仅 DRAFT */
    canEditContent: hasDraft,
    /** 提交审核：仅 DRAFT */
    canSubmit: hasDraft,
    /** 基于此版新建：非 REVIEWING */
    canNewVersion: row.currentVersionStatus !== 'REVIEWING' && row.status === 'ACTIVE',
  }
}

/** 版本命令可用性（§6.2 流转图的展示级镜像；后端 SopVersionStateMachine 为权威） */
export function versionActions(status?: string) {
  return {
    submit: status === 'DRAFT',
    /** 维护内容/版本属性：DRAFT 原位可改 */
    editContent: status === 'DRAFT',
    editMeta: status === 'DRAFT',
    review: status === 'REVIEWING',
    publish: status === 'REVIEWING',
    suspend: status === 'REVIEWING' || status === 'SCHEDULED' || status === 'EFFECTIVE',
    resume: status === 'SUSPENDED',
    retire: !!status && status !== 'RETIRED',
    newVersion: status !== 'REVIEWING',
  }
}

/** 平铺分类列表 → el-tree-select 树（parentId 空为顶级；仅 ENABLED 可选由表单控制） */
export interface SopCategoryTreeNode extends Record<string, any> {
  id: string
  label: string
  disabled?: boolean
  children?: SopCategoryTreeNode[]
}

export function buildCategoryTree(list: SopCategory[]): SopCategoryTreeNode[] {
  const nodes = new Map<string, SopCategoryTreeNode>()
  list.forEach((c) => {
    if (c.id) {
      nodes.set(c.id, {
        id: c.id,
        label: [c.categoryCode, c.categoryName].filter(Boolean).join(' · '),
        disabled: c.status !== 'ENABLED',
        raw: c,
        children: [],
      })
    }
  })
  const roots: SopCategoryTreeNode[] = []
  list.forEach((c) => {
    const node = c.id ? nodes.get(c.id) : undefined
    if (!node) return
    const parent = c.parentId ? nodes.get(c.parentId) : undefined
    if (parent) parent.children!.push(node)
    else roots.push(node)
  })
  const sortRec = (arr: SopCategoryTreeNode[]) => {
    arr.sort((a, b) => (a.raw.sortNo ?? 0) - (b.raw.sortNo ?? 0))
    arr.forEach((n) => n.children && sortRec(n.children))
  }
  sortRec(roots)
  return roots
}

/** 生成发布/操作幂等键（requestKey uk，重试/断网补传） */
export function newRequestKey(prefix: string): string {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}

/** 解析策略快照 JSON（失败返回 null，不阻断渲染） */
export function parsePolicySnapshot(raw?: string): {
  policyCode?: string
  stageCount?: number
  stages?: Array<Record<string, any>>
} | null {
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch {
    return null
  }
}

/** 解析内容快照 JSON（四段式 {schema, base, steps[], media[]}） */
export function parseContentSnapshot(raw?: string): {
  schema?: string
  base?: Record<string, any>
  steps?: Array<Record<string, any>>
  media?: Array<Record<string, any>>
} | null {
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch {
    return null
  }
}
