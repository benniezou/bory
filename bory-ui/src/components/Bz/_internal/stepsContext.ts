/**
 * BzSteps / BzStep 父子上下文 + 步骤状态纯逻辑
 * ---------------------------------------------------------------------
 * 为什么需要 context（对照 choiceContext 模式）：
 *  · BzStep 的可渲染状态由「父件 active + 自身注册顺序 + 自身显式 status」三方决定，
 *    与 el-steps/el-step 的 EP 契约等价；
 *  · 顺序以「真实 DOM 位置」为唯一权威：子件挂载时向父件注册元素引用，父件在
 *    mount/update/register 时机按 compareDocumentPosition 重排。v-for 重排、v-if 增删、
 *    异步数据填充都不依赖注册先后，索引不会错乱。
 *  · 纯函数（clamp / resolve / space 换算）在本文件导出，逐边界单测见
 *    tests/component/bz-steps-core.spec.ts。
 */
import { inject, provide, type ComputedRef, type InjectionKey } from 'vue'

/** EP el-step.status 全集（wait/process/finish/success/error） */
export type BzStepStatus = 'wait' | 'process' | 'finish' | 'success' | 'error'
/** EP el-steps.direction */
export type BzStepsDirection = 'horizontal' | 'vertical'

/** 状态的可朗读文案：完成/失败不得只靠颜色传达（无障碍硬要求） */
export const BZ_STEP_STATUS_LABEL: Record<BzStepStatus, string> = {
  wait: '未开始',
  process: '进行中',
  finish: '已完成',
  success: '已完成',
  error: '失败',
}

export interface BzStepRegistration {
  uid: number
  /** 子件根元素（li）。注册时机在 mounted，元素彼时必然可用；重排时实时读取 */
  getEl: () => HTMLElement | null
}

export interface BzStepsContext {
  /** 已按 [0, count] 钳制的当前步索引 */
  active: ComputedRef<number>
  count: ComputedRef<number>
  direction: ComputedRef<BzStepsDirection>
  alignCenter: ComputedRef<boolean>
  finishStatus: ComputedRef<BzStepStatus>
  /** 父件是否给出了有效的 space（决定子件是否落 --spaced 修饰类） */
  spaced: ComputedRef<boolean>
  register: (reg: BzStepRegistration) => () => void
  /** 按 DOM 顺序计算的步骤索引；未入序返回 -1（子件按 wait 兜底，下一次重排即修正） */
  indexOf: (uid: number) => number
}

export const BZ_STEPS_KEY: InjectionKey<BzStepsContext> = Symbol('bz-steps')

export function provideBzStepsContext(context: BzStepsContext): void {
  provide(BZ_STEPS_KEY, context)
}

export function useBzStepsContext(): BzStepsContext | null {
  return inject(BZ_STEPS_KEY, null)
}

/**
 * active 越界钳制：
 *  · 非有限数（NaN / ±Infinity）回落 0；
 *  · 负数钳到 0；
 *  · 上界为 count（active === count 表示「全部完成」，是 EP 常用终态，不得再往前钳）；
 *  · 小数按向下取整（步骤索引是整数）。
 */
export function clampBzStepsActive(active: number, count: number): number {
  if (!Number.isFinite(active)) return 0
  const safeCount = Number.isFinite(count) && count > 0 ? Math.trunc(count) : 0
  return Math.min(Math.max(Math.trunc(active), 0), safeCount)
}

/**
 * 步骤状态推导（EP 语义）：显式 status 优先；否则按「index vs active」：
 * 小于 active → finishStatus；等于 active → process；大于 active → wait。
 * index < 0（尚未入序）按 wait 兜底。
 */
export function resolveBzStepStatus(input: {
  index: number
  active: number
  count: number
  finishStatus: BzStepStatus
  explicit?: BzStepStatus
}): BzStepStatus {
  if (input.explicit) return input.explicit
  if (input.index < 0) return 'wait'
  if (input.index < input.active) return input.finishStatus
  if (input.index === input.active) return 'process'
  return 'wait'
}

/** EP 数字 space 以 px 为口径；BZ 契约禁止 px 字面值，统一按 16px 基准换算成 em。 */
const BZ_PX_PER_EM = 16

function pxToEm(px: number): string {
  return `${Math.round((px / BZ_PX_PER_EM) * 1e6) / 1e6}em`
}

/**
 * space → CSS 自定义属性值：
 *  · number：EP 语义（px），换算 em；负数/非有限数为非法；
 *  · `${n}px` 字符串：同样换算 em；
 *  · 其它非空长度串：原样透传（em/%/rem…）；
 *  · 非法值返回 undefined（不写变量，走默认令牌）。
 */
export function bzStepsSpaceToVar(space: number | string | undefined): string | undefined {
  if (space === undefined) return undefined
  if (typeof space === 'number') {
    if (!Number.isFinite(space) || space < 0) return undefined
    return pxToEm(space)
  }
  const value = String(space).trim()
  if (value === '') return undefined
  const pxMatch = /^(\d*\.?\d+)px$/.exec(value)
  if (pxMatch) {
    const px = Number(pxMatch[1])
    return Number.isFinite(px) ? pxToEm(px) : undefined
  }
  return value
}
