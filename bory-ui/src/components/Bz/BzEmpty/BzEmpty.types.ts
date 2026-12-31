/**
 * BzEmpty · 空状态契约（ARCH-01-01 冻结）
 *
 * 边界（明文，防扩散）：
 *  · `state` 只有四种**空状态**；`loading` 不在其列——加载态不是空态。
 *    现网确有「用空态承载加载态」的历史误用，实测共 9 处（`el-empty` 1 处 +
 *    `el-table` 的 `empty-text` 分支 8 处，明细见
 *    docs/V1-CONTRACT-05/loading-state-misuse-baseline.txt），迁移时改为真正的
 *    加载表达；本批**不改任何业务页面**，也不把它们当 Empty 的合法状态固化。
 *  · `imageSize` 只表达插图**最大边长**，不是组件尺寸档位，也不构成新的 size 维度：
 *    effectiveImageSize = min(imageSize, 当前 density 上限)
 *  · 无业务 API、无浏览器全局依赖、无 IO。
 */
export type BzEmptyState = 'default' | 'search' | 'forbidden' | 'error'

export interface BzEmptyProps {
  state?: BzEmptyState
  title?: string
  description?: string
  actionText?: string
  imageSize?: number
}

export interface BzEmptyEmits {
  (e: 'action'): void
}
