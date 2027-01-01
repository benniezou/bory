/**
 * BzSubMenu 公共类型（Props / Emits 唯一来源）
 * ------------------------------------------------------------------
 * EP 能力 → 实测用量 → BZ 契约：
 *   index      → 3/3 调用点绑定 → 保留（keyPath 与路径高亮依赖它）
 *   teleport   → SidebarItem.vue 传 teleported，但 BZ 浮层用 fixed 定位自行脱离裁剪容器 → **不支持**
 *   title 属性 / #title 插槽 → TopNav、TopBar、SidebarItem 均以 #title 承载图标 + 文案 → 两者都保留
 *   disabled   → 菜单树数据里存在 disabled 字段 → 保留
 */
import type { BzMenuIndex } from '../BzMenu/BzMenu.types.ts'

export interface BzSubMenuProps {
  /** 分组标识，对齐 EP el-sub-menu 的 index */
  index?: BzMenuIndex
  /** 标题文本；需要塞图标时用 #icon + #title 插槽 */
  title?: string
  /** 禁用整组：标题不可展开，子孙同样不可达 */
  disabled?: boolean
}
