/**
 * BzTransfer · 穿梭选择契约（收尾批次 · 最小可用）
 * ---------------------------------------------------------------------------
 * 对标语义：Element Plus `el-transfer`（实测 1 处 / 1 文件：RightToolbar 列显隐，
 * 用到 v-model、:titles="['显示','隐藏']"、:data、@change）。
 * 数据形状对齐 EP data：{ key, label, disabled }；modelValue = 右列表键集合。
 *
 * 未移植项（现网 0 依赖）：
 *  · filterable 搜索框、left-default-checked/right-default-checked；
 *  · 双击整行移动与「全选」勾选头（EP panel 内置 checkbox 头部）；
 *  · props 字段重映射（EP props:{key,label,disabled}——调用点直接用标准字段名）；
 *  · button-operation（点击行入候选）与 render-content 自定义渲染。
 */
export type BzTransferKey = string | number

export interface BzTransferItem {
  key: BzTransferKey
  label: string
  disabled?: boolean
}

export interface BzTransferProps {
  /** 全量候选项（EP data） */
  data?: BzTransferItem[]
  /** 右列表键集合（EP v-model） */
  modelValue?: BzTransferKey[]
  /** 两面板标题（EP titles；调用点实测 ['显示','隐藏']） */
  titles?: [string, string]
}

export interface BzTransferEmits {
  (e: 'update:modelValue', value: BzTransferKey[]): void
  /** EP change 事件同形：新值、方向、本次移动的键 */
  (e: 'change', value: BzTransferKey[], direction: 'left' | 'right', movedKeys: BzTransferKey[]): void
}
