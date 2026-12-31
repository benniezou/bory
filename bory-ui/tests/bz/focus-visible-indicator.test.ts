/**
 * BZ 焦点可见性门禁（静态扫描 + 令牌对比度数值断言）
 * ---------------------------------------------------------------------------
 * 病根（2026-12-31 实测，真实浏览器 + 真实键盘 Tab，129 个停靠点）：
 *   `--bz-comp-focus-ring-color` 解析为 `--bz-color-focus-ring` = `--bz-ref-color-blue-100`
 *   = #dbe6fe，对白底对比度 **1.25:1**。它在多数控件里只是「边框变蓝」之外的柔和光晕，
 *   无害；但一旦某控件**只有**这个环、没有 border-color 变化，键盘焦点就等于不可见：
 *     · BzSwitch（button[role=switch]）——实测 outline 2px #dbe6fe，无其它变化；
 *     · BzTooltip 触发件（span，无 border）——只有 box-shadow 环；
 *     · BzSelect 错误态——`.bz-select--invalid` 的 border-color(0,2,0) 在焦点规则之后，
 *       吃掉焦点边框，只剩浅色环；
 *     · BzButton primary——边框 transparent，变体规则同样盖掉焦点边框。
 *   实测判据：焦点线索里「可测到的最高对比度」< 3:1 即判 WEAK（WCAG 2.2 SC 1.4.11 非文本对比）。
 *   修法不是改令牌语义（环=柔和光晕是合理的），而是**用已有高对比令牌画实线/环**：
 *   `--bz-comp-focus-border-color` = blue-600 #2563eb，对白底 5.17:1。规范 05A-02:60
 *   只约定「边框 focus-border-color + 2px 外圈、偏移 2px」，未锁定环色，改色不改规范。
 *
 * 判据：
 *  A. 零单环：`:focus*` 规则块若出现浅色环令牌，同块必须出现高对比令牌
 *     （否则浅环就是唯一线索；若同块已有 border-color 高对比，柔和光晕是允许的装饰）。
 *  C. 交互件有规则：渲染可聚焦原语的组件必须声明自己的焦点规则（委托型显式豁免并写理由）。
 *  D. 下限防退化：扫描到的组件 .vue 数量与「含焦点规则的组件数」均不得低于登记值。
 *  E. 数值断言：高对比令牌对白底 ≥3:1，浅色环令牌 <3:1（两者语义一旦被互换，此门禁立刻响）。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT, allTokenDecls } from './helpers.ts'

const COMPONENT_ROOTS = [join(BORY_UI_ROOT, 'src/components/Bz'), join(BORY_UI_ROOT, 'src/components/BzErp')]

const SOFT_RING = '--bz-comp-focus-ring-color'
const STRONG_RING = '--bz-comp-focus-border-color'

/** 委托型 / 非交互型豁免：必须写清理由，新增豁免要显式改表 */
const FOCUS_RULE_EXEMPT: Record<string, string> = {
  BzIconButton: '渲染委托 BzButton（BzIconButton.vue 只负责图标位与 label 落地），焦点样式由 BzButton 承担',
  BzDialog: '关闭键委托 BzIconButton→BzButton；遮罩与容器本身不可聚焦',
  BzBadge: '纯展示件（span），不产生可聚焦面',
  BzIcon: '纯展示件（svg），不产生可聚焦面',
  ErpDictTag: '纯展示标签，不产生可聚焦面',
  ErpStatus: '纯展示状态标签，不产生可聚焦面',
  BzForm: '表单容器，不含可聚焦控件',
  BzFormItem: '表单行容器，不含可聚焦控件',
  BzPopover: '触发面由使用方 slot 提供，组件不渲染可聚焦原语',
  BzCheckboxGroup: '渲染 role=group 容器 + provide 上下文，复选框由子 BzCheckbox 渲染',
}

interface CssRule {
  selector: string
  body: string
}

/** 逐字符扫描 style 内容，返回所有规则（支持 @media 等嵌套） */
function parseRules(rawStyle: string): CssRule[] {
  // 去掉注释，避免选择器串里混入 /* ... */
  const style = rawStyle.replace(/\/\*[\s\S]*?\*\//g, '')
  const rules: CssRule[] = []
  const stack: { selector: string; start: number }[] = []
  let segStart = 0
  for (let i = 0; i < style.length; i += 1) {
    const ch = style[i]
    if (ch === '{') {
      // 多行选择器列表（如 A:focus-visible,\n B）必须整段保留，只在 ';' 处取尾段
      const selector = style.slice(segStart, i).split(';').pop()!.trim()
      stack.push({ selector, start: i + 1 })
      segStart = i + 1
    } else if (ch === '}') {
      const top = stack.pop()
      if (top) {
        const body = style.slice(top.start, i)
        if (!top.selector.startsWith('@')) rules.push({ selector: top.selector, body })
      }
      segStart = i + 1
    }
  }
  return rules
}

interface CompSource {
  name: string
  raw: string
  style: string
  rules: CssRule[]
}

function readComponents(): CompSource[] {
  const list: CompSource[] = []
  for (const root of COMPONENT_ROOTS) {
    for (const dir of readdirSync(root, { withFileTypes: true })) {
      if (!dir.isDirectory() || dir.name.startsWith('_')) continue
      let raw: string
      try {
        raw = readFileSync(join(root, dir.name, `${dir.name}.vue`), 'utf8')
      } catch {
        continue
      }
      const styleMatch = raw.match(/<style[^>]*>([\s\S]*?)<\/style>/)
      const style = styleMatch ? styleMatch[1] : ''
      list.push({ name: dir.name, raw, style, rules: parseRules(style) })
    }
  }
  return list
}

const COMPONENTS = readComponents()
const isFocusRule = (sel: string) => /:focus(-visible|-within)?\b/.test(sel)
const FOCUSABLE_PRIMITIVE = /<(button|input|textarea|select)\b|role="(combobox|switch)"|tabindex="0"/i

const rgb = (hex: string) => {
  const h = hex.trim().replace('#', '')
  return [0, 2, 4].map(i => parseInt(h.slice(i, i + 2), 16) / 255)
}
const lum = (c: number[]) => {
  const f = (v: number) => (v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4))
  return 0.2126 * f(c[0]) + 0.7152 * f(c[1]) + 0.0722 * f(c[2])
}
const contrast = (a: number[], b: number[]) => {
  const la = lum(a), lb = lum(b)
  return Math.round(((Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05)) * 100) / 100
}

describe('BZ 焦点可见性门禁', () => {
  it('D. 扫描下限：组件 .vue 与含焦点规则的组件数不低于登记值', () => {
    assert.ok(COMPONENTS.length >= 26, `扫描到的组件数过少：${COMPONENTS.length}（目录或命名变化会让本门禁静默失效）`)
    const withFocus = COMPONENTS.filter(c => c.rules.some(r => isFocusRule(r.selector)))
    assert.ok(withFocus.length >= 15, `含焦点规则的组件过少：${withFocus.length}`)
  })

  it('E. 数值断言：高对比令牌 ≥3:1，浅色环 <3:1（语义被互换则立即红）', () => {
    const decls = allTokenDecls()
    const resolve = (name: string, seen = new Set<string>()): string => {
      if (seen.has(name)) return ''
      seen.add(name)
      const d = decls.filter(x => x.name === name).pop()
      if (!d) return ''
      const ref = d.value.match(/var\(\s*(--bz-[a-z0-9-]+)/i)
      if (ref) return resolve(ref[1].toLowerCase(), seen)
      return d.value.trim()
    }
    const strong = resolve(STRONG_RING)
    const soft = resolve(SOFT_RING)
    assert.match(strong, /^#[0-9a-f]{6}$/i, `高对比令牌无法解析成十六进制：${strong}`)
    assert.match(soft, /^#[0-9a-f]{6}$/i, `浅色环令牌无法解析成十六进制：${soft}`)
    const white = [1, 1, 1]
    const cStrong = contrast(rgb(strong), white)
    const cSoft = contrast(rgb(soft), white)
    assert.ok(cStrong >= 3, `${STRONG_RING}=${strong} 对白底仅 ${cStrong}:1，低于 3:1，焦点指示不合规`)
    assert.ok(cSoft < 3, `${SOFT_RING}=${soft} 对白底 ${cSoft}:1 —— 该令牌语义是「柔和光晕」，若它已≥3:1 说明映射被改，请复核本门禁 A/B 两条的理由`)
  })

  it('A. 零单环：:focus* 规则块里浅色环不得单独出现（唯一线索必须高对比）', () => {
    const bad: string[] = []
    for (const c of COMPONENTS) {
      for (const r of c.rules) {
        if (!isFocusRule(r.selector)) continue
        if (r.body.includes(SOFT_RING) && !r.body.includes(STRONG_RING)) {
          bad.push(`${c.name} :: ${r.selector} → 只有 ${SOFT_RING}，缺 ${STRONG_RING}`)
        }
      }
    }
    assert.deepEqual(bad, [], `以下焦点规则块只给了浅色环（键盘用户看不到焦点）：\n${bad.join('\n')}`)
  })

  it('C. 交互件必须有焦点规则（委托型显式豁免）', () => {
    const missing: string[] = []
    for (const c of COMPONENTS) {
      const hasFocusRule = c.rules.some(r => isFocusRule(r.selector))
      if (hasFocusRule) continue
      if (c.name in FOCUS_RULE_EXEMPT) continue
      if (FOCUSABLE_PRIMITIVE.test(c.raw)) missing.push(`${c.name}（渲染可聚焦原语但无 :focus 规则，也未登记豁免）`)
    }
    assert.deepEqual(missing, [], `以下组件缺焦点规则：\n${missing.join('\n')}`)
  })

  it('C2. 豁免表不得成为垃圾场：每个豁免名必须对应真实组件', () => {
    const names = new Set(COMPONENTS.map(c => c.name))
    const stale = Object.keys(FOCUS_RULE_EXEMPT).filter(n => !names.has(n))
    assert.deepEqual(stale, [], `豁免表里这些名字不存在：${stale.join(', ')}`)
  })
})
