import type { BzTabName } from '../_internal/tabsContext.ts'

export type { BzTabName }

export interface BzTabPaneProps {
  /** 页签标题（EP label）。可动态变更（响应式进 tablist） */
  label?: string
  /** 页签名 = v-model 值（EP name）。未提供时回落 label，再回落内部 id */
  name?: BzTabName
  disabled?: boolean
  /** 单页签可关闭（EP pane closable），与 BzTabs closable 取并集 */
  closable?: boolean
  /** 懒挂载（EP lazy）：首次激活前不渲染内容；激活后 DOM 保留（keep-alive 语义） */
  lazy?: boolean
}
