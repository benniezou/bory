/**
 * BzBreadcrumb · 面包屑契约（收尾批次 · 最小可用）
 * ---------------------------------------------------------------------------
 * 对标语义：Element Plus `el-breadcrumb` + `el-breadcrumb-item`（实测各 1 处 / 同 1 文件：
 * 布局层 Breadcrumb，separator="/"，v-for 渲染 levelList，末项或 redirect=noRedirect
 * 渲染为不可点 span，其余为可点 a 并自行 router.push）。
 * 组件 vs options 裁决：面包屑项走 `items` 数组（与本批次 BzTransfer 的 data 同口径），
 * 不做独立 BzBreadcrumbItem 子组件——EP 的 item 仅承担「是否末项/可否跳转」两个状态，
 * 数组契约完全覆盖，且免掉一对二注册成本。
 *
 * 未移植项：
 *  · el-breadcrumb-item 的 :to/:replace 路由器跳转（BZ 层不依赖 vue-router，
 *    改为 select 事件交调用方导航——现网调用点本就是自导航）；
 *  · separator-icon 图标插槽（实测 0 处，仅 separator 字符串）；
 *  · aria-current 之外的 router landmark 语义扩展。
 */
export interface BzBreadcrumbItem {
  /** 显示文本（EP 默认插槽内容） */
  text: string
  /** 跳转目标；仅作语义承载，导航由调用方在 select 里完成 */
  to?: string
  /** 显式不可点（对齐调用点 item.redirect === 'noRedirect' 分支） */
  noRedirect?: boolean
}

export interface BzBreadcrumbProps {
  /** 分隔符（EP separator；实测 "/"） */
  separator?: string
  /** 层级序列（首项 → 末项） */
  items?: BzBreadcrumbItem[]
  /** 无障碍标签（默认「面包屑」） */
  ariaLabel?: string
}

export interface BzBreadcrumbEmits {
  (e: 'select', item: BzBreadcrumbItem, index: number): void
}
