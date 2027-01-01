/**
 * BZ Design System · 运行时入口（JS/TS 侧）
 * 样式入口是 ./index.scss；本文件只导出类型、令牌字典、纯解析函数与运行时 API。
 * 禁止在此 import vue / element-plus / 任何第三方运行时依赖。
 */
export * from './types/design-system.ts'
export { BZ_TOKEN_DICTIONARY, BZ_TOKEN_LAYER_COUNT, BZ_TOKEN_TOTAL } from './tokens/dictionary.ts'
export * from './runtime/index.ts'

export type {
  BzButtonEmits,
  BzButtonProps,
  BzButtonVariant,
} from '../components/Bz/BzButton/BzButton.types.ts'
export type {
  BzInputEmits,
  BzInputExpose,
  BzInputProps,
  BzInputType,
} from '../components/Bz/BzInput/BzInput.types.ts'
export type {
  BzDialogCloseReason,
  BzDialogEmits,
  BzDialogProps,
  BzDialogSize,
  BzDialogUserCloseReason,
} from '../components/Bz/BzDialog/BzDialog.types.ts'
export type {
  BzSelectEmits,
  BzSelectOption,
  BzSelectProps,
  BzSelectValue,
} from '../components/Bz/BzSelect/BzSelect.types.ts'
export type {
  BzCheckboxEmits,
  BzCheckboxProps,
  BzCheckboxValue,
} from '../components/Bz/BzCheckbox/BzCheckbox.types.ts'
export type {
  BzCheckboxGroupEmits,
  BzCheckboxGroupProps,
  BzCheckboxGroupValue,
} from '../components/Bz/BzCheckboxGroup/BzCheckboxGroup.types.ts'
export type {
  BzRadioEmits,
  BzRadioProps,
  BzRadioValue,
} from '../components/Bz/BzRadio/BzRadio.types.ts'
export type {
  BzRadioGroupEmits,
  BzRadioGroupProps,
  BzRadioGroupValue,
} from '../components/Bz/BzRadioGroup/BzRadioGroup.types.ts'
export type {
  BzTooltipEmits,
  BzTooltipPlacement,
  BzTooltipProps,
  BzTooltipTrigger,
} from '../components/Bz/BzTooltip/BzTooltip.types.ts'
export type { BzTagEmits, BzTagProps, BzTagTone } from '../components/Bz/BzTag/BzTag.types.ts'
export type {
  BzFormEmits,
  BzFormExpose,
  BzFormLabelPosition,
  BzFormProps,
  BzFormRule,
  BzFormRules,
  BzFormTrigger,
} from '../components/Bz/BzForm/BzForm.types.ts'
export type { BzFormItemProps } from '../components/Bz/BzFormItem/BzFormItem.types.ts'
export type {
  BzUploadData,
  BzUploadEmits,
  BzUploadExpose,
  BzUploadFile,
  BzUploadListType,
  BzUploadProgressEvent,
  BzUploadProps,
  BzUploadRequest,
  BzUploadRequestHandle,
  BzUploadRequestOptions,
  BzUploadStatus,
} from '../components/Bz/BzUpload/BzUpload.types.ts'
export type {
  BzPaginationChange,
  BzPaginationEmits,
  BzPaginationProps,
} from '../components/Bz/BzPagination/BzPagination.types.ts'

/* ------------------------------------------------------------------------------------------------
 * Layer 2 · BzErp 业务件契约 —— @experimental（未放行业务引用）
 *
 * 状态（2027-01-01 裁决 D07-BZERP-RULING-001）：
 *  · 六件源码与 55 例契约已在库，零 Element Plus、外部仅依赖 vue，质量面可用；
 *  · 但主仓存量使用面过大——<dict-tag> 410 处 / <pagination> 75 处 / <DataTable> 17 处
 *    （外加 QueryListPage 间接 17 处）/ <SearchPanel> 16 处 / <FileUpload> 7 处，
 *    **任何替换均未获授权**；
 *  · 唯一例外 ErpStatus（主仓无同职责件）：允许新页面新写，不改造既有页面。
 * 因此本节导出的是「契约与纯函数」，不是「已冻结、可依赖的稳定公共面」；
 * 业务层（src/views/**、src/components/Erp/**）不得直接 import BzErp，
 * 需先登记 selector-registry 与公共面基线。
 * ---------------------------------------------------------------------------------------------- */
export type {
  ErpDataTableEmits,
  ErpDataTableProps,
  ErpStatusTone,
  ErpTableCellType,
  ErpTableColumn,
  ErpTableSort,
  ErpTableStatusDefinition,
} from '../components/BzErp/ErpDataTable/ErpDataTable.types.ts'
export {
  formatErpCellText,
  formatErpDate,
  formatErpMoney,
  formatErpNumber,
  getErpRowKey,
  nextErpSort,
  resolveErpCellValue,
  resolveErpStatusCell,
  sortErpEntries,
  sortErpRows,
  type ErpSortableEntry,
} from '../components/BzErp/ErpDataTable/table.ts'

export type {
  ErpDictOption,
  ErpDictProvider,
  ErpDictTagProps,
  ErpDictValue,
} from '../components/BzErp/ErpDictTag/ErpDictTag.types.ts'
export { resolveErpDictItems, type ResolvedErpDictItem } from '../components/BzErp/ErpDictTag/dict-resolve.ts'

export type {
  ErpPaginationChange,
  ErpPaginationEmits,
  ErpPaginationProps,
} from '../components/BzErp/ErpPagination/ErpPagination.types.ts'
export {
  buildErpPageItems,
  normalizeErpPagination,
  type ErpPageItem,
  type NormalizedErpPagination,
} from '../components/BzErp/ErpPagination/pagination.ts'

export type {
  ErpQueryPanelColumns,
  ErpQueryPanelEmits,
  ErpQueryPanelProps,
} from '../components/BzErp/ErpQueryPanel/ErpQueryPanel.types.ts'

export type {
  ErpStatusDefinition,
  ErpStatusProps,
  ErpStatusProvider,
} from '../components/BzErp/ErpStatus/ErpStatus.types.ts'
export {
  DEFAULT_ERP_STATUS_REGISTRY,
  lookupDefaultErpStatus,
  resolveErpStatus,
  type ResolvedErpStatus,
} from '../components/BzErp/ErpStatus/status-registry.ts'

export type {
  ErpUploadEmits,
  ErpUploadExpose,
  ErpUploadFile,
  ErpUploadFileStatus,
  ErpUploadProps,
  ErpUploadRequestContext,
} from '../components/BzErp/ErpUpload/ErpUpload.types.ts'
export {
  clampErpProgress,
  createErpUploadFile,
  exceedsErpUploadSize,
  extractErpUploadUrl,
  matchesErpAccept,
} from '../components/BzErp/ErpUpload/upload.ts'
