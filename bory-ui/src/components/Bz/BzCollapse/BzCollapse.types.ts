/**
 * BzCollapse 类型契约（对外单一出口，不含实现）
 * ------------------------------------------------------------------
 * 与 Element Plus `el-collapse` 的对照（实测 2 处调用点：
 *   src/views/mes/esop/execution/components/StepExecutionPanel.vue:474
 *   src/views/mes/esop/match/MatchResultPanel.vue:168）：
 *  - EP 的 `v-model` 名叫 modelValue，两处调用点都没写 → 非受控必须开箱可用；
 *  - EP 的 `accordion` 两处都没用，但它是「互斥展开」的唯一入口，保留；
 *  - EP 的 `@change` 保留（签名同为 activeNames）。
 *
 * 冻结口径：
 *  - 不接受 size / 动画时长 / 分隔色等 prop，一律走 --bz-comp-collapse-* 与密度令牌；
 *  - 不提供 EP 的 #icon 插槽（实测 0 用量，且箭头是本组件固有 chrome，不属于业务内容）。
 */
import type { BzCollapseModelValue, BzCollapseName } from '../_internal/collapseContext.ts'

export type { BzCollapseModelValue, BzCollapseName }

export interface BzCollapseProps {
  /**
   * 当前展开项。
   *  - 不传（undefined）= 非受控，组件自持开合状态；
   *  - 传值 = 完全受控：点击只抛 update:modelValue / change，父组件不改值时展开态不变。
   * accordion 模式下给标量或 null；多选模式给数组（标量会被归一为单元素数组）。
   */
  modelValue?: BzCollapseModelValue
  /** 手风琴：同时最多一项展开。默认 false（多选） */
  accordion?: boolean
}

export interface BzCollapseEmits {
  /** 受控载荷：accordion 下为标量或 null，多选下为数组 */
  (e: 'update:modelValue', value: BzCollapseModelValue): void
  /** 与 EP @change 对齐，签名同 update:modelValue */
  (e: 'change', value: BzCollapseModelValue): void
}
