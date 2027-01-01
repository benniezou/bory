/**
 * BzButtonGroup 类型契约（对外单一出口，不含实现）
 * ------------------------------------------------------------------
 * 组合件：只负责组内相邻按钮的布局与边框收敛。
 *  - 不复制任何按钮能力：disabled / loading / variant / appearance / shape 一律不声明，
 *    这些属性属于组内的 BzButton，组合件不得成为第二个按钮契约入口；
 *  - 不接受 size / density / controlSize 等任何高度入口（D17-b 冻结 BzButton.size，
 *    组合件更不得另开第二条高度轴）。
 */
export interface BzButtonGroupProps {
  /** 占满父容器宽度：组内按钮等分剩余宽度（默认 false，即按内容宽度 inline-flex） */
  block?: boolean
}
