/**
 * BzDialog · 弹层栈（模块级单例，跨实例共享）
 * ---------------------------------------------------------------------
 * 解决两个问题（评审要求：多层 Dialog 层级正确、ESC 只关最上层）：
 *  1. 深度：每个弹层拿到自己在栈中的位置，z-index 用
 *     calc(var(--bz-comp-overlay-z) + var(--bz-comp-overlay-z-step) * depth) 逐层抬高；
 *  2. ESC 归属：只有栈顶弹层响应 Escape，其余一律忽略，
 *     并在栈顶处理时用 stopImmediatePropagation 阻断同节点的其它监听。
 *
 * 同时提供模块级自增 ID：`<script setup>` 内声明的计数器是每实例的，
 * 会导致多个 Dialog 的 titleId 撞车（aria-labelledby 指向同一 id），
 * 因此 ID 必须来自模块作用域。
 */

const stack: number[] = []
let seq = 0

/** 模块级唯一 ID（aria-labelledby 等需全局唯一） */
export function nextBzDialogId(): number {
  seq += 1
  return seq
}

/** 入栈，返回当前深度（0 = 最底层） */
export function pushBzDialog(id: number): number {
  const index = stack.indexOf(id)
  if (index >= 0) return index
  stack.push(id)
  return stack.length - 1
}

/** 出栈 */
export function popBzDialog(id: number): void {
  const index = stack.indexOf(id)
  if (index >= 0) stack.splice(index, 1)
}

/** 是否栈顶（只有栈顶弹层响应 ESC） */
export function isTopBzDialog(id: number): boolean {
  return stack.length > 0 && stack[stack.length - 1] === id
}

/** 当前深度（未入栈时为 0） */
export function getBzDialogDepth(id: number): number {
  const index = stack.indexOf(id)
  return index < 0 ? 0 : index
}

/** 当前栈深度（用于测试断言与诊断） */
export function getBzDialogStackSize(): number {
  return stack.length
}

/** 测试专用：清空栈 */
export function resetBzDialogStack(): void {
  stack.length = 0
}
