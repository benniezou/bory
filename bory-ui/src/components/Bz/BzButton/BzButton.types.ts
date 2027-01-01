/**
 * BzButton 类型契约（对外单一出口，不含实现）
 */
export type BzButtonVariant =
  | 'primary'
  | 'secondary'
  | 'text'
  | 'danger'
  | 'success'
  | 'warning'
  | 'info'

/**
 * 呈现形态（与 variant 色彩、density 高度三者正交）。
 * - solid：实心（默认，等价于 V1 现状）
 * - plain：浅底弱化
 * - link：文字链接式（透明底、无固定高度）
 * 注意：本类型不得引入任何控件高度档（D17-b 已冻结 BzButton.size）。
 */
export type BzButtonAppearance = 'solid' | 'plain' | 'link'

/**
 * 形状（纯圆角轴，与密度高度、控件尺寸完全无关）。
 * - rounded：默认圆角（跟随 --bz-comp-control-radius）
 * - circle：完全圆角；纯图标形态即正圆，带文字形态为胶囊
 * 注意：本类型同样不得引入任何控件高度档（D17-b 冻结 BzButton.size）。
 */
export type BzButtonShape = 'rounded' | 'circle'

export interface BzButtonProps {
  /** 视觉变体（色彩），默认 secondary */
  variant?: BzButtonVariant
  /** 呈现形态，默认 solid；与 variant、density 正交 */
  appearance?: BzButtonAppearance
  /** 形状，默认 rounded；只改圆角半径，不参与任何高度计算 */
  shape?: BzButtonShape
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
