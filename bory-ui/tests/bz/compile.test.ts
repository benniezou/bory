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

  it('编译产物不含物理样式（本批只有令牌，不产出控件规则）', async () => {
    const result = await sass.compileAsync(ENTRY, { style: 'compressed' })
    const css = result.css
    // 除 :root / [data-bz-*] 令牌块外不应有普通类选择器
    const classSelectors = css.match(/\.(?!bz-)[a-z-]+/gi) ?? []
    assert.deepEqual(classSelectors, [], `产物出现额外类选择器：${classSelectors.join(',')}`)
  })
})
