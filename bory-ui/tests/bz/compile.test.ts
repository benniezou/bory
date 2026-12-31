/**
 * BZ-02/BZ-03 编译测试：SCSS 独立编译（不经过 Element Plus 样式链）
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { join } from 'node:path'
import * as sass from 'sass-embedded'
import { DS_ROOT } from './helpers.ts'

const ENTRY = join(DS_ROOT, 'index.scss')

describe('BZ SCSS · 独立编译', () => {
  it('design-system/index.scss 可独立编译，且无 Element Plus 残留', async () => {
    const result = await sass.compileAsync(ENTRY, { style: 'expanded' })
    const css = result.css

    assert.ok(css.length > 5_000, `产出过小：${css.length} 字节`)
    assert.equal(css.includes('--el-'), false, '产物出现 --el- 变量')
    assert.equal(css.includes('.el-'), false, '产物出现 .el- 类')

    // 主题与密度属性选择器必须进入产物
    assert.ok(css.includes('[data-bz-theme=light]'), '产物缺少 Light 主题选择器')
    for (const density of ['compact', 'standard', 'comfortable']) {
      assert.ok(css.includes(`[data-bz-density=${density}]`), `产物缺少 ${density} 密度块`)
    }

    // 引用链必须保留 var()，不能被 sass 求值成字面值
    assert.ok(
      css.includes('--bz-color-action-primary: var(--bz-ref-color-blue-600)'),
      '语义层应保留 var() 引用',
    )
    assert.ok(css.includes(':root {'), '缺少 :root 令牌块')

    // 令牌条数：产物中出现的 --bz-* 声明数应不少于字典条目数
    const declared = new Set((css.match(/--bz-[a-z0-9-]+(?=\s*:)/g) ?? []).map((s) => s.toLowerCase()))
    assert.ok(declared.size >= 155, `产物令牌数偏少：${declared.size}`)
  })

  it('编译产物不含 .el-* 物理样式（类选择器口径见 selector-registry）', async () => {
    const result = await sass.compileAsync(ENTRY, { style: 'compressed' })
    const css = result.css
    // 口径变更（评审确认，2026-12-30）：Token Core 阶段的「普通类选择器必须为零」
    // 已不再适用——组件开始产出 .bz-* 类后，正确口径是「只允许已登记的 .bz-*，
    // 且禁止 .el-*」，由 tests/bz/selector-registry.test.ts 机器校验。
    // 本断言只保留 EP 隔离这一条硬线。
    assert.equal(css.includes('.el-'), false, '产物出现 .el- 类')
    assert.equal(css.includes('--el-'), false, '产物出现 --el- 变量')
  })
})
