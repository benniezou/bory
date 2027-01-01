/**
 * BzMenuItem 公共类型（Props / Emits 唯一来源）
 * ------------------------------------------------------------------
 * EP 能力 → 实测用量 → BZ 契约：
 *   index      → 3/3 调用点绑定 → 保留（选中上报与高亮匹配都依赖它）
 *   route      → 0 处（业务用 app-link 包裹或 @select 里跳转）→ **不支持**
 *   disabled   → SidebarItem 透传菜单数据的 disabled 字段 → 保留
 *   默认插槽   → 业务在插槽里手写 <el-icon/> + <span>文字</span>
 *     → BZ 拆成 #icon + 默认插槽两段，折叠态才能只隐藏文字而保留可访问名称
 *   href/target → 替代 app-link（src/layout/components/Sidebar/Link.vue 的真实渲染）
 */
import type { BzMenuIndex } from '../BzMenu/BzMenu.types.ts'

export interface BzMenuItemProps {
  /** 条目唯一标识，对齐 EP el-menu-item 的 index */
  index?: BzMenuIndex
  /** 渲染为真实 a 标签的地址（外链同样适用）；不传则渲染 button，导航由 select 事件交给业务 */
  href?: string
  /** 配合 href 使用；出现 target 时自动补 rel="noopener" */
  target?: string
  /** 禁用：移出 Tab 序（tabindex=-1）+ aria-disabled，方向键也会跳过它 */
  disabled?: boolean
}
