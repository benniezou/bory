/**
 * BzButton 类型契约（对外单一出口，不含实现）
 */
export type BzButtonVariant = 'primary' | 'secondary' | 'text' | 'danger'

export interface BzButtonProps {
  /** 视觉变体，默认 secondary */
  variant?: BzButtonVariant
  disabled?: boolean
  /** 加载中：禁用交互并阻止重复点击 */
  loading?: boolean
  /** 原生 button type，默认 button（避免在表单里误触发提交） */
  nativeType?: 'button' | 'submit' | 'reset'
  /** 占满父容器宽度 */
  block?: boolean
  /** 只显示图标：必须提供可访问名称（aria-label / aria-labelledby），DEV 期缺失会输出诊断 */
  iconOnly?: boolean
}

export interface BzButtonEmits {
  /** 仅在非 disabled / 非 loading 时触发 */
  (e: 'click', event: MouseEvent): void
}
