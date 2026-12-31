/**
 * V1-CONTRACT · 局部密度「单一来源」契约
 * ---------------------------------------------------------------------------
 * 为什么需要这份测试：审计页连续几轮都在要求「给 business.scss 补三档 biz 间距」，
 * 而三档值早在 tokens/density.scss 里（compact 8 / standard 12 / comfortable 16），
 * business 层只持有 var() 别名。按审计页落一份到别处 → 同一个令牌两套声明源，
 * 而级联谁赢取决于 @use 顺序，肉眼看不出来。本文件把「谁该声明、谁不该声明、
 * 谁必须后写」固化成断言，任何一侧被人「顺手补齐」都会红。
 *
 * 落点在 tests/bz/*.test.ts（node:test 唯一真实入口），不是 tests/*-adapter-*.test.mjs
 * —— 后者没有任何 glob 会收集，属于死测试。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync, existsSync, statSync } from 'node:fs'
import { join, relative } from 'node:path'
import { BORY_UI_ROOT, DS_ROOT, allTokenDecls, readTokenFile, readDsFile, refsOf } from './helpers.ts'

const BIZ_GAP_TOKENS = ['--bz-biz-form-gap', '--bz-biz-filter-gap', '--bz-biz-page-pad'] as const
const EXPECTED_VALUE: Record<string, Record<string, string>> = {
  compact: { '--bz-biz-form-gap': '8px', '--bz-biz-filter-gap': '4px', '--bz-biz-page-pad': '12px' },
  standard: { '--bz-biz-form-gap': '12px', '--bz-biz-filter-gap': '8px', '--bz-biz-page-pad': '16px' },
  comfortable: { '--bz-biz-form-gap': '16px', '--bz-biz-filter-gap': '12px', '--bz-biz-page-pad': '24px' },
}

/** 扫 src/ 与 showcase/ 下所有 scss，返回「令牌声明点」 */
function collectGapDeclarations(): { file: string; line: number; token: string; value: string }[] {
  const out: { file: string; line: number; token: string; value: string }[] = []
  const walk = (dir: string): void => {
    if (!existsSync(dir)) return
    for (const entry of readdirSync(dir)) {
      if (entry === 'node_modules' || entry === 'dist' || entry.startsWith('.')) continue
      const full = join(dir, entry)
      if (statSync(full).isDirectory()) walk(full)
      else if (entry.endsWith('.scss')) {
        const rel = relative(BORY_UI_ROOT, full)
        readFileSync(full, 'utf8')
          .split('\n')
          .forEach((raw, i) => {
            const line = raw.replace(/\/\/.*$/, '')
            const m = /^\s*(--bz-biz-(?:form-gap|filter-gap|page-pad))\s*:\s*([^;]+);/.exec(line)
            if (m) out.push({ file: rel, line: i + 1, token: m[1], value: m[2].trim() })
          })
      }
    }
  }
  walk(join(BORY_UI_ROOT, 'src'))
  walk(join(BORY_UI_ROOT, 'showcase'))
  return out
}

describe('局部密度 · 单一来源', () => {
  it('三个 biz 间距令牌全仓只有 12 处声明，且只落在 density + business 两个文件', () => {
    const decls = collectGapDeclarations()
    const files = [...new Set(decls.map((d) => d.file))].sort()
    assert.deepEqual(
      files,
      ['src/design-system/tokens/business.scss', 'src/design-system/tokens/density.scss'],
      `出现了第三个声明源：${files.join(', ')}`,
    )
    assert.equal(decls.length, 12, `声明点应为 3 令牌 × (3 档 + 1 别名) = 12，实际 ${decls.length}`)
  })

  it('src/styles/ 不存在（审计页指定的落点在本仓是空路径，落进去即无人 import 的死文件）', () => {
    assert.equal(existsSync(join(BORY_UI_ROOT, 'src/styles')), false)
  })

  it('density 层是字面值三档，business 层只能是 var() 别名', () => {
    const density = readTokenFile('tokens/density.scss')
    for (const [tier, tokens] of Object.entries(EXPECTED_VALUE)) {
      const start = density.indexOf(`[data-bz-density='${tier}']`)
      assert.notEqual(start, -1, `density.scss 缺少 ${tier} 档`)
      const block = density.slice(start, density.indexOf('}', start))
      for (const token of BIZ_GAP_TOKENS) {
        const m = new RegExp(`${token}\\s*:\\s*([^;]+);`).exec(block)
        assert.ok(m, `[${tier}] 缺 ${token}`)
        assert.equal(m![1].trim(), tokens[token], `[${tier}] ${token} 应为 ${tokens[token]}`)
      }
    }

    const business = readTokenFile('tokens/business.scss')
    assert.equal(/\[data-bz-density/.test(business), false, 'business 层出现了密度选择器')
    for (const token of BIZ_GAP_TOKENS) {
      assert.match(
        business,
        new RegExp(`${token}\\s*:\\s*var\\(--bz-space-[a-z-]+\\);`),
        `business 层的 ${token} 不是 var() 别名`,
      )
    }
  })

  it('级联顺序：density.scss 必须在 business.scss 之后被 @use', () => {
    // :root 与 [data-bz-density='x'] 同为 0-1-0，顺序颠倒 → 三档被 :root 别名整体盖掉，
    // 而且不报错、不改变任何测试结果，只有像素会变（静默失败）。
    const lines = readDsFile('tokens/index.scss').split('\n')
    const iBiz = lines.findIndex((l) => /@use\s+'\.\/business\.scss'/.test(l))
    const iDen = lines.findIndex((l) => /@use\s+'\.\/density\.scss'/.test(l))
    assert.ok(iBiz !== -1 && iDen !== -1, 'tokens/index.scss 缺少 business/density 的 @use')
    assert.ok(
      iDen > iBiz,
      `density.scss 在第 ${iDen + 1} 行、business.scss 在第 ${iBiz + 1} 行：密度必须后写才生效`,
    )
  })
})

describe('BzInput · 密度只继承，不自建', () => {
  it('props 不接受 density / size（冻结口径 #10）', () => {
    const types = readFileSync(join(BORY_UI_ROOT, 'src/components/Bz/BzInput/BzInput.types.ts'), 'utf8')
    assert.equal(/(^|[^a-zA-Z])density\??\s*:/.test(types.replace(/\/\*[\s\S]*?\*\//g, '')), false, 'BzInput 出现了 density prop')
    assert.equal(/(^|[^a-zA-Z])size\??\s*:/.test(types.replace(/\/\*[\s\S]*?\*\//g, '')), false, 'BzInput 出现了 size prop')
  })

  it('控件高度只吃 --bz-comp-control-height', () => {
    const vue = readFileSync(join(BORY_UI_ROOT, 'src/components/Bz/BzInput/BzInput.vue'), 'utf8')
    assert.match(vue, /height:\s*var\(--bz-comp-control-height\)/, 'BzInput 高度未走控件令牌')
    assert.equal(/data-bz-density/.test(vue), false, 'BzInput 自己写了密度属性')
  })
})

describe('令牌目录与测试落点自洽', () => {
  it('design-system/tokens 下五个层文件齐备', () => {
    for (const rel of ['primitives', 'semantic', 'components', 'business', 'density']) {
      assert.ok(existsSync(join(DS_ROOT, 'tokens', `${rel}.scss`)), `缺少 tokens/${rel}.scss`)
    }
  })
})

/**
 * density.scss 的 standard 档里写着一条注释：「standard 档必须与 business.scss :root 现值一致
 * （8/12/16），否则切档会静默改版」。注释不是门禁 —— 2026-12-31 实测该不变量此前无任何断言保护：
 * 把 business 的别名换成别的 --bz-space-*，或改掉 semantic 的引用，全部既有测试仍然全绿，
 * 而「根节点未声明密度」时的表单留白会整体跳档（像素变化、不报错）。
 * 因此把别名解析后的像素值算出来，跟 standard 档逐值比对。
 */
describe('局部密度 · business 别名必须解析到 standard 档的像素值', () => {
  /** 把 token 的 :root 声明解析成像素数（var 链递归；解析不出 px 一律返回 null） */
  function resolvePx(name: string, seen: Set<string> = new Set()): number | null {
    assert.equal(seen.has(name), false, `解析 var() 链时出现环：${name}`)
    seen.add(name)
    const decls = allTokenDecls().filter((d) => d.name === name && /:root/.test(d.selector))
    assert.equal(decls.length, 1, `${name} 在 :root 下应恰好一条声明，实际 ${decls.length} 条`)
    const value = decls[0].value
    const literal = /^(-?\d+(?:\.\d+)?)px$/.exec(value)
    if (literal) return Number(literal[1])
    const refs = refsOf(value)
    if (refs.length !== 1) return null
    return resolvePx(refs[0], seen)
  }

  it('三个 biz 间距令牌的 var() 别名解析后 === standard 档字面值', () => {
    for (const token of BIZ_GAP_TOKENS) {
      const resolved = resolvePx(token)
      const expected = EXPECTED_VALUE.standard[token]
      assert.notEqual(resolved, null, `${token} 的 var() 链解析不出像素值，无法与 standard 档比对`)
      assert.equal(
        `${resolved}px`,
        expected,
        `${token} 的 :root 别名与 standard 档不一致 —— 根节点未声明密度时会静默改版（未初始化视觉 = ${resolved}px，standard = ${expected}）`,
      )
    }
  })

  it('standard 块的字面值同样逐值等于别名解析值（防 EXPECTED_VALUE 与 scss 脱钩）', () => {
    const density = readTokenFile('tokens/density.scss')
    const start = density.indexOf("[data-bz-density='standard']")
    assert.notEqual(start, -1, 'density.scss 缺少 standard 档')
    const block = density.slice(start, density.indexOf('}', start))
    for (const token of BIZ_GAP_TOKENS) {
      const aliasPx = resolvePx(token)
      assert.notEqual(aliasPx, null, `${token} 别名不可解析`)
      const m = new RegExp(`${token}\\s*:\\s*([^;]+);`).exec(block)
      assert.ok(m, `[standard] 缺 ${token}`)
      assert.equal(
        m![1].trim(),
        `${aliasPx}px`,
        `[standard] ${token}=${m![1].trim()} 与 business:root 别名解析值 ${aliasPx}px 不一致`,
      )
    }
  })
})
