/**
 * BZ Showcase 独立入口
 * 说明：这是 BZ 的**独立运行宿主**，不引入 Element Plus、不依赖 BORY 应用入口。
 * 启动：npx vite --config vite.showcase.config.ts
 * 构建：npx vite build --config vite.showcase.config.ts
 */
import { createApp } from 'vue'
import { applyBzAppearance } from '../src/design-system/runtime/index.ts'
import '../src/design-system/index.scss'
import ShowcaseApp from './ShowcaseApp.vue'

applyBzAppearance({ theme: 'light', density: 'standard' })
createApp(ShowcaseApp).mount('#bz-showcase-app')
