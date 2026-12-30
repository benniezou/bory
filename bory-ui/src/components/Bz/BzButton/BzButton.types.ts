/**
 * BzButton 类型契约（对外单一出口，不含实现）
 */
export type BzButtonType = 'primary' | 'secondary' | 'text' | 'danger'
export type BzButtonSize = 'small' | 'default' | 'large'

export interface BzButtonProps {
  /** 视觉类型，默认 primary */
  type?: BzButtonType
  /** 尺寸档，默认 default；实际高度仍由当前密度档换算 */
  size?: BzButtonSize
  disabled?: boolean
  /** 加载中：禁用交互并阻止重复点击 */
  loading?: boolean
  /** 原生 button type，默认 button（避免在表单里误触发提交） */
  nativeType?: 'button' | 'submit' | 'reset'
  /** 占满父容器宽度 */
  block?: boolean
}

export interface BzButtonEmits {
  /** 仅在非 disabled / 非 loading 时触发 */
  (e: 'click', event: MouseEvent): void
}
