/**
 * BzDialog 类型契约
 */
export type BzDialogCloseReason = 'mask' | 'escape' | 'close-button' | 'programmatic'

export interface BzDialogProps {
  /** v-model，控制显隐 */
  modelValue?: boolean
  title?: string
  /** 面板宽度；数字按 px 处理，字符串原样使用（如 '40vw'） */
  width?: number | string
  /** 点击遮罩是否关闭，默认 true */
  closeOnClickModal?: boolean
  /** ESC 是否关闭，默认 true */
  closeOnPressEscape?: boolean
  /** 是否 Teleport 到 body，默认 true（避免被父级 overflow/z-index 裁剪） */
  teleported?: boolean
  /** 关闭前是否阻止（返回 true 表示拦截） */
  beforeClose?: (reason: BzDialogCloseReason) => boolean | Promise<boolean>
}

export interface BzDialogEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'open'): void
  (e: 'close', reason: BzDialogCloseReason): void
}
