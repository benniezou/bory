/**
 * BzCollapseItem 类型契约（对外单一出口，不含实现）
 * ------------------------------------------------------------------
 * 对照 EP `el-collapse-item` 的实测用量（2 处）：
 *  - `title` 字符串：2/2 使用 → 保留为 prop；
 *  - `name`：1/2 使用 → 保留为可选，缺省时组件自动生成稳定标识（EP 下无 name 的条目
 *    无法被 v-model 控制，BZ 侧仍允许，只是不可被外部点名）；
 *  - `disabled`：0/2 → 保留（任务书要求禁用态可断言，且是无障碍必需路径）；
 *  - `#title` 插槽：0/2 → 保留（title prop 的等价渲染入口，成本为单行 slot）；
 *  - `#icon` 插槽：0/2 → 不实现（见报告「不支持项」）。
 */
import type { BzCollapseName } from '../_internal/collapseContext.ts'

export type { BzCollapseName }

export interface BzCollapseItemProps {
  /** 展开状态标识。不传则内部自动生成（稳定、不参与渲染输出） */
  name?: BzCollapseName
  /** 标题文本；提供 #title 插槽时以插槽为准 */
  title?: string
  /** 禁用：标题按钮原生 disabled（不可聚焦、不可交互），且即使被点名在 v-model 里也不展开 */
  disabled?: boolean
}
