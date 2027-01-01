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

const BZ_COMPONENT_ROOTS = [
  join(BORY_UI_ROOT, 'src/components/Bz'),
  join(BORY_UI_ROOT, 'src/components/BzErp'),
]

interface ComponentSource {
  name: string
  raw: string
  style: string
}

function readComponents(): ComponentSource[] {
  const list: ComponentSource[] = []
  for (const root of BZ_COMPONENT_ROOTS) {
    for (const dir of readdirSync(root, { withFileTypes: true })) {
      if (!dir.isDirectory() || dir.name.startsWith('_')) continue
      const vuePath = join(root, dir.name, `${dir.name}.vue`)
      let raw: string
      try {
        raw = readFileSync(vuePath, 'utf8')
      } catch {
        continue
      }
      const block = raw.match(/<style[^>]*>([\s\S]*?)<\/style>/)
      list.push({ name: dir.name, raw, style: block ? block[1] : '' })
    }
  }
  return list
}

describe('BZ 组件 · 令牌使用与字面值审计', () => {
  const components = readComponents()

  it('组件目录被正确采集（BZ 基础件 + ERP 业务件全量）', () => {
    const names = components.map((c) => c.name).sort()
    assert.deepEqual(names, [
      'BzAlert',
      'BzBadge',
      'BzButton',
      'BzButtonGroup',
      'BzCard',
      'BzCheckTag',
      'BzCheckbox',
      'BzCheckboxGroup',
      'BzColorPicker',
      'BzDescriptions',
      'BzDescriptionsItem',
      'BzDialog',
      'BzDivider',
      'BzDrawer',
      'BzDropdown',
      'BzEmpty',
      'BzForm',
      'BzFormItem',
      'BzIcon',
      'BzIconButton',
      'BzInput',
      'BzInputNumber',
      'BzLink',
      'BzLoading',
      'BzMessage',
      'BzMessageBox',
      'BzNotification',
      'BzPopover',
      'BzProgress',
      'BzRadio',
      'BzRadioGroup',
      'BzResult',
      'BzSelect',
      'BzSkeleton',
      'BzSlider',
      'BzSpace',
      'BzStep',
      'BzSteps',
      'BzSwitch',
      'BzTabPane',
      'BzTable',
      'BzTableColumn',
      'BzTabs',
      'BzTag',
      'BzText',
      'BzTextarea',
      'BzTimeline',
      'BzTimelineItem',
      'BzTooltip',
      'BzTree',
      'BzTreeSelect',
      'ErpDataTable',
      'ErpDictTag',
      'ErpPagination',
      'ErpQueryPanel',
      'ErpStatus',
      'ErpUpload',
    ])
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
    // 直接承载控件盒高的组件必须消费 --bz-comp-control-height（含 -sm/-lg）。
    const directControl = [
      'BzButton',
      'BzInput',
      'BzSelect',
      'BzCheckbox',
      'BzRadio',
      'BzFormItem',
      'ErpPagination',
      'ErpUpload',
    ]
    for (const name of directControl) {
      const component = components.find((c) => c.name === name)
      assert.ok(component, `缺少组件 ${name}`)
      assert.ok(
        /var\(--bz-comp-control-height/.test(component.style),
        `${name} 未使用 --bz-comp-control-height*，无法随 data-bz-density 三档变化`,
      )
    }

    // 布局/展示/包装组件按各自职责消费密度相关组件令牌。
    const densityRequirements: Record<string, RegExp> = {
      BzCheckTag: /var\(--bz-comp-tag-/,
      BzCheckboxGroup: /var\(--bz-comp-control-font-size/,
      BzColorPicker: /var\(--bz-comp-color-picker-/,
      BzDescriptions: /var\(--bz-comp-descriptions-cell-padding-y/,
      BzDescriptionsItem: /var\(--bz-comp-descriptions-font-size/,
      BzDropdown: /var\(--bz-comp-dropdown-/,
      BzForm: /var\(--bz-comp-form-item-gap/,
      BzPopover: /var\(--bz-comp-panel-/,
      BzRadioGroup: /var\(--bz-comp-control-font-size/,
      BzSlider: /var\(--bz-comp-slider-/,
      BzStep: /var\(--bz-comp-steps-node-size/,
      BzSteps: /var\(--bz-comp-control-font-size/,
      BzTable: /var\(--bz-comp-table-row-height/,
      BzTag: /var\(--bz-comp-tag-height/,
      BzTimeline: /var\(--bz-comp-timeline-gap/,
      BzTimelineItem: /var\(--bz-comp-timeline-node-size/,
      BzTooltip: /var\(--bz-comp-tooltip-/,
      BzTree: /var\(--bz-comp-tree-/,
      BzTreeSelect: /var\(--bz-comp-control-height/,
      ErpDataTable: /var\(--bz-comp-table-row-height/,
      ErpDictTag: /var\(--bz-comp-tag-gap/,
      ErpQueryPanel: /var\(--bz-comp-control-gap/,
      ErpStatus: /var\(--bz-comp-status-/,
    }
    for (const [name, pattern] of Object.entries(densityRequirements)) {
      const component = components.find((c) => c.name === name)
      assert.ok(component, `缺少组件 ${name}`)
      assert.ok(
        pattern.test(component.style),
        `${name} 未消费预期的密度驱动组件令牌（${pattern}）`,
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

describe('BZ 控件尺寸体系 · Button/Input 单一权威（EP-10-05A-04-03）', () => {
  const components = readComponents()
  const byName = (name: string) => components.find((c) => c.name === name)!

  /**
   * 取某个「行首」选择器的声明块（按花括号配对，不依赖换行格式）。
   * 必须锚定行首：否则 `.bz-input__field {` 会先命中
   * `.bz-input--readonly .bz-input__field {` 这类后代选择器。
   */
  function blockOf(src: string, sel: string): string | undefined {
    const target = sel.trim()
    const re = new RegExp(
      '(^|\\n)[ \\t]*' + target.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'),
      'g',
    )
    const m = re.exec(src)
    if (!m) return undefined
    let depth = 0
    const begin = m.index + m[0].length
    for (let j = begin; j < src.length; j++) {
      if (src[j] === '{') depth++
      else if (src[j] === '}') {
        if (depth === 0) return src.slice(begin, j)
        depth--
      }
    }
    return undefined
  }

  it('Button 与 Input 的高度/内距/圆角/字号来自同一组权威令牌', () => {
    const cases: Array<[string, string]> = [
      ['BzButton', '.bz-button {'],
      ['BzInput', '.bz-input {'],
    ]
    for (const [name, sel] of cases) {
      const blk = blockOf(byName(name).style, sel)
      assert.ok(blk, `${name} 缺少基础块 ${sel}`)
      assert.match(blk!, /height:\s*var\(--bz-comp-control-height\)/, `${name} 高度未引用 --bz-comp-control-height`)
      assert.match(
        blk!,
        /padding:\s*0 var\(--bz-comp-control-padding-x\)/,
        `${name} 内距未引用唯一权威 --bz-comp-control-padding-x`,
      )
      assert.match(
        blk!,
        /border-radius:\s*var\(--bz-comp-control-radius\)/,
        `${name} 圆角未引用 --bz-comp-control-radius`,
      )
      assert.match(
        blk!,
        /font-size:\s*var\(--bz-comp-control-font-size\)/,
        `${name} 字号未引用 --bz-comp-control-font-size`,
      )
    }
  })

  it('Input 不保留独立尺寸机制：无 size prop / 无 BzInputSize / 不吃尺寸档令牌', () => {
    const input = byName('BzInput')
    assert.equal(/(?<![-\w])size\s*:/.test(input.raw), false, 'BzInput 仍定义 size prop')
    assert.equal(/\bBzInputSize\b/.test(input.raw), false, 'BzInput 仍存在 BzInputSize 类型')
    assert.equal(
      /var\(--bz-comp-control-height-(sm|lg)\)/.test(input.raw),
      false,
      'BzInput 仍引用尺寸档令牌（应与 Button 同轴，只随密度）',
    )
  })

  it('disabled / readonly 不改变尺寸规则（只动颜色与光标）', () => {
    const cases: Array<[string, string[]]> = [
      ['BzInput', ['.bz-input--disabled {', '.bz-input--readonly {']],
      ['BzSlider', ['.bz-slider--disabled {']],
      ['BzColorPicker', ['.bz-color-picker--disabled .bz-color-picker__trigger {']],
      ['BzCheckTag', ['.bz-check-tag--disabled {']],
    ]
    for (const [name, sels] of cases) {
      const style = byName(name).style
      for (const sel of sels) {
        const blk = blockOf(style, sel)
        assert.ok(blk, `${name} 缺少 ${sel}`)
        for (const bad of ['height', 'padding', 'font-size', 'border-radius']) {
          assert.equal(
            new RegExp(`(^|[;{\\s])${bad}\\s*:`).test(blk!),
            false,
            `${name} ${sel} 覆盖了 ${bad}，会破坏统一尺寸规则`,
          )
        }
      }
    }
  })

  it('placeholder 不裁切的前提：字段继承容器高度与行高、无 overflow 裁剪', () => {
    const style = byName('BzInput').style
    const container = blockOf(style, '.bz-input {')!
    assert.match(container, /line-height:\s*var\(--bz-line-height-tight\)/, '容器行高非令牌')
    const field = blockOf(style, '.bz-input__field {')!
    assert.match(field, /height:\s*100%/, '字段高度未继承容器，三档切换时 placeholder 有裁切风险')
    assert.match(field, /line-height:\s*inherit/, '字段行高未继承，placeholder 垂直裁切风险')
    assert.equal(/overflow:\s*(hidden|clip)/.test(field), false, '字段出现 overflow 裁剪')
    const placeholder = blockOf(style, '.bz-input__field::placeholder {')!
    assert.match(placeholder, /color:\s*var\(--bz-comp-input-placeholder\)/, 'placeholder 颜色非令牌')
  })

  it('焦点反馈与密度解耦：ring 令牌不出现在三档密度声明里', () => {
    const density = readFileSync(join(BORY_UI_ROOT, 'src/design-system/tokens/density.scss'), 'utf8')
    assert.equal(/focus-ring/.test(density), false, '焦点环令牌进了密度三档，三档反馈会不一致')
    const focus = blockOf(byName('BzInput').style, '.bz-input:focus-within {')!
    assert.match(focus, /--bz-comp-focus-ring-width/)
    assert.match(focus, /--bz-comp-focus-ring-color/)
    assert.match(focus, /--bz-comp-focus-border-color/)
  })
})
