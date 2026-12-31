/**
 * BZ API V1.0 修订 · applyBzAppearance 原子性测试
 * 契约：任一参数非法时必须先抛错，且不得留下「主题已改 / 密度未改」的部分状态
 */
import { describe, it, before, after } from 'node:test'
import assert from 'node:assert/strict'
import { installFakeDocument } from './helpers.ts'
import { applyBzAppearance } from '../../src/design-system/runtime/index.ts'
import { getBzTheme, setBzTheme } from '../../src/design-system/runtime/theme.ts'
import { getBzDensity, setBzDensity } from '../../src/design-system/runtime/density.ts'

let stub: ReturnType<typeof installFakeDocument>

before(() => {
  stub = installFakeDocument()
})

after(() => {
  stub.remove()
})

describe('applyBzAppearance · 原子性', () => {
  it('密度非法时抛 TypeError，且主题不会被先行写入', () => {
    delete stub.dataset.bzTheme
    delete stub.dataset.bzDensity

    assert.throws(
      () => applyBzAppearance({ theme: 'light', density: 'industrial' as never }),
      TypeError,
    )
    assert.equal(stub.dataset.bzTheme, undefined, '主题被部分写入（原子性被破坏）')
    assert.equal(getBzTheme(), null)
    assert.equal(getBzDensity(), null)
  })

  it('主题非法时同样零写入', () => {
    delete stub.dataset.bzTheme
    delete stub.dataset.bzDensity
    assert.throws(() => applyBzAppearance({ theme: 'dark' as never, density: 'standard' }), TypeError)
    assert.equal(stub.dataset.bzDensity, undefined)
    assert.equal(stub.dataset.bzTheme, undefined)
  })

  it('已有状态下非法调用不改变既有外观', () => {
    setBzTheme('light')
    setBzDensity('compact')
    assert.throws(() => applyBzAppearance({ theme: 'light', density: 'compact-ish' as never }), TypeError)
    assert.equal(getBzTheme(), 'light')
    assert.equal(getBzDensity(), 'compact')
  })

  it('合法调用一次写入两项；重复调用为 unchanged', () => {
    assert.equal(applyBzAppearance({ theme: 'light', density: 'comfortable' }), 'changed')
    assert.equal(stub.dataset.bzTheme, 'light')
    assert.equal(stub.dataset.bzDensity, 'comfortable')
    assert.equal(applyBzAppearance({ theme: 'light', density: 'comfortable' }), 'unchanged')
  })
})
