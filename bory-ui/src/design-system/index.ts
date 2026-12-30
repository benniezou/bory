/**
 * BZ Design System · 运行时入口（JS/TS 侧）
 * 样式入口是 ./index.scss；本文件只导出类型、令牌字典与运行时 API。
 * 禁止在此 import vue / element-plus / 任何第三方运行时依赖。
 */
export * from './types/design-system.ts'
export { BZ_TOKEN_DICTIONARY, BZ_TOKEN_LAYER_COUNT, BZ_TOKEN_TOTAL } from './tokens/dictionary.ts'
export * from './runtime/index.ts'
