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
  /** 是否 Teleport，默认 true（避免被父级 overflow/z-index 裁剪） */
  teleported?: boolean
  /**
   * Teleport 目标选择器，默认 'body'。
   * 当主题/密度挂在局部业务容器（而非 html）上时，可指定把弹层挂到该容器内，
   * 或依赖 BzDialog 的「上下文外观继承」（见组件说明）。
   */
  to?: string
  /** 关闭前拦截：返回 true 放行、false 拦截；抛错或 reject 视同 false */
  beforeClose?: (reason: BzDialogCloseReason) => boolean | Promise<boolean>
  /** 描述文案；与 #description 插槽互斥，插槽优先。**永不用默认插槽充当描述** */
  description?: string
}

export interface BzDialogEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'open'): void
  (e: 'close', reason: BzDialogCloseReason): void
}
