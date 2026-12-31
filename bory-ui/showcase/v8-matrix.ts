/**
 * V8 矩阵夹具入口（R-h Rev.7）
 *
 * 用途：为 4 variant × 3 density = 12 个采集点提供**真实 DOM**：
 * 每个 variant 在页面上恰好 1 个按钮，因此 `.bz-button--<variant>` 的 count 必须为 1。
 * 密度由 `?density=` 注入（缺省 standard），驱动里按档重新导航，保证每点测的是
 * 真实 `data-bz-density` 生效后的计算样式，而不是同一页面上手工改属性。
 */
import { createApp } from 'vue'

import { applyBzAppearance } from '../src/design-system/runtime/index.ts'
import type { BzDensity } from '../src/design-system/types/design-system.ts'
import '../src/design-system/index.scss'
import V8MatrixApp from './V8MatrixApp.vue'

const DENSITIES: readonly BzDensity[] = ['compact', 'standard', 'comfortable']

const asked = new URLSearchParams(location.search).get('density')
const density: BzDensity = DENSITIES.includes(asked as BzDensity) ? (asked as BzDensity) : 'standard'

applyBzAppearance({ theme: 'light', density })

createApp(V8MatrixApp).mount('#v8-matrix-app')
