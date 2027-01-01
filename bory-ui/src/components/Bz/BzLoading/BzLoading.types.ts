/**
 * BzLoading · 类型契约单一来源（BZ-COMP/message 原生全屏遮罩）
 */

/** 组件层 Props（渲染态；实例生命周期由 index.ts 工厂持有） */
export interface BzLoadingProps {
  /** 提示文案；缺省不渲染文本节点 */
  text?: string
  /** 叠层顺序号（dialog-stack 分配） */
  order?: number
}

/** 命令式调用句柄（setText 为真实同实例更新，不是关闭重开） */
export interface BzLoadingHandle {
  close: () => void
  setText: (text: string) => void
}
