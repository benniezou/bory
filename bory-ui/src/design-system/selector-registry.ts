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
  | 'BzDivider'
  | 'BzTabPane'
  | 'BzTabs'
  | 'BzTable'
  | 'BzTableColumn'
  | 'BzLink'
  | 'BzSpace'
  | 'BzText'
  | 'BzAlert'
  | 'BzCard'
  | 'BzProgress'
  | 'BzResult'
  | 'BzSkeleton'
  | 'BzDropdown'
  | 'BzTree'
  | 'BzStep'
  | 'BzSteps'
  | 'BzTimeline'
  | 'BzTimelineItem'
  | 'BzDescriptions'
  | 'BzDescriptionsItem'
  | 'BzCheckTag'
  | 'BzColorPicker'
  | 'BzSlider'
  | 'BzLoading'
  | 'BzMessage'
  | 'BzMessageBox'
  | 'BzNotification'
  | 'BzCollapse'
  | 'BzCollapseItem'
  | 'BzMenu'
  | 'BzMenuItem'
  | 'BzSubMenu'

/** 类名前缀（唯一允许的命名空间） */
export const BZ_SELECTOR_PREFIX = 'bz-'

/**
 * 已登记的 BZ 类选择器（不含前导点）。
 * - design-system：令牌核心自身的结构性样式（仅未初始化诊断态使用，命中组件类）
 * - 其余：各组件 scoped / Teleport 样式
 */
export const BZ_SELECTOR_REGISTRY: Readonly<Record<BzSelectorOwner, readonly string[]>> = {
  'design-system': ['bz-root', 'bz-button', 'bz-input', 'bz-scroll-area', 'bz-scroll-area--x', 'bz-scroll-area--y'],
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
  BzForm: ['bz-form', 'bz-form--disabled', 'bz-form--inline'],
  BzFormItem: [
    'bz-form-item',
    'bz-form-item--inline-message',
    'bz-form-item--label-right',
    'bz-form-item--label-top',
    'bz-form-item--success',
    'bz-form-item--warning',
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
  BzDivider: [
    'bz-divider',
    'bz-divider--dashed',
    'bz-divider--left',
    'bz-divider--right',
    'bz-divider--vertical',
    'bz-divider__text',
  ],
  BzTabPane: ['bz-tab-pane'],
  BzTabs: [
    'bz-tabs',
    'bz-tabs--border-card',
    'bz-tabs--card',
    'bz-tabs--stretch',
    'bz-tabs__close',
    'bz-tabs__content',
    'bz-tabs__header',
    'bz-tabs__item',
    'bz-tabs__item--active',
    'bz-tabs__item--disabled',
    'bz-tabs__label',
  ],
  BzTable: [
    'bz-table',
    'bz-table--border',
    'bz-table--fixed-header',
    'bz-table--stripe',
    'bz-table__cell',
    'bz-table__cell--ellipsis',
    'bz-table__cell--fixed-left',
    'bz-table__cell--fixed-right',
    'bz-table__empty',
    'bz-table__expand-button',
    'bz-table__expand-row',
    'bz-table__inner',
    'bz-table__loading',
    'bz-table__loading-text',
    'bz-table__register',
    'bz-table__row',
    'bz-table__row--current',
    'bz-table__sort-button',
    'bz-table__sort-indicator',
    'bz-table__spinner',
    'bz-table__table',
    'bz-table__th',
  ],
  BzTableColumn: [],
  BzLink: [
    'bz-link',
    'bz-link--danger',
    'bz-link--disabled',
    'bz-link--info',
    'bz-link--normal',
    'bz-link--primary',
    'bz-link--success',
    'bz-link--underline-always',
    'bz-link--underline-never',
    'bz-link--warning',
    'bz-link__external-hint',
    'bz-link__icon',
  ],
  BzSpace: [
    'bz-space',
    'bz-space--align-baseline',
    'bz-space--align-center',
    'bz-space--align-end',
    'bz-space--align-start',
    'bz-space--align-stretch',
    'bz-space--size-loose',
    'bz-space--size-normal',
    'bz-space--size-tight',
    'bz-space--vertical',
    'bz-space--wrap',
    'bz-space__separator',
  ],
  BzText: [
    'bz-text',
    'bz-text--bold',
    'bz-text--base',
    'bz-text--clamp',
    'bz-text--danger',
    'bz-text--info',
    'bz-text--lg',
    'bz-text--normal',
    'bz-text--primary',
    'bz-text--sm',
    'bz-text--success',
    'bz-text--truncated',
    'bz-text--warning',
  ],
  BzAlert: [
    'bz-alert',
    'bz-alert--center',
    'bz-alert--error',
    'bz-alert--info',
    'bz-alert--success',
    'bz-alert--warning',
    'bz-alert--with-description',
    'bz-alert__close',
    'bz-alert__content',
    'bz-alert__description',
    'bz-alert__icon',
    'bz-alert__title',
  ],
  BzCard: [
    'bz-card',
    'bz-card--always',
    'bz-card--hover',
    'bz-card--never',
    'bz-card__body',
    'bz-card__footer',
    'bz-card__header',
    'bz-card__title',
  ],
  BzProgress: [
    'bz-progress',
    'bz-progress__bar',
    'bz-progress__bar--exception',
    'bz-progress__bar--flow',
    'bz-progress__bar--striped',
    'bz-progress__bar--success',
    'bz-progress__bar--warning',
    'bz-progress--indeterminate',
    'bz-progress--text-inside',
    'bz-progress__text',
    'bz-progress__track',
  ],
  BzResult: [
    'bz-result',
    'bz-result--error',
    'bz-result--info',
    'bz-result--success',
    'bz-result--warning',
    'bz-result__extra',
    'bz-result__figure',
    'bz-result__glyph',
    'bz-result__sub-title',
    'bz-result__title',
  ],
  BzSkeleton: [
    'bz-skeleton',
    'bz-skeleton--animated',
    'bz-skeleton__group',
    'bz-skeleton__line',
    'bz-skeleton__placeholder',
    'bz-skeleton__title',
  ],
  BzDropdown: [
    'bz-dropdown',
    'bz-dropdown__trigger',
    'bz-dropdown__trigger--disabled',
    'bz-dropdown__split',
    'bz-dropdown__split-main',
    'bz-dropdown__split-caret',
    'bz-dropdown__panel',
    'bz-dropdown__menu',
    'bz-dropdown__item',
    'bz-dropdown__item--disabled',
    'bz-dropdown__item--divided',
    'bz-dropdown__item-icon',
    'bz-dropdown__empty',
  ],
  BzTree: [
    'bz-tree',
    'bz-tree__empty',
    'bz-tree__node',
    'bz-tree__node--current',
    'bz-tree__node--disabled',
    'bz-tree__toggle',
    'bz-tree__toggle--open',
    'bz-tree__toggle--leaf',
    'bz-tree__content',
  ],
  BzSteps: ['bz-steps', 'bz-steps--align-center', 'bz-steps--vertical'],
  BzStep: [
    'bz-step',
    'bz-step--center',
    'bz-step--error',
    'bz-step--finish',
    'bz-step--last',
    'bz-step--process',
    'bz-step--spaced',
    'bz-step--success',
    'bz-step--vertical',
    'bz-step--wait',
    'bz-step__connector',
    'bz-step__content',
    'bz-step__description',
    'bz-step__node',
    'bz-step__state',
    'bz-step__title',
  ],
  BzTimeline: ['bz-timeline'],
  BzTimelineItem: [
    'bz-timeline-item',
    'bz-timeline-item--danger',
    'bz-timeline-item--hollow',
    'bz-timeline-item--info',
    'bz-timeline-item--large',
    'bz-timeline-item--primary',
    'bz-timeline-item--success',
    'bz-timeline-item--warning',
    'bz-timeline-item__content',
    'bz-timeline-item__main',
    'bz-timeline-item__node',
    'bz-timeline-item__rail',
    'bz-timeline-item__tail',
    'bz-timeline-item__timestamp',
  ],
  BzDescriptions: [
    'bz-descriptions',
    'bz-descriptions--border',
    'bz-descriptions__content',
    'bz-descriptions__empty',
    'bz-descriptions__empty-alt',
    'bz-descriptions__header',
    'bz-descriptions__label',
    'bz-descriptions__label--blank',
    'bz-descriptions__list',
    'bz-descriptions__table',
    'bz-descriptions__title',
  ],
  BzDescriptionsItem: [
    'bz-descriptions-item',
    'bz-descriptions-item--vertical',
    'bz-descriptions-item__content',
    'bz-descriptions-item__empty',
    'bz-descriptions-item__empty-alt',
    'bz-descriptions-item__label',
  ],
  BzSlider: [
    'bz-slider',
    'bz-slider--disabled',
    'bz-slider__fill',
    'bz-slider__handle',
    'bz-slider__mark',
    'bz-slider__runway',
  ],
  BzCheckTag: [
    'bz-check-tag',
    'bz-check-tag--checked',
    'bz-check-tag--disabled',
    'bz-check-tag__icon',
    'bz-check-tag__text',
  ],
  BzColorPicker: [
    'bz-color-picker',
    'bz-color-picker--disabled',
    'bz-color-picker__group-label',
    'bz-color-picker__label',
    'bz-color-picker__native',
    'bz-color-picker__panel',
    'bz-color-picker__preset',
    'bz-color-picker__presets',
    'bz-color-picker__swatch',
    'bz-color-picker__trigger',
  ],
  BzLoading: ['bz-loading-layer', 'bz-loading__spinner', 'bz-loading__text'],
  BzMessage: [
    'bz-message',
    'bz-message-list',
    'bz-message--closing',
    'bz-message--error',
    'bz-message--info',
    'bz-message--success',
    'bz-message--warning',
    'bz-message__content',
    'bz-message__icon',
  ],
  BzMessageBox: [
    'bz-message-box',
    'bz-message-box-layer',
    'bz-message-box-mask',
    'bz-message-box--closing',
    'bz-message-box--error',
    'bz-message-box--info',
    'bz-message-box--success',
    'bz-message-box--warning',
    'bz-message-box__body',
    'bz-message-box__close',
    'bz-message-box__content',
    'bz-message-box__error',
    'bz-message-box__field',
    'bz-message-box__footer',
    'bz-message-box__header',
    'bz-message-box__icon',
    'bz-message-box__input',
    'bz-message-box__main',
    'bz-message-box__title',
  ],
  BzNotification: [
    'bz-notification',
    'bz-notification-list',
    'bz-notification--closing',
    'bz-notification--error',
    'bz-notification--info',
    'bz-notification--success',
    'bz-notification--warning',
    'bz-notification__body',
    'bz-notification__close',
    'bz-notification__content',
    'bz-notification__icon',
    'bz-notification__title',
  ],
  BzCollapse: ['bz-collapse'],
  BzCollapseItem: [
    'bz-collapse-item',
    'bz-collapse-item--disabled',
    'bz-collapse-item--open',
    'bz-collapse-item__arrow',
    'bz-collapse-item__header',
    'bz-collapse-item__heading',
    'bz-collapse-item__panel',
    'bz-collapse-item__title',
    'bz-collapse-item__wrap',
  ],
  BzMenu: ['bz-menu', 'bz-menu--collapse', 'bz-menu--horizontal', 'bz-menu--vertical'],
  BzMenuItem: [
    'bz-menu-item',
    'bz-menu-item__body',
    'bz-menu-item__icon',
    'bz-menu-item__title',
    'bz-menu-item--active',
    'bz-menu-item--collapse',
    'bz-menu-item--disabled',
  ],
  BzSubMenu: [
    'bz-submenu',
    'bz-submenu__arrow',
    'bz-submenu__icon',
    'bz-submenu__panel',
    'bz-submenu__title',
    'bz-submenu__trigger',
    'bz-submenu__wrap',
    'bz-submenu__wrap--inline',
    'bz-submenu__wrap--popup',
    'bz-submenu--active-path',
    'bz-submenu--collapse',
    'bz-submenu--disabled',
    'bz-submenu--open',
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
