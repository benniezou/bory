/**
 * BZ Design System · 类型与契约
 * 该文件是 BZ 的「对外类型单一出口」，不得依赖 vue / element-plus / 任何运行时依赖。
 */

/** 第一期正式主题；暗色主题待后续批次纳入本联合类型 */
export type BzTheme = 'light'

/** 三档自适应密度；默认档由运行时显式传入，BZ 自身不写死 */
export type BzDensity = 'compact' | 'standard' | 'comfortable'

/** 令牌层级；theme 表示「随主题切换而重新赋值」的语义层 */
export type BzTokenLayer = 'ref' | 'semantic' | 'component' | 'business' | 'density' | 'theme'

/** 运行时开关结果：changed=已写入 / unchanged=本来就是该值 / unsupported=无 document（SSR） */
export type BzRuntimeResult = 'changed' | 'unchanged' | 'unsupported'

/** 单条令牌字典项 */
export interface BzTokenDefinition {
  /** 完整 CSS 自定义属性名，含 `--bz-` 前缀 */
  readonly name: string
  /** 所属层级 */
  readonly layer: BzTokenLayer
  /** 是否只在 `[data-bz-theme]` 作用域内生效 */
  readonly themeScoped: boolean
  /** 该令牌引用的上游令牌（`var(--bz-*)` 解析结果） */
  readonly references: readonly string[]
}

/** 密度档位对应的核心尺度（与 tokens/density.scss 必须逐值一致） */
export interface BzDensityScale {
  /** 控件高度 --bz-control-height */
  readonly controlHeight: string
  /** 数据表行高 --bz-table-row-height */
  readonly tableRowHeight: string
  /** 表格字号 --bz-table-font-size */
  readonly tableFontSize: string
  /** 密度间距 --bz-density-gap */
  readonly densityGap: string
  /** 布局间距兼容别名 --bz-layout-gap */
  readonly layoutGap: string
}

/** 初始化诊断码 */
export type BzDiagnosticCode =
  | 'runtime-unsupported'
  | 'missing-density'
  | 'unknown-theme'
  | 'before-close-error'
  | 'icon-only-missing-name'
  | 'icon-missing-name'
  | 'slider-missing-name'
  | 'collapse-accordion-multi'
  | 'menu-collapsed-item-unlabeled'
  | 'text-invalid-tag'
  | 'progress-invalid-percentage'
  | 'progress-missing-name'
  | 'skeleton-invalid-rows'
  | 'steps-active-out-of-range'
  | 'timeline-item-attr-unknown'
  | 'upload-object-url-failed'
  | 'upload-missing-transport'

/** 一条初始化诊断 */
export interface BzDiagnostic {
  readonly code: BzDiagnosticCode
  readonly severity: 'error' | 'warn'
  readonly message: string
}

/** 外观参数：两项都必须显式给出，BZ 不提供默认密度 */
export interface BzAppearance {
  readonly theme: BzTheme
  readonly density: BzDensity
}

export const BZ_THEMES: readonly BzTheme[] = ['light']

export const BZ_DENSITIES: readonly BzDensity[] = ['compact', 'standard', 'comfortable']

/** documentElement 上的 dataset 键（对应属性 data-bz-theme / data-bz-density） */
export const BZ_THEME_DATASET_KEY = 'bzTheme'
export const BZ_DENSITY_DATASET_KEY = 'bzDensity'

/** 实际写入 DOM 的属性名 */
export const BZ_THEME_ATTRIBUTE = 'data-bz-theme'
export const BZ_DENSITY_ATTRIBUTE = 'data-bz-density'

/** 密度持久化键。与 BZ_DENSITY_ATTRIBUTE 同源于本文件：任何地方再写字面量就是第二套真相 */
export const BZ_DENSITY_STORAGE_KEY = 'bz:density:v1'

/** 最小 Storage 契约（只用到两个方法），便于测试注入与 SSR 降级 */
export interface BzDensityStorage {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
}

/** 读存储的结果：raw 原样回传（非法值不销毁证据），错误不抛只报告 */
export interface BzDensityStorageRead {
  readonly density: BzDensity | null
  readonly raw: string | null
  readonly storageError: string | null
}

/** 写存储的结果 */
export interface BzDensityPersistResult {
  readonly persisted: boolean
  readonly storageError: string | null
}

/**
 * 首屏初始化入参。
 * `fallback` **必须显式给出**：BZ 的冻结规则是「不提供默认密度」（见 runtime/density.ts 头注释），
 * 由应用层（05A-07 的 main.ts）决定"没有存储值时用哪一档"，系统层不替它拍板。
 */
export interface BzDensityBootstrapOptions {
  readonly fallback: BzDensity
  readonly storage?: BzDensityStorage | null
}

export interface BzDensityBootstrapResult extends BzDensityStorageRead {
  readonly density: BzDensity
  /** storage = 来自存储的有效值；fallback = 没存/存了非法值/存储不可用 */
  readonly source: 'storage' | 'fallback'
  readonly applied: BzRuntimeResult
}

/** CSS 变量名前缀，用于机检 */
export const BZ_TOKEN_PREFIX = '--bz-'

/** 当前设计系统的版本标识，写进运行时日志与 Showcase */
export const BZ_VERSION = '0.1.0-core'
