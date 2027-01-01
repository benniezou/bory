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
      'BzBreadcrumb',
      'BzButton',
      'BzButtonGroup',
      'BzCard',
      'BzCheckTag',
      'BzCheckbox',
      'BzCheckboxGroup',
      'BzCollapse',
      'BzCollapseItem',
      'BzColorPicker',
      'BzDatePicker',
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
      'BzImage',
      'BzInput',
      'BzInputNumber',
      'BzLink',
      'BzLoading',
      'BzMenu',
      'BzMenuItem',
      'BzMessage',
      'BzMessageBox',
      'BzNotification',
      'BzPagination',
      'BzPopover',
      'BzProgress',
      'BzRadio',
      'BzRadioGroup',
      'BzResult',
      'BzScrollbar',
      'BzSelect',
      'BzSkeleton',
      'BzSlider',
      'BzSpace',
      'BzStep',
      'BzSteps',
      'BzSubMenu',
      'BzSwitch',
      'BzTabPane',
      'BzTable',
      'BzTableColumn',
      'BzTabs',
      'BzTag',
      'BzText',
      'BzTextarea',
      'BzTimePicker',
      'BzTimeline',
      'BzTimelineItem',
      'BzTooltip',
      'BzTransfer',
      'BzTree',
      'BzTreeSelect',
      'BzUpload',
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
      'BzDatePicker',
      'BzInput',
      'BzSelect',
      'BzTimePicker',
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
      BzCollapse: /var\(--bz-comp-collapse-/,
      BzCollapseItem: /var\(--bz-comp-collapse-/,
      BzColorPicker: /var\(--bz-comp-color-picker-/,
      BzDatePicker: /var\(--bz-comp-datepicker-/,
      BzDescriptions: /var\(--bz-comp-descriptions-cell-padding-y/,
      BzDescriptionsItem: /var\(--bz-comp-descriptions-font-size/,
      BzDropdown: /var\(--bz-comp-dropdown-/,
      BzForm: /var\(--bz-comp-form-item-gap/,
      BzMenu: /var\(--bz-comp-menu-/,
      BzMenuItem: /var\(--bz-comp-menu-/,
      BzPagination: /var\(--bz-comp-control-height/,
      BzPopover: /var\(--bz-comp-panel-/,
      BzRadioGroup: /var\(--bz-comp-control-font-size/,
      BzSlider: /var\(--bz-comp-slider-/,
      BzStep: /var\(--bz-comp-steps-node-size/,
      BzSteps: /var\(--bz-comp-control-font-size/,
      BzTable: /var\(--bz-comp-table-row-height/,
      BzTag: /var\(--bz-comp-tag-height/,
      BzTimeline: /var\(--bz-comp-timeline-gap/,
      BzTimelineItem: /var\(--bz-comp-timeline-node-size/,
      BzTimePicker: /var\(--bz-comp-timepicker-/,
      BzTooltip: /var\(--bz-comp-tooltip-/,
      BzTree: /var\(--bz-comp-tree-/,
      BzTreeSelect: /var\(--bz-comp-control-height/,
      BzUpload: /var\(--bz-comp-control-height/,
      // 收尾批次：滚动条外观必须复用路线 A 既有令牌组（禁止新造第二套）
      BzScrollbar: /var\(--bz-comp-scrollbar-/,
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
      // 日期/时间选择器的触发框与 Input 同轴（BZ 控件家族统一尺寸来源）
      ['BzDatePicker', '.bz-date-picker__field {'],
      ['BzTimePicker', '.bz-time-picker__field {'],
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

/**
 * BzCollapse / BzMenu 家族（折叠与导航件）的静态契约
 * ---------------------------------------------------------------------------
 * 这三条断言的存在理由：折叠动画与导航换肤是 EP 最容易「带病移植」的两处——
 *  1. EP 折叠靠 JS 测 scrollHeight 写 max-height，Resize / 动态子项一律失准；
 *     BZ 侧改用 grid-template-rows: 0fr → 1fr，一旦有人退回 max-height 就红；
 *  2. EP 菜单提供 background-color / text-color / active-text-color 三个「传色值字符串」API
 *     （实测 src/layout/components/Sidebar/index.vue:8-11 三处全用），
 *     BZ 侧颜色必须收进 --bz-comp-menu-* 令牌，禁止组件样式直连语义色，
 *     否则整站换肤会出现「只有菜单不跟随」的破口。
 */
describe('BZ 折叠 / 导航件 · 动画与换肤静态契约', () => {
  const components = readComponents()
  const byName = (name: string) => components.find((c) => c.name === name)!

  function blockOf(src: string, sel: string): string | undefined {
    const target = sel.trim()
    const re = new RegExp('(^|\\n)[ \\t]*' + target.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'g')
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

  // 注释里会讨论「为什么不用 max-height」，断言前必须先去注释，否则自打脸。
  const stripComments = (src: string) => src.replace(/\/\*[\s\S]*?\*\//g, '')

  it('折叠动画走 grid-template-rows 0fr→1fr，禁止 max-height hack 与写死高度', () => {
    for (const name of ['BzCollapseItem', 'BzSubMenu']) {
      const style = stripComments(byName(name).style)
      assert.match(style, /grid-template-rows:\s*0fr/, `${name} 未使用 0fr 折叠基态`)
      assert.match(style, /grid-template-rows:\s*1fr/, `${name} 未使用 1fr 展开态`)
      assert.match(style, /transition:\s*grid-template-rows\s+var\(--bz-duration/, `${name} 折叠过渡未走时长令牌`)
      assert.equal(/max-height|min-height:\s*\d/.test(style), false, `${name} 退回 max-height / 写死高度 hack`)
      assert.match(style, /prefers-reduced-motion:\s*reduce/, `${name} 缺少动效降级`)
    }
  })

  it('折叠 / 菜单的可聚焦行高度走密度控件令牌（三档跟随的结构证据）', () => {
    const cases: Array<[string, string, RegExp]> = [
      ['BzCollapseItem', '.bz-collapse-item__header {', /var\(--bz-comp-control-height\)/],
      ['BzMenuItem', '.bz-menu-item__body {', /var\(--bz-comp-control-height\)/],
      ['BzSubMenu', '.bz-submenu__trigger {', /var\(--bz-comp-control-height\)/],
    ]
    for (const [name, sel, pattern] of cases) {
      const blk = blockOf(byName(name).style, sel)
      assert.ok(blk, `${name} 缺少基础块 ${sel}`)
      assert.match(blk!, pattern, `${name} 行高未直接引用 --bz-comp-control-height（经令牌中转会脱离局部密度容器）`)
      assert.match(blk!, /var\(--bz-comp-control-padding-x\)/, `${name} 内距未直接引用 --bz-comp-control-padding-x`)
      assert.match(blk!, /var\(--bz-comp-control-font-size\)/, `${name} 字号未直接引用 --bz-comp-control-font-size`)
    }
  })

  it('禁用态只改颜色与光标，不改尺寸（折叠 / 菜单同规则）', () => {
    const cases: Array<[string, string]> = [
      ['BzCollapseItem', '.bz-collapse-item__header:disabled {'],
      ['BzMenuItem', '.bz-menu-item--disabled .bz-menu-item__body {'],
      ['BzSubMenu', '.bz-submenu--disabled > .bz-submenu__trigger {'],
    ]
    for (const [name, sel] of cases) {
      const blk = blockOf(byName(name).style, sel)
      assert.ok(blk, `${name} 缺少 ${sel}`)
      for (const bad of ['height', 'min-block-size', 'padding', 'font-size', 'border-radius']) {
        assert.equal(
          new RegExp(`(^|[;{\\s])${bad}\\s*:`).test(blk!),
          false,
          `${name} 的 ${sel} 覆盖了 ${bad}，破坏统一尺寸规则`,
        )
      }
    }
  })

  it('导航件颜色只能经 --bz-comp-menu-* 中转，禁止直连语义色（换肤单一入口）', () => {
    const menuFamily = ['BzMenu', 'BzMenuItem', 'BzSubMenu']
    const offenders: string[] = []
    for (const name of menuFamily) {
      const style = byName(name).style.replace(/\/\*[\s\S]*?\*\//g, '')
      for (const m of style.matchAll(/(?:^|[;{\s])(color|background|background-color|border-color)\s*:\s*([^;}]+)/g)) {
        if (/var\(--bz-color-/.test(m[2])) offenders.push(`${name}: ${m[1]}: ${m[2].trim()}`)
      }
    }
    assert.deepEqual(offenders, [], `出现绕过 --bz-comp-menu-* 的直连语义色：\n${offenders.join('\n')}`)
  })

  it('可聚焦行焦点环走 ring 令牌，且 z-index 不写死数字', () => {
    for (const name of ['BzCollapseItem', 'BzMenuItem', 'BzSubMenu', 'BzMenu']) {
      const style = byName(name).style
      assert.equal(/z-index:\s*-?\d/.test(style), false, `${name} 写死了数字 z-index`)
    }
    const focus = blockOf(byName('BzMenuItem').style, '.bz-menu-item__body:focus-visible {')
    assert.ok(focus, 'BzMenuItem 缺少 :focus-visible 规则')
    assert.match(focus!, /--bz-comp-focus-ring-width/)
    // 与 focus-visible 门禁 A 同口径：这类「无边框变化」的行，外圈是唯一线索，必须用高对比令牌
    assert.match(focus!, /--bz-comp-focus-border-color/)
  })
})
