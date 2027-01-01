/**
 * BzSlider 类型契约（EP el-slider 替代，Layer 1）
 * ---------------------------------------------------------------------
 * 支持范围来自实测普查（BZ-COMP/inputs-extra.md）：
 *  · 支持：modelValue（单值 / range 双值）、min/max/step、disabled、marks（纯刻度点，
 *    实测唯一用法就是无标签刻度 { 12: '' }）、change 提交语义。
 *  · 不支持（实测 0 用量，见报告映射表）：show-input / show-stops / vertical 方向 /
 *    marks 标签文案 / range-start 单独插槽。
 */
export type BzSliderValue = number | [number, number]

export interface BzSliderProps {
  /** v-model；range=true 时为 [下限, 上限] */
  modelValue?: BzSliderValue
  min?: number
  max?: number
  /** 步进；<=0 视为连续取值（不吸附） */
  step?: number
  range?: boolean
  disabled?: boolean
  /** 刻度点位置（仅渲染无标签刻度，越界/非有限项过滤） */
  marks?: number[]
  /** 可访问名称；range 可传 [下柄名, 上柄名]，传单串时自动加（下限）/（上限）后缀 */
  ariaLabel?: string | [string, string]
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，不再内联副本） */
export interface BzSliderEmits {
  (e: 'update:modelValue', value: BzSliderValue): void
  (e: 'change', value: BzSliderValue): void
}
