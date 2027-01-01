/**
 * T-13～T-26 迁移基线 · 门禁测试（node --test）
 * 覆盖：目标件真实存在、挂起项与组件标记一致、EP 编号写法唯一、批次闸门语义、测量口径。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT } from './helpers.ts'
import {
  BZ_EP_MIGRATION_BASELINE,
  BZ_MIGRATION_MEASURE,
  canMigrateBatch,
  canMigrateMetric,
} from '../../src/design-system/migration-baseline.ts'

const BZ_DIR = join(BORY_UI_ROOT, 'src/components/Bz')
const EXISTING = readdirSync(BZ_DIR, { withFileTypes: true })
  .filter((d) => d.isDirectory() && d.name !== '_internal')
  .map((d) => d.name)

describe('迁移基线 · 目标件必须真实存在', () => {
  it('每个 component 目标都有对应组件目录（不许登记不存在的目标件）', () => {
    const missing = BZ_EP_MIGRATION_BASELINE.filter(
      (m) => m.targetKind === 'component' && !EXISTING.includes(m.target),
    ).map((m) => `${m.epTag}→${m.target}`)
    assert.deepEqual(missing, [], '存在未落盘的目标件，应先落盘再登记')
  })

  it('deferred 目标必须确实尚未落盘（落盘后须改回 component，否则会永久卡在迁移闸门外）', () => {
    const stale = BZ_EP_MIGRATION_BASELINE.filter(
      (m) => m.targetKind === 'component-deferred' && EXISTING.includes(m.target),
    ).map((m) => `${m.epTag}→${m.target}`)
    assert.deepEqual(stale, [], '目标件已落盘却仍登记为 deferred')
  })

  it('layout-token 目标不得有同名组件目录（栅格不造组件）', () => {
    const wrong = BZ_EP_MIGRATION_BASELINE.filter(
      (m) => m.targetKind === 'layout-token' && EXISTING.includes(m.target),
    ).map((m) => m.target)
    assert.deepEqual(wrong, [])
  })

  it('十五个标签齐备，且实例数/文件数为正、文件数不超过实例数口径合理', () => {
    // 2027-01-02 收尾批次：el-scrollbar / el-image / el-transfer / el-breadcrumb 四件落盘后入册
    // 2027-01-02 补登：el-pagination（241/212，此前普查漏条目，非口径分歧）
    assert.equal(BZ_EP_MIGRATION_BASELINE.length, 15)
    for (const m of BZ_EP_MIGRATION_BASELINE) {
      assert.ok(m.instances > 0, `${m.epTag} 实例数应为正`)
      assert.ok(m.files > 0, `${m.epTag} 文件数应为正`)
      assert.ok(m.files <= m.instances, `${m.epTag} 文件数不应超过实例数`)
    }
  })
})

describe('迁移基线 · 挂起项与组件标记一致', () => {
  it('blocked 项的目标组件必须输出同名 data-blocked-by 标记', () => {
    const blocked = BZ_EP_MIGRATION_BASELINE.filter((m) => m.blockedBy)
    assert.ok(blocked.length > 0, 'el-icon 应处于挂起态')
    for (const metric of blocked) {
      const vue = join(BZ_DIR, metric.target, `${metric.target}.vue`)
      assert.ok(existsSync(vue), `${metric.target}.vue 不存在`)
      const source = readFileSync(vue, 'utf8')
      assert.match(
        source,
        new RegExp(`data-blocked-by|'${metric.blockedBy}'`),
        `${metric.target} 未标注 ${metric.blockedBy}`,
      )
      assert.ok(
        source.includes(`'${metric.blockedBy}'`),
        `${metric.target} 的挂起常量应为 ${metric.blockedBy}`,
      )
    }
  })

  it('全仓不存在下划线编号写法（EP 编号写法唯一）', () => {
    const offenders: string[] = []
    const walk = (dir: string): void => {
      for (const entry of readdirSync(dir, { withFileTypes: true })) {
        if (entry.name === 'node_modules' || entry.name.startsWith('.')) continue
        const full = join(dir, entry.name)
        if (entry.isDirectory()) {
          walk(full)
          continue
        }
        if (!/\.(ts|vue|mjs|js)$/.test(entry.name)) continue
        // 关键词动态拼接，避免本文件自身成为命中项（自检脚本的自命中）
        const needle = ['EP', '10', '03'].join('_')
        if (readFileSync(full, 'utf8').includes(needle)) offenders.push(full)
      }
    }
    walk(join(BORY_UI_ROOT, 'src'))
    walk(join(BORY_UI_ROOT, 'tests'))
    assert.deepEqual(offenders, [])
  })
})

describe('迁移基线 · 批次闸门', () => {
  it('batch 1 因 el-icon 挂起而整批不可执行', () => {
    const decision = canMigrateBatch(1, EXISTING)
    assert.equal(decision.ok, false)
    assert.match(decision.reason ?? '', /^el-icon → BLOCKED_BY_EP-10-03$/)
  })

  it('batch 2 的目标件已齐备 → 闸门放行（放行不等于批准执行，替换仍需单独授权）', () => {
    const decision = canMigrateBatch(2, EXISTING)
    assert.deepEqual(decision, { ok: true })
  })

  it('batch 3 因栅格无组件目标被拒（BzDrawer 落盘后仍拒，理由变为 LAYOUT_TOKEN_ONLY）', () => {
    const decision = canMigrateBatch(3, EXISTING)
    assert.equal(decision.ok, false)
    assert.match(decision.reason ?? '', /^el-row → LAYOUT_TOKEN_ONLY$/)
  })

  it('注入完整目标集后 batch 1 除挂起项外均可放行', () => {
    const full = [...EXISTING]
    const icon = canMigrateMetric(BZ_EP_MIGRATION_BASELINE.find((m) => m.epTag === 'el-icon'), full)
    assert.deepEqual(icon, { ok: false, reason: 'BLOCKED_BY_EP-10-03' })
    const inputNumber = canMigrateMetric(
      BZ_EP_MIGRATION_BASELINE.find((m) => m.epTag === 'el-input-number'),
      full,
    )
    assert.deepEqual(inputNumber, { ok: true })
  })

  it('未知标签与栅格项给出明确拒绝原因', () => {
    assert.deepEqual(canMigrateMetric(undefined), { ok: false, reason: 'UNKNOWN_EP_TAG' })
    const row = BZ_EP_MIGRATION_BASELINE.find((m) => m.epTag === 'el-row')
    assert.deepEqual(canMigrateMetric(row), { ok: false, reason: 'LAYOUT_TOKEN_ONLY' })
  })

  it('空批次不得静默放行', () => {
    assert.equal(canMigrateBatch(1).ok, false)
    assert.equal(canMigrateBatch(3).ok, false)
  })
})

describe('迁移基线 · 测量口径', () => {
  it('口径命令必须使用跨行安全的先行断言（2027-01-02 起为 (?=[\\s/>]|$)，不消费分隔符）', () => {
    // 原断言 /\(\$\|\[ >\/\]\)/ 对应旧口径 ($|[ >/])；收尾批次按新口径改为断言先行断言本体，
    // 「跨行安全」的判据意图不变：标签独占一行时 (?=[\s/>]|$) 仍命中 \s。
    assert.match(BZ_MIGRATION_MEASURE.command, /\(\?=\[\\s\/>\]\|\$\)/)
    assert.match(BZ_MIGRATION_MEASURE.command, /--pcre2/)
    assert.match(BZ_MIGRATION_MEASURE.command, /-g '\*\.vue'/)
    assert.match(BZ_MIGRATION_MEASURE.caveat, /禁止使用/)
    assert.equal(BZ_MIGRATION_MEASURE.tree, 'bory-v1-contract-snapshot')
  })
})
