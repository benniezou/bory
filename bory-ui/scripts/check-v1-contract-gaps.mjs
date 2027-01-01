#!/usr/bin/env node
/**
 * V1-CONTRACT 缺口自检（无浏览器、无构建，秒级）
 * ---------------------------------------------------------------------------
 * 用途：提交新快照 / 送审前先跑一遍，把「审计页反复说的三个阻塞点」变成可执行判据。
 *
 * 与审计页给的版本的三处修正（原脚本在新树上会全 SKIP 后 exit 0，等于假绿）：
 *   1. 路径必须是本仓真实路径（business.scss 在 src/design-system/tokens/，
 *      ErpDataTable 在 src/components/BzErp/ErpDataTable/，根本没有 src/styles/ 与 src/bz/）；
 *   2. 文件缺失 = FAIL，不是 SKIP —— 一个"跳过即通过"的检查器就是下一个门禁盲区；
 *   3. 判据方向要跟冻结口径一致：密度覆盖**只能**在 density.scss（写进 business.scss 会造出
 *      第二套同义声明），重试区类名是 `__retry` 不是审计页写的 `__retry-scope`。
 *
 * 退出码：0 全通过 / 1 有 FAIL。
 * 入口：npm run check:gaps（已挂到 test:bz 前置）
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')

const results = []
function record(name, ok, detail) {
  results.push({ name, ok, detail })
  console.log(`[${ok ? 'PASS' : 'FAIL'}] ${name}${detail ? `  ${detail}` : ''}`)
}

function read(rel) {
  const full = path.join(ROOT, rel)
  if (!fs.existsSync(full)) return null
  return fs.readFileSync(full, 'utf8')
}

function walkVue(dir = ROOT, acc = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === 'node_modules' || entry.name === 'dist' || entry.name.startsWith('.')) continue
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) walkVue(full, acc)
    else if (entry.name.endsWith('.vue')) acc.push(full)
  }
  return acc
}

const relOf = (full) => path.relative(ROOT, full)

function walkScss(dir, acc = []) {
  if (!fs.existsSync(dir)) return acc
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === 'node_modules' || entry.name === 'dist' || entry.name.startsWith('.')) continue
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) walkScss(full, acc)
    else if (entry.name.endsWith('.scss')) acc.push(full)
  }
  return acc
}

/* ------------------------------------------------------------------ 1. 局部密度三档 */

const BIZ_TIERS = {
  compact: { '--bz-biz-form-gap': '8px', '--bz-biz-filter-gap': '4px', '--bz-biz-page-pad': '12px' },
  standard: { '--bz-biz-form-gap': '12px', '--bz-biz-filter-gap': '8px', '--bz-biz-page-pad': '16px' },
  comfortable: { '--bz-biz-form-gap': '16px', '--bz-biz-filter-gap': '12px', '--bz-biz-page-pad': '24px' },
}

function checkBizDensity() {
  const density = read('src/design-system/tokens/density.scss')
  const business = read('src/design-system/tokens/business.scss')
  if (density === null) return record('density-biz-3tiers', false, '缺少 src/design-system/tokens/density.scss')
  if (business === null) return record('density-biz-3tiers', false, '缺少 src/design-system/tokens/business.scss')

  const problems = []
  for (const [tier, tokens] of Object.entries(BIZ_TIERS)) {
    const start = density.indexOf(`[data-bz-density='${tier}']`)
    if (start === -1) {
      problems.push(`density.scss 缺少 '${tier}' 档`)
      continue
    }
    const block = density.slice(start, density.indexOf('}', start) + 1)
    for (const [token, expected] of Object.entries(tokens)) {
      const m = new RegExp(`${token}\\s*:\\s*([^;]+);`).exec(block)
      if (!m) problems.push(`[${tier}] 缺 ${token}`)
      else if (m[1].trim() !== expected) problems.push(`[${tier}] ${token}=${m[1].trim()} 应为 ${expected}`)
    }
  }
  // 方向判定：密度覆盖只能有一个来源
  if (/\[data-bz-density/.test(business)) problems.push('business.scss 出现密度选择器（应只在 density.scss）')
  for (const token of Object.keys(BIZ_TIERS.standard)) {
    if (!new RegExp(`${token}\\s*:\\s*var\\(--bz-`).test(business)) {
      problems.push(`business.scss 的 ${token} 不再是 var() 别名`)
    }
  }
  // 第二套来源：扫全仓 scss，而不是写死几个路径（审计页每轮换一个落点，写死清单必然漏）
  // 注意口径：components.scss / diagnostic.scss 里也有 [data-bz-density 选择器，那是合法的
  //   （前者做容器无关复声明、后者做未初始化描红），所以只禁「重复声明 biz 间距令牌」这一件事。
  const OWNED = new Set(['src/design-system/tokens/density.scss', 'src/design-system/tokens/business.scss'])
  const GAP_TOKENS = Object.keys(BIZ_TIERS.standard)
  for (const full of walkScss(path.join(ROOT, 'src'), walkScss(path.join(ROOT, 'showcase')))) {
    const rel = relOf(full)
    if (OWNED.has(rel)) continue
    const lines = fs.readFileSync(full, 'utf8').split('\n')
    lines.forEach((line, i) => {
      const code = line.replace(/\/\/.*$/, '')
      for (const token of GAP_TOKENS) {
        if (new RegExp(`^\\s*${token}\\s*:`).test(code)) {
          problems.push(`${rel}:${i + 1} 重复声明 ${token}（只允许 density/business 两层）`)
        }
      }
    })
  }
  if (fs.existsSync(path.join(ROOT, 'src/styles'))) {
    problems.push('存在 src/styles/（本仓没有这个目录；审计页的补丁落进去就是没人 import 的死文件）')
  }

  // 级联顺序：:root 与 [data-bz-density] 同为 0-1-0，后写者胜 → density 必须在 business 之后
  const indexScss = read('src/design-system/tokens/index.scss') ?? ''
  const idx = (re) => indexScss.split('\n').findIndex((l) => re.test(l))
  const iBiz = idx(/@use\s+'\.\/business\.scss'/)
  const iDen = idx(/@use\s+'\.\/density\.scss'/)
  if (iBiz === -1 || iDen === -1) problems.push('tokens/index.scss 缺少 business/density 的 @use')
  else if (iDen < iBiz) {
    problems.push(`density.scss 在 business.scss 之前被 @use（第 ${iDen + 1} 行 < 第 ${iBiz + 1} 行）：:root 别名会盖掉三档`)
  }

  record('density-biz-3tiers', problems.length === 0, problems.join('; ') || 'compact/standard/comfortable × 3 令牌逐值一致')
}

/* ------------------------------------------------------------ 2. BzButton D17 契约 */

function checkButtonContract() {
  const types = read('src/components/Bz/BzButton/BzButton.types.ts')
  const vue = read('src/components/Bz/BzButton/BzButton.vue')
  if (types === null) return record('bzbutton-d17-contract', false, '缺少 BzButton.types.ts')
  if (vue === null) return record('bzbutton-d17-contract', false, '缺少 BzButton.vue')

  const problems = []
  // variant 取值白名单：色彩轴扩展必须显式登记在此（success/warning/info 于 EP-10-05A 后登记），
  // 任何尺寸档词汇（small/large/mini/xs/xl/数字档）都不允许出现在该联合类型里 —— 这是 D17 的语义边界。
  const VARIANT_ALLOW = ['primary', 'secondary', 'text', 'danger', 'success', 'warning', 'info']
  const variantBlock = (types.match(/export type BzButtonVariant\s*=([\s\S]*?)(?:\n\s*\n|$)/) || [])[1] || ''
  const variantValues = [...variantBlock.matchAll(/'([^']+)'/g)].map((m) => m[1])
  if (variantValues.length === 0) problems.push('variant 联合类型缺失')
  const variantUnknown = variantValues.filter((v) => !VARIANT_ALLOW.includes(v))
  if (variantUnknown.length > 0) problems.push(`variant 出现未登记取值 ${variantUnknown.join(',')}`)
  const variantMissing = VARIANT_ALLOW.filter((v) => !variantValues.includes(v))
  if (variantMissing.length > 0) problems.push(`variant 缺少冻结取值 ${variantMissing.join(',')}`)
  if (variantValues.some((v) => /^(small|large|mini|mini2|xs|xl|\d+)$/.test(v))) {
    problems.push('variant 出现尺寸档取值')
  }
  if (!/variant\?:/.test(types)) problems.push('variant prop 缺失')
  for (const banned of [/^\s*size\?:/m, /BzButtonSize/, /^\s*density\?:/m, /^\s*type\?:/m]) {
    if (banned.test(types)) problems.push(`types 出现被禁成员 ${banned}`)
  }
  if (!/<slot[^>]*name="icon"/.test(vue)) problems.push('缺少 #icon 插槽')
  if (!/iconOnly/.test(vue)) problems.push('缺少 iconOnly')
  if (!/defineExpose(?:<[^>]*>)?\(\{\s*isDisabled/.test(vue)) problems.push('未暴露 isDisabled')
  if (/bz-button--(small|large|xs|xl)/.test(vue)) problems.push('残留 size 派生类')
  if (!/nativeType\?:/.test(types)) problems.push('缺少 nativeType（原生 type 走 nativeType，不用 type）')

  record('bzbutton-d17-contract', problems.length === 0, problems.join('; ') || 'variant/nativeType/block/iconOnly/#icon/isDisabled，零 size')
}

/* -------------------------------------------------- 3. BzButton 调用点（含 showcase） */

function checkCallSites() {
  const files = walkVue()
  const offenders = []
  let tags = 0
  let implicit = 0
  for (const file of files) {
    const src = fs.readFileSync(file, 'utf8')
    for (const m of src.matchAll(/<BzButton\b[^>]*>/gs)) {
      tags += 1
      const span = m[0]
      if (/(^|\s)type=/.test(span)) offenders.push(`${relOf(file)}: type=`)
      if (/(^|\s)size=/.test(span)) offenders.push(`${relOf(file)}: size=`)
      if (!/(:?variant)=/.test(span)) implicit += 1
    }
  }
  // 12 处未显式传 variant 是冻结表已登记的目标态（默认 secondary 的视觉变更），不算缺口，只报数
  if (tags < 40) offenders.push(`只扫到 ${tags} 个 <BzButton> 标签（阈值 40），疑似 glob/路径失效`)
  record(
    'bzbutton-callsites',
    offenders.length === 0,
    offenders.length === 0
      ? `${tags} 个 <BzButton> 标签零 type=/size=；未显式 variant ${implicit} 处（冻结表登记的视觉变更项）`
      : `${offenders.length} 处违规：${[...new Set(offenders)].slice(0, 5).join(' | ')}`,
  )
}

/* ------------------------------------------------------- 4. ErpDataTable 重试区作用域 */

function checkRetryScope() {
  const table = read('src/components/BzErp/ErpDataTable/ErpDataTable.vue')
  if (table === null) return record('erp-retry-scope', false, '缺少 ErpDataTable.vue')

  const problems = []
  const boundaries = (table.match(/data-bz-density/g) ?? []).length
  if (boundaries !== 1) problems.push(`密度边界 ${boundaries} 处（应为 1）`)
  const line = table.split('\n').find((l) => l.includes('data-bz-density')) ?? ''
  if (!/class="bz-erp-data-table__retry"/.test(line)) problems.push('边界未挂在 .bz-erp-data-table__retry 容器上')
  if (/<BzButton/.test(line)) problems.push('边界仍标在 BzButton 自身')
  if (!/\.bz-erp-data-table__retry\s*\{\s*display:\s*contents;?\s*\}/.test(table)) {
    problems.push('容器缺少 display: contents（会改变布局）')
  }
  for (const rel of [
    'src/components/BzErp/ErpPagination/ErpPagination.vue',
    'src/components/BzErp/ErpQueryPanel/ErpQueryPanel.vue',
    'src/components/BzErp/ErpUpload/ErpUpload.vue',
  ]) {
    const src = read(rel)
    if (src === null) problems.push(`缺少 ${rel}`)
    else if (src.includes('data-bz-density')) problems.push(`${rel} 被写入密度属性`)
  }

  record('erp-retry-scope', problems.length === 0, problems.join('; ') || '1 处边界 / 在作用域容器 / display:contents / 外层零污染')
}

/* -------------------------------------------------------------- 5. 落点与门禁守卫 */

function checkLanding() {
  const problems = []
  if (fs.existsSync(path.join(ROOT, 'src/bz'))) problems.push('存在 src/bz/（会逃出三道门禁）')
  if (!fs.existsSync(path.join(ROOT, 'src/components/Bz'))) problems.push('src/components/Bz 不存在（根目录解析错？）')
  const testsDir = path.join(ROOT, 'tests')
  const strays = []
  if (fs.existsSync(testsDir)) {
    for (const entry of fs.readdirSync(testsDir, { withFileTypes: true })) {
      if (entry.isFile() && /adapter.*\.test\.mjs$/.test(entry.name)) strays.push(entry.name)
      if (entry.isDirectory()) {
        for (const sub of fs.readdirSync(path.join(testsDir, entry.name))) {
          if (/adapter.*\.test\.mjs$/.test(sub)) strays.push(`${entry.name}/${sub}`)
        }
      }
    }
  }
  if (strays.length > 0) problems.push(`无执行者的 .mjs 契约测试：${strays.join(', ')}`)
  record('landing-guard', problems.length === 0, problems.join('; ') || 'src/bz 不存在 / 无 *_adapter_*.mjs 孤儿')
}

/* ------------------------------------------------------------------------ 运行 */

checkBizDensity()
checkButtonContract()
checkCallSites()
checkRetryScope()
checkLanding()

const failed = results.filter((r) => !r.ok).length
console.log(`checks=${results.length} pass=${results.length - failed} fail=${failed}`)
process.exitCode = failed > 0 ? 1 : 0
