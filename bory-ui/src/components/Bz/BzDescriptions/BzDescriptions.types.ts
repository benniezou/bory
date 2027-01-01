/**
 * BzDescriptions · 描述列表容器
 * ---------------------------------------------------------------------------
 * 对标 EP `el-descriptions`（主仓实测 405 个标签）。契约来自普查：
 *  `:column` 405/405、`border` 399/405、`title` 17、`size="small"` 271、`class` 100、`style` 19，
 *  `direction` / `label-width` / `label-align` 实测 0 使用（保留为契约，见 descriptions.md 未覆盖项说明）。
 *
 * 冻结口径：
 *  - 不接受 `size` prop：尺寸只随 `data-bz-density` 三档派生（同 BzButton D17 去尺寸规则）；
 *    业务里 271 处 `size="small"` 迁移时改由外层 `[data-bz-density='compact']` 容器表达；
 *  - 不接 EP 的 `extra`（右上角操作区，实测 0 使用）：需要时在标题区自行用 flex 排布；
 *  - 空值统一占位 `—` 并附屏读文本「无内容」，业务里 `—` 1276 处 / `-` 829 处两种写法收敛到前者。
 */
export type BzDescriptionsDirection = 'horizontal' | 'vertical'

/** 文本对齐：与 EP 保持 left / center / right 口径（横向书写系统下等价于 start / center / end） */
export type BzDescriptionsAlign = 'left' | 'center' | 'right'

export interface BzDescriptionsProps {
  /** 每行描述项数量，非法值回落 3；跨列（item span）按本值钳制 */
  column?: number
  /** 排布方向：horizontal 为「表头 | 值」同行；vertical 为「表头在上、值在下」 */
  direction?: BzDescriptionsDirection
  /** 边框模式：输出真 `<table>`（th scope + colspan），非边框模式输出 dl/dt/dd + CSS Grid */
  border?: boolean
  /** 标题文本；也可用 #title 插槽整体替换 */
  title?: string
  /**
   * 表头列宽。只接受带单位的字符串（如 '7em'、'16rem'）——
   * EP 的数字入参等价 px，BZ 不收裸 px，避免组件库里出现与密度脱钩的固定像素。
   */
  labelWidth?: string
  /** 表头水平对齐；未给时边框模式跟随 th 默认（start） */
  labelAlign?: BzDescriptionsAlign
  /** 空值占位文本，默认 '—'；传空串表示显式不占位（单元格留空，但仍保留可访问名称） */
  emptyText?: string
}
