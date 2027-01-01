/**
 * BZ · 输入件第二波纯逻辑单测（node:test）
 * ---------------------------------------------------------------------
 * 覆盖 BzSlider 的步进取整/clamp/比例换算 与 BzColorPicker 的 hex 归一化。
 * 逐边界：非法输入、极值、step 不整除、缩写 hex、alpha hex 拒绝。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import {
  clampNumber,
  normalizeSliderValue,
  percentOfValue,
  snapToStep,
  valueFromRatio,
} from '../../src/components/Bz/_internal/slider-math.ts'
import {
  normalizeHexColor,
  resolveNativeColor,
} from '../../src/components/Bz/_internal/color-math.ts'

describe('slider-math · clampNumber', () => {
  it('区间内原样返回；越界夹紧', () => {
    assert.equal(clampNumber(5, 0, 10), 5)
    assert.equal(clampNumber(-1, 0, 10), 0)
    assert.equal(clampNumber(11, 0, 10), 10)
  })
  it('非有限值回落 min；max<min 退化返回 min', () => {
    assert.equal(clampNumber(Number.NaN, 1, 10), 1)
    assert.equal(clampNumber(Number.POSITIVE_INFINITY, 1, 10), 1)
    assert.equal(clampNumber(5, 4, 1), 4)
  })
})

describe('slider-math · snapToStep', () => {
  it('整数 step 就近取整到 step 网格（以 min 为锚点）', () => {
    assert.equal(snapToStep(4, 0, 3), 3)
    assert.equal(snapToStep(5, 0, 3), 6)
    assert.equal(snapToStep(4.5, 1, 2), 5)
    assert.equal(snapToStep(11, 1, 3), 10)
  })
  it('小数 step 不产生浮点毛刺（0.1+0.2 类）', () => {
    assert.equal(snapToStep(0.30000000000000004, 0, 0.1), 0.3)
    assert.equal(snapToStep(1.5, 0, 0.5), 1.5)
    assert.equal(snapToStep(0.14, 0, 0.05), 0.15)
  })
  it('step<=0 或非有限时不取整，原值返回', () => {
    assert.equal(snapToStep(4.7, 0, 0), 4.7)
    assert.equal(snapToStep(4.7, 0, -1), 4.7)
    assert.equal(snapToStep(4.7, 0, Number.NaN), 4.7)
  })
})

describe('slider-math · normalizeSliderValue', () => {
  it('clamp + snap 组合，非有限回落 min', () => {
    assert.equal(normalizeSliderValue(150, 0, 100, 10), 100)
    assert.equal(normalizeSliderValue(-5, 0, 100, 10), 0)
    assert.equal(normalizeSliderValue(44, 0, 100, 10), 40)
    assert.equal(normalizeSliderValue(Number.NaN, 2, 100, 5), 2)
  })
})

describe('slider-math · percentOfValue / valueFromRatio', () => {
  it('端点 0/100；中点 50；max===min 退化 0', () => {
    assert.equal(percentOfValue(0, 0, 100), 0)
    assert.equal(percentOfValue(100, 0, 100), 100)
    assert.equal(percentOfValue(50, 0, 100), 50)
    assert.equal(percentOfValue(12, 1, 24), (11 / 23) * 100)
    assert.equal(percentOfValue(5, 5, 5), 0)
  })
  it('ratio 越界先夹紧，再按 step 吸附', () => {
    assert.equal(valueFromRatio(1.2, 0, 100, 1), 100)
    assert.equal(valueFromRatio(-0.5, 0, 100, 1), 0)
    assert.equal(valueFromRatio(0.42, 0, 10, 2), 4)
  })
})

describe('color-math · normalizeHexColor', () => {
  it('6 位 hex 归一为小写带 #', () => {
    assert.equal(normalizeHexColor('#1D4ED8'), '#1d4ed8')
    assert.equal(normalizeHexColor('3B82F6'), '#3b82f6')
  })
  it('缩写 hex 展开', () => {
    assert.equal(normalizeHexColor('#abc'), '#aabbcc')
    assert.equal(normalizeHexColor('#FFF'), '#ffffff')
  })
  it('首尾空白容忍', () => {
    assert.equal(normalizeHexColor('  #0f0 '), '#00ff00')
  })
  it('非法输入返回 null：空/非字符串/颜色名/rgb()/4 位/8 位带 alpha/含非法字符', () => {
    for (const bad of [
      '',
      '   ',
      null,
      undefined,
      123,
      {},
      'red',
      'rgb(1,2,3)',
      '#abcd',
      '#ff000080',
      '#12g456',
      '##fff',
    ]) {
      assert.equal(normalizeHexColor(bad), null, `期望 null：${String(bad)}`)
    }
  })
})

describe('color-math · resolveNativeColor', () => {
  it('合法 hex 原样进原生控件；null 回落纯黑兜底', () => {
    assert.equal(resolveNativeColor('#3b82f6'), '#3b82f6')
    assert.equal(resolveNativeColor(null), '#000000')
  })
})
