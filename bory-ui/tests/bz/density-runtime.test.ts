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
      assert.ok(scss.includes(scale.layoutGap), `${density} 间距未出现在 scss`)
    }
  })
})
