/**
 * BZ 选择器登记门禁（评审确认，2026-12-30）
 * ---------------------------------------------------------------------
 * 取代旧的「普通类选择器必须为零」断言。旧断言只适用于纯令牌阶段；
 * 组件开始产出 .bz-* 类之后，正确的口径是：
 *   只允许已登记的 .bz-* 选择器，且禁止 .el-*。
 *
 * 覆盖两个来源：
 *   1. 令牌核心产物（design-system/index.scss 编译）
 *   2. 每个 Bz 组件 SFC 的 <style> 块（独立编译，不经过 vite/vue 插件）
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import * as sass from 'sass-embedded'
import { BORY_UI_ROOT, DS_ROOT } from './helpers.ts'
import {
  BZ_ALLOWED_SELECTORS,
  BZ_SELECTOR_PREFIX,
  BZ_SELECTOR_REGISTRY,
} from '../../src/design-system/selector-registry.ts'

const ENTRY = join(DS_ROOT, 'index.scss')
const BZ_COMPONENT_ROOTS = [
  join(BORY_UI_ROOT, 'src/components/Bz'),
  join(BORY_UI_ROOT, 'src/components/BzErp'),
]

/** 从 CSS 文本中提取所有类选择器（不含前导点） */
function collectClassSelectors(css: string): Set<string> {
  const found = new Set<string>()
  for (const m of css.matchAll(/\.[a-zA-Z_][\w-]*/g)) {
    const name = m[0].slice(1)
    // 只把「选择器位置」的点号当作类；排除属性值/字符串里的点（如 0.5、1.25rem）
    if (/^\d/.test(name)) continue
    found.add(name)
  }
  return found
}

/** 读取并编译每个 Bz 组件的样式块 */
function compileComponentStyles(): Map<string, string> {
  const out = new Map<string, string>()
  for (const root of BZ_COMPONENT_ROOTS) {
    for (const dir of readdirSync(root, { withFileTypes: true })) {
      if (!dir.isDirectory() || dir.name.startsWith('_')) continue
      const vuePath = join(root, dir.name, `${dir.name}.vue`)
      let src: string
      try {
        src = readFileSync(vuePath, 'utf8')
      } catch {
        continue
      }
      const block = src.match(/<style[^>]*>([\s\S]*?)<\/style>/)
      if (!block) continue
      out.set(dir.name, sass.compileString(block[1], { style: 'compressed' }).css)
    }
  }
  return out
}

describe('BZ 选择器登记 · 只允许已登记的 .bz-*', () => {
  it('令牌核心产物：类选择器全部登记且以 bz- 开头', async () => {
    const css = (await sass.compileAsync(ENTRY, { style: 'compressed' })).css
    const found = collectClassSelectors(css)

    const unregistered = [...found].filter((n) => !BZ_ALLOWED_SELECTORS.has(n))
    assert.deepEqual(unregistered, [], `出现未登记的类选择器：${unregistered.join(', ')}`)

    const wrongPrefix = [...found].filter((n) => !n.startsWith(BZ_SELECTOR_PREFIX))
    assert.deepEqual(wrongPrefix, [], `出现非 bz- 前缀的类选择器：${wrongPrefix.join(', ')}`)

    assert.equal(css.includes('.el-'), false, '产物出现 .el- 类')
    assert.equal(css.includes('--el-'), false, '产物出现 --el- 变量')
  })

  it('每个 Bz 组件：样式类全部登记且不含 .el-*', () => {
    const compiled = compileComponentStyles()
    assert.ok(compiled.size >= 18, `组件样式采集不足：${compiled.size}`)

    for (const [name, css] of compiled) {
      const found = collectClassSelectors(css)
      const unregistered = [...found].filter((n) => !BZ_ALLOWED_SELECTORS.has(n))
      assert.deepEqual(unregistered, [], `${name} 出现未登记的类选择器：${unregistered.join(', ')}`)

      const wrongPrefix = [...found].filter((n) => !n.startsWith(BZ_SELECTOR_PREFIX))
      assert.deepEqual(wrongPrefix, [], `${name} 出现非 bz- 前缀的类选择器：${wrongPrefix.join(', ')}`)

      assert.equal(css.includes('.el-'), false, `${name} 样式出现 .el- 类（禁止以 EP 类名适配）`)
      assert.equal(css.includes('--el-'), false, `${name} 样式出现 --el- 变量`)
    }
  })

  it('登记表无陈旧项：每个登记的选择器都在产物或组件样式中真实存在', async () => {
    const coreCss = (await sass.compileAsync(ENTRY, { style: 'compressed' })).css
    const used = collectClassSelectors(coreCss)
    for (const css of compileComponentStyles().values()) {
      for (const n of collectClassSelectors(css)) used.add(n)
    }

    const stale = [...BZ_ALLOWED_SELECTORS].filter((n) => !used.has(n))
    assert.deepEqual(stale, [], `登记表存在陈旧选择器：${stale.join(', ')}`)
  })

  it('登记表结构合法：非空、按 owner 无重复、无前导点、无 .el- 残留', () => {
    const flat = Object.values(BZ_SELECTOR_REGISTRY).flat()
    assert.ok(flat.length > 0, '登记表为空')

    // 同一类名允许被多个 owner 登记（如诊断规则命中 bz-button，组件自身也定义它），
    // 但单个 owner 内不得重复。
    for (const [owner, list] of Object.entries(BZ_SELECTOR_REGISTRY)) {
      assert.equal(new Set(list).size, list.length, `${owner} 内部存在重复登记项`)
    }

    for (const name of flat) {
      assert.ok(name.startsWith(BZ_SELECTOR_PREFIX), `登记项未以 ${BZ_SELECTOR_PREFIX} 开头：${name}`)
      assert.equal(name.startsWith('.'), false, `登记项不应带前导点：${name}`)
      assert.equal(name.startsWith('bz-el-'), false, `登记项不得出现 EP 语义：${name}`)
    }
  })
})
