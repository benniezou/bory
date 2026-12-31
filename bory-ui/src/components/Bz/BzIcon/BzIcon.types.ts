export type BzIconSize = number | string

/**
 * BzIcon · T-13 / S2-1（挂起态）
 * ---------------------------------------------------------------
 * 字形库（lucide / EP_ICON_REGISTRY）尚未定案，EP-10-03 已被否决合并，
 * 因此本组件只提供「图标位」的尺寸、可访问性与挂起标记，不渲染真实字形。
 *
 * 契约要点：
 *  1. 不接受 density prop：局部密度只由祖先 [data-bz-density] 决定（冻结口径 #10）；
 *  2. size 仅表示图标字形像素，属 D17 的显式 carve-out，未传时走 --bz-comp-icon-size；
 *  3. decorative 默认 true（对辅助技术隐藏）；非装饰模式必须给 label，否则 DEV 诊断。
 */
export interface BzIconProps {
  /** 图标名：当前仅作占位标识与 data-icon-name 输出 */
  name?: string
  /** 字形像素尺寸；number 按 px 处理，string 原样透传为 CSS 值 */
  size?: BzIconSize
  /** 非装饰模式下的可访问名 */
  label?: string
  /** 装饰性图标对辅助技术隐藏，默认 true */
  decorative?: boolean
}
