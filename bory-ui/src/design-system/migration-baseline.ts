/**
 * EP 元素级迁移基线（T-13～T-26 替换前置门禁）
 * ---------------------------------------------------------------------------
 * 与骨架的差异（均为实测纠偏，见 docs/V1-CONTRACT/V1-CONTRACT-05/13-…md §6）：
 * 1. 数字一律用**当前快照实测值**，不使用早期表格里偏低的口径：
 *    旧表 el-icon 214/63、el-input-number 590/152、el-tree-select 44/2…
 *    实测 240/72、634/274、49/40（文件数系统性偏低 1.7～18 倍）。
 * 2. 挂起标记统一为 `EP-10-03`（连字符），文案 `BLOCKED_BY_EP-10-03`，
 *    与组件上 `data-blocked-by="EP-10-03"` 一致；不带下划线写法。
 * 3. 栅格（el-row / el-col）不设组件目标：`targetKind: 'layout-token'`。
 * 4. 只有 `targetKind: 'component'` 且目标目录真实存在时，`canMigrateMetric` 才放行。
 */

/**
 * component         目标件已落盘，可迁移
 * component-deferred 目标件未落盘，登记但不许迁移
 * layout-token      无组件目标，只靠令牌/约定收敛
 */
export type BzMigrationTargetKind = 'component' | 'component-deferred' | 'layout-token'

export interface BzMigrationMetric {
  /** EP 标签名（含 el- 前缀） */
  epTag: string
  /** 实测实例数（`rg -o -e '<el-x($|[ >/])' src`） */
  instances: number
  /** 实测文件数（`rg -l` 同口径） */
  files: number
  /** 目标件（组件名 / 布局令牌） */
  target: string
  targetKind: BzMigrationTargetKind
  /** 挂起原因；存在即禁止迁移 */
  blockedBy?: 'EP-10-03'
  /** 迁移批次建议 */
  batch: 1 | 2 | 3
  note?: string
}

/** 测量口径冻结记录：数字随树变化时必须重新实测并更新本注释 */
export const BZ_MIGRATION_MEASURE = {
  tree: 'bory-v1-contract-snapshot',
  measuredAt: '2026-12-31',
  command:
    "rg -o -e '<el-<tag>($|[ >/])' src | wc -l  /  rg -l -e '<el-<tag>($|[ >/])' src | wc -l",
  /** 跨行安全：标签独占一行时必须用 ($|[ >/]) 而不是 [ >/] */
  caveat: '单行正则 <el-x[ >/] 会漏计跨行标签，禁止使用',
} as const

export const BZ_EP_MIGRATION_BASELINE: readonly BzMigrationMetric[] = [
  {
    epTag: 'el-icon',
    instances: 240,
    files: 72,
    target: 'BzIcon',
    targetKind: 'component',
    blockedBy: 'EP-10-03',
    batch: 1,
    note: '目标件已落地但字形挂起，替换后语义先对齐、视觉不变',
  },
  {
    epTag: 'el-input-number',
    instances: 634,
    files: 274,
    target: 'BzInputNumber',
    targetKind: 'component',
    batch: 1,
    note: '契约 1:1；长尾分布：实例数=1 的文件 135 个',
  },
  {
    epTag: 'el-radio-button',
    instances: 132,
    files: 32,
    target: 'BzRadioGroup',
    targetKind: 'component',
    batch: 1,
    note: '已并入既有 BzRadioGroup 的 options + buttonMode',
  },
  {
    epTag: 'el-switch',
    instances: 161,
    files: 92,
    target: 'BzSwitch',
    targetKind: 'component',
    batch: 2,
    note: '先扫 active-text / inactive-text 用量',
  },
  {
    epTag: 'el-popover',
    instances: 6,
    files: 5,
    target: 'BzPopover',
    targetKind: 'component',
    batch: 2,
    note: '目标件未落盘；量小，人工替换优于 codemod',
  },
  {
    epTag: 'el-option-group',
    instances: 1,
    files: 1,
    target: 'BzSelect',
    targetKind: 'component',
    batch: 2,
    note: '单点手工，不进脚本',
  },
  {
    epTag: 'el-tree-select',
    instances: 49,
    files: 40,
    target: 'BzTreeSelect',
    targetKind: 'component',
    batch: 2,
    note: '批准动作③ 已落盘为「选择器壳 + BzTree 面板」（2027-01-01 集成树实测 49/40 与登记一致）：`:props` 49、`:data` 49、v-model 48、`node-key` 36、`value-key` 15 全部接线，取值键优先级与 EP tree.ts 同序；`show-checkbox`/`check-strictly`/`default-expand-all`/`filterable`/`lazy`/`accordion` 实测均 0 处，由 BzTree 底座承载但不作迁移前置；`filterable` 语义（EP filterNodeMethod 默认大小写不敏感）未移植，留待有调用点时另批裁决',
  },
  {
    epTag: 'el-drawer',
    instances: 400,
    files: 315,
    target: 'BzDrawer',
    targetKind: 'component',
    batch: 3,
    note: 'BzDrawer 已落盘（2027-01-01 集成树实测 400/315 与登记一致）；size carve-out 仍待裁定（D17），放行不等于批准执行',
  },
  {
    epTag: 'el-row',
    instances: 754,
    files: 377,
    target: '--bz-layout-gap',
    targetKind: 'layout-token',
    batch: 3,
    note: '栅格属业务布局，不造组件',
  },
  {
    epTag: 'el-col',
    instances: 3072,
    files: 364,
    target: '--bz-layout-gap',
    targetKind: 'layout-token',
    batch: 3,
    note: '栅格跨度靠令牌与约定，不造组件',
  },
]

export interface BzMigrateDecision {
  ok: boolean
  reason?: string
}

/**
 * 单个标签是否可迁移。
 * `existingTargets` 由调用方注入（例如迁移脚本传入实际存在的组件目录），
 * 便于纯函数测试，也避免本模块依赖文件系统。
 */
export function canMigrateMetric(
  metric: BzMigrationMetric | undefined,
  existingTargets: readonly string[] = [],
): BzMigrateDecision {
  if (!metric) return { ok: false, reason: 'UNKNOWN_EP_TAG' }
  if (metric.blockedBy) return { ok: false, reason: `BLOCKED_BY_${metric.blockedBy}` }
  if (metric.targetKind === 'layout-token') {
    return { ok: false, reason: 'LAYOUT_TOKEN_ONLY' }
  }
  if (metric.targetKind === 'component-deferred') {
    return { ok: false, reason: `TARGET_NOT_IMPLEMENTED:${metric.target}` }
  }
  if (existingTargets.length > 0 && !existingTargets.includes(metric.target)) {
    return { ok: false, reason: `TARGET_NOT_IMPLEMENTED:${metric.target}` }
  }
  return { ok: true }
}

/** 首次替换前的闸门：任一批次内存在 blocked 项即整批不可执行 */
export function canMigrateBatch(
  batch: 1 | 2 | 3,
  existingTargets: readonly string[] = [],
): BzMigrateDecision {
  const metrics = BZ_EP_MIGRATION_BASELINE.filter((m) => m.batch === batch)
  if (metrics.length === 0) return { ok: false, reason: `EMPTY_BATCH:${batch}` }
  for (const metric of metrics) {
    const decision = canMigrateMetric(metric, existingTargets)
    if (!decision.ok) return { ok: false, reason: `${metric.epTag} → ${decision.reason}` }
  }
  return { ok: true }
}
