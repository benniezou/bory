/**
 * BzDescriptions · 父子内部契约（库内私有，不从 Bz 入口导出）
 * ---------------------------------------------------------------------------
 * 为什么这两个组件必须共享一个内部模块：
 *  1. border 模式的跨列（span）与断行是**整行协同**问题——子件各自渲染算不出 colspan，
 *     也不可能在 CSS 里表达「本行剩余单位不足就整体换行」，因此边框模式由父件产出真 `<table>`；
 *  2. 父件读取子件的方式用「扫 slot 虚拟节点」而不是「子件挂载时自注册」：
 *     自注册依赖挂载顺序，v-if / v-for 增删与异步卸载都会让顺序与视觉顺序脱节；
 *     扫虚拟节点天然与 DOM 顺序一致，且 slot 内读了页面上的响应式数据就会随父件重渲染；
 *  3. 非 border 模式（详情页裸定义列表，EP 里占 1.5%）由子件自渲染 dl/dt/dd，
 *     断行交给 CSS Grid，父件只注入 column / direction / emptyText 等上下文。
 *
 * 命名口径：provide / use 成对导出，与 _internal/choiceContext.ts 一致。
 */
import { Comment, Fragment, Static, Text, inject, provide, type ComputedRef, type InjectionKey, type VNode } from 'vue'
import type { BzDescriptionsAlign, BzDescriptionsDirection } from '../BzDescriptions/BzDescriptions.types.ts'

/** 空值统一占位符：业务普查里 `—` 1276 处、`-` 829 处，收敛到全角破折号（视觉宽度稳定，不与连字符混淆） */
export const BZ_DESCRIPTIONS_EMPTY_TEXT = '—'
/** 占位符对屏幕阅读器不可见（避免朗读成「杠」），用这段文本补上真实语义 */
export const BZ_DESCRIPTIONS_EMPTY_ALT_TEXT = '无内容'

/** 子件标识：靠组件名匹配而非导入组件对象——避免 _internal 反向依赖组件目录造成循环 import */
const DESCRIPTIONS_ITEM_NAME = 'BzDescriptionsItem'

export interface BzDescriptionsContext {
  /** 每行项数（已归一为 >= 1 的整数） */
  column: ComputedRef<number>
  direction: ComputedRef<BzDescriptionsDirection>
  /** 边框模式：单元格由父件产出，子件不再自渲染 */
  border: ComputedRef<boolean>
  labelWidth: ComputedRef<string | undefined>
  labelAlign: ComputedRef<BzDescriptionsAlign | undefined>
  /** 容器级空值占位，子项 emptyText 未给时兜底；空串表示显式不占位 */
  emptyText: ComputedRef<string>
}

const descriptionsContextKey: InjectionKey<BzDescriptionsContext> = Symbol('BzDescriptionsContext')

export function provideBzDescriptionsContext(context: BzDescriptionsContext): void {
  provide(descriptionsContextKey, context)
}

/** 脱离容器单独使用时返回 null，子件按「独立定义列表项」降级渲染 */
export function useBzDescriptionsContext(): BzDescriptionsContext | null {
  return inject(descriptionsContextKey, null)
}

/** column 归一：非法值回落默认 3（EP 同款容错），BZ 不设隐式 0 列 */
export function normalizeBzDescriptionsColumn(value: unknown, fallback = 3): number {
  const n = Math.floor(Number(value))
  return Number.isFinite(n) && n >= 1 ? n : fallback
}

/** span 钳制：小于 1 视作 1，大于 column 时占满整行，避免在表格里留下永远填不满的洞 */
export function clampBzDescriptionsSpan(value: unknown, column: number): number {
  const n = Math.floor(Number(value))
  if (!Number.isFinite(n) || n <= 1) return 1
  return n > column ? column : n
}

function isItemVNode(value: unknown): boolean {
  if (!value || typeof value !== 'object') return false
  const type = (value as VNode).type as { name?: string; __name?: string } | undefined
  if (!type || typeof type !== 'object') return false
  return type.name === DESCRIPTIONS_ITEM_NAME || type.__name === DESCRIPTIONS_ITEM_NAME
}

/**
 * 判断 slot 渲染结果是否为「空值」。
 * 口径：null / undefined / false / 注释节点（v-if 关闭）/ 纯空白文本算空；
 *      数字 0 与字符串 '0' 是有效业务值，必须算非空（ERP 里数量为 0、折扣为 0 很常见）；
 *      渲染出元素或子组件的节点（图标、状态标签）即使没有文本也算非空。
 */
export function isBzDescriptionsContentEmpty(nodes: unknown): boolean {
  if (nodes === null || nodes === undefined || typeof nodes === 'boolean') return !nodes
  if (typeof nodes === 'string' || typeof nodes === 'number') return String(nodes).trim() === ''
  if (Array.isArray(nodes)) return nodes.every(isBzDescriptionsContentEmpty)
  if (typeof nodes !== 'object') return false

  const vnode = nodes as VNode
  const type = vnode.type
  if (type === Comment) return true
  if (type === Static) return false
  if (type === Text) return String(vnode.children ?? '').trim() === ''
  if (type === Fragment) return isBzDescriptionsContentEmpty(vnode.children)
  if (typeof type === 'string') {
    // 原生元素：没有 children 就是自闭合节点（图标类），视为有内容
    if (vnode.children === null || vnode.children === undefined) return false
    return isBzDescriptionsContentEmpty(vnode.children)
  }
  // 子组件：内部渲染结果此处不可知，保守判定为有内容
  return false
}

export interface BzDescriptionsItemModel {
  key: string
  label: string
  /** #label 插槽产物；未用插槽时为 null（此时 label 文本兜底） */
  labelNodes: unknown[] | null
  contentNodes: unknown[]
  hasLabel: boolean
  empty: boolean
  span: number
  align?: BzDescriptionsAlign
  emptyText: string
}

export interface BzDescriptionsCollectOptions {
  column: number
  emptyText: string
}

function slotNodes(slot: unknown): unknown[] {
  if (typeof slot !== 'function') return []
  const out = (slot as () => unknown)()
  return Array.isArray(out) ? out : [out]
}

/** 扫描默认插槽里的 BzDescriptionsItem 虚拟节点，读出排布与渲染所需的模型 */
export function collectBzDescriptionsItems(
  slotNodesValue: unknown,
  options: BzDescriptionsCollectOptions,
): BzDescriptionsItemModel[] {
  const items: BzDescriptionsItemModel[] = []

  const walk = (value: unknown): void => {
    if (Array.isArray(value)) {
      for (const child of value) walk(child)
      return
    }
    if (!value || typeof value !== 'object') return
    const vnode = value as VNode
    if (!isItemVNode(vnode)) {
      // 只穿透 Fragment（v-if / v-for 产物）；普通元素与子组件内部的项属于它们自己
      if (vnode.type === Fragment) walk(vnode.children)
      return
    }
    const props = (vnode.props ?? {}) as Record<string, unknown>
    const children = vnode.children as Record<string, (() => unknown) | undefined> | null
    const label = typeof props.label === 'string' ? props.label : props.label === undefined ? '' : String(props.label)
    const labelSlot = children?.label
    const labelNodes = typeof labelSlot === 'function' ? slotNodes(labelSlot) : null
    const contentNodes = slotNodes(children?.default)
    const emptyText = props.emptyText === undefined ? options.emptyText : String(props.emptyText)

    items.push({
      key: `bz-descriptions-cell-${items.length}`,
      label,
      labelNodes,
      contentNodes,
      hasLabel: labelNodes !== null || label.trim() !== '',
      empty: isBzDescriptionsContentEmpty(contentNodes),
      span: clampBzDescriptionsSpan(props.span, options.column),
      align: props.align as BzDescriptionsAlign | undefined,
      emptyText,
    })
  }

  walk(slotNodesValue)
  return items
}

export interface BzDescriptionsCellModel {
  item: BzDescriptionsItemModel
  kind: 'label' | 'content'
  colspan: number
  /** 无 label 的表头格：保留格位但视觉与朗读都退让，保证表格矩阵不缺列 */
  blank: boolean
}

/**
 * 排布算法。
 *  · horizontal：一行 2*column 个单位（label 占 1，content 占 2*span-1），装不下就整体换行；
 *  · vertical：一行 column 个单位，一组项先出表头行再出数值行（各自 span 相同），
 *    与 EP 的「上下结构」一致，且表头行用 th scope="col" 指向本列。
 */
export function buildBzDescriptionsRows(
  items: BzDescriptionsItemModel[],
  column: number,
  direction: BzDescriptionsDirection,
): BzDescriptionsCellModel[][] {
  const rows: BzDescriptionsCellModel[][] = []
  if (direction === 'vertical') {
    const units = column
    let group: BzDescriptionsItemModel[] = []
    let used = 0
    const flush = () => {
      if (!group.length) return
      const rowsForGroup: BzDescriptionsCellModel[][] = [
        group.map((item) => ({ item, kind: 'label', colspan: item.span, blank: !item.hasLabel })),
        group.map((item) => ({ item, kind: 'content', colspan: item.span, blank: false })),
      ]
      // 尾组不满行时把余量给最后一格，让纵向边框与上面的行对齐（EP 会留缺口）
      const rest = units - used
      if (rest > 0) {
        for (const row of rowsForGroup) row[row.length - 1].colspan += rest
      }
      rows.push(...rowsForGroup)
      group = []
      used = 0
    }
    for (const item of items) {
      if (used + item.span > units) flush()
      group.push(item)
      used += item.span
    }
    flush()
    return rows
  }

  const units = column * 2
  let row: BzDescriptionsCellModel[] = []
  let used = 0
  // 每行都必须凑满 2*column 个单位：不满行的最后一格吃满余量，
  // 否则该行边框数与整行不一致，视觉上会错列（EP 在此留缺口）
  const close = () => {
    if (!row.length) return
    const rest = units - used
    if (rest > 0) row[row.length - 1].colspan += rest
    rows.push(row)
    row = []
    used = 0
  }
  for (const item of items) {
    const need = item.span * 2
    if (used + need > units) close()
    row.push({ item, kind: 'label', colspan: 1, blank: !item.hasLabel })
    row.push({ item, kind: 'content', colspan: need - 1, blank: false })
    used += need
  }
  close()
  return rows
}
