#!/usr/bin/env node
/**
 * BzButton 调用点盘点（只读，不改任何文件）
 * ---------------------------------------------------------------------------
 * 与审计页给的版本的三处差异（原版会把数字算错，且完全看不到 showcase）：
 *   1. 扫描根是整个 bory-ui（含 showcase/），不是只有 src/ —— 54 个标签在 showcase 里；
 *   2. 判定按**标签跨度**（`<BzButton … >` 跨行匹配），不是按「行里出现 size=/type=」
 *      —— 行级正则会把同一文件里 `<input type="text">`、`type="submit"` 全算成 BzButton 的旧用法；
 *   3. 单独列出「未显式传 variant」的位置（默认值 primary→secondary 的视觉变更面）。
 *
 * 用法：
 *   node scripts/audit-bz-button-callsites.mjs            # 人类可读摘要
 *   node scripts/audit-bz-button-callsites.mjs --json     # 机器可读（含逐条行号）
 *   node scripts/audit-bz-button-callsites.mjs --strict   # 发现旧 type=/size= 时 exit 1
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const EXTS = new Set(['.vue', '.ts', '.tsx'])
const args = new Set(process.argv.slice(2))
const asJson = args.has('--json')
const strict = args.has('--strict')

function walk(dir, acc = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    // tests/ 与 scripts/ 里的 `<BzButton` 多是断言字符串，不是调用点
    if (['node_modules', 'dist', '.git', 'tests', 'scripts'].includes(entry.name)) continue
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) walk(full, acc)
    else if (EXTS.has(path.extname(entry.name))) acc.push(full)
  }
  return acc
}

const lineOf = (text, index) => text.slice(0, index).split('\n').length
const rows = []

for (const file of walk(ROOT)) {
  const text = fs.readFileSync(file, 'utf8')
  if (!/<BzButton\b/.test(text)) continue
  for (const m of text.matchAll(/<BzButton\b[^>]*>/gs)) {
    const tag = m[0]
    const variant = /(?::|v-bind:)?variant="([^"]*)"/.exec(tag)?.[1]
    const dynamicVariant = /(?::|v-bind:)variant=/.test(tag)
    rows.push({
      file: path.relative(ROOT, file),
      line: lineOf(text, m.index),
      variant: dynamicVariant ? '<dynamic>' : (variant ?? null),
      legacyType: /(^|\s)type=/.test(tag),
      legacySize: /(^|\s)size=/.test(tag),
      snippet: tag.replace(/\s+/g, ' ').slice(0, 120),
    })
  }
}

const byFile = new Map()
for (const r of rows) {
  const e = byFile.get(r.file) ?? { file: r.file, tags: 0, explicit: 0, implicit: 0, dynamic: 0, legacyType: 0, legacySize: 0 }
  e.tags += 1
  if (r.legacyType) e.legacyType += 1
  if (r.legacySize) e.legacySize += 1
  if (r.variant === '<dynamic>') e.dynamic += 1
  else if (r.variant === null) e.implicit += 1
  else e.explicit += 1
  byFile.set(r.file, e)
}

const totals = {
  tags: rows.length,
  explicit: rows.filter((r) => r.variant && r.variant !== '<dynamic>').length,
  dynamic: rows.filter((r) => r.variant === '<dynamic>').length,
  implicit: rows.filter((r) => r.variant === null).length,
  legacyType: rows.filter((r) => r.legacyType).length,
  legacySize: rows.filter((r) => r.legacySize).length,
  files: byFile.size,
}

const implicitRows = rows.filter((r) => r.variant === null)

if (asJson) {
  console.log(JSON.stringify({ root: ROOT, totals, byFile: [...byFile.values()], implicit: implicitRows, rows }, null, 2))
} else {
  console.log(`BzButton 调用点盘点（${path.basename(ROOT)}）`)
  console.log(`  标签总数 ${totals.tags} / 文件 ${totals.files}；显式 variant ${totals.explicit}、动态 ${totals.dynamic}、未显式 ${totals.implicit}`)
  console.log(`  旧属性残留：type= ${totals.legacyType}、size= ${totals.legacySize}`)
  console.log('')
  for (const e of byFile.values()) {
    console.log(`  ${e.file}: 标签 ${e.tags}（显式 ${e.explicit} / 动态 ${e.dynamic} / 未显式 ${e.implicit}）旧 type=${e.legacyType} size=${e.legacySize}`)
  }
  if (implicitRows.length > 0) {
    console.log('')
    console.log('  未显式传 variant（默认 secondary；冻结表登记的视觉变更面）：')
    for (const r of implicitRows) console.log(`    ${r.file}:${r.line}  ${r.snippet}`)
  }
}

if (strict && (totals.legacyType > 0 || totals.legacySize > 0)) {
  process.exitCode = 1
}
