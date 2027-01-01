/**
 * BzSkeleton · 骨架屏契约（BZ-COMP2-feedback）
 *
 * 边界（普查驱动）：现网 `<el-skeleton>` 仅 1 处（eam 扫码页 `:rows="6" animated`），
 *  · `rows`（1 处）、`animated`（1 处）保留；`loading` / `count` / `template` 插槽 /
 *    默认插槽为 EP 的基础用法面，零现网证据但属组件核心语义，最小实现。
 *  · EP `throttle`（0 用量）与独立 `el-skeleton-item` 的 variant 体系（0 用量）不提供；
 *    自定义骨架结构走 `template` 插槽（见映射表）。
 *  · 不设 `size` prop（硬门禁 §3-8）。
 */
export interface BzSkeletonProps {
  /** 占位线条数（EP 默认 4）；负数/NaN 钳到 0，超 64 钳到 64，均 DEV 诊断 */
  rows?: number
  /** 闪烁动效（缺省 false，实测用法为 true） */
  animated?: boolean
  /** 加载中：true 显示骨架，false 渲染默认插槽；两者互斥不共存 */
  loading?: boolean
  /** 骨架重复组数（EP 默认 1）；非法回落 1 */
  count?: number
}
