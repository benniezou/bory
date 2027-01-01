/**
 * EP 元素级迁移基线（T-13～T-26 替换前置门禁）
 * ---------------------------------------------------------------------------
 * 与骨架的差异（均为实测纠偏，见 docs/V1-CONTRACT/V1-CONTRACT-05/13-…md §6）：
 * 1. 数字一律用**当前快照实测值**，不使用早期表格里偏低的口径：
 *    旧表 el-icon 214/63、el-input-number 590/152、el-tree-select 44/2…
 *    实测 240/72、634/274、49/40（文件数系统性偏低 1.7～18 倍）。
 *    2027-01-02 收尾批次曾把 el-icon 改登 241/73 并归因于「先行断言新口径复测」，
 *    实证为误：同一棵树上旧口径 `($|[ >/])` 同样得 241/73，正则变更本身不改任何数字；
 *    差值 1 处全部来自 BZ 自身契约注释里照抄的 el-icon 开标签字面量
 *    （src/components/Bz/BzMenuItem/BzMenuItem.types.ts:8）自污染。
 *    排除 BZ 自身后回到 **240/72**，即原登记值是对的，那次改动属回归、已回退。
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
  /** 实测实例数（口径见 BZ_MIGRATION_MEASURE.command：先行断言正则 + 排除 BZ 自身目录） */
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
  /**
   * 本文件所有数字绑定的集成树 Commit SHA（快照自洽：禁止跨提交混用数字与测试结果）。
   * 首次实测于 51e3cb66；并入 BzPagination 与普查专项后在 3c338c04 全 15 项逐一复测，
   * 结果逐项相同（两个并入批次只在排除目录内新增代码，不新增业务侧调用点）。
   * 该字段指向**最近一次四通道全绿且复测数字一致的树**而非本提交自身（提交无法自指）；
   * 仅改注释或本字段的提交不改变任何计数，改动一旦触及 src 业务面必须重新实测并推进本字段。
   */
  commit: '3c338c04',
  command:
    "rg --pcre2 -o -e '<el-<tag>(?=[\\s/>]|$)' --glob '!src/components/Bz/**' --glob '!src/design-system/**' -g '*.vue' -g '*.ts' -g '*.tsx' -g '*.js' src | wc -l  /  rg --pcre2 -l 同正则 同排除 | wc -l",
  /**
   * 口径规则（2027-01-02 定稿，两条都是**收紧**，未降低任何门禁）：
   * 1. 先行断言 `(?=[\s/>]|$)` 不消费分隔符，并限定 .vue/.ts/.tsx/.js 四类文件。
   *    跨行安全：标签独占一行时命中 `\s`。旧口径 `($|[ >/])` 在本树同样实测该值，
   *    可见正则切换本身不改变任何数字。
   * 2. 必须排除 `src/components/Bz/**` 与 `src/design-system/**`。台账统计的是
   *    **待迁移的业务侧 EP 调用点**，BZ 组件与设计系统自身文档里会照抄 el-* 开标签
   *    字面量做语义对照，计入即自污染。实测 el-icon：全量 241/73 → 排除后 240/72；
   *    el-tree-select：全量 51/41 → 排除后 49/40。本文件自己也不许写 el-* 字面量。
   */
  denominator: {
    distinctElTags: 65,
    instances: 46927,
    files: 871,
    coveredInstances: 5706,
    note: '同排除口径下对 src 全量 el-* 标签的普查（51e3cb66）。本台账覆盖 15 个标签 ≈ 标签数 23.1%、实例数 12.2%，属抽样而非穷举。未覆盖的大头：el-table-column 8335 / el-form-item 7719 / el-descriptions-item 4796 / el-input 3857 / el-button 3609 / el-option 2276 / el-select 2049 / el-tag 1378 / el-table 995 / el-dialog 750',
  },
  caveat:
    '单行正则「标签名 + 单个字符类分隔符」会漏计跨行标签，禁止使用；「非贪婪匹配到第一个 > 」会在属性表达式里的箭头函数处提前截断，只保证下界，禁止用作终值；开标签切片普查不统计插槽子节点（如 template #default），子节点数须另测',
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
    note: '目标件已落地但字形挂起，替换后语义先对齐、视觉不变；240/72 为排除 BZ 自身后的复核实测值',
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
    note: '批准动作③ 已落盘为「选择器壳 + BzTree 面板」（51e3cb66 实测 49/40 与登记一致）：`:props` 49、`:data` 49、v-model/:model-value 49、`node-key` 36、`value-key` 15 全部接线，取值键优先级与 EP tree.ts 同序。属性切片实测（同排除口径）：`check-strictly` 49/40、`filterable` 28/21、`default-expand-all` 9/9、`multiple` 2/2、`#default` 插槽点 1、`ref` 取值为 0；`show-checkbox`/`lazy`/`accordion` 实测 0 处，由 BzTree 底座承载但不作迁移前置。早先版本把 `check-strictly`/`default-expand-all`/`filterable` 一并登记为 0 处属普查失实——截断正则遇属性表达式里的箭头函数提前收尾，只给出下界；由引号与花括号深度感知的标签解析器结清。`filterable` 已实现（默认判定对齐 EP filterNodeMethod 的大小写不敏感语义 + 转义后编译正则），不再是待裁决项；`ref` 方法面（getCurrentNode 等）在无调用点前不移植',
  },
  {
    epTag: 'el-pagination',
    instances: 241,
    files: 212,
    target: 'BzPagination',
    targetKind: 'component',
    batch: 2,
    note: '51e3cb66 补登：此前台账**漏条目**（非口径分歧）。241 处实例分布在 212 个文件，平均每文件 1.14 处，属高度分散的长尾。目标件 BzPagination 已由 bz06 专项落盘（6ab7a4ec，三层单源 + 36 例契约）。现网语义基准是业务封装层的 ErpPagination（主仓 erp 组件目录下，非 BZ 包内资产），跳页、每页条数切换、total 文案三处语义差异仍属待裁决项（含 change 载荷字段名 {page} vs {currentPage}），未裁决前禁止批量替换',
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
    instances: 753,
    files: 376,
    target: '--bz-layout-gap',
    targetKind: 'layout-token',
    batch: 3,
    note: '栅格属业务布局，不造组件。753/376 为冻结口径实测；旧登记 754/377 来自**未限扩展名**的普查，多算的 1 处是 src/assets/styles/legacy-pages.scss 里的注释文本、不是调用点。2ee24db5 与 51e3cb66 两棵树上均为 753，差值纯属口径而非树漂移',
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
