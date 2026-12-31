/**
 * EP-10-05A-04 · 表单 Token 消费链契约（静态、零浏览器）
 *
 * 目的：把 04 批次"新增键 → 登记 → 真实消费"这条链固化成断言，防止后续有人
 *   · 把新键改成字面值（绕过 theme 层）
 *   · 删掉消费处，让新键变成零消费者
 *   · 改回常量内距，让内距不再随密度走
 *
 * 口径：只解析源码文本，不做像素断言（计算样式在浏览器侧取，见 04 证据）。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT, allTokenDecls, readTokenFile, refsOf } from './helpers.ts'
import { BZ_TOKEN_DICTIONARY } from '../../src/design-system/tokens/dictionary.ts'

const decls = allTokenDecls()
const valueOf = (name: string): string | undefined =>
  decls.find((d) => d.name === name)?.value

const uiFile = (rel: string): string => readFileSync(join(BORY_UI_ROOT, rel), 'utf8')

/** 取 scss 里某个选择器块的正文字面（粗粒度：按选择器起始行到下一个 `}`） */
function blockOf(text: string, selector: string): string | undefined {
  const idx = text.indexOf(selector)
  if (idx === -1) return undefined
  const start = text.lastIndexOf('}', idx) + 1
  const open = text.indexOf('{', idx)
  const close = text.indexOf('}', open)
  return text.slice(open + 1, close)
}

describe('04 · 只读态新键（I03 / I04）', () => {
  it('--bz-comp-readonly-bg 声明为 theme 层引用，不写字面色值', () => {
    assert.equal(valueOf('--bz-comp-readonly-bg'), 'var(--bz-color-surface-subtle)')
  })

  it('--bz-comp-readonly-text 声明为 theme 层引用，不写字面色值', () => {
    assert.equal(valueOf('--bz-comp-readonly-text'), 'var(--bz-color-text-secondary)')
  })

  it('两键都已进字典（layer=component，references 指向 theme 键）', () => {
    const dict = new Map(BZ_TOKEN_DICTIONARY.map((t) => [t.name, t]))
    for (const [name, ref] of [
      ['--bz-comp-readonly-bg', '--bz-color-surface-subtle'],
      ['--bz-comp-readonly-text', '--bz-color-text-secondary'],
    ] as const) {
      const entry = dict.get(name)
      assert.ok(entry, `${name} 未登记进字典`)
      assert.equal(entry.layer, 'component')
      assert.deepEqual([...entry.references], [ref])
    }
  })

  it('消费点真实存在：.bz-input--readonly 用新键，且不再直接引 theme 面', () => {
    const vue = uiFile('src/components/Bz/BzInput/BzInput.vue')
    const block = blockOf(vue, '.bz-input--readonly {')
    assert.ok(block, '.bz-input--readonly 块不存在')
    assert.match(block!, /background:\s*var\(--bz-comp-readonly-bg\)/)
    assert.equal(
      block!.includes('var(--bz-color-surface-subtle)'),
      false,
      '只读背景必须经组件键，不得直引 theme 面（I03 的收敛目的）',
    )
  })

  it('消费点真实存在：只读文字色走 --bz-comp-readonly-text', () => {
    const vue = uiFile('src/components/Bz/BzInput/BzInput.vue')
    const block = blockOf(vue, '.bz-input--readonly .bz-input__field {')
    assert.ok(block, '只读文字色规则不存在（I04 无消费者）')
    assert.match(block!, /color:\s*var\(--bz-comp-readonly-text\)/)
  })

  it('新键不引入 Element Plus 变量，也不靠 !important 生效', () => {
    for (const name of ['--bz-comp-readonly-bg', '--bz-comp-readonly-text']) {
      const decl = decls.find((d) => d.name === name)!
      assert.equal(decl.file, 'tokens/components.scss')
      assert.equal(refsOf(decl.value).every((r) => !r.startsWith('--el-')), true)
      assert.equal(decl.value.includes('!important'), false)
    }
  })
})

describe('04 · Token 边界没有因为本批被放宽', () => {
  it('components.scss 仍不含十六进制 / rgba 字面值', () => {
    const text = readTokenFile('tokens/components.scss')
    assert.equal(/#[0-9a-f]{3,8}\b/i.test(text), false)
    assert.equal(/rgba\(/.test(text), false)
  })

  it('只读态没有新增选择器类名（selector-registry 无需扩表）', () => {
    const registry = uiFile('src/design-system/selector-registry.ts')
    assert.match(registry, /'bz-input--readonly'/)
  })
})

describe('04 · 内距随密度（I05 / I06 / N06-1 / D13 方案 B）', () => {
  it('I05：--bz-comp-control-padding-x 直接引用密度档位标量 --bz-layout-gap', () => {
    assert.equal(valueOf('--bz-comp-control-padding-x'), 'var(--bz-layout-gap)')
  })

  it('I05：不引入 12px 静默兜底（D12/D15），键值里没有逗号兜底', () => {
    const decl = decls.filter((d) => d.name === '--bz-comp-control-padding-x')
    assert.ok(decl.length >= 1)
    for (const d of decl) assert.equal(/var\([^)]*,/.test(d.value), false, `出现兜底：${d.value}`)
  })

  it('I06：--bz-comp-input-padding-x 收敛为 control-padding-x 的别名', () => {
    assert.equal(valueOf('--bz-comp-input-padding-x'), 'var(--bz-comp-control-padding-x)')
  })

  it('N06-1：局部密度复声明块同时含 control-padding-x 与 input-padding-x', () => {
    const text = readTokenFile('tokens/components.scss')
    const block = blockOf(text, "[data-bz-density='compact'],")
    assert.ok(block, '局部密度复声明块不存在')
    assert.match(block!, /--bz-comp-control-padding-x:\s*var\(--bz-layout-gap\)/)
    assert.match(block!, /--bz-comp-input-padding-x:\s*var\(--bz-comp-control-padding-x\)/)
  })

  it('D17 取代 D13：BzButton 不再有 small/large 尺寸块（尺寸单轴只由密度提供）', () => {
    const vue = uiFile('src/components/Bz/BzButton/BzButton.vue')
    for (const sel of ['.bz-button--small {', '.bz-button--large {']) {
      assert.equal(blockOf(vue, sel), undefined, `${sel} 仍存在：D17 已删除独立 size 维度`)
    }
  })

  it('D17：按钮高度与内距只有一条来源链，且不再引用任何尺寸档专用令牌', () => {
    const vue = uiFile('src/components/Bz/BzButton/BzButton.vue')
    const base = blockOf(vue, '.bz-button {')!
    assert.match(base, /height:\s*var\(--bz-comp-control-height\)/)
    assert.match(base, /padding:\s*0 var\(--bz-comp-control-padding-x\)/)
    for (const bad of [
      '--bz-comp-control-height-sm',
      '--bz-comp-control-height-lg',
      '--bz-font-size-sm',
      '--bz-font-size-lg',
    ]) {
      assert.equal(vue.includes(bad), false, `组件仍引尺寸档专用令牌 ${bad}`)
    }
  })

  it('D17：图标尺寸与纯图标宽度同样只有单链来源，且 loading 时图标交给 CSS 隐藏', () => {
    const vue = uiFile('src/components/Bz/BzButton/BzButton.vue')
    const icon = blockOf(vue, '.bz-button__icon {')!
    assert.match(icon, /width:\s*var\(--bz-comp-icon-size\)/)
    assert.match(icon, /height:\s*var\(--bz-comp-icon-size\)/)
    const iconOnly = blockOf(vue, '.bz-button--icon-only {')!
    assert.match(iconOnly, /width:\s*var\(--bz-comp-control-height\)/)
    assert.match(iconOnly, /padding:\s*0/)
    // 加载态：图标 visibility:hidden（与 label 同策略），宽度不跳
    assert.match(vue, /\.bz-button--loading \.bz-button__icon \{[\s\S]*?visibility:\s*hidden/)
    // 禁止出现字面值 px 尺寸
    assert.equal(/:\s*\d+(\.\d+)?px/.test(icon + iconOnly), false, '图标样式出现字面值 px')
  })

  it('I05/I06 没有改动 Element Plus 原生变量，也没有新增 !important', () => {
    const text = readTokenFile('tokens/components.scss')
    assert.equal(/--el-/.test(text.replace(/\/\/.*$/gm, '')), false)
    assert.equal(text.includes('!important'), false)
  })
})
