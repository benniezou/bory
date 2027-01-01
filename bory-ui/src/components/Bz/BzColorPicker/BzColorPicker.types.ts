/**
 * BzColorPicker · 对外契约（单一来源）
 * ---------------------------------------------------------------------
 * 支持范围（按 EP 实测用量裁剪，见批次报告映射表）：
 * · v-model 受控 hex 字符串（含 null 空值），缩写 hex 自动归一为 6 位小写；
 * · predefine 预设色板（Settings 主题色 8 色为真实用量）；
 * · name 渲染隐藏域，兼容原生表单提交。
 * 0 用量不支持：show-alpha（alpha 通道）、color-format（rgb/hsl 回传）、
 * size（组件已去 size 化，D17-b）、predefine 之外的自定义面板。
 * change 语义与 EP 一致：仅在「确认选择」时触发——点选预设、原生取色器 change、
 * 弹层关闭前落定；面板内 input 事件只同步 update:modelValue。
 */

export interface BzColorPickerProps {
  /** 当前色值（hex，接受 #abc/abc/#aabbcc 等，非法值按未选择处理） */
  modelValue?: string | null
  /** 预设色板；非法项（非字符串/不可归一）自动过滤 */
  predefine?: unknown[]
  /** 禁用：不可聚焦打开面板，仅改颜色与光标 */
  disabled?: boolean
  /** 原生表单域 name，渲染 input[type=hidden] 承载归一化色值 */
  name?: string
  /** 覆盖触发器可访问名称前缀（默认「选择颜色」） */
  ariaLabel?: string
}

export interface BzColorPickerEmits {
  (e: 'update:modelValue', value: string | null): void
  (e: 'change', value: string | null): void
}
