/**
 * BzScrollbar · 滚动容器契约
 * ---------------------------------------------------------------------------
 * 对标语义：Element Plus `el-scrollbar`（node_modules/element-plus/es/components/
 * scrollbar/src/scrollbar.vue.mjs 实测回读，2027-01-02）。
 * 普查（@2ee24db5，14 实例 / 9 文件）实际用到的只有 class / v-loading / wrap-class /
 * max-height 与 wrapRef 可编程滚动（ScrollPane 经 $refs 直取 wrap）；
 * `noresize / tag / view-class / @scroll` 实测均 0 处，但属布局层可预见诉求，按最小契约收录。
 *
 * 未移植项（登记于 migration-baseline，量与语义均无现网依赖）：
 *  · native（原生滚动条模式：BZ 已有 .bz-scroll-area CSS 工具类承接该形态）；
 *  · distance / end-reached（触底事件，0 处使用）；
 *  · min-size（滑块最小长度下限，暂以比例近似）；
 *  · view 上的 id / role / aria-* 透传与 accessibity tabindex 注入。
 */
import type { ClassValue, StyleValue } from 'vue'

export interface BzScrollPosition {
  scrollTop: number
  scrollLeft: number
}

export interface BzScrollbarProps {
  /** wrap 高度（EP height：number 视为 px，string 原样） */
  height?: string | number
  /** wrap 最大高度（实测 2 处 max-height="320px"） */
  maxHeight?: string | number
  /** 视图层根标签（EP tag，默认 div） */
  tag?: string
  /** 关闭内部 ResizeObserver 自适应（EP noresize） */
  noresize?: boolean
  /** 常驻显示滚动条轨道（EP always），否则仅悬停且溢出时出现 */
  always?: boolean
  /** wrap 附加类（实测 1 处 wrap-class="scrollbar-wrapper"） */
  wrapClass?: ClassValue
  /** wrap 附加样式 */
  wrapStyle?: StyleValue
  /** view 附加类 */
  viewClass?: ClassValue
  /** view 附加样式 */
  viewStyle?: StyleValue
}

export interface BzScrollbarEmits {
  /** 滚动事件（rAF 节流：一帧内多次滚动只抛一帧合并后的位置；EP 原生不节流，为语义差异点） */
  (e: 'scroll', position: BzScrollPosition): void
}
