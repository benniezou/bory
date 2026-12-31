/**
 * BzBadge · T-16 静态契约（node --test，无需 DOM）
 * 锁定四件事：不接 density/size、不输出密度属性、样式只用令牌、无障碍开关存在。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT } from './helpers.ts'

const DIR = join(BORY_UI_ROOT, 'src/components/Bz/BzBadge')
const types = readFileSync(join(DIR, 'BzBadge.types.ts'), 'utf8')
const vue = readFileSync(join(DIR, 'BzBadge.vue'), 'utf8')
const style = (vue.match(/<style[^>]*>([\s\S]*?)<\/style>/) ?? [, ''])[1]

describe('BzBadge · 契约边界', () => {
  it('不接受 density / size prop（局部密度只走祖先 [data-bz-density]）', () => {
    assert.equal(/density\s*\??\s*:/.test(types), false, 'BzBadge 声明了 density prop')
    assert.equal(/size\s*\??\s*:/.test(types), false, 'BzBadge 声明了 size prop')
  })

  it('模板不输出 data-bz-density（避免自建密度边界）', () => {
    assert.equal(/:?data-bz-density=/.test(vue), false, 'BzBadge 自行输出密度属性')
  })

  it('样式只用令牌：无字面值 px、不引用 Primitive 层、无 Element Plus 命名、无 !important', () => {
    assert.equal(/\d+px/.test(style), false, '出现字面值 px')
    assert.equal(/var\(--bz-ref-/.test(style), false, '直接引用 Primitive 层令牌')
    assert.equal(/--el-|\.el-/.test(style), false, '出现 Element Plus 命名')
    assert.equal(/--bory-/.test(style), false, '出现已作废的 --bory- 命名')
    assert.equal(/!important/.test(style), false, '使用 !important')
  })

  it('超限钳制口径是 max+（不是截断也不是省略号）', () => {
    assert.match(vue, /props\.value > props\.max/)
    assert.match(vue, /\$\{props\.max\}\+/)
  })

  it('无障碍是显式开关：默认装饰，给 label 才朗读', () => {
    assert.match(vue, /aria-hidden="label \? undefined : 'true'"/)
    assert.match(vue, /:role="label \? 'img' : undefined"/)
    assert.match(vue, /:aria-label="label"/)
  })

  it('圆点与计数共用同一容器类，只有修饰类变化（避免两套 DOM）', () => {
    assert.match(vue, /bz-badge__content--dot/)
    assert.match(vue, /v-if="visible"/)
  })
})
