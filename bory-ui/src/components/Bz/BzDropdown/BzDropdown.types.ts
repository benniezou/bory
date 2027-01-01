/**
 * BzDropdown · el-dropdown 替代（普查证据见 BZ-COMP/tree-dropdown.md）
 * ---------------------------------------------------------------------
 * 契约来源（实测）：
 *  · 28 例 `<el-dropdown>`：trigger 全部显式（click 27 / hover 1）、placement top 11 / bottom 4 /
 *    bottom-end 1、hide-on-click 1、@command 23、split-button 0；
 *  · 63 例 `<el-dropdown-item>`：command 46 / disabled 9 / icon 9 / divided 6，
 *    其中 12 例是 v-for + `:command="item.value"` 数据驱动。
 *
 * 组件 vs options 裁决（对齐 BzRadioGroup options+buttonMode 先例）：
 *  · 菜单项采用 **options 数组** 为主形态（v-for 数据驱动是普查主形态，直接映射）；
 *  · `#dropdown` 插槽保留 EP 逃生门（自定义菜单内容），两种形态均可用；
 *  · 不再单独提供 BzDropdownMenu / BzDropdownItem 组件：项本体无独立状态机（焦点/选择都在
 *    面板内闭环），拆组件只会把 roving focus 变成跨层 provide/inject，成本大于收益。
 *
 * 未覆盖 EP 能力（列理由）：
 *  · placement 的 *-end 变体（bottom-end 仅 1/28；floating 层只支持四边 + flip/shift，
 *    端点对齐需扩 floating，属另一批基建改造，此处以 bottom 近似）；
 *  · `tabindex` / `show-timeout` / `hide-timeout` 调参（hover 1 例无时延需求，先按固定 0 时延）；
 *  · `size` prop（尺寸统一走 --bz-comp-dropdown-* 密度令牌，禁逐组件开口子）。
 */
export type BzDropdownTrigger = 'click' | 'hover'

/** 菜单项（EP el-dropdown-item 的字段子集：command / label / disabled / divided / icon） */
export interface BzDropdownOption {
  command: string | number
  label: string
  disabled?: boolean
  /** EP `divided`：项前分隔线 */
  divided?: boolean
  /** 图标字形（文本级，业务图标字体场景；组件级图标用 #dropdown 插槽自定义） */
  icon?: string
}

export interface BzDropdownProps {
  /** 数据驱动的菜单项；与 #dropdown 插槽二选一（插槽优先） */
  options?: readonly BzDropdownOption[]
  /** 触发方式，默认 'click'（EP 一致；普查 click 27 / hover 1） */
  trigger?: BzDropdownTrigger
  /** 浮层方位（floating 层能力：四边 + flip/shift），默认 'bottom' */
  placement?: 'top' | 'right' | 'bottom' | 'left'
  /** 浮层与触发元素的间距 */
  offset?: number
  /** 点击菜单项后是否关闭面板，默认 true（EP hide-on-click 一致） */
  hideOnClick?: boolean
  disabled?: boolean
  /** EP split-button：主按钮 + 箭头副按钮双区（普查 0 例，按设计要求补齐） */
  splitButton?: boolean
  /** 主按钮单独禁用（EP split-button-disabled） */
  splitButtonDisabled?: boolean
  /** 触发器无障碍名（split 箭头副按钮沿用「打开操作菜单」缺省） */
  ariaLabel?: string
  /** 面板最小宽度是否跟随触发元素（EP 默认 false，BZ 默认 true 以保证菜单可读宽度） */
  matchTriggerWidth?: boolean
}

/** 事件契约（唯一出口；组件内 defineEmits 必须引用本接口，禁止内联副本） */
export interface BzDropdownEmits {
  (e: 'command', command: string | number): void
  (e: 'click', event: MouseEvent): void
  (e: 'visible-change', visible: boolean): void
}
