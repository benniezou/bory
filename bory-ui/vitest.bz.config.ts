import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vitest/config'
import vue from '@vitejs/plugin-vue'

/**
 * BZ 组件层测试配置（与仓库根 vitest 配置互不影响）
 * 只跑 tests/component/**\/*.spec.ts；不加载 auto-import / setup-extend / svg-icon 插件，
 * 以保证 BZ 组件能「零仓库插件依赖」被独立验证。
 *
 * 环境策略（2026-12-30 记录）：
 *  · 固定 jsdom。BZ 的焦点/弹层契约依赖 activeElement、focus()、getClientRects、[inert] 的真实语义，
 *    jsdom 在这些点上行为可预期；换 DOM 实现属于"改测试地基"，必须整套重跑并重估断言。
 *  · 如需逐文件换 happy-dom：先批准该 devDependency，再在目标文件头加
 *    `// @vitest-environment happy-dom`（Vitest 原生支持逐文件覆盖），不要改全局默认。
 *  · 当前全套 97 例实测 1.4s，尚无"为了速度引入第二个 DOM 实现"的必要。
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
    /**
     * 显式排除（2026-12-31 合入主仓时登记，不是遗漏）：
     *  · tests/component/bz-pagination.spec.ts —— 主仓既有分页封装的自有测试，断言对象不是 BZ 契约；
     *  · tests/component/bz-tag.spec.ts        —— 同上，主仓既有标签实现；
     *  · tests/component/tokens.spec.ts        —— 同上，主仓 assets/styles/tokens.scss 体系。
     * 这三个文件只存在于主仓，BZ 资产侧没有对应实现；不排除的话，BZ 配置会拿主仓存量实现去套 BZ 契约，
     * 结果只能是假失败、或者为了过测去改主仓实现。按 D1 裁决：保留原文件、不删除、不覆盖，仅在本配置内排除。
     */
    exclude: [
      'node_modules/**',
      'tests/component/bz-pagination.spec.ts',
      'tests/component/bz-tag.spec.ts',
      'tests/component/tokens.spec.ts',
    ],
    setupFiles: ['tests/component/setup.ts'],
    reporters: ['default'],
    css: false,
  },
})
