/**
 * BZ-03 Adaptive Density · 令牌测试
 * 覆盖：三档刻度逐值、无默认档、SCSS 与 TS 刻度表一致、未初始化即令牌缺失
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readTokenFile } from './helpers.ts'
import { BZ_DENSITY_SCALE } from '../../src/design-system/runtime/density.ts'
import { BZ_DENSITIES } from '../../src/design-system/types/design-system.ts'

const text = readTokenFile('tokens/density.scss')

describe('BZ Density · 三档刻度', () => {
  it('恰好声明 compact / standard / comfortable 三档选择器', () => {
    // 容器无关口径：选择器不得绑定 :root，必须能挂在任意容器（Scoped Density）
    const selectors = text.match(/\[data-bz-density='[a-z]+'\]/g) ?? []
    assert.equal(selectors.length, 3, `密度选择器数量异常：${selectors.join(',')}`)
    for (const d of BZ_DENSITIES) {
      assert.ok(
        selectors.some((s) => s.includes(`'${d}'`)),
        `缺少 data-bz-density='${d}' 档位`,
      )
    }
  })

  it('密度选择器不绑定 :root（支持局部容器覆盖）', () => {
    assert.equal(
      /:root\[data-bz-density/.test(text),
      false,
      '密度选择器被锁在 :root 上，局部容器无法覆盖密度',
    )
  })

  it('每档精确给出控件高 / 行高 / 表格字号 / 密度间距令牌', () => {
    const blocks = text
      .replace(/\/\/.*$/gm, '')
      .split(/(?=\[data-bz-density=')/)
      .filter((b) => b.includes('--bz-'))
    assert.equal(blocks.length, 3)

    const expected = {
      compact: { control: '28px', row: '32px', font: '12px', gap: '8px' },
      standard: { control: '32px', row: '40px', font: '13px', gap: '12px' },
      comfortable: { control: '36px', row: '48px', font: '14px', gap: '16px' },
    } as const

    for (const block of blocks) {
      const density = /data-bz-density='([a-z]+)'/.exec(block)?.[1] as keyof typeof expected
      assert.ok(density, `未能识别档位：${block.slice(0, 40)}`)
      const pick = (name: string) => new RegExp(`${name}\\s*:\\s*([^;]+);`).exec(block)?.[1].trim()
      assert.equal(pick('--bz-control-height'), expected[density].control, `${density} 控件高不符`)
      assert.equal(pick('--bz-density-control-height'), expected[density].control, `${density} 架构命名控件高不符`)
      assert.equal(pick('--bz-table-row-height'), expected[density].row, `${density} 行高不符`)
      assert.equal(pick('--bz-density-table-row-height'), expected[density].row, `${density} 架构命名行高不符`)
      assert.equal(pick('--bz-table-font-size'), expected[density].font, `${density} 表格字号不符`)
      assert.equal(pick('--bz-density-font-size'), expected[density].font, `${density} 架构命名字号不符`)
      assert.equal(pick('--bz-density-gap'), expected[density].gap, `${density} 密度间距不符`)
      assert.equal(pick('--bz-layout-gap'), expected[density].gap, `${density} 兼容间距不符`)
    }
  })

  it('TS 刻度表与 SCSS 逐值一致', () => {
    for (const density of BZ_DENSITIES) {
      const scale = BZ_DENSITY_SCALE[density]
      assert.ok(scale, `TS 缺少 ${density} 刻度`)
      const block = text.split(/(?=\[data-bz-density=')/).find((b) => b.includes(`'${density}'`)) ?? ''
      const pick = (name: string) => new RegExp(`${name}\\s*:\\s*([^;]+);`).exec(block)?.[1].trim()
      assert.equal(scale.controlHeight, pick('--bz-control-height'))
      assert.equal(scale.tableRowHeight, pick('--bz-table-row-height'))
      assert.equal(scale.tableFontSize, pick('--bz-table-font-size'))
      assert.equal(scale.densityGap, pick('--bz-density-gap'))
      assert.equal(scale.layoutGap, pick('--bz-layout-gap'))
    }
  })

  it('不写死默认档：三档令牌只出现在属性选择器内，且 TS 无默认密度常量', () => {
    const outside = text
      .split(/(?=\[data-bz-density=')/)
      .filter(
        (b) =>
          !b.startsWith("[data-bz-density='") &&
          /--bz-(control-height|table-row-height|table-font-size|density-gap|layout-gap|density-control-height|density-table-row-height|density-font-size)\s*:/.test(b),
      )
    assert.deepEqual(outside, [], '存在不在属性选择器内的密度令牌定义（等于隐式默认档）')

    const src = readTokenFile('runtime/density.ts')
    assert.equal(/DEFAULT_BZ_DENSITY|BZ_DEFAULT_DENSITY/.test(src), false, 'TS 侧出现默认密度常量')
  })
})
