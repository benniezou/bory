/**
 * BZ Token 字典生成器（零依赖，node 直接执行）
 * 用法：node scripts/gen-bz-token-dictionary.mjs
 * 产出：bory-ui/src/design-system/tokens/dictionary.ts
 *
 * 设计原则：字典不手写，一律由 scss 解析生成，保证「代码是真值、字典是投影」，
 * 杜绝字典与实现漂移。tests/bz/token-graph.test.ts 会反向校验字典 == scss 解析结果，
 * tests/bz/token-dictionary-generator.test.ts 会校验「生成器可运行且产出与磁盘逐字节一致」。
 *
 * 跨文件重名规则（2026-12-31 修正）：
 *   business 层的 --bz-biz-form-gap / -filter-gap / -page-pad 是 :root 下的 var() 别名，
 *   同时在 density.scss 里按三档以字面值重声明（局部密度覆盖，见 tokens/density.scss 注释）。
 *   这是**同一个令牌的密度覆盖**，不是跨层重复定义 —— 旧版一律抛错，导致
 *   「文件头写的生成命令」实际不可执行（字典从那一刻起退化成手工维护文本）。
 *   现在的口径：
 *     · density 文件的重名 → 视为密度覆盖，合并引用、保留 canonical 层；
 *     · 其它任意两层重名 → 仍然抛错（真·跨层重复）。
 */
import { readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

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

/** 允许「同名重声明」的层：只做密度档位覆盖，不改变令牌的 canonical 层 */
const OVERLAY_LAYER = 'density'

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

/** 纯函数：返回字典条目（不写盘，供测试复用） */
export function buildTokenDictionary() {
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
          const isDensityOverlay =
            source.layer === OVERLAY_LAYER || existing.layer === OVERLAY_LAYER
          if (!isDensityOverlay) {
            throw new Error(`[BZ] 令牌 ${entry.name} 跨层重复定义：${existing.layer} / ${source.layer}`)
          }
          // 密度档位覆盖：canonical 层取非 density 的那一层（density 只提供档位值）
          if (existing.layer === OVERLAY_LAYER) existing.layer = source.layer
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
  return collected
}

/** 纯函数：返回字典文件全文 */
export function renderTokenDictionary(collected = buildTokenDictionary()) {
  const lines = collected
    .map(
      (t) =>
        `  { name: '${t.name}', layer: '${t.layer}', themeScoped: ${t.themeScoped}, references: [${t.references
          .map((r) => `'${r}'`)
          .join(', ')}] },`,
    )
    .join('\n')

  return `/**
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
}

/** 字典文件绝对路径 */
export const DICTIONARY_PATH = join(ds, 'tokens/dictionary.ts')

/** 写盘并打印分层统计 */
export function writeTokenDictionary() {
  const collected = buildTokenDictionary()
  writeFileSync(DICTIONARY_PATH, renderTokenDictionary(collected), 'utf8')
  console.log(`[BZ] 字典已生成：${collected.length} 条`)
  for (const layer of ['ref', 'semantic', 'component', 'business', 'density', 'theme']) {
    console.log(`  ${layer}: ${collected.filter((c) => c.layer === layer).length}`)
  }
  return collected
}

// 直接执行时才写盘；被测试 import 时只导出纯函数，绝不改动磁盘
const invokedDirectly =
  process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href
if (invokedDirectly) writeTokenDictionary()
