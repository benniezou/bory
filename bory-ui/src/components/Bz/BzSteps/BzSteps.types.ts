import type { BzStepStatus, BzStepsDirection } from '../_internal/stepsContext.ts'

export interface BzStepsProps {
  /** 当前步骤索引（EP active）。越界自动钳制到 [0, count] 并在 DEV 输出诊断 */
  active?: number
  /** EP direction：横向/纵向 */
  direction?: BzStepsDirection
  /** EP finish-status：已完成步骤呈现的状态（常见取值 success / finish） */
  finishStatus?: BzStepStatus
  /** EP align-center：标题居中于节点下方 */
  alignCenter?: boolean
  /**
   * EP space：数字沿用 EP 口径（px），但组件内部换算为 em 落到
   * --bz-comp-steps-space（门禁禁止 px 字面值）；字符串原样透传（em/% 等）。
   */
  space?: number | string
}
