/**
 * V1-CONTRACT-03 审计 → 最小补丁 · 契约复核（可执行）
 * ---------------------------------------------------------------------
 * 为什么要有这个文件：审计页对 `V1-CONTRACT-03-SOURCE-AUDIT.zip` 的四条结论里，
 * 有的成立（business 缺三档局部密度）、有的基于旧树（da377a35 的 BzButton type+size、
 * 63 处调用点）。口头对账不能被门禁复算，所以把「结论 ↔ 补丁」逐条写成断言：
 *   A. business 三档局部密度：补在 density.scss 而非新建 patch 文件，值可复算；
 *   B. DataTable 重试区：恰好 1 处密度边界，落在不生成盒子的作用域容器上；
 *   C. BzPopover：受控 prop 叫 modelValue（`open` 只作事件）、零 size/density、
 *      非模态但必须有 teleport/aria/外部点击/Esc；
 *   D. 入口一致性：`tests/*-adapter-*.test.mjs` 这类落点在本仓不会被任何门禁执行。
 *
 * 真实执行入口：`npm run test:bz` → `node --test tests/bz/*.test.ts`
 * （仓内不存在 `tests/*-adapter-*.test.mjs`，断言 D 会把它钉住）
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { join } from 'node:path'
import {
  BORY_UI_ROOT,
  DS_ROOT,
  allTokenDecls,
  parseTokenFile,
  readTokenFile,
  refsOf,
} from './helpers.ts'

/* ------------------------------------------------------------------ 解析工具 */

const ALL_DECLS = allTokenDecls()

/** 取该名首个声明（与 token-graph 的字典口径一致），并递归解析到字面值 */
function resolveToken(name: string, depth = 0): string | null {
  if (depth > 12) return null
  const decl = ALL_DECLS.find((d) => d.name === name)
  if (!decl) return null
  const refs = refsOf(decl.value)
  if (refs.length === 0) return decl.value
  return resolveToken(refs[0].toLowerCase(), depth + 1)
}

/** 抽出 density.scss 中某个密度档的声明集合 */
function densityBlock(density: string): Map<string, string> {
  const out = new Map<string, string>()
  for (const d of parseTokenFile('tokens/density.scss', 'density')) {
    if (d.selector.includes(`'${density}'`)) out.set(d.name, d.value)
  }
  return out
}

const readSrc = (rel: string): string => readFileSync(join(BORY_UI_ROOT, rel), 'utf8')

/* ---------------------------------------- A. business 三档局部密度（审计 FAIL 项） */

const BIZ_TIERS = {
  compact: { '--bz-biz-form-gap': '8px', '--bz-biz-filter-gap': '4px', '--bz-biz-page-pad': '12px' },
  standard: { '--bz-biz-form-gap': '12px', '--bz-biz-filter-gap': '8px', '--bz-biz-page-pad': '16px' },
  comfortable: { '--bz-biz-form-gap': '16px', '--bz-biz-filter-gap': '12px', '--bz-biz-page-pad': '24px' },
} as const

describe('A · business 局部密度三档（审计 FAIL 项）', () => {
  it('三档各自声明 form-gap / filter-gap / page-pad 且逐值精确', () => {
    for (const [density, expected] of Object.entries(BIZ_TIERS)) {
      const block = densityBlock(density)
      for (const [name, value] of Object.entries(expected)) {
        assert.equal(block.get(name), value, `[${density}] ${name} 期望 ${value}，实际 ${block.get(name)}`)
      }
    }
  })

  it('三档值均为字面量（density 层禁止 var() 引用）', () => {
    const text = readTokenFile('tokens/density.scss')
    for (const line of text.split('\n')) {
      if (!/--bz-biz-/.test(line)) continue
      assert.equal(/var\(/.test(line), false, `density 层 biz 令牌出现 var()：${line.trim()}`)
    }
  })

  it('standard 档等于 business.scss 的现值（切档不静默改版）', () => {
    const business = parseTokenFile('tokens/business.scss', 'business')
    const pairs = [
      ['--bz-biz-form-gap', '--bz-space-gap-base'],
      ['--bz-biz-filter-gap', '--bz-space-gap-tight'],
      ['--bz-biz-page-pad', '--bz-space-page-pad'],
    ] as const
    for (const [biz, space] of pairs) {
      const decl = business.find((d) => d.name === biz)
      assert.ok(decl, `business.scss 缺少 ${biz}`)
      assert.deepEqual(refsOf(decl.value), [space], `${biz} 应引用 ${space}`)
      const resolved = resolveToken(space)
      assert.equal(
        densityBlock('standard').get(biz),
        resolved,
        `standard 档 ${biz} 必须等于 business 现值 ${resolved}`,
      )
    }
  })

  it('不存在第二套密度来源文件（audit 页给的 business-density-patch.scss 不得回潮）', () => {
    assert.equal(existsSync(join(DS_ROOT, 'styles/business-density-patch.scss')), false)
    assert.equal(existsSync(join(BORY_UI_ROOT, 'src/styles/business-density-patch.scss')), false)
    // biz 令牌的密度覆盖只允许出现在 density.scss 的属性选择器里
    for (const f of ['tokens/business.scss', 'tokens/components.scss', 'tokens/semantic.scss']) {
      const text = readTokenFile(f)
      assert.equal(
        /\[data-bz-density[^\]]*\][\s\S]{0,200}--bz-biz-/.test(text),
        false,
        `${f} 出现了 biz 令牌的密度选择器覆盖（应只在 density.scss）`,
      )
    }
  })
})

/* ------------------------------------------ B. ErpDataTable 重试区局部 compact */

describe('B · ErpDataTable 错误重试区（局部密度作用域）', () => {
  const REL = 'src/components/BzErp/ErpDataTable/ErpDataTable.vue'
  const raw = readSrc(REL)

  it('源内恰好 1 处 data-bz-density，且挂在 retry 作用域容器上', () => {
    assert.equal(raw.match(/data-bz-density/g)?.length ?? 0, 1)
    const line = raw.split('\n').find((l) => l.includes('data-bz-density')) ?? ''
    assert.match(line, /class="bz-erp-data-table__retry"/)
    assert.match(line, /data-bz-density="compact"/)
    assert.equal(/<BzButton/.test(line), false, '密度属性不应再标在 BzButton 自身')
  })

  it('作用域容器不生成盒子（display: contents），避免包一层改变布局', () => {
    assert.match(raw, /\.bz-erp-data-table__retry\s*\{\s*display:\s*contents;?\s*\}/)
  })

  it('表格 / 分页 / 筛选 / 上传等共享容器均未被写入密度属性', () => {
    const others = [
      'src/components/BzErp/ErpPagination/ErpPagination.vue',
      'src/components/BzErp/ErpQueryPanel/ErpQueryPanel.vue',
      'src/components/BzErp/ErpUpload/ErpUpload.vue',
    ]
    for (const rel of others) {
      assert.equal(readSrc(rel).includes('data-bz-density'), false, `${rel} 出现 data-bz-density`)
    }
  })

  it('retry 作用域类已登记到 selector-registry（CSS 有产出就必须登记）', () => {
    const registry = readSrc('src/design-system/selector-registry.ts')
    assert.equal(registry.includes("'bz-erp-data-table__retry'"), true)
  })
})

/* ----------------------------------------------------- C. BzPopover 契约面 */

describe('C · BzPopover（T-15 / S2-7）', () => {
  const DIR = join(BORY_UI_ROOT, 'src/components/Bz/BzPopover')
  const TYPES = readSrc('src/components/Bz/BzPopover/BzPopover.types.ts')
  const VUE = readSrc('src/components/Bz/BzPopover/BzPopover.vue')

  it('落点在 src/components/Bz/（src/bz/ 会同时逃出三道门禁，必须是空）', () => {
    assert.equal(existsSync(join(BORY_UI_ROOT, 'src/bz')), false, 'src/bz/ 不得存在')
    assert.equal(existsSync(join(DIR, 'BzPopover.vue')), true)
    assert.equal(existsSync(join(DIR, 'index.ts')), true)
  })

  it('受控 prop 为 modelValue（与 BzDialog 一致）；open 只作事件', () => {
    assert.match(TYPES, /modelValue\?: boolean/)
    assert.equal(/^\s*open\?:/m.test(TYPES), false, '不应存在 open prop')
    // 事件契约已单源到 TYPES（2026-12-31 去重）：断言语义不变，落点改为契约所在文件
    assert.match(TYPES, /\(e: 'update:modelValue', value: boolean\)/)
    assert.match(TYPES, /\(e: 'open'\): void/)
    assert.equal(TYPES.includes("'update:open'"), false, 'update:open 已废弃，只保留 update:modelValue')
    assert.equal(VUE.includes("'update:open'"), false, 'update:open 已废弃，只保留 update:modelValue')
    assert.match(VUE, /defineEmits<BzPopoverEmits>\(\)/, 'BzPopover 必须引用契约接口，不得再内联事件字面量')
    assert.equal(/defineEmits<\{/.test(VUE), false, 'BzPopover 出现内联 defineEmits 副本')
  })

  it('零 size / 零 density prop（冻结口径 #10：局部密度只走祖先属性）', () => {
    assert.equal(/^\s*density\?:/m.test(TYPES), false)
    assert.equal(/^\s*size\?:/m.test(TYPES), false)
    assert.equal(/data-bz-density=/.test(VUE), false, '组件不得自建密度边界')
  })

  it('placement 四值，与 BzTooltip 冻结口径一致', () => {
    assert.match(TYPES, /BzFloatingPlacement/)
    const floating = readSrc('src/components/Bz/_internal/floating.ts')
    assert.match(floating, /export type BzFloatingPlacement = 'top' \| 'right' \| 'bottom' \| 'left'/)
  })

  it('非模态也要有 teleport / role=dialog / aria / 外部点击 / Esc', () => {
    assert.match(VUE, /<Teleport|teleport/i)
    assert.match(VUE, /role="dialog"/)
    assert.match(VUE, /aria-haspopup="dialog"/)
    assert.match(VUE, /:aria-expanded="isOpen"/)
    assert.match(VUE, /:aria-controls="panelId"/)
    assert.match(VUE, /addEventListener\('pointerdown'/)
    assert.match(VUE, /'Escape'/)
    // 非模态边界：不得引入焦点陷阱 / 滚动锁（那是 BzDialog 的职责）
    assert.equal(/focus-trap|inert-guard|dialog-stack/.test(VUE), false, 'Popover 不得复用/重造模态基础设施')
  })
})

/* ------------------------------------------------------- D. 执行入口一致性 */

describe('D · 门禁执行入口（对齐审计页给错的命令）', () => {
  const pkg = JSON.parse(readSrc('package.json').replace(/^\uFEFF/, '')) as {
    scripts: Record<string, string>
  }

  it('test:bz 真实执行 tests/bz/*.test.ts（node --test 需要 glob）', () => {
    assert.match(pkg.scripts['test:bz'], /node --test tests\/bz\/\*\.test\.ts/)
  })

  it('不存在 *-adapter-*.test.mjs（该落点不会被任何门禁执行）', () => {
    const found: string[] = []
    for (const rel of ['tests', 'tests/bz', 'tests/component']) {
      const dir = join(BORY_UI_ROOT, rel)
      if (!existsSync(dir)) continue
      for (const entry of readdirSync(dir)) {
        if (/adapter.*\.test\.mjs$/.test(entry)) found.push(`${rel}/${entry}`)
      }
    }
    assert.deepEqual(found, [], `这些 .mjs 契约测试没有执行者：${found.join(', ')}`)
  })
})

/* ------------------------------------------- E. 缺口自检脚本（能跑，且能红） */

describe('E · scripts/check-v1-contract-gaps.mjs', () => {
  const script = join(BORY_UI_ROOT, 'scripts/check-v1-contract-gaps.mjs')

  it('脚本存在且已挂进 test:bz（否则又是一个没人执行的孤儿）', () => {
    assert.equal(existsSync(script), true)
    const pkg = JSON.parse(readSrc('package.json').replace(/^\uFEFF/, '')) as { scripts: Record<string, string> }
    assert.match(pkg.scripts['test:bz'], /check-v1-contract-gaps\.mjs/)
    assert.equal(pkg.scripts['check:gaps'], 'node scripts/check-v1-contract-gaps.mjs')
  })

  it('在当前树上 5 项全过、退出码 0', () => {
    const out = execFileSync(process.execPath, ['scripts/check-v1-contract-gaps.mjs'], {
      cwd: BORY_UI_ROOT,
      encoding: 'utf8',
    })
    assert.match(out, /checks=5 pass=5 fail=0/)
    assert.equal((out.match(/\[PASS\]/g) ?? []).length, 5)
    assert.equal(/\[SKIP\]/.test(out), false, '缺口检查不得有 SKIP 语义')
  })
})

/* ---------------------------------- F. 调用点盘点脚本（只读，数字要对得上） */

describe('F · scripts/audit-bz-button-callsites.mjs', () => {
  it('盘点覆盖 showcase、零旧属性、未显式 variant 落在 ShowcaseApp', () => {
    const json = execFileSync(process.execPath, ['scripts/audit-bz-button-callsites.mjs', '--json'], {
      cwd: BORY_UI_ROOT,
      encoding: 'utf8',
    })
    const data = JSON.parse(json) as {
      totals: { tags: number; implicit: number; legacyType: number; legacySize: number; files: number }
      implicit: Array<{ file: string; line: number }>
    }
    // 标签总量只做下限约束，避免把"删了 Showcase"当成盘点退化
    assert.ok(data.totals.tags >= 40, `标签数异常：${data.totals.tags}`)
    assert.equal(data.totals.legacyType, 0, '仍存在旧 type=')
    assert.equal(data.totals.legacySize, 0, '仍存在旧 size=')
    // src/ 口径会漏掉 showcase：这里必须能看到它，否则就是审计页那版脚本
    assert.ok(
      data.implicit.some((r) => r.file.startsWith('showcase/')),
      `未显式 variant 未覆盖 showcase：${JSON.stringify(data.implicit.slice(0, 3))}`,
    )
    assert.equal(data.implicit.length, data.totals.implicit)
  })
})
