/**
 * BzMessage · 类型契约单一来源（BZ-COMP/message 原生轻提示）
 * Props 与对外选项在此定义，index.ts 全量再导出；组件内禁止内联字面量类型。
 */

/** 消息语义类型（与门面 BzNotifyType 对齐，组件层不反向依赖门面） */
export type BzMessageType = 'info' | 'success' | 'warning' | 'error'

/** 组件层 Props（渲染态；时长计时器由 index.ts 命令式工厂持有） */
export interface BzMessageProps {
  /** 消息正文 */
  message: string
  /** 语义类型，缺省 info */
  type?: BzMessageType
  /** 退场中标记：由工厂置位，触发退出动画类；组件自身不驱动 */
  closing?: boolean
}

/** 命令式调用选项 */
export interface BzMessageOptions {
  message: string
  type?: BzMessageType
  /** 自动关闭毫秒数；0 = 常驻不自动关闭；缺省 3000 */
  duration?: number
}

/** 命令式调用句柄 */
export interface BzMessageHandle {
  /** 手动关闭（进入退场动画，落定后 DOM 移除；重复调用无副作用） */
  close: () => void
}
