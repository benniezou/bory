/**
 * BzAlert · 类型契约（对外单一出口，不含实现）
 * ---------------------------------------------------------------------
 * 对标 el-alert（主仓快照 728 处 / 383 文件），能力口径逐条见
 * `docs/11-前端工程治理/BZ-COMP/card-alert.md`。
 *
 * 冻结要点：
 *  1. `type` 保留 EP 的四值 `info | success | warning | error`，**不改名为 danger**：
 *     主仓 728 处里 error 96 / warning 165 / info 421 / success 12，且 `:type="runAlertType(...)"`
 *     这类动态返回值也全是 EP 字面量；改名会把等价替换变成 728 处语义改写。
 *     色调在样式层映射到既有语义 tone：error→bad、warning→warn、success→ok、info→info。
 *  2. 不接受 `size` / `density` prop：内边距与字号只随祖先 `[data-bz-density]` 三档变化
 *     （与 BzButton / BzBadge 同一冻结口径）。
 *  3. 不提供 EP 的 `effect`（light/dark）与 `close-text`：实测主仓 el-alert 上零用量
 *     （`effect` 238 处全部属于 el-tag），留到真实需求出现再加。
 */

/** 提醒类型（与 el-alert 逐字对齐，保证调用点可整体替换） */
export type BzAlertType = 'info' | 'success' | 'warning' | 'error'

export interface BzAlertProps {
  /** 类型，默认 info；决定色调与 role（error / warning → alert，info / success → status） */
  type?: BzAlertType
  /** 标题文案；也可用 `#title` 插槽覆盖 */
  title?: string
  /** 描述文案；也可用默认插槽覆盖（EP 语义：默认插槽即正文区） */
  description?: string
  /** 是否可关闭，默认 true（EP 一致）。主仓 726/728 显式传 false，属可控高频项 */
  closable?: boolean
  /** 关闭按钮的可访问名称，默认「关闭提醒」；EP 的 close-text 是可见文案，本项是 aria-label */
  closeLabel?: string
  /** 是否显示状态字形，默认 false（主仓 651 处显式开启） */
  showIcon?: boolean
  /** 内容水平居中，默认 false（EP center） */
  center?: boolean
}

export interface BzAlertEmits {
  /** 点击关闭按钮时抛出；组件自身负责隐藏 */
  (e: 'close'): void
}
