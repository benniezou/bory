/**
 * BzBadge · T-16
 * 徽章薄壳：包住目标元素，在其右上角输出计数或圆点。
 * 与 BzTag 的区别：Tag 是可关闭的标签实体，Badge 是附着在宿主上的状态标记，不占布局流。
 *
 * 冻结口径：
 *  - 不接受 size / density prop。盒子尺寸走 --bz-comp-tag-height，密度由祖先 [data-bz-density] 决定；
 *  - 默认 tone 为 danger（未读数），这是**颜色**默认，不涉及密度默认。
 */
export type BzBadgeTone = 'danger' | 'primary'

export interface BzBadgeProps {
  /** 显示值：数字超过 max 显示 `${max}+`；传空字符串/null 且非圆点时不渲染 */
  value?: number | string | null
  /** 数字上限，超出显示 max+ */
  max?: number
  /** 圆点形态，不显示数值 */
  isDot?: boolean
  /** 强制不渲染（保留宿主布局） */
  hidden?: boolean
  tone?: BzBadgeTone
  /** 无障碍名称。不传则徽章为装饰（aria-hidden="true"），语义由宿主说明 */
  label?: string
}
