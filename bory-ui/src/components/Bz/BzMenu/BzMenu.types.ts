/**
 * BzMenu 公共类型（Props / Emits 唯一来源，门禁 §1 与 public-api-contract 断言 A/B）
 * ------------------------------------------------------------------
 * EP 能力 → 实测用量 → BZ 契约（详见 BZ-COMP/collapse-menu.md 普查表）：
 *   mode="vertical|horizontal"  → 3/3 调用点显式声明 → 保留，默认 vertical
 *   default-active              → 3/3 调用点受控传入 → 改名 activeIndex（它本就是受控值，EP 名字有误导）
 *   collapse                    → Sidebar/index.vue:7 一处 → 保留
 *   unique-opened               → Sidebar/index.vue:9 一处 → 保留
 *   background-color/text-color/active-text-color → Sidebar 与 TopBar 共 4 处（反模式）
 *     → **不支持**：改色统一走 --bz-comp-menu-* 令牌覆写，理由见报告风险项
 *   router                      → 0 处（导航由 @select + 路由跳转或 app-link 包裹完成）
 *     → **不支持**：Layer 1 不得依赖路由库
 *   ellipsis                    → 2 处且都显式写死 false → **不支持**：横向溢出交给容器
 */
export type BzMenuMode = 'vertical' | 'horizontal'

export type BzMenuIndex = string | number

export interface BzMenuProps {
  /** 排列方向，同时决定 ARIA 角色（horizontal → menubar，vertical → menu） */
  mode?: BzMenuMode
  /** 受控高亮项 index；组件自身不改写它（对齐 EP default-active 的实际语义） */
  activeIndex?: BzMenuIndex
  /** 纵向折叠为图标条（仅对 mode="vertical" 生效） */
  collapse?: boolean
  /** 同层只允许展开一个子菜单（内联模式；弹层模式本就互斥） */
  uniqueOpened?: boolean
}

export interface BzMenuEmits {
  /** 条目被激活。index = 条目 index，keyPath = 祖先 index 到自身（对齐 EP handleSelect(key, keyPath)） */
  (e: 'select', index: BzMenuIndex, keyPath: BzMenuIndex[]): void
}
