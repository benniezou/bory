import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vitest/config'
import vue from '@vitejs/plugin-vue'

/**
 * BZ 组件层测试配置（与仓库根 vitest 配置互不影响）
 * 只跑 tests/component/**\/*.spec.ts；不加载 auto-import / setup-extend / svg-icon 插件，
 * 以保证 BZ 组件能「零仓库插件依赖」被独立验证。
 */
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    include: ['tests/component/**/*.spec.ts'],
    setupFiles: ['tests/component/setup.ts'],
    reporters: ['default'],
    css: false,
  },
})
