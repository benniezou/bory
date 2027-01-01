/**
 * EP 元素级迁移基线（T-13～T-26 替换前置门禁）
 * ---------------------------------------------------------------------------
 * 与骨架的差异（均为实测纠偏，见 docs/V1-CONTRACT/V1-CONTRACT-05/13-…md §6）：
 * 1. 数字一律用**当前快照实测值**，不使用早期表格里偏低的口径：
 *    旧表 el-icon 214/63、el-input-number 590/152、el-tree-select 44/2…
 *    实测 241/73、634/274、49/40（文件数系统性偏低 1.7～18 倍；el-icon 为
 *    2027-01-02 新口径 (?=[\s/>]|$) 复测值，旧口径产物为 240/72）。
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
  /** 实测实例数（口径见 BZ_MIGRATION_MEASURE.command，2027-01-02 起为先行断言正则） */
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
  measuredAt: '2027-01-02',
  command:
    "rg --pcre2 -o -e '<el-<tag>(?=[\\s/>]|$)' -g '*.vue' -g '*.ts' -g '*.tsx' -g '*.js' src | wc -l  /  rg --pcre2 -l 同正则 | wc -l",
  /**
   * 口径变更（2027-01-02 收尾批次）：由消费分隔符的 ($|[ >/]) 改为**不消费**分隔符的
   * 先行断言 (?=[\s/>]|$)，并限定 .vue/.ts/.tsx/.js 四类文件。
   * 旧口径会把 `<el-icon\n` 的换行吃进 `$` 分支前多吞一格（对 `>`/`/` 紧邻形态存在漏计），
   * 新口径下 el-icon 实测 241/73（旧登记 240/72 系旧正则 + 未限扩展名混合口径产物）。
   * 跨行安全依旧成立：标签独占一行时先行断言命中 \s。
   */
  caveat: '单行正则 <el-x[ >/] 会漏计跨行标签，禁止使用',
} as const

export const BZ_EP_MIGRATION_BASELINE: readonly BzMigrationMetric[] = [
  {
    epTag: 'el-icon',
    instances: 241,
    files: 73,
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
  // ---- 收尾批次（residual · 2027-01-02 新口径实测） ----
  {
    epTag: 'el-scrollbar',
    instances: 14,
    files: 9,
    target: 'BzScrollbar',
    targetKind: 'component',
    batch: 3,
    note: 'BzScrollbar 已落盘（14/9；其中 3 处在布局层 ScrollPane/Sidebar/HeaderSearch，迁移需单独授权）。语义对齐：三段式根>wrap>view、height/maxHeight 施加于 wrap、tag 动态视图标签、wrap-class/view-class 透传、轨道显隐对齐 EP thumb（always 或 悬停且溢出，不溢出时轨道不出现）。差异点：@scroll 为 rAF 节流后抛 {scrollTop,scrollLeft}（EP 原样透传、自带 update/scrollTo/setScrollTop/setScrollLeft 已全部对齐）；未移植：native（由 .bz-scroll-area 工具类承接既有路线 A 裁决）、distance/end-reached、min-size、accessibity tabindex 注入、EP GAP=4px 端隙微调。历史路线 A 裁决（不建 JS 组件）与本件并存：布局层调用点仍允许走工具类，本批次只落组件与契约，不动调用点',
  },
  {
    epTag: 'el-image',
    instances: 1,
    files: 1,
    target: 'BzImage',
    targetKind: 'component',
    batch: 3,
    note: '单点（components/ImagePreview）。语义对齐：src/fit（inline object-fit）、preview-src-list + preview-teleported（Teleport 蒙层）、错误态 #error 插槽兜底。未移植：lazy/scroll-container、#loading、完整 viewer（多图切换/缩放/旋转/工具栏）、z-index prop；现网预览走 BzImage 内置最小查看器，接入前需人工比对交互',
  },
  {
    epTag: 'el-transfer',
    instances: 1,
    files: 1,
    target: 'BzTransfer',
    targetKind: 'component',
    batch: 3,
    note: '单点（components/RightToolbar 列显隐）。语义对齐：modelValue=右侧键集合、data={key,label,disabled}、titles、change(value,direction,movedKeys) 三参同 EP；disabled 两侧均不可勾选/移动；移动后保持既有顺序+新移入的稳定序。未移植：filterable、左右默认勾选（left/right-default-checked）、双击整行移动、props 字段重映射、render-content、button-operation',
  },
  {
    epTag: 'el-breadcrumb',
    instances: 1,
    files: 1,
    target: 'BzBreadcrumb',
    targetKind: 'component',
    batch: 3,
    note: '单点（layout Breadcrumb）。el-breadcrumb-item 实测同为 1/1，按「组件 vs options」裁决并入 items 数组（item={text,to,noRedirect}），不建独立子件。语义对齐：separator 字符串、末项与 noRedirect 渲染为不可点 span（aria-current=page）、其余渲染 a 并抛 select。未移植：item :to 的路由器跳转（BZ 层不依赖 vue-router，导航由调用方 select 处理，与现网自导航一致）、separator-icon',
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
