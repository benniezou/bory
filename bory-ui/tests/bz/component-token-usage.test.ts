/**
 * BZ 组件样式令牌使用审计（静态扫描，node --test 运行，无需 DOM）
 * ---------------------------------------------------------------------
 * 对应任务书「硬隔离规则」与「三档密度适配」的可机检部分：
 *  1. 组件样式不得出现字面值（颜色 / px 尺寸），必须走令牌；
 *  2. 组件不得引用 Primitive 层（--bz-ref-*）；
 *  3. 组件不得读取旧密度系统（data-density）；
 *  4. 组件尺寸必须来自密度驱动的组件契约令牌；
 *  5. 不得使用 !important 强覆盖；
 *  6. 不得出现 .el- / --el-。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT } from './helpers.ts'

const BZ_COMPONENTS_DIR = join(BORY_UI_ROOT, 'src/components/Bz')

interface ComponentSource {
  name: string
  raw: string
  style: string
}

function readComponents(): ComponentSource[] {
  const list: ComponentSource[] = []
  for (const dir of readdirSync(BZ_COMPONENTS_DIR, { withFileTypes: true })) {
    if (!dir.isDirectory()) continue
    const vuePath = join(BZ_COMPONENTS_DIR, dir.name, `${dir.name}.vue`)
    let raw: string
    try {
      raw = readFileSync(vuePath, 'utf8')
    } catch {
      continue
    }
    const block = raw.match(/<style[^>]*>([\s\S]*?)<\/style>/)
    list.push({ name: dir.name, raw, style: block ? block[1] : '' })
  }
  return list
}

describe('BZ 组件 · 令牌使用与字面值审计', () => {
  const components = readComponents()

  it('组件目录被正确采集（至少 Button / Input / Dialog）', () => {
    const names = components.map((c) => c.name).sort()
    assert.deepEqual(names, ['BzButton', 'BzDialog', 'BzInput'])
  })

  it('样式与模板中不出现字面值颜色（hex / rgb / hsl）', () => {
    for (const { name, style } of components) {
      const hits = style.match(/#[0-9a-fA-F]{3,8}\b|rgba?\(|hsla?\(/g) ?? []
      assert.deepEqual(hits, [], `${name} 样式出现字面值颜色：${hits.join(', ')}`)
    }
  })

  it('样式与模板中不出现字面值 px 尺寸', () => {
    for (const { name, style } of components) {
      const hits = style.match(/-?\d*\.?\d+px\b/g) ?? []
      assert.deepEqual(hits, [], `${name} 样式出现字面值 px：${hits.join(', ')}`)
    }
    // 模板内联 style 也不允许写死尺寸（Dialog 的 zIndex 只用 var 计算）
    for (const { name, raw } of components) {
      const inline = raw.match(/:style="\{[^}]*\}[^"]*"/g) ?? []
      for (const expr of inline) {
        assert.equal(/-?\d*\.?\d+px/.test(expr), false, `${name} 内联样式出现字面值 px：${expr}`)
      }
    }
  })

  it('不引用 Primitive 层（--bz-ref-* 只属于令牌核心）', () => {
    for (const { name, raw } of components) {
      const hits = raw.match(/var\(--bz-ref-[a-z0-9-]+/g) ?? []
      assert.deepEqual(hits, [], `${name} 直接引用 Primitive 令牌：${hits.join(', ')}`)
    }
  })

  it('不读取旧密度系统（data-density）与旧命名（--bory-*）', () => {
    for (const { name, raw } of components) {
      assert.equal(/data-density/.test(raw), false, `${name} 读取了旧密度属性 data-density`)
      assert.equal(/--bory-/.test(raw), false, `${name} 出现已作废的 --bory-* 命名`)
      assert.equal(/--el-|\.el-/.test(raw), false, `${name} 出现 Element Plus 命名`)
    }
  })

  it('不使用 !important 强覆盖', () => {
    for (const { name, style } of components) {
      assert.equal(/!important/.test(style), false, `${name} 样式使用 !important`)
    }
  })

  it('控件尺寸来自密度驱动的组件契约令牌（三档密度适配的结构证据）', () => {
    for (const { name, style } of components) {
      if (name === 'BzDialog') continue
      assert.ok(
        /var\(--bz-comp-control-height\)/.test(style),
        `${name} 未使用 --bz-comp-control-height，无法随 data-bz-density 三档变化`,
      )
    }
    // Dialog 的层级必须由栈深度 + 令牌计算，不得写死 z-index
    const dialog = components.find((c) => c.name === 'BzDialog')
    assert.ok(dialog, '缺少 BzDialog')
    assert.ok(
      /--bz-comp-overlay-z/.test(dialog.raw) && /--bz-comp-overlay-z-step/.test(dialog.raw),
      'BzDialog 层级未使用 --bz-comp-overlay-z / --bz-comp-overlay-z-step',
    )
    assert.equal(
      /z-index:\s*\d/.test(dialog.style),
      false,
      'BzDialog 样式里写死了数字 z-index（应由栈深度注入）',
    )
  })
})

describe('BZ 组件 · Industrial Professional 微细节（静态契约）', () => {
  const components = readComponents()
  const byName = (name: string) => components.find((c) => c.name === name)!

  it('BzButton：loading 为覆盖式，不得挤压文字导致宽度跳动', () => {
    const button = byName('BzButton')
    assert.equal(
      /\.bz-button__spinner\s*{[^}]*position:\s*absolute/.test(button.style.replace(/\n/g, '')),
      true,
      'loading 指示器不是绝对定位，会出现「文字+图标」宽度跳变',
    )
    assert.equal(
      /\.bz-button--loading\s+\.bz-button__label\s*{[^}]*visibility:\s*hidden/.test(
        button.style.replace(/\n/g, ''),
      ),
      true,
      'loading 时未隐藏 label 保留宽度，点击瞬间按钮宽度会变化',
    )
  })

  it('BzInput：数字等宽（tabular-nums），便于物料编码/单号/金额纵向对齐', () => {
    const input = byName('BzInput')
    assert.equal(
      /font-variant-numeric:\s*tabular-nums/.test(input.style),
      true,
      '输入框未启用等宽数字',
    )
  })

  it('密度选择器容器无关：可在局部容器上覆盖（Scoped Density）', () => {
    const density = readFileSync(join(BORY_UI_ROOT, 'src/design-system/tokens/density.scss'), 'utf8')
    assert.equal(/\[data-bz-density='compact'\]/.test(density), true, '缺少容器无关的 compact 选择器')
    assert.equal(
      /:root\[data-bz-density/.test(density),
      false,
      '密度选择器仍绑定 :root，局部容器无法覆盖',
    )
  })
})
