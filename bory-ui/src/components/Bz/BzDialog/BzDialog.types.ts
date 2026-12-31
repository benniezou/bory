/**
 * BzDialog 类型契约（EP-10-02B-00 §5）
 */
export type BzDialogSize = 'sm' | 'md' | 'lg'
export type BzDialogCloseReason = 'close-button' | 'mask' | 'escape' | 'programmatic'
export type BzDialogUserCloseReason = Exclude<BzDialogCloseReason, 'programmatic'>

export interface BzDialogProps {
  /** v-model；受控显示状态 */
  modelValue: boolean
  title?: string
  size?: BzDialogSize
  closeOnMask?: boolean
  closeOnEsc?: boolean
  showClose?: boolean
  destroyOnClose?: boolean
  /** 用户主动关闭前的确认钩子；不会以 programmatic 调用 */
  beforeClose?: (
    reason: BzDialogUserCloseReason,
  ) => boolean | void | Promise<boolean | void>
}

export interface BzDialogEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'close', reason: BzDialogCloseReason): void
  (e: 'closed'): void
  (e: 'open'): void
}
