/**
 * BzDrawer 类型契约
 * ---------------------------------------------------------------------------
 * 与 BzDialog 对齐的部分：modelValue / title / closeOnMask / closeOnEsc /
 * showClose / destroyOnClose / beforeClose 与 update:modelValue / close(reason) /
 * closed / open 事件（业务页迁移时是"标签替换"而非逻辑重写）。
 * 差异：
 *  · direction：抽屉四向落位（对应 el-drawer direction）；
 *  · size：**尺寸轴**（CSS 长度），不是 BzButton 式密度三档枚举。
 *    实测 400 例 el-drawer 全部显式传长度（329 px / 70 % / 1 动态绑定），
 *    枚举无法无损表达，故类型收紧为 string | number，
 *    数字按 px 解释（如 600 → "600px"）。
 */

/** 抽屉弹出方向（与 el-drawer 同语义：ltr 左侧、rtl 右侧、ttb 顶部、bttb 底部） */
export type BzDrawerDirection = 'ltr' | 'rtl' | 'ttb' | 'bttb'

/**
 * 尺寸轴取值：CSS 长度字符串（'640px' / '72%'）或数字（视为 px）。
 * 刻意不接受 'sm' | 'md' | 'lg' 之类的密度枚举，避免与 D17 尺寸体系混淆。
 */
export type BzDrawerSize = string | number

export type BzDrawerCloseReason = 'close-button' | 'mask' | 'escape' | 'programmatic'
export type BzDrawerUserCloseReason = Exclude<BzDrawerCloseReason, 'programmatic'>

export interface BzDrawerProps {
  /** v-model；受控显示状态 */
  modelValue: boolean
  title?: string
  /** 弹出方向，默认 rtl（右侧） */
  direction?: BzDrawerDirection
  /** 沿弹出轴的尺寸（宽度或高度），CSS 长度或 px 数字；缺省走 --bz-comp-drawer-size-default */
  size?: BzDrawerSize
  closeOnMask?: boolean
  closeOnEsc?: boolean
  showClose?: boolean
  destroyOnClose?: boolean
  /** 用户主动关闭前的确认钩子；不会以 programmatic 调用 */
  beforeClose?: (
    reason: BzDrawerUserCloseReason,
  ) => boolean | void | Promise<boolean | void>
}

export interface BzDrawerEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'close', reason: BzDrawerCloseReason): void
  (e: 'closed'): void
  (e: 'open'): void
}
