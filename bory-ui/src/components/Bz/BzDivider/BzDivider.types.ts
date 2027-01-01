export type BzDividerDirection = 'horizontal' | 'vertical'
export type BzDividerContentPosition = 'left' | 'center' | 'right'

export interface BzDividerProps {
  direction?: BzDividerDirection
  /** 文字位置（EP content-position；实测业务全部显式 left） */
  contentPosition?: BzDividerContentPosition
  /** 虚线（对应 EP border-style="dashed" 的常用形态，布尔化收口） */
  dashed?: boolean
}
