/**
 * BZ-04 Theme Runtime · 行为测试（最小 document 桩，不引入 jsdom）
 */
import { describe, it, before, after } from 'node:test'
import assert from 'node:assert/strict'
import { installFakeDocument, readTokenFile } from './helpers.ts'
import {
  BZ_THEME_ATTRIBUTE,
  BZ_THEME_DATASET_KEY,
  BZ_THEMES,
} from '../../src/design-system/types/design-system.ts'
import {
  clearBzTheme,
  getBzTheme,
  isBzRuntimeAvailable,
  setBzTheme,
} from '../../src/design-system/runtime/theme.ts'

let stub: ReturnType<typeof installFakeDocument>

before(() => {
  stub = installFakeDocument()
})

after(() => {
  stub.remove()
})

describe('BZ Theme Runtime', () => {
  it('写 DOM 用的是 documentElement.dataset.bzTheme（对应 data-bz-theme）', () => {
    assert.equal(BZ_THEME_DATASET_KEY, 'bzTheme')
    assert.equal(BZ_THEME_ATTRIBUTE, 'data-bz-theme')
    stub.dataset[BZ_THEME_DATASET_KEY] = undefined

    assert.equal(isBzRuntimeAvailable(), true)
    assert.equal(setBzTheme('light'), 'changed')
    assert.equal(stub.dataset[BZ_THEME_DATASET_KEY], 'light')
    assert.equal(getBzTheme(), 'light')
  })

  it('重复设置同一主题不重复写 DOM（幂等）', () => {
    assert.equal(setBzTheme('light'), 'unchanged')
  })

  it('清除主题回到未设置态', () => {
    assert.equal(clearBzTheme(), 'changed')
    assert.equal(getBzTheme(), null)
    assert.equal(clearBzTheme(), 'unchanged')
  })

  it('非法主题抛 TypeError，且不污染 DOM', () => {
    assert.throws(() => setBzTheme('dark' as never), TypeError)
    assert.throws(() => setBzTheme(undefined as never), TypeError)
    assert.throws(() => setBzTheme('LIGHT' as never), TypeError)
    assert.equal(stub.dataset[BZ_THEME_DATASET_KEY], undefined)
  })

  it('非法残留值不会被 getBzTheme 当成合法主题', () => {
    stub.dataset[BZ_THEME_DATASET_KEY] = 'dark'
    assert.equal(getBzTheme(), null)
    stub.dataset[BZ_THEME_DATASET_KEY] = undefined
  })

  it('运行时属性名与 Light 主题样式选择器一致', () => {
    const lightScss = readTokenFile('themes/light.scss')
    assert.ok(lightScss.includes(`[${BZ_THEME_ATTRIBUTE}='light']`), 'light.scss 选择器与运行时属性不一致')
    assert.deepEqual([...BZ_THEMES], ['light'])
  })
})
