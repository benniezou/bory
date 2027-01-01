import { inject, provide, type ComputedRef, type InjectionKey } from 'vue'

/**
 * BzCollapse 父子上下文（沿用 _internal/choiceContext.ts 的 InjectionKey + provide/use 模式）
 * ------------------------------------------------------------------
 * 与 choiceContext 的差异：折叠面板不需要「集合导航」（方向键在兄弟间移动），
 * 子项只要能读到当前展开集合并上报开合，因此这里**不做条目注册表**，
 * 避免在子组件 setup 阶段反向写父组件响应式状态触发额外渲染。
 * 禁用项由条目自身把关（disabled 时既不展开也不上报），父级无需知道谁被禁用。
 */

/** 展开项标识：EP 的 name 允许 string | number */
export type BzCollapseName = string | number

/**
 * v-model 载荷。
 *  - `undefined` = 非受控（EP 实测 2/2 调用点就是不写 v-model，必须开箱可用）
 *  - 数组 = 多选
 *  - 标量 / null = accordion 模式
 */
export type BzCollapseModelValue = BzCollapseName[] | BzCollapseName | null

export interface BzCollapseContext {
  accordion: ComputedRef<boolean>
  /** 当前展开项名（已按 accordion 归一为「最多一项」） */
  activeNames: ComputedRef<BzCollapseName[]>
  isOpen: (name: BzCollapseName) => boolean
  toggle: (name: BzCollapseName) => void
}

export const BZ_COLLAPSE_KEY: InjectionKey<BzCollapseContext> = Symbol('bz-collapse')

export function provideBzCollapseContext(context: BzCollapseContext): void {
  provide(BZ_COLLAPSE_KEY, context)
}

export function useBzCollapseContext(): BzCollapseContext | null {
  return inject(BZ_COLLAPSE_KEY, null)
}

/** 把受控载荷归一为「展开名数组」；null / undefined 归一为空数组 */
export function normalizeBzCollapseModelValue(value: BzCollapseModelValue | undefined): BzCollapseName[] {
  if (value === undefined || value === null) return []
  return Array.isArray(value) ? [...value] : [value]
}
