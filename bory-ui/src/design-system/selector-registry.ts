/**
 * BZ 选择器登记表（Selector Registry）
 * ---------------------------------------------------------------------
 * 目的：把「BZ 只允许产出已登记的 .bz-* 选择器」这条规则从口头约束变成机器门禁。
 *
 * 规则（评审确认，2026-12-30）：
 *  1. 任何 CSS 产出的类选择器必须以 `bz-` 开头；
 *  2. 任何类选择器必须在本表登记，未登记即测试失败（禁止随手起名）；
 *  3. 本表中登记的每个选择器都必须真实存在（防陈旧登记），登记表与产物必须集合相等；
 *  4. `.el-*` 一律禁止，出现即失败（不管是否登记）；
 *  5. 选择器只在 BZ 命名空间内，不得以 Element Plus 类名做适配。
 *
 * 新增组件时：先在组件 owner 下登记类名，再写样式；多余/缺失都会让
 * `tests/bz/selector-registry.test.ts` 失败。
 */

export type BzSelectorOwner = 'design-system' | 'BzButton' | 'BzInput' | 'BzDialog'

/** 类名前缀（唯一允许的命名空间） */
export const BZ_SELECTOR_PREFIX = 'bz-'

/**
 * 已登记的 BZ 类选择器（不含前导点）。
 * - design-system：令牌核心自身的结构性样式（仅未初始化诊断态使用，命中组件类）
 * - BzButton / BzInput / BzDialog：各组件 scoped 样式
 */
export const BZ_SELECTOR_REGISTRY: Readonly<Record<BzSelectorOwner, readonly string[]>> = {
  'design-system': ['bz-button', 'bz-input'],
  BzButton: [
    'bz-button',
    'bz-button--block',
    'bz-button--danger',
    'bz-button--large',
    'bz-button--loading',
    'bz-button--primary',
    'bz-button--secondary',
    'bz-button--small',
    'bz-button--text',
    'bz-button__label',
    'bz-button__spinner',
  ],
  BzInput: [
    'bz-input--disabled',
    'bz-input--invalid',
    'bz-input--large',
    'bz-input--readonly',
    'bz-input--small',
    'bz-input-shell',
    'bz-input__clear',
    'bz-input__inner',
    'bz-input__prefix',
    'bz-input__suffix',
  ],
  BzDialog: [
    'bz-dialog',
    'bz-dialog-root',
    'bz-dialog__body',
    'bz-dialog__close',
    'bz-dialog__desc',
    'bz-dialog__footer',
    'bz-dialog__header',
    'bz-dialog__mask',
    'bz-dialog__title',
  ],
}

/** 扁平化后的登记集合（去重） */
export const BZ_ALLOWED_SELECTORS: ReadonlySet<string> = new Set(
  Object.values(BZ_SELECTOR_REGISTRY).flat(),
)

/** 选择器所属 owner（同名可被多层共同使用，返回全部 owner） */
export function getBzSelectorOwners(selector: string): readonly BzSelectorOwner[] {
  return (Object.keys(BZ_SELECTOR_REGISTRY) as BzSelectorOwner[]).filter((owner) =>
    BZ_SELECTOR_REGISTRY[owner].includes(selector),
  )
}
