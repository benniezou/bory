/**
 * BZ-04 · SSR / 无 document 环境安全测试
 * 独立进程运行：本文件不安装任何 document 桩
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import {
  getBzDensity,
  getBzDensityScale,
  setBzDensity,
  clearBzDensity,
} from '../../src/design-system/runtime/density.ts'
import { clearBzTheme, getBzTheme, isBzRuntimeAvailable, setBzTheme } from '../../src/design-system/runtime/theme.ts'
import { applyBzAppearance, getBzSnapshot } from '../../src/design-system/runtime/index.ts'
import * as designSystem from '../../src/design-system/index.ts'

describe('BZ Runtime · 无 document 环境', () => {
  it('模块导入本身不抛错，且能拿到字典', () => {
    assert.equal(typeof designSystem.BZ_TOKEN_TOTAL, 'number')
    assert.ok(designSystem.BZ_TOKEN_TOTAL > 100)
  })

  it('主题/密度 API 全部返回 unsupported，不抛错', () => {
    assert.equal(isBzRuntimeAvailable(), false)
    assert.equal(setBzTheme('light'), 'unsupported')
    assert.equal(clearBzTheme(), 'unsupported')
    assert.equal(getBzTheme(), null)

    assert.equal(setBzDensity('standard'), 'unsupported')
    assert.equal(clearBzDensity(), 'unsupported')
    assert.equal(getBzDensity(), null)
    assert.equal(getBzDensityScale(), null)
  })

  it('applyBzAppearance 在无 document 时返回 unsupported（仍然完成参数校验）', () => {
    assert.equal(applyBzAppearance({ theme: 'light', density: 'standard' }), 'unsupported')
    assert.deepEqual(getBzSnapshot(), { theme: null, density: null, available: false })
    assert.throws(() => applyBzAppearance({ theme: 'dark' as never, density: 'standard' }), TypeError)
  })
})
