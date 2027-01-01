/**
 * BzText 类型契约（对外单一出口，不含实现）
 * 对位 Element Plus el-text（普查 15 处：truncated=4、type=7、size=1、bold=1；
 * tag / line-clamp / tooltip 实测零用量，line-clamp 为前瞻能力）。
 * 差异：
 *  - `type` → `tone`（与 BzTag / BzBadge 同一命名轴）；
 *  - EP `size="large|default|small"` → BZ `size="lg|base|sm"`（仅 1 处实测，待主会话确认尺寸轴）；
 *  - tooltip 联动不在本件内做浮层：BzTooltip 已存在，截断提示用 `<BzTooltip><BzText/></BzTooltip>` 组合。
 */
export type BzTextTone = 'normal' | 'primary' | 'success' | 'warning' | 'danger' | 'info'

/** 字号档：命名档映射 --bz-font-size-*，不接受任意数字 */
export type BzTextSize = 'sm' | 'base' | 'lg'

export interface BzTextProps {
  /** 渲染标签名，默认 span；非法标签名 DEV 诊断并回退 span */
  tag?: string
  /** 语义色档；不设时继承上下文颜色 */
  tone?: BzTextTone
  /** 字号档；不设时继承上下文字号（EP el-text 默认即继承） */
  size?: BzTextSize
  /** 加粗（普查 1 处 :bold 用量） */
  bold?: boolean
  /** 单行截断省略 */
  truncated?: boolean
  /** 多行截断行数（纯数字，经内联自定义属性注入，禁 px 字面值） */
  lineClamp?: number
}
