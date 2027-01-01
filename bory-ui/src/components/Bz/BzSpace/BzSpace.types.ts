/**
 * BzSpace 类型契约（对外单一出口，不含实现）
 * 对位 Element Plus el-space（普查 7 处，全部零 prop 使用，仅 class 钩子）。
 * 差异：
 *  - `size` 不接受任意数字（EP size 允许 number=pixel）。BZ 只收命名档，
 *    映射 --bz-space-gap-tight/base/loose；普查确认业务未传数字，无需开口子。
 *  - EP `alignment` 取值沿用（flex-start/center/... 简化为 start/center/end/baseline/stretch）。
 */
export type BzSpaceDirection = 'horizontal' | 'vertical'

export type BzSpaceAlignment = 'start' | 'center' | 'end' | 'baseline' | 'stretch'

/** 命名间距档（唯一合法输入；数字会被类型系统拒绝） */
export type BzSpaceSize = 'tight' | 'normal' | 'loose'

export interface BzSpaceProps {
  /** 排列方向，默认 horizontal */
  direction?: BzSpaceDirection
  /** 交叉轴对齐（flex align-items），默认 center */
  alignment?: BzSpaceAlignment
  /** 是否换行，默认 false */
  wrap?: boolean
  /** 间距档，默认 normal */
  size?: BzSpaceSize
  /** 子项之间的分隔符文本（也可用 #separator 插槽自定义节点） */
  separator?: string
  /** 分隔符无障碍朗读文本；默认不朗读（装饰） */
  separatorLabel?: string
}
