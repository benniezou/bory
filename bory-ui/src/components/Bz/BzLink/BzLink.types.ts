/**
 * BzLink 类型契约（对外单一出口，不含实现）
 * 对位 Element Plus el-link（普查 33 处调用），差异见映射表：
 *  - `type` → `tone`（与 BzTag / BzBadge 同一命名轴）；
 *  - `icon` prop 不支持，改用 #icon 插槽（与 BzButton 一致，普查零 icon 用量）；
 *  - `underline` 兼容 boolean（EP 旧口径：true=always，false=hover）与三档字符串。
 */
export type BzLinkTone = 'normal' | 'primary' | 'success' | 'warning' | 'danger' | 'info'

/** 下划线策略：always 常显 / hover 悬停显（默认）/ never 不显示 */
export type BzLinkUnderline = 'always' | 'hover' | 'never'

export interface BzLinkProps {
  /** 语义色档，默认 normal（正文色，悬停转主色） */
  tone?: BzLinkTone
  /** 存在时渲染 <a>，否则渲染可点击 <button type="button"> */
  href?: string
  /** 外链：自动 target=_blank + rel=noopener noreferrer，并输出无障碍「新窗口」标识 */
  external?: boolean
  /** 下划线策略；boolean 为 EP 兼容输入：true→always，false→hover */
  underline?: BzLinkUnderline | boolean
  /** 禁用：移出 Tab 序（tabindex=-1）、aria-disabled，且不响应 click */
  disabled?: boolean
}

export interface BzLinkEmits {
  /** disabled 时不触发 */
  (e: 'click', event: MouseEvent): void
}
