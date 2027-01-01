/**
 * BzCard · 类型契约（对外单一出口，不含实现）
 * ---------------------------------------------------------------------
 * 对标 el-card（主仓快照 582 处 / 261 文件），能力口径逐条见
 * `docs/11-前端工程治理/BZ-COMP/card-alert.md`。
 *
 * 冻结要点：
 *  1. 无事件契约（el-card 也不抛业务事件；`@click` 属原生监听，靠 attrs 透传落根节点）。
 *  2. 不接受 `size` / `density` prop：头部高度与内距只随祖先 `[data-bz-density]` 三档变化。
 *  3. `shadow` 保留 EP 三值 `always | hover | never`：主仓 550 处里 never 538 / hover 12 /
 *     always 0，但缺省档仍是 EP 的 hover，缺省值改变会造成整屏视觉改版。
 *  4. `bodyStyle` 与 EP 同名同语义（字符串或 CSS 对象），覆盖发生在 body 节点内联样式上，
 *     缺省内距走 `--bz-comp-card-padding`，因此调用方删掉 body-style 即可回到密度三档。
 *  5. `bordered` 不做 prop：el-card 从未有过该属性，主仓 2 处 `:bordered="false"` 今日即为
 *     无效透传；BZ 保持 attrs 透传，行为等价（迁移时由调用侧删除）。
 */

/** 投影时机（与 el-card 逐字对齐） */
export type BzCardShadow = 'always' | 'hover' | 'never'

/** 内联覆盖正文样式：与 CSSStyleDeclaration 的常用子集对齐，避免组件内出现字面量尺寸 */
export type BzCardBodyStyle = string | Record<string, string>

export interface BzCardProps {
  /** 头部标题文本；被 `#header` 插槽覆盖（EP 一致）。两者都没有时不渲染头部节点 */
  header?: string
  /** 投影模式，默认 hover */
  shadow?: BzCardShadow
  /** 正文容器内联样式（EP body-style） */
  bodyStyle?: BzCardBodyStyle
}
