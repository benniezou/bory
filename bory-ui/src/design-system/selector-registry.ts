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

export type BzSelectorOwner =
  | 'design-system'
  | 'BzBadge'
  | 'BzButton'
  | 'BzButtonGroup'
  | 'BzInput'
  | 'BzDialog'
  | 'BzDrawer'
  | 'BzSelect'
  | 'BzCheckbox'
  | 'BzCheckboxGroup'
  | 'BzRadio'
  | 'BzRadioGroup'
  | 'BzTooltip'
  | 'BzTag'
  | 'BzEmpty'
  | 'BzForm'
  | 'BzFormItem'
  | 'BzIcon'
  | 'BzInputNumber'
  | 'BzPopover'
  | 'BzTextarea'
  | 'BzTreeSelect'
  | 'BzSwitch'
  | 'ErpStatus'
  | 'ErpDictTag'
  | 'ErpPagination'
  | 'ErpDataTable'
  | 'ErpQueryPanel'
  | 'ErpUpload'

/** 类名前缀（唯一允许的命名空间） */
export const BZ_SELECTOR_PREFIX = 'bz-'

/**
 * 已登记的 BZ 类选择器（不含前导点）。
 * - design-system：令牌核心自身的结构性样式（仅未初始化诊断态使用，命中组件类）
 * - 其余：各组件 scoped / Teleport 样式
 */
export const BZ_SELECTOR_REGISTRY: Readonly<Record<BzSelectorOwner, readonly string[]>> = {
  'design-system': ['bz-root', 'bz-button', 'bz-input'],
  BzBadge: [
    'bz-badge',
    'bz-badge__content',
    'bz-badge__content--danger',
    'bz-badge__content--dot',
    'bz-badge__content--primary',
  ],
  BzButtonGroup: ['bz-button-group', 'bz-button-group--block'],
  BzButton: [
    'bz-button',
    'bz-button--block',
    'bz-button--circle',
    'bz-button--danger',
    'bz-button--icon-only',
    'bz-button--info',
    'bz-button--link',
    'bz-button--loading',
    'bz-button--plain',
    'bz-button--primary',
    'bz-button--secondary',
    'bz-button--success',
    'bz-button--text',
    'bz-button--warning',
    'bz-button__icon',
    'bz-button__label',
    'bz-button__spinner',
  ],
  BzInput: [
    'bz-input',
    'bz-input--disabled',
    'bz-input--invalid',
    'bz-input--readonly',
    'bz-input__clear',
    'bz-input__field',
    'bz-input__prefix',
    'bz-input__suffix',
  ],
  BzDialog: [
    'bz-dialog',
    'bz-dialog--lg',
    'bz-dialog--md',
    'bz-dialog--sm',
    'bz-dialog-enter-active',
    'bz-dialog-enter-from',
    'bz-dialog-layer',
    'bz-dialog-leave-active',
    'bz-dialog-leave-to',
    'bz-dialog-mask',
    'bz-dialog__body',
    'bz-dialog__close',
    'bz-dialog__footer',
    'bz-dialog__header',
    'bz-dialog__title',
  ],
  BzDrawer: [
    'bz-drawer',
    'bz-drawer--bttb',
    'bz-drawer--ltr',
    'bz-drawer--rtl',
    'bz-drawer--ttb',
    'bz-drawer-enter-active',
    'bz-drawer-enter-from',
    'bz-drawer-layer',
    'bz-drawer-leave-active',
    'bz-drawer-leave-to',
    'bz-drawer-mask',
    'bz-drawer__body',
    'bz-drawer__close',
    'bz-drawer__footer',
    'bz-drawer__header',
    'bz-drawer__title',
  ],
  BzSelect: [
    'bz-popper',
    'bz-select',
    'bz-select--disabled',
    'bz-select--invalid',
    'bz-select--open',
    'bz-select__caret',
    'bz-select__chip',
    'bz-select__chip--count',
    'bz-select__chips',
    'bz-select__clear',
    'bz-select__empty',
    'bz-select__loading',
    'bz-select__loading-state',
    'bz-select__option',
    'bz-select__option--active',
    'bz-select__option--disabled',
    'bz-select__option--selected',
    'bz-select__option-icon',
    'bz-select__option-label',
    'bz-select__options',
    'bz-select__prefix',
    'bz-select__search',
    'bz-select__trigger',
    'bz-select__value',
    'bz-select__value--placeholder',
  ],
  BzCheckbox: [
    'bz-checkbox',
    'bz-checkbox--checked',
    'bz-checkbox--disabled',
    'bz-checkbox--indeterminate',
    'bz-checkbox--invalid',
    'bz-checkbox__box',
    'bz-checkbox__input',
    'bz-checkbox__label',
  ],
  BzCheckboxGroup: ['bz-checkbox-group'],
  BzRadio: [
    'bz-radio',
    'bz-radio--checked',
    'bz-radio--disabled',
    'bz-radio--invalid',
    'bz-radio__dot',
    'bz-radio__input',
    'bz-radio__label',
  ],
  BzRadioGroup: [
    'bz-radio-group',
    'bz-radio-group__button',
    'bz-radio-group__button--active',
  ],
  BzTooltip: [
    'bz-tooltip',
    'bz-tooltip__content',
    'bz-tooltip__popper',
    'bz-tooltip__popper--interactive',
    'bz-tooltip__trigger',
  ],
  BzEmpty: [
    'bz-empty',
    'bz-empty__actions',
    'bz-empty__art',
    'bz-empty__description',
    'bz-empty__figure',
    'bz-empty__title',
  ],
  BzTag: [
    'bz-tag',
    'bz-tag--danger',
    'bz-tag--disabled',
    'bz-tag--info',
    'bz-tag--primary',
    'bz-tag--success',
    'bz-tag--warning',
    'bz-tag__close',
    'bz-tag__text',
  ],
  BzForm: ['bz-form', 'bz-form--disabled'],
  BzFormItem: [
    'bz-form-item',
    'bz-form-item--label-top',
    'bz-form-item__content',
    'bz-form-item__error',
    'bz-form-item__hint',
    'bz-form-item__label',
    'bz-form-item__required',
  ],
  BzIcon: ['bz-icon', 'bz-icon--decorative'],
  BzInputNumber: [
    'bz-input-number',
    'bz-input-number--disabled',
    'bz-input-number--invalid',
    'bz-input-number--readonly',
    'bz-input-number__field',
    'bz-input-number__step',
  ],
  BzPopover: [
    'bz-popover',
    'bz-popover__panel',
    'bz-popover__trigger',
  ],
  BzTreeSelect: [
    'bz-tree-select',
    'bz-tree-select__clear',
    'bz-tree-select__empty',
    'bz-tree-select__item',
    'bz-tree-select__item--active',
    'bz-tree-select__item--disabled',
    'bz-tree-select__item--selected',
    'bz-tree-select__panel',
    'bz-tree-select__placeholder',
    'bz-tree-select__trigger',
    'bz-tree-select__value',
  ],
  BzTextarea: [
    'bz-textarea--disabled',
    'bz-textarea--invalid',
    'bz-textarea--readonly',
    'bz-textarea__field',
  ],
  BzSwitch: [
    'bz-switch',
    'bz-switch--checked',
    'bz-switch--disabled',
    'bz-switch__label',
    'bz-switch__thumb',
    'bz-switch__track',
  ],
  ErpStatus: [
    'bz-erp-status',
    'bz-erp-status--danger',
    'bz-erp-status--info',
    'bz-erp-status--success',
    'bz-erp-status--warning',
    'bz-erp-status__dot',
    'bz-erp-status__icon',
    'bz-erp-status__label',
  ],
  ErpDictTag: ['bz-erp-dict-tag'],
  ErpPagination: [
    'bz-erp-pagination',
    'bz-erp-pagination__ellipsis',
    'bz-erp-pagination__jumper',
    'bz-erp-pagination__jumper-label',
    'bz-erp-pagination__pages',
    'bz-erp-pagination__size',
    'bz-erp-pagination__status',
    'bz-erp-pagination__total',
  ],
  ErpDataTable: [
    'bz-erp-data-table',
    'bz-erp-data-table__cell',
    'bz-erp-data-table__code',
    'bz-erp-data-table__error',
    'bz-erp-data-table__error-text',
    'bz-erp-data-table__loading',
    'bz-erp-data-table__number',
    'bz-erp-data-table__retry',
    'bz-erp-data-table__row',
    'bz-erp-data-table__row--selected',
    'bz-erp-data-table__scroll',
    'bz-erp-data-table__select-cell',
    'bz-erp-data-table__select-col',
    'bz-erp-data-table__sort',
    'bz-erp-data-table__sort-indicator',
    'bz-erp-data-table__state-row',
    'bz-erp-data-table__state-text',
    'bz-erp-data-table__status',
    'bz-erp-data-table__status--danger',
    'bz-erp-data-table__status--info',
    'bz-erp-data-table__status--success',
    'bz-erp-data-table__status--warning',
    'bz-erp-data-table__status-dot',
    'bz-erp-data-table__status-icon',
    'bz-erp-data-table__table',
    'bz-erp-data-table__th',
  ],
  ErpQueryPanel: [
    'bz-erp-query-panel',
    'bz-erp-query-panel__actions',
    'bz-erp-query-panel__advanced',
    'bz-erp-query-panel__body',
    'bz-erp-query-panel__buttons',
    'bz-erp-query-panel__footer',
    'bz-erp-query-panel__grid',
    'bz-erp-query-panel__grid--1',
    'bz-erp-query-panel__grid--2',
    'bz-erp-query-panel__grid--3',
    'bz-erp-query-panel__grid--4',
    'bz-erp-query-panel__header',
    'bz-erp-query-panel__title',
    'bz-erp-query-panel__toggle-icon',
  ],
  ErpUpload: [
    'bz-erp-upload',
    'bz-erp-upload__actions',
    'bz-erp-upload__alert',
    'bz-erp-upload__dropzone',
    'bz-erp-upload__dropzone--disabled',
    'bz-erp-upload__dropzone--dragging',
    'bz-erp-upload__dropzone-hint',
    'bz-erp-upload__dropzone-text',
    'bz-erp-upload__file-error',
    'bz-erp-upload__file-link',
    'bz-erp-upload__file-main',
    'bz-erp-upload__file-name',
    'bz-erp-upload__file-status',
    'bz-erp-upload__input',
    'bz-erp-upload__item',
    'bz-erp-upload__item--error',
    'bz-erp-upload__item--ready',
    'bz-erp-upload__item--success',
    'bz-erp-upload__item--uploading',
    'bz-erp-upload__list',
    'bz-erp-upload__progress',
    'bz-erp-upload__progress-bar',
    'bz-erp-upload__progress-text',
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
