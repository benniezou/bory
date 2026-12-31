/**
 * BZ 组件 · 公共 API 运行时门禁（vitest + jsdom，无需 mount）
 * ---------------------------------------------------------------------------
 * 为什么需要它：把 `defineEmits<{ ... }>()` 改成 `defineEmits<BzXxxEmits>()`（引用外部接口）
 * 是**类型层**改动，但 Vue 的 `emits` 选项还需要编译器把接口解析成运行时事件表。
 * 若解析失败，`emits` 会变成空数组甚至 undefined，后果是监听器 fallthrough 到根元素
 * （@click 之类被当成 DOM 属性、或在根节点二次触发）—— 这类回归类型检查发现不了。
 *
 * 因此这里断言：凡声明了事件契约的组件，编译产物里的 emits 表必须非空，且与契约逐名相等。
 * 同时锁住「以 <Name>Emits 引用」这一形态（静态侧见 public-api-contract.test.ts B 条）。
 */
import { describe, it, expect } from 'vitest'
import { readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'

const UI_ROOT = join(__dirname, '../..')
const COMPONENT_ROOT = join(UI_ROOT, 'src/components')

/** 组件名 → 组件定义（静态 import 会更好，但清单是动态的，这里用 glob 导入） */
const modules = import.meta.glob('../../src/components/{Bz,BzErp}/*/*.vue', { eager: true }) as Record<
  string,
  { default: { emits?: unknown } }
>

interface Issue {
  name: string
  reason: string
}

function contractEmits(globKey: string, name: string): string[] | null {
  // globKey 形如 '../../src/components/Bz/BzButton/BzButton.vue'
  const rel = globKey.replace('../../src/components/', '').split('/')
  const typesPath = join(COMPONENT_ROOT, rel[0], rel[1], `${name}.types.ts`)
  let src = ''
  try {
    src = readFileSync(typesPath, 'utf8')
  } catch {
    return null
  }
  const header = `export interface ${name}Emits`
  const idx = src.indexOf(header)
  if (idx < 0) return null
  const open = src.indexOf('{', idx + header.length)
  if (open < 0) return null
  let depth = 1
  let end = -1
  for (let j = open + 1; j < src.length; j++) {
    if (src[j] === '{') depth++
    else if (src[j] === '}') {
      depth--
      if (depth === 0) {
        end = j
        break
      }
    }
  }
  if (end < 0) return null
  const block = src.slice(open + 1, end)
  const out: string[] = []
  const re = /\(\s*e\s*:\s*'([^']+)'/g
  let m: RegExpExecArray | null
  while ((m = re.exec(block)) !== null) out.push(m[1])
  return Array.from(new Set(out)).sort()
}

describe('BZ 公共 API · 运行时 emits 表由契约解析而来', () => {
  const entries = Object.entries(modules)
  const problems: Issue[] = []
  const checked: string[] = []

  for (const [path, mod] of entries) {
    const name = path.split('/').at(-2) ?? ''
    const contract = contractEmits(path, name)
    if (contract === null) continue // 无事件契约的组件不在本门禁范围
    checked.push(name)
    const runtime = (mod.default as { emits?: unknown }).emits
    const list = Array.isArray(runtime) ? (runtime as string[]) : null
    if (!list || list.length === 0) {
      problems.push({ name, reason: `运行时 emits 为空（${JSON.stringify(runtime)}）—— 契约未被编译器解析` })
      continue
    }
    const got = Array.from(new Set(list)).sort()
    const missing = contract.filter((x) => !got.includes(x))
    const extra = got.filter((x) => !contract.includes(x))
    if (missing.length) problems.push({ name, reason: `运行时缺少契约事件：${missing.join(', ')}` })
    if (extra.length) problems.push({ name, reason: `运行时多出契约外事件：${extra.join(', ')}` })
  }

  it('至少覆盖 BZ 层全部声明了事件契约的组件（不允许空跑）', () => {
    expect(checked.length).toBeGreaterThanOrEqual(16)
  })

  it('每个声明了事件契约的组件，运行时 emits 与契约逐名相等', () => {
    expect(problems.map((p) => `${p.name}: ${p.reason}`)).toEqual([])
  })

  it('组件清单非空（glob 命中真实组件目录）', () => {
    const dirs = readdirSync(join(COMPONENT_ROOT, 'Bz'), { withFileTypes: true }).filter((d) => d.isDirectory())
    expect(dirs.length).toBeGreaterThanOrEqual(20)
    expect(entries.length).toBeGreaterThanOrEqual(26)
  })
})
