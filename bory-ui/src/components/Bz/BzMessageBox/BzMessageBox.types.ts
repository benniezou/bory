/**
 * BzMessageBox · 类型契约单一来源（BZ-COMP/message 原生模态确认框）
 * 关闭原语与属性名与 BzDialog 完全同源（closeOnMask / closeOnEsc / showClose），
 * 并复用同一 dialog-stack 基础设施（Esc 栈顶归属、焦点陷阱、滚动锁、inert 守卫）。
 */

/** 形态：confirm = 双按钮确认；prompt = 带输入框 */
export type BzMessageBoxVariant = 'confirm' | 'prompt'

/** 语义类型（决定状态图标与色相），与轻提示对齐 */
export type BzMessageBoxType = 'info' | 'success' | 'warning' | 'error'

/**
 * 关闭原因（BzDialogCloseReason 的同源扩展）：
 * 'close-button' | 'mask' | 'escape' 与 BzDialog 完全同名同义；
 * 'cancel-button' 为取消按钮专用（BzDialog 无取消按钮）；
 * 'programmatic' 与 BzDialog 同义（代码主动关闭 / 批量清理）。
 */
export type BzMessageBoxDismissReason =
  | 'cancel-button'
  | 'close-button'
  | 'mask'
  | 'escape'
  | 'programmatic'

/** 确认时的载荷（prompt 形态携带输入值） */
export interface BzMessageBoxConfirmPayload {
  value?: string
}

/** 组件层 Props（由 index.ts 命令式工厂灌入渲染态） */
export interface BzMessageBoxProps {
  /** 栈序号（工厂 push 后回写，用于 overlay 层级 calc） */
  dialogId?: number
  /** 叠层顺序号（栈分配，不复用） */
  order?: number
  title: string
  message: string
  variant?: BzMessageBoxVariant
  type?: BzMessageBoxType
  confirmText?: string
  cancelText?: string
  /** 与 BzDialog 同名：标题栏关闭键 */
  showClose?: boolean
  /** 与 BzDialog 同名：遮罩三点击关闭 */
  closeOnMask?: boolean
  /** 与 BzDialog 同名：Esc 关闭（栈顶归属由 dialog-stack 统一裁决） */
  closeOnEsc?: boolean
  /** 富文本消息（对齐既有 alert 的两处富文本用法；内容视为可信 HTML，谨慎使用） */
  dangerouslyUseHTMLString?: boolean
  inputPlaceholder?: string
  inputValue?: string
  inputType?: 'text' | 'textarea'
  inputPattern?: RegExp
  inputErrorMessage?: string
  inputValidator?: (value: string) => boolean | string
  /** 退场中标记（工厂置位） */
  closing?: boolean
}

/**
 * 组件事件：
 *  - confirm：确认按钮（prompt 形态先过校验，校验失败不触发）；
 *  - dismiss：取消按钮 / 关闭键 / 遮罩 / Esc / 程序化关闭，携带关闭原因。
 */
export interface BzMessageBoxEmits {
  (e: 'confirm', payload: BzMessageBoxConfirmPayload): void
  (e: 'dismiss', reason: BzMessageBoxDismissReason): void
}

/** 对外调用选项（Promise 结算策略由门面/适配器层决定，这里只描述内容） */
export interface BzMessageBoxOptions {
  title: string
  message: string
  type?: BzMessageBoxType
  confirmText?: string
  cancelText?: string
  showClose?: boolean
  closeOnMask?: boolean
  closeOnEsc?: boolean
  dangerouslyUseHTMLString?: boolean
}

/** prompt 调用选项 */
export interface BzMessageBoxPromptOptions extends BzMessageBoxOptions {
  inputPlaceholder?: string
  inputValue?: string
  inputType?: 'text' | 'textarea'
  inputPattern?: RegExp
  inputErrorMessage?: string
  inputValidator?: (value: string) => boolean | string
}
