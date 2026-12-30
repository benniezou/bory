import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

/**
 * BZ Showcase 独立构建/开发配置
 * 只服务 showcase/ 目录，不加载仓库 auto-import / setup-extend / svg-icon 插件，
 * 以保证「BZ 能脱离 BORY 应用链路独立运行」这一结论可复现。
 * 开发：npx vite --config vite.showcase.config.ts
 * 构建：npx vite build --config vite.showcase.config.ts
 */
export default defineConfig({
  root: fileURLToPath(new URL('./showcase', import.meta.url)),
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  build: {
    outDir: fileURLToPath(new URL('./dist-showcase', import.meta.url)),
    emptyOutDir: true,
    target: 'es2020',
  },
  server: {
    port: 4174,
    strictPort: false,
  },
})
