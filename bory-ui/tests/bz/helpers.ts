/**
 * BZ 测试公共工具：解析 scss 令牌声明（零依赖，纯正则/状态机）
 */
import { readFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))

/** bory-ui 根目录 */
export const BORY_UI_ROOT = resolve(here, '../..')
/** design-system 根目录 */
export const DS_ROOT = join(BORY_UI_ROOT, 'src/design-system')

export const TOKEN_FILES = [
  { rel: 'tokens/primitives.scss', layer: 'ref' },
  { rel: 'tokens/semantic.scss', layer: 'semantic' },
  { rel: 'tokens/components.scss', layer: 'component' },
  { rel: 'tokens/business.scss', layer: 'business' },
  { rel: 'tokens/density.scss', layer: 'density' },
  { rel: 'themes/light.scss', layer: 'theme' },
] as const

export type TokenLayer = (typeof TOKEN_FILES)[number]['layer']

export interface TokenDecl {
  name: string
  value: string
  selector: string
  file: string
  layer: TokenLayer
}

/** 去掉行注释（scss `//`），保留块注释用于说明 */
function stripLineComments(line: string): string {
  for (let i = 0; i < line.length - 1; i += 1) {
    const prev = i === 0 ? '' : line[i - 1]
    if (line[i] === '/' && line[i + 1] === '/' && prev !== ':') return line.slice(0, i)
  }
  return line
}

const DECL_RE = /^\s*(--bz-[a-z0-9-]+)\s*:\s*(.+?);\s*$/i
const REF_RE = /var\(\s*(--bz-[a-z0-9-]+)/gi

export function readTokenFile(rel: string): string {
  return readFileSync(join(DS_ROOT, rel), 'utf8')
}

export function parseTokenFile(rel: string, layer: TokenLayer): TokenDecl[] {
  const text = readTokenFile(rel)
  const decls: TokenDecl[] = []
  let selector = ''
  let depth = 0

  for (const raw of text.split('\n')) {
    const line = stripLineComments(raw)
    const openIndex = line.indexOf('{')
    if (openIndex !== -1) {
      const sel = line.slice(0, openIndex).trim()
      selector = (selector ? `${selector}, ${sel}` : sel).replace(/\s+/g, ' ')
      depth += 1
      continue
    }
    if (line.includes('}')) {
      depth = Math.max(0, depth - 1)
      if (depth === 0) selector = ''
      continue
    }
    const m = DECL_RE.exec(line)
    if (m) {
      decls.push({
        name: m[1].toLowerCase(),
        value: m[2].trim(),
        selector,
        file: rel,
        layer,
      })
    }
  }
  return decls
}

export function allTokenDecls(): TokenDecl[] {
  return TOKEN_FILES.flatMap((f) => parseTokenFile(f.rel, f.layer))
}

/** 抽出 value 中所有 var(--bz-*) 引用名 */
export function refsOf(value: string): string[] {
  const out: string[] = []
  REF_RE.lastIndex = 0
  let m: RegExpExecArray | null
  while ((m = REF_RE.exec(value)) !== null) out.push(m[1].toLowerCase())
  return out
}

/** 全部 BZ 源文件（scss + ts），用于跨文件扫描禁用符号 */
export function bzSourceFiles(): string[] {
  const list: string[] = []
  for (const f of TOKEN_FILES) list.push(f.rel)
  list.push('index.scss', 'index.ts', 'tokens/dictionary.ts')
  list.push('runtime/theme.ts', 'runtime/density.ts', 'runtime/index.ts', 'types/design-system.ts')
  return list
}

export function readDsFile(rel: string): string {
  return readFileSync(join(DS_ROOT, rel), 'utf8')
}

/** 构造最小 document 桩：只实现 documentElement.dataset */
export function installFakeDocument(): { dataset: Record<string, string | undefined>; remove: () => void } {
  const dataset: Record<string, string | undefined> = {}
  const fake = { documentElement: { dataset } }
  ;(globalThis as unknown as { document: unknown }).document = fake
  return {
    dataset,
    remove: () => {
      delete (globalThis as unknown as { document?: unknown }).document
    },
  }
}
