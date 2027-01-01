import { inject, provide, type ComputedRef, type InjectionKey } from 'vue'

/** Tab 名（v-model 值）：与 EP 口径一致，允许字符串或数字 */
export type BzTabName = string | number

/** BzTabPane 挂载时向 BzTabs 注册的记录（label/disabled/closable 保持响应式） */
export interface BzTabPaneRegistration {
  name: BzTabName
  label: ComputedRef<string>
  disabled: ComputedRef<boolean>
  /** pane 自身 closable 与 tabs 级 closable 的合并结果（任一为真即真） */
  closable: ComputedRef<boolean>
  /** tab 按钮与 tabpanel 的 id：aria-controls / aria-labelledby 双向关联用 */
  tabId: string
  panelId: string
}

export interface BzTabsContext {
  /** 当前激活名（含非受控兜底与「指向未注册名回落首个可用项」的解析结果） */
  activeName: ComputedRef<BzTabName | undefined>
  closable: ComputedRef<boolean>
  register: (pane: BzTabPaneRegistration) => void
  unregister: (pane: BzTabPaneRegistration) => void
  select: (name: BzTabName) => void
  requestRemove: (name: BzTabName) => void
}

export const BZ_TABS_KEY: InjectionKey<BzTabsContext> = Symbol('bz-tabs')

export function provideBzTabsContext(context: BzTabsContext): void {
  provide(BZ_TABS_KEY, context)
}

export function useBzTabsContext(): BzTabsContext | null {
  return inject(BZ_TABS_KEY, null)
}
