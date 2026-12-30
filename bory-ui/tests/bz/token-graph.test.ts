/**
 * BZ-01 Token Core · 图结构测试
 * 覆盖：引用可解析、无环、层级单向、字典与实现同步、禁用符号零出现、字面值收敛
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import {
  DS_ROOT,
  TOKEN_FILES,
  allTokenDecls,
  bzSourceFiles,
  readDsFile,
  readTokenFile,
  refsOf,
} from './helpers.ts'
import { BZ_TOKEN_DICTIONARY, BZ_TOKEN_TOTAL } from '../../src/design-system/tokens/dictionary.ts'

const decls = allTokenDecls()

/** name → 声明集合（同名可在多档/多主题重复出现） */
const byName = new Map<string, typeof decls>()
for (const d of decls) {
  const list = byName.get(d.name) ?? []
  list.push(d)
  byName.set(d.name, list)
}

describe('BZ Token · 结构完整性', () => {
  it('令牌目录下所有声明 --bz-* 的文件都已在 TOKEN_FILES 登记', () => {
    // 防「假绿」：跨层检查只解析 TOKEN_FILES，新增一个 tokens/form.scss 不在清单里就永远不会被检查
    const declared = new Set<string>(TOKEN_FILES.map((f) => f.rel))
    const unregistered: string[] = []
    const walk = (rel: string): void => {
      for (const entry of readdirSync(join(DS_ROOT, rel), { withFileTypes: true })) {
        const child = rel ? `${rel}/${entry.name}` : entry.name
        if (entry.isDirectory()) walk(child)
        else if (
          entry.name.endsWith('.scss') &&
          !declared.has(child) &&
          /^\s*--bz-[a-z0-9-]+\s*:/im.test(readFileSync(join(DS_ROOT, child), 'utf8'))
        ) {
          unregistered.push(child)
        }
      }
    }
    walk('tokens')
    walk('themes')
    assert.deepEqual(
      unregistered,
      [],
      `未登记的令牌文件（其声明不会进入跨层/无环/字典校验）：${unregistered.join(', ')}`,
    )
  })

  it('令牌名唯一且全部带 --bz- 前缀', () => {
    for (const name of byName.keys()) {
      assert.match(name, /^--bz-[a-z0-9-]+$/, `非法令牌名：${name}`)
    }
    assert.ok(byName.size > 100, `令牌数量异常：${byName.size}`)
  })

  it('每个令牌至少有非空值', () => {
    for (const d of decls) assert.ok(d.value.length > 0, `${d.name} 值为空`)
  })

  it('所有 var(--bz-*) 引用都能解析到已声明的令牌（无悬挂引用）', () => {
    const dangling: string[] = []
    for (const d of decls) {
      for (const ref of refsOf(d.value)) {
        if (!byName.has(ref)) dangling.push(`${d.file}: ${d.name} → ${ref}`)
      }
    }
    assert.deepEqual(dangling, [], `存在悬挂引用：\n${dangling.join('\n')}`)
  })

  it('令牌之间不存在循环引用', () => {
    const edges = new Map<string, string[]>()
    for (const [name, list] of byName) {
      const refs = list.flatMap((d) => refsOf(d.value))
      edges.set(name, Array.from(new Set(refs)))
    }
    const visiting = new Set<string>()
    const done = new Set<string>()
    const cycles: string[] = []

    const dfs = (node: string, path: string[]) => {
      if (done.has(node)) return
      if (visiting.has(node)) {
        cycles.push([...path.slice(path.indexOf(node)), node].join(' → '))
        return
      }
      visiting.add(node)
      for (const next of edges.get(node) ?? []) {
        if (edges.has(next)) dfs(next, [...path, node])
      }
      visiting.delete(node)
      done.add(node)
    }

    for (const name of edges.keys()) dfs(name, [])
    assert.deepEqual(cycles, [], `存在循环引用：\n${cycles.join('\n')}`)
  })
})

describe('BZ Token · 层级单向依赖', () => {
  const layerOf = (name: string): string =>
    (byName.get(name)?.[0].layer as string | undefined) ?? 'unknown'

  it('Primitive（ref 层）必须自洽：不引用任何其他 BZ 令牌', () => {
    for (const d of byName.get('--bz-ref-color-blue-600') ?? []) {
      assert.deepEqual(refsOf(d.value), [])
    }
    const offenders = decls
      .filter((d) => d.layer === 'ref' && refsOf(d.value).length > 0)
      .map((d) => `${d.name} → ${refsOf(d.value).join(',')}`)
    assert.deepEqual(offenders, [], `ref 层出现引用：${offenders.join('; ')}`)
  })

  it('Semantic 只引用 ref 层', () => {
    const bad = decls
      .filter((d) => d.layer === 'semantic')
      .flatMap((d) => refsOf(d.value).filter((r) => layerOf(r) !== 'ref').map((r) => `${d.name} → ${r}(${layerOf(r)})`))
    assert.deepEqual(bad, [], `semantic 跨层引用：${bad.join('; ')}`)
  })

  it('Component 只允许依赖 Semantic / Theme / Density / Component（BZ-R01 分层规则）', () => {
    const allowed = new Set(['semantic', 'theme', 'density', 'component'])
    const bad = decls
      .filter((d) => d.layer === 'component')
      .flatMap((d) => refsOf(d.value).filter((r) => !allowed.has(layerOf(r))).map((r) => `${d.name} → ${r}(${layerOf(r)})`))
    assert.deepEqual(bad, [], `component 越层引用：${bad.join('; ')}`)
  })

  it('Business 只允许依赖 Semantic / Theme / Component / Business', () => {
    const allowed = new Set(['semantic', 'theme', 'component', 'business'])
    const bad = decls
      .filter((d) => d.layer === 'business')
      .flatMap((d) => refsOf(d.value).filter((r) => !allowed.has(layerOf(r))).map((r) => `${d.name} → ${r}(${layerOf(r)})`))
    assert.deepEqual(bad, [], `business 越层引用：${bad.join('; ')}`)
  })

  it('Density 不依赖任何层，Theme 只依赖 Primitive（禁止反向依赖）', () => {
    const densityRefs = decls.filter((d) => d.layer === 'density').flatMap((d) => refsOf(d.value))
    assert.deepEqual(densityRefs, [], `density 出现引用：${densityRefs.join(',')}`)

    const themeBad = decls
      .filter((d) => d.layer === 'theme')
      .flatMap((d) => refsOf(d.value).filter((r) => layerOf(r) !== 'ref').map((r) => `${d.name} → ${r}(${layerOf(r)})`))
    assert.deepEqual(themeBad, [], `theme 反向依赖：${themeBad.join('; ')}`)
  })

  it('Theme（Light）只引用调色板 ref', () => {
    const bad = decls
      .filter((d) => d.layer === 'theme')
      .flatMap((d) => refsOf(d.value).filter((r) => !/^--bz-ref-color-/.test(r)))
    assert.deepEqual(bad, [], `theme 引用了非调色板令牌：${bad.join('; ')}`)
  })
})

describe('BZ Token · 字典与实现同步', () => {
  it('字典条目数等于实现解析出的令牌数', () => {
    assert.equal(BZ_TOKEN_TOTAL, BZ_TOKEN_DICTIONARY.length)
    assert.equal(BZ_TOKEN_DICTIONARY.length, byName.size)
  })

  it('字典逐条与 scss 一致（name / layer / references）', () => {
    const dict = new Map(BZ_TOKEN_DICTIONARY.map((t) => [t.name, t]))
    assert.equal(dict.size, BZ_TOKEN_DICTIONARY.length, '字典存在重复条目')
    for (const [name, list] of byName) {
      const entry = dict.get(name)
      assert.ok(entry, `字典缺少 ${name}`)
      assert.equal(entry.layer, list[0].layer, `${name} 层级不一致`)
      const expected = Array.from(new Set(list.flatMap((d) => refsOf(d.value)))).sort()
      assert.deepEqual([...entry.references].sort(), expected, `${name} 引用不一致`)
    }
  })
})

describe('BZ 隔离 · 禁用符号与字面值', () => {
  it('BZ 源文件不含 --el- / .el- / --bory-', () => {
    const offenders: string[] = []
    for (const rel of bzSourceFiles()) {
      const text = readDsFile(rel)
        .replace(/\/\*[\s\S]*?\*\//g, '')
        .replace(/^\s*\/\/.*$/gm, '')
        .replace(/\/\/.*$/gm, '')
      for (const pattern of ['--el-', '.el-', '--bory-', 'element-plus']) {
        if (text.includes(pattern)) offenders.push(`${rel} 含 ${pattern}`)
      }
    }
    assert.deepEqual(offenders, [], offenders.join('\n'))
  })

  it('十六进制字面值只允许出现在 primitives.scss，主题文件必须全部走引用', () => {
    for (const f of TOKEN_FILES) {
      const text = readTokenFile(f.rel)
      const hasHex = /#[0-9a-f]{3,8}\b/i.test(text)
      if (f.rel === 'tokens/primitives.scss') {
        assert.ok(hasHex, `${f.rel} 应包含调色板字面值`)
      } else {
        assert.equal(hasHex, false, `${f.rel} 出现十六进制字面值，应改为引用 ref 层`)
      }
    }
  })

  it('rgba 字面值同样收敛在 primitives.scss 与 themes/light.scss', () => {
    for (const f of TOKEN_FILES) {
      const text = readTokenFile(f.rel)
      const hasRgba = /rgba\(/.test(text)
      const allowed = f.rel === 'tokens/primitives.scss' || f.rel === 'themes/light.scss'
      assert.equal(hasRgba, allowed, `${f.rel} rgba 字面值出现位置不合规`)
    }
  })
})
