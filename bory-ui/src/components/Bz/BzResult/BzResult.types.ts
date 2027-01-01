/**
 * BzResult · 结果页契约（BZ-COMP2-feedback）
 *
 * 边界（普查驱动）：现网 5 处 `<el-result>`，icon 分布 success×2 / warning×3 / error×1（动态），
 * 全部走 title/sub-title 文本；#extra 2 处、#sub-title 插槽 1 处；#icon 覆盖 0 处（保留，EP 基础用法面）。
 *  · role 语义按 icon 判定：warning/error → `alert`（需强播报），success/info → `status`。
 *  · 图标是装饰（aria-hidden），语义一律由 title/sub-title 文字承载，不单靠颜色表义。
 *  · 图标为组件内联 SVG（currentColor），零 EP 图标依赖；最终字形待 EP-10-03 统一裁决，
 *    届时只需替换四段 path，契约不变（报告说明口子）。
 *  · 不设 `size` prop（硬门禁 §3-8）。
 */
export type BzResultIcon = 'success' | 'warning' | 'info' | 'error'

export interface BzResultProps {
  /** 预设图标语义，缺省 info */
  icon?: BzResultIcon
  /** 主标题（插槽 #title 优先） */
  title?: string
  /** 副标题（插槽 #sub-title 优先） */
  subTitle?: string
}
