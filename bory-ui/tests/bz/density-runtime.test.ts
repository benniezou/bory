/**
 * BZ-04 Density Runtime · 行为测试（三档切换、无默认档、幂等、校验）
 */
import { describe, it, before, after } from 'node:test'
import assert from 'node:assert/strict'
import { installFakeDocument, readTokenFile } from './helpers.ts'
import {
  BZ_DENSITIES,
  BZ_DENSITY_ATTRIBUTE,
  BZ_DENSITY_DATASET_KEY,
} from '../../src/design-system/types/design-system.ts'
import {
  BZ_DENSITY_SCALE,
  clearBzDensity,
  getBzDensity,
  getBzDensityScale,
  resolveBzDensityFromElement,
  setBzDensity,
} from '../../src/design-system/runtime/density.ts'
import { applyBzAppearance, getBzSnapshot } from '../../src/design-system/runtime/index.ts'

let stub: ReturnType<typeof installFakeDocument>

before(() => {
  stub = installFakeDocument()
})

after(() => {
  stub.remove()
})

describe('BZ Density Runtime', () => {
  it('初始态没有密度（BZ 不写死默认档）', () => {
    assert.equal(getBzDensity(), null)
    assert.equal(getBzDensityScale(), null)
  })

  it('三档依次切换，每次写入正确属性值', () => {
    for (const density of BZ_DENSITIES) {
      assert.equal(setBzDensity(density), 'changed')
      assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], density)
      assert.equal(getBzDensity(), density)
      assert.deepEqual(getBzDensityScale(), BZ_DENSITY_SCALE[density])
    }
  })

  it('切换可反复往返，不残留上一档', () => {
    const order = ['comfortable', 'compact', 'standard', 'compact'] as const
    const seen: string[] = []
    for (const density of order) {
      setBzDensity(density)
      seen.push(String(getBzDensity()))
    }
    assert.deepEqual(seen, [...order])
  })

  it('重复设置同一档为 unchanged（幂等）', () => {
    setBzDensity('standard')
    assert.equal(setBzDensity('standard'), 'unchanged')
  })

  it('非法档位抛 TypeError，不改 DOM', () => {
    const before = stub.dataset[BZ_DENSITY_DATASET_KEY]
    assert.throws(() => setBzDensity('industrial' as never), TypeError)
    assert.throws(() => setBzDensity(28 as never), TypeError)
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], before)
  })

  it('clearBzDensity 回到未初始化态', () => {
    assert.equal(clearBzDensity(), 'changed')
    assert.equal(getBzDensity(), null)
    assert.equal(getBzDensityScale(), null)
    assert.equal(clearBzDensity(), 'unchanged')
  })

  it('applyBzAppearance 要求 theme 与 density 同时显式给出', () => {
    assert.throws(() => applyBzAppearance({ theme: 'light' } as never), TypeError)
    assert.throws(() => applyBzAppearance({ density: 'compact' } as never), TypeError)
    assert.throws(() => applyBzAppearance(null as never), TypeError)

    assert.equal(applyBzAppearance({ theme: 'light', density: 'compact' }), 'changed')
    assert.deepEqual(getBzSnapshot(), { theme: 'light', density: 'compact', available: true })
    assert.equal(applyBzAppearance({ theme: 'light', density: 'compact' }), 'unchanged')
  })

  it('运行时属性名与 density.scss 选择器、TS 刻度表三处一致', () => {
    assert.equal(BZ_DENSITY_DATASET_KEY, 'bzDensity')
    assert.equal(BZ_DENSITY_ATTRIBUTE, 'data-bz-density')
    const scss = readTokenFile('tokens/density.scss')
    for (const density of BZ_DENSITIES) {
      assert.ok(scss.includes(`[${BZ_DENSITY_ATTRIBUTE}='${density}']`), `density.scss 缺 ${density} 选择器`)
    }
    for (const density of BZ_DENSITIES) {
      const scale = BZ_DENSITY_SCALE[density]
      assert.ok(scss.includes(scale.controlHeight), `${density} 控件高未出现在 scss`)
      assert.ok(scss.includes(scale.tableRowHeight), `${density} 行高未出现在 scss`)
      assert.ok(scss.includes(scale.tableFontSize), `${density} 表格字号未出现在 scss`)
      assert.ok(scss.includes(scale.densityGap), `${density} 密度间距未出现在 scss`)
      assert.ok(scss.includes(scale.layoutGap), `${density} 间距未出现在 scss`)
    }
  })
})

/**
 * EP-10-05A-04-03 · 局部密度与嵌套隔离
 * 目的：证明「外层 standard / 内层 compact」这类局部覆盖只影响其子树，
 * 且容器外部控件保持原密度、嵌套不会意外继承到无关元素。
 * 被测函数：resolveBzDensityFromElement（元素向上就近读取，非法值跳过继续向上）。
 */
describe('BZ Density · 局部容器与嵌套隔离', () => {
  type FakeEl = { getAttribute(name: string): string | null; parentElement: FakeEl | null }

  function el(density: string | null, parent: FakeEl | null = null): FakeEl {
    return {
      getAttribute: (name) => (name === BZ_DENSITY_ATTRIBUTE ? density : null),
      parentElement: parent,
    }
  }

  it('外层 standard、内层 compact：内层就近命中 compact', () => {
    const outer = el('standard')
    const inner = el('compact', outer)
    assert.equal(resolveBzDensityFromElement(inner as unknown as Element), 'compact')
  })

  it('外层 comfortable、内层 compact：内层仍是 compact（不被外层拉高）', () => {
    const outer = el('comfortable')
    const inner = el('compact', outer)
    assert.equal(resolveBzDensityFromElement(inner as unknown as Element), 'compact')
  })

  it('compact 容器外部控件保持原密度（隔离，不串档）', () => {
    const outer = el('standard')
    const compactBox = el('compact', outer)
    const insideChild = el(null, compactBox)
    const outsideSibling = el(null, outer)
    assert.equal(resolveBzDensityFromElement(insideChild as unknown as Element), 'compact')
    assert.equal(
      resolveBzDensityFromElement(outsideSibling as unknown as Element),
      'standard',
      'compact 容器外的控件被带偏',
    )
  })

  it('嵌套 compact > standard：最近一层优先，不沿用更外层', () => {
    const root = el('comfortable')
    const compactBox = el('compact', root)
    const standardBox = el('standard', compactBox)
    const leaf = el(null, standardBox)
    assert.equal(resolveBzDensityFromElement(leaf as unknown as Element), 'standard')
  })

  it('非法值跳过继续向上：内层写 small 不生效，仍取外层 standard', () => {
    const outer = el('standard')
    const bad = el('small', outer)
    assert.equal(resolveBzDensityFromElement(bad as unknown as Element), 'standard')
  })

  it('无任何祖先声明时回落到根：根已初始化 standard 则取 standard', () => {
    stub.dataset[BZ_DENSITY_DATASET_KEY] = 'standard'
    const leaf = el(null, null)
    assert.equal(resolveBzDensityFromElement(leaf as unknown as Element), 'standard')
    delete stub.dataset[BZ_DENSITY_DATASET_KEY]
  })

  it('根未初始化且祖先全无声明时返回 null（不静默兜底成某一档）', () => {
    delete stub.dataset[BZ_DENSITY_DATASET_KEY]
    assert.equal(resolveBzDensityFromElement(el(null) as unknown as Element), null)
  })
})
