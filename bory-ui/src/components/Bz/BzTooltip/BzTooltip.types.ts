export type BzTooltipPlacement = 'top' | 'right' | 'bottom' | 'left'
export type BzTooltipTrigger = 'hover' | 'focus' | 'click'

export interface BzTooltipProps {
  content?: string
  placement?: BzTooltipPlacement
  trigger?: BzTooltipTrigger
  disabled?: boolean
  delay?: number
  interactive?: boolean
}

export interface BzTooltipEmits {
  (e: 'open'): void
  (e: 'close'): void
  (e: 'update:open', value: boolean): void
}
