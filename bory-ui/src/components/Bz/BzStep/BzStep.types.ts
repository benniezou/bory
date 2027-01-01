import type { BzStepStatus } from '../_internal/stepsContext.ts'

export interface BzStepProps {
  /** EP title：步骤标题（可被 #title 插槽替换） */
  title?: string
  /** EP description：步骤描述（可被 #description 插槽替换） */
  description?: string
  /** EP status：显式状态，优先于父件按 active 推导的状态 */
  status?: BzStepStatus
}
