import type { BzDescriptionsAlign } from '../BzDescriptions/BzDescriptions.types.ts'

export type { BzDescriptionsAlign }

/**
 * BzDescriptionsItem · 契约（EP 对齐口径见 descriptions.md）
 *  - label：文本表头；需要富表头（带图标/帮助气泡）时用 #label 插槽整体替换；
 *  - span：跨几列（容器 column 之内钳制，超出按整行处理）；
 *  - align：值区水平对齐（EP 的 item.align 同款；表头对齐归容器 labelAlign）；
 *  - emptyText：单项空值占位，覆盖容器 emptyText；传空串表示该项不占位。
 * EP 的 width / min-width / label-width / label-align / class-name / label-class-name / rowspan
 * 在主仓实测 0 使用，不进契约。
 */
export interface BzDescriptionsItemProps {
  label?: string
  span?: number
  align?: BzDescriptionsAlign
  emptyText?: string
}
