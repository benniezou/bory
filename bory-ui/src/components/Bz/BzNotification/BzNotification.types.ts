/**
 * BzNotification · 类型契约单一来源（BZ-COMP/message 原生通知卡片）
 */

/** 通知语义类型 */
export type BzNotificationType = 'info' | 'success' | 'warning' | 'error'

/** 组件层 Props（渲染态；时长计时由 index.ts 工厂持有） */
export interface BzNotificationProps {
  /** 正文 */
  message: string
  /** 标题（可选，缺省不渲染标题节点） */
  title?: string
  /** 语义类型，缺省 info */
  type?: BzNotificationType
  /** 退场中标记（工厂置位） */
  closing?: boolean
}

/** 组件事件：× 关闭键点击（不抢占焦点，键盘可达且焦点可见） */
export interface BzNotificationEmits {
  (e: 'close'): void
}

/** 命令式调用选项 */
export interface BzNotificationOptions {
  message: string
  title?: string
  type?: BzNotificationType
  /** 自动关闭毫秒数；0 = 常驻；缺省 4500 */
  duration?: number
}

/** 命令式调用句柄 */
export interface BzNotificationHandle {
  close: () => void
}
