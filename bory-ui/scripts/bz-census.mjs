#!/usr/bin/env node
/**
 * bz-census · EP → BZ 迁移普查工具（GOV-002 计量基座）
 * ---------------------------------------------------------------------------
 * 用途：把「EP 标签用了多少、某个属性在**该标签上**用了多少」变成可重跑、机器可读、
 * 自带口径与命令的输出，杜绝 migration-baseline.ts 那种「裸断言写进台账还全绿」的事故。
 *
 * 口径：tag-scoped（限定标签口径）。先定位 epTag 的**开始标签**文本范围，
 * 只在该范围内切分属性。子元素、兄弟元素、同文件其它标签上的同名属性一律不计。
 * 这是迁移度量唯一合法口径：`filterable` 全仓 540 实例（含 el-select / el-table /
 * BZ 自身定义 / 注释），限定到 el-tree-select 内才是迁移要的那个数字。
 *
 * ── 为何与 migration-baseline.ts 里 BZ_MIGRATION_MEASURE.command 的旧口径不同 ──
 * 旧命令 `rg -o -e '<el-<tag>($|[ >/])' src | wc -l` 有三处不足以支撑属性计量：
 *   1. 无文件类型边界：`rg ... src` 会把 .js / .json / .md / .scss 一并扫入。
 *      本工具用显式可扩展名集合（默认 vue/ts/tsx），`--file-types` 可配但不许无界 glob。
 *      （注：旧命令的**实例数/文件数**本身与 rg 口径可比，本工具默认口径保持一致，
 *        差异只在扫到的文件集合上；实测 el-tree-select 49/40 与台账登记吻合。）
 *   2. 右边界写法 `($|[ >/])` 在 rg 的行模式下 `$` 只等于行尾，跨行标签虽侥幸命中，
 *      但 `wc -l` 统计的是行数：一行两个标签会少计，标签后紧跟 `\r` 或制表符以外字符会漏。
 *      本工具用 `(?=[\s/>]|$)` 前瞻 + 全文扫描，`\s` 覆盖换行/制表/\r。
 *   3. 旧口径**根本不产属性计数**。台账里 `:props` 49、`:data` 49 是用
 *      `rg '[\s;]([a-zA-Z][\w:-]*)'` 一类写法凑出来的，字母起头的捕获组把
 *      `:` / `@` / `#` / `v-` 前缀全部拒收，`:props` 恒为 0；反斜杠转义、
 *      冒号、分号还会把对象字面量里的键（`label`、`children`）误当属性计入。
 *      本工具改为「跳过属性值」的迷你分词器：值内的 `>`、引号、对象键都不会污染计数。
 *
 * ── 已知测不准边界（务必连同数字一起引用；隐瞒比数字错更危险）──
 * A. 属性计数是**下界**（会低估）：
 *    - 开始标签结束位由「引号感知的 `>`」判定。若属性值存在**未加引号**且内含 `>`
 *      的写法（如 `@click=(v)=>f(v)`，非合法模板但历史代码可能出现），会在 `=>` 处截断，
 *      其后的属性丢失；找不到闭合点时退化为「第一个 `>`」，同样是截断。
 *    - 属性值里出现与外层同类引号（`label="a "b" c"`）时截断。
 *    - 动态绑定整体拼出来的属性（`v-bind="obj"` / `v-bind(Object.assign(...))`）
 *      内含的真实属性名不可见 → 该属性计 0，只能靠人工审阅 obj。
 *    - `:props="{ checkStrictly: true }"` 里的**驼峰键不算属性**（它不是标签属性）。
 *      台账若把这类写法当作「check-strictly 已用」的证据，本工具不会替它背书。
 *    - `<component is="el-tree-select">`、PascalCase 的 `<ElTreeSelect>`、
 *      运行时字符串拼接的标签名都不命中 kebab 口径 → 低估。
 * B. 实例计数是**上界**（会高估，且与旧 rg 口径同源）：
 *    - 注释里的示例标签照样计数（`<!-- <el-tree-select ... /> -->`、
 *      `<script>` 里的文档字符串、`.ts` 中的说明文本）。
 *    - 需要排除注释时传 `--skip-comments`；此时数字**不再与台账登记值同口径**，
 *      必须自行标注，不得直接覆盖台账。
 * C. 属性名大小写与原样输出：`:filterable` 与 `:Filterable` 是两条记录，不合并。
 * D. 计数只覆盖开始标签；`</el-x>` 结束标签、插槽内容里的属性不计。
 *
 * 输出：stdout JSON，或 `--out <path>` 落盘。数字必附 measuredAt / gitSha / roots /
 * fileTypes / command / countingPolicy / knownLimits，缺任一即视为不可引用。
 *
 * 退出码：0 成功 / 1 参数错误或扫描根不存在（宁可不产出，也不产出假绿空集）。
 *
 * 用法：
 *   node scripts/bz-census.mjs --tag el-tree-select --attribute filterable --attribute check-strictly
 *   node scripts/bz-census.mjs --tag el-icon --tag el-pagination --root src --baseline
 *   node scripts/bz-census.mjs --tag el-drawer --file-types vue --out /tmp/census.json
 *
 * 零依赖：只用 node 内置模块（fs / path / child_process / url）。
 */
import fs from 'node:fs'
import path from 'node:path'
import { spawnSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'

export const CENSUS_TOOL_VERSION = '1'
/** 显式文件类型集合：不得无界 glob。改这里要同时改台账口径注释。 */
export const DEFAULT_FILE_TYPES = ['vue', 'ts', 'tsx']
export const DEFAULT_ROOTS = ['src']
const SKIP_DIR_NAMES = new Set(['node_modules', 'dist', 'dist-showcase', '.git'])
const COUNTING_POLICY =
  'tag-scoped: instances = epTag 开始标签数; perAttribute[name] = 该**原样写法**在开始标签范围内的出现次数之和（name 不合并前缀/大小写）; perBaseName[name] = 去绑定前缀与修饰符后的基名聚合（引用属性用量以此为准，附 spellings 原样写法）; 两者的 tags = 至少含该属性一次的目标标签数, files = 命中的去重文件数; 属性值内部文本不计为属性'

export class CensusError extends Error {
  constructor(message) {
    super(message)
    this.name = 'CensusError'
  }
}

const escapeForRegExp = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
const isTagName = (s) => typeof s === 'string' && /^[A-Za-z][A-Za-z0-9._-]*$/.test(s)

const QUOTES = { '"': '"', "'": "'", '`': '`' }
const isSpace = (ch) => ch !== undefined && /\s/.test(ch)

/**
 * 定位 epTag 的所有**开始标签**文本范围。
 * 前瞻 `(?=[\s/>]|$)`：右边界只认空白（含换行/制表/\r）、`>`、`/` 或字符串结尾，
 * 因此 `<el-tree-select` 不会误配 `<el-tree-select-panel`。
 * @returns {Array<{start:number,end:number,region:string}>}
 */
export function findStartTagRegions(text, epTag, options = {}) {
  if (typeof text !== 'string') throw new CensusError('findStartTagRegions: text 必须是字符串')
  if (!isTagName(epTag)) throw new CensusError(`findStartTagRegions: 非法标签名 ${String(epTag)}`)
  const { skipComments = false } = options
  const out = []
  const re = new RegExp(`<${escapeForRegExp(epTag)}(?=[\\s/>]|$)`, 'g')
  const commentRanges = skipComments ? htmlCommentRanges(text) : []
  const inComment = (idx) => commentRanges.some(([s, e]) => idx >= s && idx < e)

  let m
  while ((m = re.exec(text)) !== null) {
    if (inComment(m.index)) continue
    const end = findStartTagEnd(text, m.index + m[0].length)
    out.push({ start: m.index, end, region: text.slice(m.index, end + 1) })
    re.lastIndex = end >= m.index ? end : m.index + m[0].length
  }
  return out
}

function htmlCommentRanges(text) {
  const ranges = []
  const re = /<!--[\s\S]*?-->/g
  let m
  while ((m = re.exec(text)) !== null) ranges.push([m.index, m.index + m[0].length])
  return ranges
}

/**
 * 从标签名之后扫到开始标签的闭合 `>`，带引号栈。
 * 引号内的 `>`（含 `label="a > b"`、`@click="(v) => f(v)"`）不作为边界。
 * 找不到时退化为第一个 `>`（下界语义，见文件头 A 条）。
 */
function findStartTagEnd(text, from) {
  let quote = null
  let firstGt = -1
  for (let i = from; i < text.length; i += 1) {
    const ch = text[i]
    if (quote) {
      if (ch === quote) quote = null
      continue
    }
    if (ch === '>') {
      if (firstGt === -1) firstGt = i
      // 未加引号的 `=>`：不是标签边界（历史写法，合法模板里应当带引号）
      if (text[i - 1] === '=') continue
      if (text[i - 1] === '<') continue // `->` 同理
      return i
    }
    if (QUOTES[ch]) quote = ch
  }
  return firstGt !== -1 ? firstGt : text.length - 1
}

/**
 * 绑定前缀与修饰符归一后的属性基名，用于把 `check-strictly` / `:check-strictly="true"` /
 * `@change` 与 `@change.native` 归到同一个可引用数字上。
 * 事故根源之一就是「写法不同 → 数字不同」，只给一种口径必然再次被误读。
 * 规则：去 `::` / `:` / `@` / `#` / `v-` 前缀，截断第一个 `.` 之后的修饰符，整体小写。
 */
export function baseAttributeName(name) {
  let s = String(name ?? '')
  if (s.startsWith('::')) s = s.slice(2)
  else if (s.startsWith(':') || s.startsWith('@') || s.startsWith('#')) s = s.slice(1)
  else if (s.toLowerCase().startsWith('v-')) s = s.slice(2)
  const dot = s.indexOf('.')
  if (dot > 0) s = s.slice(0, dot)
  return s.toLowerCase()
}

/**
 * 在开始标签范围内切分属性名（含 `:` / `::` / `@` / `#` / `v-` 前缀），按出现顺序返回。
 * 关键点：**整段跳过属性值**，所以值里的 `>`、引号、对象键（label/children）不会污染计数。
 * 不去重：重复出现要能被看见（口径见 COUNTING_POLICY 与测试注释）。
 */
export function parseAttributeNames(region) {
  if (typeof region !== 'string' || !region.startsWith('<')) return []
  const names = []
  let i = 1
  // 跳过标签名
  while (i < region.length && /[^\s/>]/.test(region[i])) i += 1
  while (i < region.length) {
    while (i < region.length && (isSpace(region[i]) || region[i] === '/')) i += 1
    if (i >= region.length || region[i] === '>') break
    const start = i
    while (i < region.length && !isSpace(region[i]) && !'="/>'.includes(region[i])) i += 1
    const name = region.slice(start, i)
    if (name.length === 0) {
      i += 1
      continue
    }
    names.push(name)
    // 跳过 = 与值
    let j = i
    while (j < region.length && isSpace(region[j])) j += 1
    if (region[j] !== '=') {
      i = i === start ? i + 1 : j
      continue
    }
    j += 1
    while (j < region.length && isSpace(region[j])) j += 1
    const q = QUOTES[region[j]]
    if (q) {
      j += 1
      while (j < region.length && region[j] !== q) j += 1
      i = j + 1
    } else {
      while (j < region.length && !isSpace(region[j]) && region[j] !== '>') j += 1
      i = j
    }
  }
  return names
}

/** 单文件文本 → 实例数 + 属性计数（raw 写法维度 + base 基名维度） */
export function censusText(text, epTag, options = {}) {
  const regions = findStartTagRegions(text, epTag, options)
  const attributes = {}
  const tagsPerAttribute = {}
  const base = {}
  const tagsPerBase = {}
  const spellings = {}
  for (const r of regions) {
    const seenRaw = new Set()
    const seenBase = new Set()
    for (const name of parseAttributeNames(r.region)) {
      attributes[name] = (attributes[name] ?? 0) + 1
      if (!seenRaw.has(name)) {
        tagsPerAttribute[name] = (tagsPerAttribute[name] ?? 0) + 1
        seenRaw.add(name)
      }
      const b = baseAttributeName(name)
      base[b] = (base[b] ?? 0) + 1
      if (!seenBase.has(b)) {
        tagsPerBase[b] = (tagsPerBase[b] ?? 0) + 1
        seenBase.add(b)
      }
      if (!spellings[b]) spellings[b] = new Set([name])
      else spellings[b].add(name)
    }
  }
  return { instances: regions.length, attributes, tagsPerAttribute, base, tagsPerBase, spellings }
}

/**
 * 多文档汇总（纯函数，docs = [{ file, text }]，便于内联 fixture 单测）。
 * @param {{attributes?: string[]}} opts 白名单按**基名**解释：
 *        - perBaseName：名单内的基名即使为 0 也显式输出（"实测 0 处"必须可证伪）；
 *        - perAttribute：保留基名命中名单的**原样写法**，并给名单名本身补 0，
 *          这样 `check-strictly: 0` 与 `:check-strictly: 46` 会同时可见，
 *          不会再出现"写法不同 → 读表人以为没用"的误读。
 *        白名单外的属性不出现在输出里。
 */
export function censusDocs(docs, epTag, opts = {}) {
  const allowList = Array.isArray(opts.attributes) && opts.attributes.length > 0 ? opts.attributes : null
  const allow = allowList ? new Set(allowList.map((a) => baseAttributeName(a))) : null
  const raw = {}
  const bas = {}
  let instances = 0
  let files = 0
  for (const doc of docs) {
    const res = censusText(doc.text ?? '', epTag, opts)
    if (res.instances > 0) files += 1
    instances += res.instances
    for (const [name, count] of Object.entries(res.attributes)) {
      const slot = (raw[name] ??= { instances: 0, tags: 0, files: 0 })
      slot.instances += count
      slot.tags += res.tagsPerAttribute[name] ?? 0
      slot.files += 1
    }
    for (const [name, count] of Object.entries(res.base)) {
      const slot = (bas[name] ??= { instances: 0, tags: 0, files: 0, spellings: [] })
      slot.instances += count
      slot.tags += res.tagsPerBase[name] ?? 0
      slot.files += 1
    }
    for (const [b, set] of Object.entries(res.spellings)) {
      const bucket = (bas[b] ??= { instances: 0, tags: 0, files: 0, spellings: [] }).spellings
      for (const s of set) if (!bucket.includes(s)) bucket.push(s)
    }
  }
  let perAttribute = raw
  let perBaseName = bas
  if (allow) {
    perAttribute = {}
    for (const name of Object.keys(raw)) {
      if (allow.has(baseAttributeName(name))) perAttribute[name] = raw[name]
    }
    // 名单名本身（按用户书写的原样）缺席时补显式 0：让「实测 0 处」可被证伪，
    // 也使 `check-strictly: 0` 与 `:check-strictly: 46` 同时可见，杜绝"写法不同即没用"的误读。
    for (const name of allowList) {
      if (!perAttribute[name]) perAttribute[name] = { instances: 0, tags: 0, files: 0 }
    }
    perBaseName = {}
    for (const b of allow) {
      perBaseName[b] = bas[b] ?? { instances: 0, tags: 0, files: 0, spellings: [] }
    }
  }
  return { instances, files, scannedFiles: docs.length, perAttribute, perBaseName }
}

/** 显式扩展名过滤的可重跑文件清单；扫描根不存在 = 报错，不返回空集（空集会被当成「0 命中」假绿） */
export function resolveSourceFiles({ cwd, roots = DEFAULT_ROOTS, fileTypes = DEFAULT_FILE_TYPES } = {}) {
  if (!cwd) throw new CensusError('resolveSourceFiles: 缺少 cwd')
  if (!Array.isArray(roots) || roots.length === 0) throw new CensusError('resolveSourceFiles: 缺少 --root')
  if (!Array.isArray(fileTypes) || fileTypes.length === 0) {
    throw new CensusError('resolveSourceFiles: 缺少 --file-types（禁止无界 glob）')
  }
  for (const t of fileTypes) validateFileType(t)
  const exts = new Set(fileTypes.map((t) => `.${t.toLowerCase()}`))
  const acc = []
  for (const root of roots) {
    const full = path.resolve(cwd, root)
    if (!fs.existsSync(full)) throw new CensusError(`扫描根不存在：${root}（解析为 ${full}）`)
    if (!fs.statSync(full).isDirectory() && !exts.has(path.extname(full).toLowerCase())) {
      throw new CensusError(`扫描根不是目录且扩展名不在文件类型集合内：${root}`)
    }
    const walk = (dir, depth) => {
      if (depth > 32) throw new CensusError(`目录层级超过 32，疑似符号链接成环：${dir}`)
      for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
        const p = path.join(dir, entry.name)
        if (entry.isDirectory()) {
          if (SKIP_DIR_NAMES.has(entry.name) || entry.name.startsWith('.')) continue
          walk(p, depth + 1)
          continue
        }
        if (!entry.isFile()) continue
        if (exts.has(path.extname(entry.name).toLowerCase())) acc.push(p)
      }
    }
    if (fs.statSync(full).isDirectory()) walk(full, 0)
    else acc.push(full)
  }
  return acc
}

const VALIDATE_BASENAME = (s) => typeof s === 'string' && s.trim().length > 0

/** 读取台账作为**对照输入**（只读，绝不回写 migration-baseline.ts） */
export function readBaselineDeclared(cwd, rel = 'src/design-system/migration-baseline.ts') {
  const full = path.resolve(cwd, rel)
  if (!fs.existsSync(full)) throw new CensusError(`台账文件不存在：${rel}（解析为 ${full}）`)
  const src = fs.readFileSync(full, 'utf8')
  const entries = []
  const re = /epTag:\s*'([^']+)'(?:[\s\S]{0,400}?)instances:\s*(\d+)(?:[\s\S]{0,400}?)files:\s*(\d+)/g
  let m
  while ((m = re.exec(src)) !== null) {
    entries.push({ epTag: m[1], instances: Number(m[2]), files: Number(m[3]) })
  }
  return { path: rel, entries }
}

export function parseCliArgs(argv = []) {
  const tags = []
  const roots = []
  const fileTypes = []
  const attributes = []
  let out = null
  let baseline = false
  let skipComments = false
  let help = false

  const known = new Map([
    ['--tag', 'tag'],
    ['--root', 'root'],
    ['--file-types', 'fileTypes'],
    ['--attribute', 'attribute'],
    ['--out', 'out'],
    ['--baseline', 'flag'],
    ['--skip-comments', 'flag'],
    ['--help', 'flag'],
    ['-h', 'flag'],
  ])

  for (let i = 0; i < argv.length; i += 1) {
    const token = argv[i]
    if (!token.startsWith('-')) throw new CensusError(`多余的位置参数：${token}`)
    const eq = token.indexOf('=')
    const flag = eq === -1 ? token : token.slice(0, eq)
    const inline = eq === -1 ? null : token.slice(eq + 1)
    if (!known.has(flag)) throw new CensusError(`未知选项：${flag}（可用：${[...known.keys()].join(', ')}）`)
    const kind = known.get(flag)
    if (kind === 'flag') {
      if (inline !== null) throw new CensusError(`${flag} 是开关，不接受取值`)
      if (flag === '--baseline') baseline = true
      else if (flag === '--skip-comments') skipComments = true
      else help = true
      continue
    }
    let value = inline
    if (value === null) {
      value = argv[i + 1]
      i += 1
    }
    if (value === undefined || value === '') throw new CensusError(`${flag} 缺少取值`)
    switch (kind) {
      case 'tag':
        for (const t of value.split(',')) {
          const tag = t.trim()
          if (!isTagName(tag)) throw new CensusError(`非法 --tag：${t}（须形如 el-tree-select）`)
          if (!tags.includes(tag)) tags.push(tag)
        }
        break
      case 'root':
        for (const r of value.split(',')) {
          const root = r.trim()
          if (!VALIDATE_BASENAME(root)) throw new CensusError('非法 --root：空值')
          if (!roots.includes(root)) roots.push(root)
        }
        break
      case 'fileTypes':
        for (const t of value.split(',')) {
          const type = t.trim().toLowerCase()
          validateFileType(type)
          if (!fileTypes.includes(type)) fileTypes.push(type)
        }
        break
      case 'attribute':
        for (const a of value.split(',')) {
          const attr = a.trim()
          if (!VALIDATE_BASENAME(attr) || /\s/.test(attr)) throw new CensusError(`非法 --attribute：${a}`)
          if (!attributes.includes(attr)) attributes.push(attr)
        }
        break
      default:
        if (!VALIDATE_BASENAME(value)) throw new CensusError(`${flag} 取值不能为空`)
        out = value
    }
  }

  if (help) return { help: true, tags, roots, fileTypes, attributes, out, baseline, skipComments }
  if (tags.length === 0) {
    throw new CensusError('至少一个 --tag <epTag>（缺省即拒绝，避免无目标全量扫描产出不可引用的数字）')
  }
  return {
    help: false,
    tags,
    roots: roots.length > 0 ? roots : [...DEFAULT_ROOTS],
    fileTypes: fileTypes.length > 0 ? fileTypes : [...DEFAULT_FILE_TYPES],
    attributes,
    out,
    baseline,
    skipComments,
  }
}

function validateFileType(t) {
  if (typeof t !== 'string' || !/^[a-z0-9]+$/i.test(t.trim())) {
    throw new CensusError(`file-types 只接受裸扩展名（逗号分隔，如 vue,ts,tsx），收到：${String(t)}`)
  }
}

function detectGitSha(cwd) {
  const r = spawnSync('git', ['-C', cwd, 'rev-parse', 'HEAD'], { encoding: 'utf8' })
  return r.status === 0 ? r.stdout.trim() : 'unknown'
}

function detectGitRoot(cwd) {
  const r = spawnSync('git', ['-C', cwd, 'rev-parse', '--show-toplevel'], { encoding: 'utf8' })
  return r.status === 0 ? r.stdout.trim() : 'unknown'
}

/** 可重跑命令：把全部口径参数回显，任何人复制即可复现同一数字 */
export function buildCommandString({ tags, roots, fileTypes, attributes, skipComments, baseline }) {
  const parts = ['node scripts/bz-census.mjs']
  for (const t of tags) parts.push(`--tag ${t}`)
  parts.push(`--root ${roots.join(',')}`)
  parts.push(`--file-types ${fileTypes.join(',')}`)
  if (attributes?.length) parts.push(`--attribute ${attributes.join(',')}`)
  if (skipComments) parts.push('--skip-comments')
  if (baseline) parts.push('--baseline')
  return parts.join(' ')
}

const KNOWN_LIMITS = [
  'perAttribute 计数为**下界**：未加引号的 `>` / `=>`、同类引号嵌套、`v-bind="obj"` 动态展开、`:props="{ checkStrictly: true }"` 式驼峰键均不计为属性',
  'instances 计数为**上界**（与旧 rg 口径同源）：注释与 <script> 文本里出现的 `<el-x>` 会被计入；需排除请显式传 --skip-comments 并在引用时改口径标注',
  '只匹配 kebab-case 开始标签：<ElTreeSelect>、<component is="el-tree-select">、运行时拼接标签名一律不计',
  '属性名原样输出不合并大小写；只统计开始标签范围，插槽内容与结束标签不计',
  '默认扫描根为 src（与台账登记口径一致）；showcase / html 等目录需显式 --root，否则数字不可与含 showcase 的口径对比',
]

export function runCensus(options = {}) {
  const cwd = options.cwd
  if (!cwd) throw new CensusError('runCensus: 缺少 cwd')
  const { tags, roots, fileTypes } = {
    tags: options.tags,
    roots: options.roots ?? [...DEFAULT_ROOTS],
    fileTypes: options.fileTypes ?? [...DEFAULT_FILE_TYPES],
  }
  if (!Array.isArray(tags) || tags.length === 0) throw new CensusError('runCensus: 缺少 tags')
  for (const t of tags) if (!isTagName(t)) throw new CensusError(`runCensus: 非法标签名 ${t}`)
  const attributes = Array.isArray(options.attributes) ? options.attributes : []
  const skipComments = Boolean(options.skipComments)

  const files = resolveSourceFiles({ cwd, roots, fileTypes })
  const docs = files.map((f) => ({ file: path.relative(cwd, f), text: fs.readFileSync(f, 'utf8') }))

  const payload = {
    tool: 'bz-census',
    toolVersion: CENSUS_TOOL_VERSION,
    scope: 'tag-scoped',
    measuredAt: options.measuredAt ?? new Date().toISOString(),
    gitSha: options.gitSha ?? detectGitSha(cwd),
    gitRoot: options.gitRoot ?? detectGitRoot(cwd),
    roots,
    fileTypes,
    skipComments,
    attributeFilter: attributes.length > 0 ? attributes : null,
    command:
      options.command ??
      buildCommandString({ tags, roots, fileTypes, attributes, skipComments, baseline: Boolean(options.baseline) }),
    countingPolicy: COUNTING_POLICY,
    authoritativeAttributeMap: 'perBaseName',
    knownLimits: KNOWN_LIMITS,
    scannedFiles: docs.length,
    tags: {},
  }
  for (const tag of tags) {
    payload.tags[tag] = censusDocs(docs, tag, { attributes, skipComments })
  }
  if (options.baseline) {
    const declared = readBaselineDeclared(cwd, typeof options.baseline === 'string' ? options.baseline : undefined)
    const byTag = new Map(declared.entries.map((e) => [e.epTag, e]))
    payload.baseline = {
      path: declared.path,
      note: '只读对照；台账订正由主会话单点写入，本工具不回写 migration-baseline.ts',
      compare: tags.map((tag) => {
        const hit = byTag.get(tag)
        const measured = payload.tags[tag]
        return {
          epTag: tag,
          declared: hit ? { instances: hit.instances, files: hit.files } : null,
          measured: { instances: measured.instances, files: measured.files },
          instancesDelta: hit ? measured.instances - hit.instances : null,
          filesDelta: hit ? measured.files - hit.files : null,
          declaredMissing: !hit,
        }
      }),
    }
  }
  return payload
}

const USAGE = `bz-census · EP→BZ 迁移普查（限定标签口径，零依赖）

用法：
  node scripts/bz-census.mjs --tag <epTag>[,<epTag>...] [选项]

选项：
  --tag <name>          必填，可重复或逗号分隔。EP 标签名（kebab，含 el- 前缀）
  --root <dir>          扫描根，可重复；默认 src（与台账登记口径一致）
  --file-types <a,b>    显式扩展名集合，默认 vue,ts,tsx；禁止无界 glob
  --attribute <name>    属性白名单，可重复；名单内属性即使 0 也显式输出
  --out <path>          JSON 落盘路径；缺省打到 stdout
  --baseline              附带与 src/design-system/migration-baseline.ts 登记值的对照
                          （只读对照，工具绝不回写台账；订正由主会话单点写入）
  --skip-comments       排除 HTML 注释内的标签（会改变口径，引用时须标注）
  -h, --help            显示本帮助

退出码：0 成功 / 1 参数错误或扫描根不存在
已知测不准边界见文件头注释，引用数字时必须连同 knownLimits 一起引用。
`

const isMain =
  process.argv[1] && path.resolve(process.argv[1]) === path.resolve(fileURLToPath(import.meta.url))

if (isMain) {
  try {
    const argv = process.argv.slice(2)
    const args = parseCliArgs(argv)
    if (args.help) {
      console.log(USAGE)
      process.exitCode = 0
    } else {
      const cwd = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
      const payload = runCensus({ cwd, ...args })
      const json = `${JSON.stringify(payload, null, 2)}\n`
      if (args.out) {
        fs.mkdirSync(path.dirname(path.resolve(cwd, args.out)), { recursive: true })
        fs.writeFileSync(path.resolve(cwd, args.out), json)
        console.error(`bz-census: 写入 ${args.out}（scannedFiles=${payload.scannedFiles}, gitSha=${payload.gitSha}）`)
      } else {
        process.stdout.write(json)
      }
      process.exitCode = 0
    }
  } catch (err) {
    const msg = err instanceof CensusError ? err.message : `bz-census 运行失败：${err?.stack ?? err}`
    console.error(`error: ${msg}`)
    if (err instanceof CensusError) console.error('提示：node scripts/bz-census.mjs --help 查看用法')
    process.exitCode = 1
  }
}
