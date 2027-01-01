/**
 * BzImage · 图片展示契约（收尾批次 · 最小可用）
 * ---------------------------------------------------------------------------
 * 对标语义：Element Plus `el-image`（el-image 实测 1 处 / 1 文件：
 * ImagePreview 组件，用到 :src、fit="cover"、:style 尺寸、:preview-src-list、
 * preview-teleported；loading/lazy/scroll-container/z-index 均 0 处）。
 *
 * 未移植项（0 使用量，避免过度设计）：
 *  · lazy + scroll-container（IntersectionObserver 懒加载）；
 *  · #loading 插槽与占位图（现网调用点未传）；
 *  · viewer 完整查看器（多图切换 / 缩放 / 旋转 / 工具栏）——BZ 仅内置
 *    「点大图 + 蒙层关闭 + Esc 关闭」的最小预览；
 *  · inset 加载动画、referrer-policy、SSR 兼容位。
 */
export type BzImageFit = 'fill' | 'contain' | 'cover' | 'none' | 'scale-down'

export interface BzImageProps {
  /** 图片源（EP src） */
  src?: string
  /** 填充方式（EP fit；调用点实测 cover） */
  fit?: BzImageFit
  /** 无障碍替代文本 */
  alt?: string
  /** 点击可预览的大图列表（EP preview-src-list；空则不启用预览） */
  previewSrcList?: string[]
  /** 预览层是否传送到 body（EP preview-teleported） */
  previewTeleported?: boolean
}

export interface BzImageEmits {
  (e: 'load'): void
  (e: 'error'): void
  (e: 'open'): void
  (e: 'close'): void
}
