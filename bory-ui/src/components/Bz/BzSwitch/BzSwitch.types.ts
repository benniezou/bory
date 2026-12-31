export type BzSwitchValue = boolean | string | number

/**
 * BzSwitch · T-19
 * 高度随 --bz-comp-control-height 三档变化；不接受 size / density prop。
 * 语义为原生 button + role="switch"，键盘 Enter / Space 由浏览器原生触发。
 */
export interface BzSwitchProps {
  modelValue?: BzSwitchValue
  activeValue?: BzSwitchValue
  inactiveValue?: BzSwitchValue
  disabled?: boolean
  label?: string
  id?: string
  name?: string
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，不再内联副本） */
export interface BzSwitchEmits {
  (e: 'update:modelValue', value: BzSwitchValue): void
  (e: 'change', value: BzSwitchValue): void
}
