/** 时间戳相对内容的摆放位置（DOM 顺序与视觉顺序一致，读屏不受影响） */
export type BzTimelinePlacement = 'top' | 'bottom'

/** 节点色调（对照 EP type；实测值域 primary/success/info/warning/danger） */
export type BzTimelineTone = 'primary' | 'success' | 'warning' | 'danger' | 'info'

/** 节点尺寸档位（EP 合法值 normal|large；调用点出现的 "small" 为非法值，运行时回落并诊断） */
export type BzTimelineItemSize = 'normal' | 'large'

/**
 * BzTimelineItem props（单一来源），对照 EP el-timeline-item 实测用量：
 * timestamp ×16、placement="top" ×12、type ×5、hollow ×1、size（仅非法值）。
 * EP 的 color / center 实测零用量，不支持（见交付报告普查表）。
 */
export interface BzTimelineItemProps {
  /** 时间戳文案（纯文本；无值则不渲染时间戳节点） */
  timestamp?: string
  /** 时间戳位置：top 在内容之前，bottom（默认）在内容之后 */
  placement?: BzTimelinePlacement
  /** 节点色调，缺省 info */
  tone?: BzTimelineTone
  /** 空心节点 */
  hollow?: boolean
  /** 节点尺寸档位，缺省 normal */
  size?: BzTimelineItemSize
}
