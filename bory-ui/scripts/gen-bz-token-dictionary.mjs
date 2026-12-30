/**
 * BZ Token 字典生成器（零依赖，node 直接执行）
 * 用法：node scripts/gen-bz-token-dictionary.mjs
 * 产出：bory-ui/src/design-system/tokens/dictionary.ts
 *
 * 设计原则：字典不手写，一律由 scss 解析生成，保证「代码是真值、字典是投影」，
 * 杜绝字典与实现漂移。tests/bz/token-graph.test.ts 会反向校验字典 == scss 解析结果。
 */
import { readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const root = resolve(here, '..')
const ds = join(root, 'src/design-system')

/** 文件 → 层级映射；主题文件记为 theme 层 */
const SOURCES = [
  { file: 'tokens/primitives.scss', layer: 'ref', themeScoped: false },
  { file: 'tokens/semantic.scss', layer: 'semantic', themeScoped: false },
  { file: 'tokens/components.scss', layer: 'component', themeScoped: false },
  { file: 'tokens/business.scss', layer: 'business', themeScoped: false },
  { file: 'tokens/density.scss', layer: 'density', themeScoped: false },
  { file: 'themes/light.scss', layer: 'theme', themeScoped: true },
]

const DECL = /^\s*(--bz-[a-z0-9-]+)\s*:\s*(.+?);/gm
const REF = /var\(\s*(--bz-[a-z0-9-]+)/g

function parse(text) {
  const entries = []
  let m
  DECL.lastIndex = 0
  while ((m = DECL.exec(text)) !== null) {
    const refs = []
    const body = m[2]
    let r
    REF.lastIndex = 0
    while ((r = REF.exec(body)) !== null) refs.push(r[1])
    entries.push({ name: m[1], references: dedupe(refs) })
  }
  return entries
}

function dedupe(list) {
  return Array.from(new Set(list)).sort()
}

const collected = []
for (const source of SOURCES) {
  const text = readFileSync(join(ds, source.file), 'utf8')
  for (const entry of parse(text)) {
    const existing = collected.find((c) => c.name === entry.name)
    if (existing) {
      // 同一令牌在多档/多主题中出现（例如密度三档、light 的 :root 与属性双重选择器）
      existing.references = dedupe([...existing.references, ...entry.references])
      existing.themeScoped = existing.themeScoped || source.themeScoped
      if (existing.layer !== source.layer) {
        throw new Error(`[BZ] 令牌 ${entry.name} 跨层重复定义：${existing.layer} / ${source.layer}`)
      }
      continue
    }
    collected.push({
      name: entry.name,
      layer: source.layer,
      themeScoped: source.themeScoped,
      references: entry.references,
    })
  }
}

collected.sort((a, b) => a.name.localeCompare(b.name))

const lines = collected
  .map(
    (t) =>
      `  { name: '${t.name}', layer: '${t.layer}', themeScoped: ${t.themeScoped}, references: [${t.references
        .map((r) => `'${r}'`)
        .join(', ')}] },`,
  )
  .join('\n')

const content = `/**
 * BZ Design System · Token 字典（自动生成，勿手改）
 * 生成命令：node scripts/gen-bz-token-dictionary.mjs
 * 来源：src/design-system/tokens/*.scss + src/design-system/themes/light.scss
 * 条目数：${collected.length}
 */
import type { BzTokenDefinition } from '../types/design-system.ts'

export const BZ_TOKEN_DICTIONARY: readonly BzTokenDefinition[] = [
${lines}
]

/** 按层级统计，供文档与 Showcase 展示 */
export const BZ_TOKEN_LAYER_COUNT = {
  ref: BZ_TOKEN_DICTIONARY.filter((t) => t.layer === 'ref').length,
  semantic: BZ_TOKEN_DICTIONARY.filter((t) => t.layer === 'semantic').length,
  component: BZ_TOKEN_DICTIONARY.filter((t) => t.layer === 'component').length,
  business: BZ_TOKEN_DICTIONARY.filter((t) => t.layer === 'business').length,
  density: BZ_TOKEN_DICTIONARY.filter((t) => t.layer === 'density').length,
  theme: BZ_TOKEN_DICTIONARY.filter((t) => t.layer === 'theme').length,
} as const

export const BZ_TOKEN_TOTAL = BZ_TOKEN_DICTIONARY.length
`

writeFileSync(join(ds, 'tokens/dictionary.ts'), content, 'utf8')
console.log(`[BZ] 字典已生成：${collected.length} 条`)
for (const layer of ['ref', 'semantic', 'component', 'business', 'density', 'theme']) {
  console.log(`  ${layer}: ${collected.filter((c) => c.layer === layer).length}`)
}
