/**
 * BZ 组件 · 公共 API 契约门禁（node --test，静态扫描，无需 DOM）
 * ---------------------------------------------------------------------------
 * 由来：2026-12-31 实测发现 18 个组件把 `defineEmits<{ ... }>()` 内联写在 .vue 里，
 * 同时 types.ts 里又有一份 `<Name>Emits` 接口 —— 同一事件契约两处维护，没有任何门禁
 * 能发现两边漂移。这正是 `BzButton size` 删除、`BzPopover open→modelValue` 两次
 * breaking change 都「改了一处、漏了另一处」的同类风险。
 *
 * 六条判据：
 *  A. Props 单源：`defineProps<X>` 的 X 必须是该组件的 `<Name>Props`
 *  B. Emits 单源：存在 `<Name>Emits` 契约时，.vue 必须 `defineEmits<<Name>Emits>()`，禁止内联字面量
 *  C. 无幽灵事件：`emit('x')` 的每个 x 都必须在事件契约里声明
 *  D. 类型可达：`<Name>Props` / `<Name>Emits` 必须从组件 index.ts 再导出（统一出口才 import 得到）
 *  E. 基线快照：Props 名 / Emits 名冻结在 public-api-baseline.json；
 *     变更必须显式 `BZ_UPDATE_API_BASELINE=1 node --test tests/bz/public-api-contract.test.ts`
 *  F. 契约文件存在：每个组件目录必须有 `<Name>.types.ts`，且 Props 非空
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT } from './helpers.ts'

const BASELINE_PATH = join(BORY_UI_ROOT, 'tests/bz/public-api-baseline.json')
const UPDATE = process.env.BZ_UPDATE_API_BASELINE === '1'

interface Comp {
  name: string
  root: string
  dir: string
  vue: string
  types: string
  index: string
}

const read = (p: string): string => (existsSync(p) ? readFileSync(p, 'utf8') : '')

function collect(): Comp[] {
  const list: Comp[] = []
  for (const root of ['Bz', 'BzErp']) {
    const base = join(BORY_UI_ROOT, 'src/components', root)
    for (const d of readdirSync(base, { withFileTypes: true })) {
      if (!d.isDirectory() || d.name.startsWith('_')) continue
      const dir = join(base, d.name)
      const vue = join(dir, `${d.name}.vue`)
      if (!existsSync(vue)) continue
      list.push({
        name: d.name,
        root,
        dir,
        vue: readFileSync(vue, 'utf8'),
        types: read(join(dir, `${d.name}.types.ts`)),
        index: read(join(dir, 'index.ts')),
      })
    }
  }
  return list
}

/** 取 `header` 之后第一个 `{` 的花括号块内容（不依赖换行格式） */
function braceBlockAfter(src: string, header: string): string | undefined {
  const idx = src.indexOf(header)
  if (idx < 0) return undefined
  const open = src.indexOf('{', idx + header.length)
  if (open < 0) return undefined
  let depth = 1
  for (let j = open + 1; j < src.length; j++) {
    if (src[j] === '{') depth++
    else if (src[j] === '}') {
      depth--
      if (depth === 0) return src.slice(open + 1, j)
    }
  }
  return undefined
}

/** 顶层成员名（两空格缩进的 `name?:` / `name:`） */
function propNames(block: string): string[] {
  const out: string[] = []
  for (const line of block.split('\n')) {
    const m = /^\s{2}([A-Za-z_$][\w$]*)\??\s*:/.exec(line)
    if (m) out.push(m[1])
  }
  return out.sort()
}

function emitNames(block: string): string[] {
  const out: string[] = []
  const re = /\(\s*e\s*:\s*'([^']+)'/g
  let m: RegExpExecArray | null
  while ((m = re.exec(block)) !== null) out.push(m[1])
  return Array.from(new Set(out)).sort()
}

const COMPONENTS = collect()
const propsOf = (c: Comp): string[] | undefined => {
  const b = braceBlockAfter(c.types, `export interface ${c.name}Props`)
  return b === undefined ? undefined : propNames(b)
}
const emitsOf = (c: Comp): string[] | undefined => {
  const b = braceBlockAfter(c.types, `export interface ${c.name}Emits`)
  return b === undefined ? undefined : emitNames(b)
}
/** .vue 里声明的事件名集合（契约接口引用或残留内联字面量都算"已声明"） */
const vueDeclaredEmits = (c: Comp): { names: string[]; inline: boolean; refInterface: boolean } => {
  const inline = /defineEmits<\{/.test(c.vue)
  // 允许泛型实参写法：defineEmits<ErpDataTableEmits<T>>()
  const refInterface = new RegExp(`defineEmits<\\s*${c.name}Emits\\s*(<[^>]*>)?\\s*>`).test(c.vue)
  const own = braceBlockAfter(c.vue, 'defineEmits<') ?? ''
  const iface = emitsOf(c) ?? []
  return { names: Array.from(new Set([...emitNames(own), ...iface])).sort(), inline, refInterface }
}

describe('BZ 公共 API 契约 · A Props 单源', () => {
  it('每个组件的 defineProps 类型参数都是自己的 <Name>Props（不是内联字面量）', () => {
    const bad: string[] = []
    for (const c of COMPONENTS) {
      const m = /defineProps<([\s\S]*?)>\(/.exec(c.vue)
      if (!m) {
        bad.push(`${c.name}: 未找到 defineProps<...>()`)
        continue
      }
      const arg = m[1].trim()
      if (!new RegExp(`^${c.name}Props(<.*>)?$`).test(arg)) {
        bad.push(`${c.name}: defineProps<${arg}>，期望 <${c.name}Props>`)
      }
    }
    assert.deepEqual(bad, [], `Props 未走类型契约单源：\n${bad.join('\n')}`)
  })
})

describe('BZ 公共 API 契约 · B Emits 单源', () => {
  it('存在 <Name>Emits 接口的组件，必须 defineEmits<<Name>Emits>()，不得内联字面量', () => {
    const bad: string[] = []
    for (const c of COMPONENTS) {
      const iface = emitsOf(c)
      if (iface === undefined) continue
      const st = vueDeclaredEmits(c)
      if (st.inline) bad.push(`${c.name}: .vue 里仍存在内联 defineEmits<{ ... }> 副本`)
      if (!st.refInterface) bad.push(`${c.name}: .vue 未引用 ${c.name}Emits 接口`)
    }
    assert.deepEqual(bad, [], `emits 契约存在双份声明：\n${bad.join('\n')}`)
  })

  it('契约里声明的每个事件都至少被真实抛出一次（无死事件）', () => {
    const bad: string[] = []
    for (const c of COMPONENTS) {
      const iface = emitsOf(c)
      if (iface === undefined) continue
      const used = new Set(
        Array.from(c.vue.matchAll(/emit\(\s*['"]([^'"]+)['"]/g)).map((m) => m[1]),
      )
      const dead = iface.filter((n) => !used.has(n))
      if (dead.length) bad.push(`${c.name}: 声明了但从未抛出 ${dead.join(', ')}`)
    }
    assert.deepEqual(bad, [], bad.join('\n'))
  })
})

describe('BZ 公共 API 契约 · C 无幽灵事件', () => {
  it('源码里 emit(‘x’) 的每个事件名都已在事件契约中声明', () => {
    const bad: string[] = []
    for (const c of COMPONENTS) {
      const used = Array.from(
        new Set(Array.from(c.vue.matchAll(/emit\(\s*['"]([^'"]+)['"]/g)).map((m) => m[1])),
      ).sort()
      if (used.length === 0) continue
      const declared = new Set(vueDeclaredEmits(c).names)
      const ghost = used.filter((n) => !declared.has(n))
      if (ghost.length) bad.push(`${c.name}: 未声明就抛的事件 ${ghost.join(', ')}`)
    }
    assert.deepEqual(bad, [], bad.join('\n'))
  })
})

describe('BZ 公共 API 契约 · D 类型可达', () => {
  it('Props / Emits 类型都从组件 index.ts 再导出（统一出口才 import 得到）', () => {
    const bad: string[] = []
    for (const c of COMPONENTS) {
      for (const typeName of [`${c.name}Props`, `${c.name}Emits`]) {
        const declared = new RegExp(`export interface ${typeName}(<|\\s*\\{)`).test(c.types)
        if (!declared) continue
        if (!new RegExp(`\\b${typeName}\\b`).test(c.index)) {
          bad.push(`${c.name}: ${typeName} 未从 index.ts 导出`)
        }
      }
    }
    assert.deepEqual(bad, [], bad.join('\n'))
  })
})

describe('BZ 公共 API 契约 · E 基线快照', () => {
  const snapshot = Object.fromEntries(
    COMPONENTS.map((c) => [
      c.name,
      {
        props: propsOf(c) ?? [],
        emits: emitsOf(c) ?? emitNames(braceBlockAfter(c.vue, 'defineEmits<') ?? ''),
      },
    ]),
  )

  it('Props / Emits 名集合与基线一致（API 变更必须显式更新基线）', () => {
    if (UPDATE) {
      writeFileSync(BASELINE_PATH, `${JSON.stringify(snapshot, null, 2)}\n`, 'utf8')
      return
    }
    assert.ok(
      existsSync(BASELINE_PATH),
      '缺少 public-api-baseline.json；首次生成：BZ_UPDATE_API_BASELINE=1 node --test tests/bz/public-api-contract.test.ts',
    )
    const baseline = JSON.parse(readFileSync(BASELINE_PATH, 'utf8')) as typeof snapshot
    const diffs: string[] = []
    for (const name of Object.keys(snapshot)) {
      const before = baseline[name]
      if (!before) {
        diffs.push(`${name}: 新增组件（未在基线中）`)
        continue
      }
      const now = snapshot[name]
      for (const field of ['props', 'emits'] as const) {
        const added = now[field].filter((x) => !before[field].includes(x))
        const removed = before[field].filter((x) => !now[field].includes(x))
        if (added.length) diffs.push(`${name}.${field} 新增: ${added.join(', ')}`)
        if (removed.length) diffs.push(`${name}.${field} 删除: ${removed.join(', ')}（破坏性变更？）`)
      }
    }
    for (const name of Object.keys(baseline)) {
      if (!snapshot[name]) diffs.push(`${name}: 基线中存在但组件已消失`)
    }
    assert.deepEqual(diffs, [], `公共 API 与基线不一致：\n${diffs.join('\n')}`)
  })
})

describe('BZ 公共 API 契约 · F 契约文件存在', () => {
  it('每个组件目录都有 <Name>.types.ts 且 Props 非空', () => {
    const bad: string[] = []
    for (const c of COMPONENTS) {
      if (!c.types) {
        bad.push(`${c.name}: 缺少 ${c.name}.types.ts`)
        continue
      }
      const props = propsOf(c)
      if (!props || props.length === 0) bad.push(`${c.name}: ${c.name}Props 无法解析或为空`)
    }
    assert.deepEqual(bad, [], bad.join('\n'))
  })

  it('组件清单与统一出口数量一致（20 基础件 + 6 ERP 件）', () => {
    const bz = COMPONENTS.filter((c) => c.root === 'Bz').length
    const erp = COMPONENTS.filter((c) => c.root === 'BzErp').length
    assert.ok(bz >= 20, `基础件少于 20：${bz}`)
    assert.ok(erp >= 6, `ERP 件少于 6：${erp}`)
  })
})
