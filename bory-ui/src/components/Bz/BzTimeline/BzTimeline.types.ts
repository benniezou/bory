/**
 * BzTimeline props（单一来源）。
 * EP el-timeline 语义属性实测零用量（reverse 等不支持，见 BZ-COMP/steps-timeline.md 普查表）；
 * ariaLabel 为 BZ 增强项：给 ul 提供可访问名称。
 */
export interface BzTimelineProps {
  /** 列表可访问名称（读屏播报），可选 */
  ariaLabel?: string
}
