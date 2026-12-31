/**
 * Token 字典生成器 · 可运行性与幂等门禁
 * ---------------------------------------------------------------------------
 * 为什么需要这份测试：
 *   dictionary.ts 文件头写着「自动生成，勿手改」，生成命令是
 *   `node scripts/gen-bz-token-dictionary.mjs`。2026-12-31 实测该命令 **rc=1 崩溃**：
 *   business 层的 --bz-biz-form-gap / -filter-gap / -page-pad 在 density.scss 里按三档
 *   以字面值重声明（局部密度覆盖），旧版生成器把这种同名重声明一律判成「跨层重复定义」并抛错。
 *   后果不是报错本身，而是：从那次 scss 变更起，字典再也无法由命令重建，
 *   「字典是 scss 的投影」这条设计原则实际失效，只剩 token-graph 的反向比对在兜着 ——
 *   一旦有人真的需要改 scss，就只能手改这个「勿手改」文件。
 *
 * 本门禁钉住两件事：
 *   A 生成器可运行：纯函数产出与磁盘 dictionary.ts 逐字节一致（改了 scss 忘了重跑就红）
 *   B 密度覆盖的 canonical 层仍是 business（不是被 density 抢走）
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import {
  DICTIONARY_PATH,
  buildTokenDictionary,
  renderTokenDictionary,
} from '../../scripts/gen-bz-token-dictionary.mjs'
import { BZ_TOKEN_DICTIONARY, BZ_TOKEN_TOTAL } from '../../src/design-system/tokens/dictionary.ts'

const OVERLAY_TOKENS = ['--bz-biz-form-gap', '--bz-biz-filter-gap', '--bz-biz-page-pad']

describe('Token 字典生成器 · 可运行且幂等', () => {
  it('生成器产出与磁盘 dictionary.ts 逐字节一致（忘了重跑生成器即红）', () => {
    const onDisk = readFileSync(DICTIONARY_PATH, 'utf8')
    const generated = renderTokenDictionary()
    if (onDisk !== generated) {
      const firstDiff = onDisk
        .split('\n')
        .findIndex((line, i) => line !== generated.split('\n')[i])
      assert.fail(
        `dictionary.ts 与生成器产出不一致（首个差异在第 ${firstDiff + 1} 行）。` +
          '请执行 node scripts/gen-bz-token-dictionary.mjs 重建，不要手改该文件。',
      )
    }
    assert.equal(onDisk, generated)
  })

  it('生成器不再因「密度档位重声明」崩溃，且每条令牌只产出一行', () => {
    const collected = buildTokenDictionary()
    const names = collected.map((t) => t.name)
    assert.equal(new Set(names).size, names.length, '字典出现同名重复条目')
    assert.equal(collected.length, BZ_TOKEN_TOTAL, '生成条目数与磁盘 BZ_TOKEN_TOTAL 不符')
  })

  it('密度三档覆盖的三个 biz 令牌，canonical 层仍是 business', () => {
    const collected = buildTokenDictionary()
    for (const name of OVERLAY_TOKENS) {
      const entry = collected.find((t) => t.name === name)
      assert.ok(entry, `生成结果缺 ${name}`)
      assert.equal(
        entry.layer,
        'business',
        `${name} 的层被 density 抢走 —— 密度覆盖只提供档位值，不改变令牌归属层`,
      )
      const onDisk = BZ_TOKEN_DICTIONARY.find((t) => t.name === name)
      assert.ok(onDisk, `磁盘字典缺 ${name}`)
      assert.equal(onDisk.layer, 'business', `磁盘字典里 ${name} 的层不是 business`)
    }
  })
})
