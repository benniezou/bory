/**
 * T-13～T-26 组件薄壳 · 静态契约（node --test，无需 DOM）
 * ---------------------------------------------------------------------
 * 锁定三条与冻结口径相关的事实：
 *  1. 新薄壳一律不接受 density prop（局部密度只走祖先 [data-bz-density]）；
 *  2. 尺寸一律来自控件令牌，不出现组件级 size 契约（BzIcon/BzIconButton 的字形尺寸为显式 carve-out）；
 *  3. BzIcon 的图标库挂起必须显式可见（BLOCKED_BY_EP-10-03），BzIconButton 不得另起按钮实现。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT } from './helpers.ts'

const BZ_ROOT = join(BORY_UI_ROOT, 'src/components/Bz')
const read = (rel: string) => readFileSync(join(BZ_ROOT, rel), 'utf8')
const styleOf = (source: string): string => {
  const block = source.match(/<style[^>]*>([\s\S]*?)<\/style>/)
  return block ? block[1] : ''
}

const SHELLS = ['BzIcon', 'BzIconButton', 'BzInputNumber', 'BzPopover', 'BzTextarea', 'BzSwitch', 'BzTreeSelect'] as const

describe('T-13～T-26 薄壳 · 不接受 density prop', () => {
  for (const name of [...SHELLS, 'BzRadioGroup']) {
    it(`${name}.types.ts 不声明 density 属性`, () => {
      const types = read(`${name}/${name}.types.ts`)
      assert.equal(
        /density\s*\??\s*:/.test(types),
        false,
        `${name} 出现 density prop，违背冻结口径 #10（局部密度用 [data-bz-density]）`,
      )
    })

    it(`${name}.vue 不输出 data-bz-density（避免自建密度边界）`, () => {
      const source = read(`${name}/${name}.vue`)
      assert.equal(
        /:?data-bz-density=/.test(source),
        false,
        `${name} 自行输出密度属性，会把祖先的局部密度覆盖成固定档`,
      )
    })
  }
})

describe('T-13 BzIcon · 图标库挂起态显式可见', () => {
  const source = read('BzIcon/BzIcon.vue')

  it('源码带 BLOCKED_BY_EP-10-03 标记并输出 data-blocked-by', () => {
    assert.match(source, /EP-10-03/)
    assert.match(source, /data-blocked-by/)
  })

  it('尺寸走 --bz-comp-icon-size，未传 size 时不产生内联样式', () => {
    const style = styleOf(source)
    assert.match(style, /var\(--bz-icon-size, var\(--bz-comp-icon-size\)\)/)
    assert.match(source, /if \(size === undefined \|\| size === null \|\| size === ''\) return undefined/)
  })

  it('非装饰模式缺 label 时走既有诊断通道（不静默）', () => {
    assert.match(source, /reportBzDiagnosticOnce\([\s\S]*?icon-missing-name/)
  })
})

describe('T-14 BzIconButton · 薄壳不另起按钮实现', () => {
  const source = read('BzIconButton/BzIconButton.vue')

  it('复用 BzButton 的 iconOnly 能力，不自建 <button>', () => {
    assert.match(source, /import BzButton from '\.\.\/BzButton\/BzButton\.vue'/)
    assert.match(source, /icon-only/)
    assert.equal(/<button/.test(source), false, 'BzIconButton 不应再实现一份按钮')
  })

  it('label 落到 aria-label，且没有自有样式块（无重复尺寸逻辑）', () => {
    assert.match(source, /:aria-label="label"/)
    assert.equal(styleOf(source), '', 'BzIconButton 不应有样式块，尺寸全部来自 BzButton')
  })

  it('透传 attrs 且关闭继承，避免二次落地', () => {
    assert.match(source, /inheritAttrs: false/)
    assert.match(source, /v-bind="\$attrs"/)
  })
})

describe('T-17 / T-19 · 尺寸来自控件令牌', () => {
  it('BzInputNumber：高度与内距使用 control 权威令牌', () => {
    const style = styleOf(read('BzInputNumber/BzInputNumber.vue'))
    assert.match(style, /height:\s*var\(--bz-comp-control-height\)/)
    assert.match(style, /padding:\s*0 var\(--bz-comp-control-padding-x\)/)
    assert.match(style, /font-size:\s*var\(--bz-comp-control-font-size\)/)
  })

  it('BzTextarea：内距、圆角、字号来自控件令牌', () => {
    const style = styleOf(read('BzTextarea/BzTextarea.vue'))
    assert.match(style, /padding:\s*var\(--bz-space-inline-xs\) var\(--bz-comp-control-padding-x\)/)
    assert.match(style, /border-radius:\s*var\(--bz-comp-control-radius\)/)
    assert.match(style, /font-size:\s*var\(--bz-comp-control-font-size\)/)
  })

  it('BzSwitch：语义为 role=switch，轨迹尺寸由图标令牌推导', () => {
    const source = read('BzSwitch/BzSwitch.vue')
    assert.match(source, /role="switch"/)
    assert.match(styleOf(source), /var\(--bz-comp-icon-size\)/)
  })

  it('BzRadioGroup 按钮形态：role=radio 且高度走控件令牌', () => {
    const source = read('BzRadioGroup/BzRadioGroup.vue')
    assert.match(source, /role="radio"/)
    assert.match(source, /data-bz-radio-index/)
    assert.match(styleOf(source), /height:\s*var\(--bz-comp-control-height\)/)
  })
})
