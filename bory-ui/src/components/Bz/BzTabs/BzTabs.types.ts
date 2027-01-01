import type { BzTabName } from '../_internal/tabsContext.ts'

export type { BzTabName }

/**
 * 视觉形态（替代 EP el-tabs 的 `type`）：
 * - line：默认下划线（EP 无 type）
 * - card：卡片页签（EP type="card"）
 * - border-card：边框容器页签（EP type="border-card"，实测 5 处）
 */
export type BzTabsVariant = 'line' | 'card' | 'border-card'

export interface BzTabsProps {
  /** v-model；受控激活名。未绑定时走内部兜底（默认首个可用 pane） */
  modelValue?: BzTabName
  variant?: BzTabsVariant
  /** 各 tab 等分撑满（EP stretch，实测 1 处） */
  stretch?: boolean
  /** 全局可关闭（EP closable；业务实测 0 处，API 对齐保留）。关闭动作发 tabRemove，由父端移除数据 */
  closable?: boolean
}

export interface BzTabsEmits {
  (e: 'update:modelValue', name: BzTabName): void
  /** 激活项真实变化时触发（EP @tab-change） */
  (e: 'tabChange', name: BzTabName): void
  /** 点击关闭图标时触发（EP @tab-remove），组件自身不移除 pane */
  (e: 'tabRemove', name: BzTabName): void
}
