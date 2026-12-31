/**
 * BZ · 密度消费面门禁
 *
 * 目的：把「三档密度到底兑现到哪一层」变成可复算的事实，而不是散文里的"已支持三档密度"。
 *
 * 为什么需要它：
 *   tokens/density.scss 声明了 12 个密度令牌，但一个令牌"被声明"不等于"被消费"。
 *   只有沿着 var() 引用链一路追到 src/components/** 或 src/design-system/styles/** 的真实 CSS 规则里，
 *   才算这个密度令牌真的影响了渲染。此前出现过 `--bz-density-font-size` 三档都定义了却零消费者的情况。
 *
 * 判据：
 *   A. 三档齐全且严格递增（compact < standard < comfortable），且存在未初始化态（state=missing）。
 *   B. 每个密度令牌必须登记在 baseline 里（新增令牌必须显式落盘，不允许静默上线）。
 *   C. baseline 与实测一致：终消费文件清单、计数都不许漂移（漂移=改渲染面，必须显式更新基线）。
 *   D. 零终消费的令牌必须出现在 DEAD_REGISTRY 并写明原因（禁止沉默死令牌）。
 *   E. DEAD_REGISTRY 里的令牌必须仍然是零消费（一旦被消费必须从登记表摘掉，防止"假死记录"）。
 *
 * 更新基线：BZ_UPDATE_DENSITY_BASELINE=1 node --test tests/bz/density-consumption.test.ts
 */
import { test } from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const HERE = path.dirname(fileURLToPath(import.meta.url))
const UI_ROOT = path.resolve(HERE, '../..')
const DENSITY_SCSS = path.join(UI_ROOT, 'src/design-system/tokens/density.scss')
const BASELINE_PATH = path.join(HERE, 'density-consumption-baseline.json')

const TIERS = ['compact', 'standard', 'comfortable'] as const

/** 零终消费令牌登记表：key = 令牌名，value = 为什么现在零消费 + 什么时候能消费 */
const DEAD_REGISTRY: Record<string, string> = {
  '--bz-density-control-height':
    '与 --bz-control-height 同值的副本；组件层只映射了 --bz-control-height（components.scss:17），该副本零引用。清理需与 04 Token 批次一起做，本批次只登记不删。',
  '--bz-density-table-row-height':
    '与 --bz-table-row-height 同值的副本，零引用。表格密度目前走"适配层 padding 覆盖"（B-2 锁定的 EditableTable:730），不是令牌驱动。',
  '--bz-density-font-size':
    '三档 12/13/14 已定义但零消费：控件字号走 --bz-comp-control-font-size（= --bz-font-size-base，13px 恒定）。'
    + '若接线会让 V8 采集的 fontSize 期望（capture-bz-button-v8.fixed.mjs FONT 按 size 固定 12/13/15）全红，属改冻结基线，需 R-h/V8 Rev.7 拍板，本批次不实施。',
  '--bz-density-state':
    '未初始化诊断走的是选择器 [data-bz-density] 的存在性判断（diagnostic.scss:8 + runtime），不是读这个令牌；Showcase 也未读。保留作为"可诊断状态"的语义出口，暂零消费。',
  '--bz-biz-form-gap': '业务留白别名，组件零引用（业务页仍用各自的字面 gap）；待页面迁移批次统一消费。',
  '--bz-biz-filter-gap': '同上（查询区专用留白），组件零引用。',
  '--bz-biz-page-pad': '同上（页面外留白），组件零引用。',
}

const DECL_RE = /^\s*(--bz-[a-z0-9-]+)\s*:/
const TOKEN_RE = /--bz-[a-z0-9-]+/g
const CONSUMER_PREFIXES = ['src/components/', 'src/design-system/styles/']

function walk(dir: string, out: string[] = []): string[] {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === 'node_modules' || entry.name.startsWith('.')) continue
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) walk(full, out)
    else out.push(full)
  }
  return out
}

interface Graph {
  /** 令牌 -> 它喂给了哪些令牌（声明行 `--bz-a: ... var(--bz-b)` 产生 b → a 的边） */
  feeds: Map<string, Set<string>>
  /** 令牌 -> 在 CSS 规则里被直接使用（无声明头）的文件 */
  terminals: Map<string, Set<string>>
}

/**
 * 只按"声明行"建边：`--bz-a: ... var(--bz-b) ...` 才是 b 喂给 a 的证据。
 * 不能按文件级共现建边——令牌文件里同屏出现上百个令牌，会造出完全二部图（实测把表格链误判成 31 个消费者）。
 */
function buildGraph(files: string[]): Graph {
  const feeds = new Map<string, Set<string>>()
  const terminals = new Map<string, Set<string>>()
  for (const file of files) {
    const rel = path.relative(UI_ROOT, file)
    const content = fs.readFileSync(file, 'utf8')
    for (const raw of content.split('\n')) {
      const line = raw.replace(/\/\/.*$/, '').replace(/\/\*[\s\S]*?\*\//g, '')
      const tokens = line.match(TOKEN_RE)
      if (!tokens) continue
      const decl = line.match(DECL_RE)?.[1]
      if (decl) {
        for (const token of tokens) {
          if (token === decl) continue
          let set = feeds.get(token)
          if (!set) feeds.set(token, (set = new Set()))
          set.add(decl)
        }
      } else {
        for (const token of tokens) {
          let set = terminals.get(token)
          if (!set) terminals.set(token, (set = new Set()))
          set.add(rel)
        }
      }
    }
  }
  return { feeds, terminals }
}

/** 沿引用链向上追（最多 4 跳），返回真实消费该令牌的组件/样式文件 */
function endConsumers(graph: Graph, token: string, depth = 4): string[] {
  const seen = new Set([token])
  let frontier = new Set([token])
  const hit = new Set<string>()
  for (let d = 0; d < depth; d += 1) {
    const next = new Set<string>()
    for (const current of frontier) {
      for (const file of graph.terminals.get(current) ?? []) {
        if (CONSUMER_PREFIXES.some((prefix) => file.startsWith(prefix))) hit.add(file)
      }
      for (const parent of graph.feeds.get(current) ?? []) {
        if (seen.has(parent)) continue
        seen.add(parent)
        next.add(parent)
      }
    }
    frontier = next
  }
  return [...hit].sort()
}

interface TierValues {
  [tier: string]: Record<string, string>
}

/** 解析 density.scss 的三档取值 + 未初始化态 */
function parseTiers(): { tiers: TierValues; missing: Record<string, string>; tokens: string[] } {
  const source = fs.readFileSync(DENSITY_SCSS, 'utf8')
  const tiers: TierValues = {}
  const missing: Record<string, string> = {}
  const tokens: string[] = []
  for (const tier of TIERS) {
    const block = source.match(new RegExp(`\\[data-bz-density='${tier}'\\]\\s*\\{([\\s\\S]*?)\\n\\}`))
    assert.ok(block, `density.scss 缺少 [data-bz-density='${tier}'] 档位`)
    const values: Record<string, string> = {}
    for (const line of block![1].split('\n')) {
      const m = line.match(/^\s*(--bz-[a-z0-9-]+)\s*:\s*([^;]+);/)
      if (!m) continue
      values[m[1]] = m[2].trim()
      if (!tokens.includes(m[1])) tokens.push(m[1])
    }
    tiers[tier] = values
  }
  const missingBlock = source.match(/:root:not\(\[data-bz-density\]\)\s*\{([\s\S]*?)\n\}/)
  assert.ok(missingBlock, 'density.scss 缺少未初始化态 :root:not([data-bz-density]) 块')
  for (const line of missingBlock![1].split('\n')) {
    const m = line.match(/^\s*(--bz-[a-z0-9-]+)\s*:\s*([^;]+);/)
    if (m) missing[m[1]] = m[2].trim()
  }
  return { tiers, missing, tokens: tokens.sort() }
}

const graphFiles = walk(path.join(UI_ROOT, 'src'))
  .concat(walk(path.join(UI_ROOT, 'showcase')))
  .filter((file) => /\.(vue|scss|ts)$/.test(file))
const graph = buildGraph(graphFiles)
const { tiers, missing, tokens } = parseTiers()

function consumersOf(token: string): string[] {
  return endConsumers(graph, token)
}

test('A. 三档齐全且严格递增，未初始化态存在', () => {
  const numeric = ['--bz-control-height', '--bz-table-row-height', '--bz-table-font-size', '--bz-density-gap']
  for (const token of numeric) {
    const values = TIERS.map((tier) => tiers[tier][token])
    for (const [i, value] of values.entries()) {
      assert.match(value ?? '', /^\d+px$/, `${token} 在 ${TIERS[i]} 档缺失或不是 px 值：${value}`)
    }
    const nums = values.map((value) => Number.parseFloat(value!))
    assert.ok(nums[0] < nums[1] && nums[1] < nums[2], `${token} 三档未严格递增：${nums.join(' / ')}`)
  }
  assert.equal(missing['--bz-density-state'], 'missing', '未初始化态必须把 --bz-density-state 标为 missing')
  // density-* 副本必须与本体同值：否则两套名字会悄悄发散成两个事实
  for (const tier of TIERS) {
    assert.equal(tiers[tier]['--bz-density-control-height'], tiers[tier]['--bz-control-height'], `${tier} 档 control-height 副本发散`)
    assert.equal(tiers[tier]['--bz-density-table-row-height'], tiers[tier]['--bz-table-row-height'], `${tier} 档 table-row-height 副本发散`)
    assert.equal(tiers[tier]['--bz-density-font-size'], tiers[tier]['--bz-table-font-size'], `${tier} 档 font-size 与表格字号发散`)
  }
})

test('B. 每个密度令牌都必须登记在消费基线里', () => {
  const baseline = JSON.parse(fs.readFileSync(BASELINE_PATH, 'utf8')) as {
    tokens: Record<string, { consumers: string[]; tierValues: string[] }>
  }
  const missingInBaseline = tokens.filter((token) => !baseline.tokens[token])
  assert.deepEqual(missingInBaseline, [], `新增密度令牌必须先更新基线：${missingInBaseline.join(', ')}`)
  const staleInBaseline = Object.keys(baseline.tokens).filter((token) => !tokens.includes(token))
  assert.deepEqual(staleInBaseline, [], `基线里存在已不存在的令牌：${staleInBaseline.join(', ')}`)
})

test('C. 实测消费面与基线一致（漂移即红，必须显式更新基线）', () => {
  if (process.env.BZ_UPDATE_DENSITY_BASELINE === '1') {
    const next = {
      note: 'BZ 密度令牌终消费基线：consumers = 真实消费该令牌的组件/样式文件；tierValues = 三档取值',
      tokens: Object.fromEntries(
        tokens.map((token) => [
          token,
          {
            tierValues: TIERS.map((tier) => tiers[tier][token] ?? null),
            consumers: consumersOf(token),
          },
        ]),
      ),
    }
    fs.writeFileSync(BASELINE_PATH, `${JSON.stringify(next, null, 2)}\n`)
    return
  }
  const baseline = JSON.parse(fs.readFileSync(BASELINE_PATH, 'utf8')) as {
    tokens: Record<string, { consumers: string[]; tierValues: string[] }>
  }
  const drift: string[] = []
  for (const token of tokens) {
    const expected = baseline.tokens[token]?.consumers ?? []
    const actual = consumersOf(token)
    if (expected.join('|') !== actual.join('|')) {
      drift.push(`${token}：基线 ${expected.length} 个 → 实测 ${actual.length} 个（${actual.slice(0, 3).join(', ') || '无'}）`)
    }
  }
  assert.deepEqual(drift, [], `密度消费面漂移：\n${drift.join('\n')}`)
})

test('D. 零终消费的令牌必须登记原因', () => {
  const unregistered = tokens.filter((token) => consumersOf(token).length === 0 && !DEAD_REGISTRY[token])
  assert.deepEqual(unregistered, [], `以下密度令牌零消费者且未登记原因：\n${unregistered.join('\n')}`)
})

test('E. 登记为死令牌的必须仍然零消费（被消费后要摘掉登记，防止假死记录）', () => {
  const revived = Object.keys(DEAD_REGISTRY).filter((token) => consumersOf(token).length > 0)
  assert.deepEqual(revived, [], `以下令牌已被消费，必须从 DEAD_REGISTRY 摘除：\n${revived.join('\n')}`)
})
