import type { BzButtonShape, BzButtonVariant } from '../BzButton/BzButton.types.ts'
import type { BzIconSize } from '../BzIcon/BzIcon.types.ts'

/**
 * BzIconButton · T-14
 * ---------------------------------------------------------------
 * 不新建按钮实现：本组件是 BzButton 的 iconOnly 形态薄壳，
 * 复用 04-02c 已冻结的能力（#icon 插槽 / icon-only 尺寸 / aria 校验 / spinner）。
 * 因此不存在第二份可访问性逻辑，也不接受 density prop。
 */
export interface BzIconButtonProps {
  /** 图标名，透传给 BzIcon（BLOCKED_BY_EP-10-03 占位） */
  name?: string
  /** 必需的可访问名，最终落到 <button aria-label> */
  label: string
  /** 图标字形尺寸（carve-out，非控件高度） */
  size?: BzIconSize
  variant?: BzButtonVariant
  /** 形状（圆角轴）：纯图标形态下 circle 为正圆，用于工具栏圆形图标按钮 */
  shape?: BzButtonShape
  loading?: boolean
  disabled?: boolean
  nativeType?: 'button' | 'submit' | 'reset'
}
