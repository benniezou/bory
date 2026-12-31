/**
 * 05A-07 前置 · 密度持久化与首屏初始化
 * ---------------------------------------------------------------------------
 * 覆盖审计页点名要的五件事：storage key、默认回退、非法值处理、持久化、首屏时机边界。
 * 与审计页骨架的三处关键差异（这里断言的就是这三处）：
 *  1. 读路径**零写入** —— bootstrap 不写 storage，只有显式 persistBzDensity 才写；
 *  2. 非法存储值**不覆写**，raw 原样回传（否则「存储里有脏数据」这个证据被静默销毁）；
 *  3. fallback **必须由调用方给** —— 系统层不内置 'standard'（冻结规则：BZ 不提供默认密度）。
 * 另外守一条结构性约束：密度属性的写入方在 src 下**只能有一个**（runtime/density.ts）。
 */
import { describe, it, beforeEach, afterEach } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync, statSync } from 'node:fs'
import { join } from 'node:path'
import { installFakeDocument, BORY_UI_ROOT } from './helpers.ts'
import {
  BZ_DENSITY_STORAGE_KEY,
  BZ_DENSITY_DATASET_KEY,
} from '../../src/design-system/types/design-system.ts'
import {
  bootstrapBzDensity,
  getBzDensity,
  persistBzDensity,
  readPersistedBzDensity,
  setBzDensity,
} from '../../src/design-system/runtime/density.ts'

/** 内存 Storage：可注入初始值、可注入抛错 */
function memoryStorage(
  initial: Record<string, string> = {},
  options: { throwOnGet?: boolean; throwOnSet?: boolean } = {},
) {
  const map = new Map(Object.entries(initial))
  const writes: string[] = []
  return {
    map,
    writes,
    getItem(key: string): string | null {
      if (options.throwOnGet) throw new Error('SecurityError: storage blocked')
      return map.has(key) ? (map.get(key) as string) : null
    },
    setItem(key: string, value: string): void {
      if (options.throwOnSet) throw new Error('QuotaExceededError')
      writes.push(key)
      map.set(key, value)
    },
  }
}

let stub: ReturnType<typeof installFakeDocument>

beforeEach(() => {
  stub = installFakeDocument()
})

afterEach(() => {
  stub.remove()
})

describe('存储键与读取', () => {
  it('键值固定为 bz:density:v1，且常量只注册在 types 一处', () => {
    assert.equal(BZ_DENSITY_STORAGE_KEY, 'bz:density:v1')
    const literals: string[] = []
    const walk = (dir: string): void => {
      for (const entry of readdirSync(dir)) {
        if (entry === 'node_modules' || entry.startsWith('.')) continue
        const full = join(dir, entry)
        if (statSync(full).isDirectory()) walk(full)
        else if (/\.(ts|vue)$/.test(entry)) {
          const text = readFileSync(full, 'utf8')
          if (text.includes("'bz:density:v1'")) literals.push(full.replace(BORY_UI_ROOT, ''))
        }
      }
    }
    walk(join(BORY_UI_ROOT, 'src'))
    assert.deepEqual(literals, ['/src/design-system/types/design-system.ts'])
  })

  it('有效值原样读取；首尾空格被归一', () => {
    assert.deepEqual(readPersistedBzDensity(memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'compact' })), {
      density: 'compact',
      raw: 'compact',
      storageError: null,
    })
    assert.equal(readPersistedBzDensity(memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: ' compact ' })).density, 'compact')
  })

  it('非法值解析为 null，但 raw 原样保留（不销毁证据）', () => {
    const read = readPersistedBzDensity(memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'ultra-dense' }))
    assert.equal(read.density, null)
    assert.equal(read.raw, 'ultra-dense')
    assert.equal(read.storageError, null)
  })

  it('storage 为 null / 抛错时只报告，不抛', () => {
    assert.equal(readPersistedBzDensity(null).storageError, 'storage-unavailable')
    const read = readPersistedBzDensity(memoryStorage({}, { throwOnGet: true }))
    assert.equal(read.density, null)
    assert.match(String(read.storageError), /SecurityError/)
  })
})

describe('首屏 bootstrap', () => {
  it('存储有有效值：用它，并写进 DOM', () => {
    const storage = memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'comfortable' })
    const result = bootstrapBzDensity({ fallback: 'standard', storage })
    assert.equal(result.density, 'comfortable')
    assert.equal(result.source, 'storage')
    assert.equal(result.applied, 'changed')
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], 'comfortable')
    assert.equal(getBzDensity(), 'comfortable')
    assert.deepEqual(storage.writes, [], '读路径不该产生任何写入（哪怕是回写同一个有效值）')
  })

  it('存储为空：走调用方给的 fallback，且**不往存储写**（读路径零写入）', () => {
    const storage = memoryStorage()
    const result = bootstrapBzDensity({ fallback: 'standard', storage })
    assert.equal(result.density, 'standard')
    assert.equal(result.source, 'fallback')
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], 'standard')
    assert.equal(storage.map.has(BZ_DENSITY_STORAGE_KEY), false, 'bootstrap 不该写存储')
    assert.deepEqual(storage.writes, [], '读路径零写入')
  })

  it('存储是非法值：走 fallback，且**不覆写**存储', () => {
    const storage = memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'ultra-dense' })
    const result = bootstrapBzDensity({ fallback: 'compact', storage })
    assert.equal(result.density, 'compact')
    assert.equal(result.source, 'fallback')
    assert.equal(result.raw, 'ultra-dense')
    assert.equal(storage.map.get(BZ_DENSITY_STORAGE_KEY), 'ultra-dense', '非法值被覆写了')
    assert.deepEqual(storage.writes, [], '读路径零写入（脏数据也不许顺手修）')
  })

  it('storage 抛错：DOM 仍然初始化（绝不留在未初始化态）', () => {
    const result = bootstrapBzDensity({ fallback: 'standard', storage: memoryStorage({}, { throwOnGet: true }) })
    assert.equal(result.applied, 'changed')
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], 'standard')
    assert.match(String(result.storageError), /SecurityError/)
  })

  it('已初始化成同一档时为 unchanged（幂等）', () => {
    setBzDensity('standard')
    assert.equal(bootstrapBzDensity({ fallback: 'standard', storage: memoryStorage() }).applied, 'unchanged')
  })

  it('非法 fallback 抛 TypeError，且一个 DOM 都不写', () => {
    assert.throws(() => bootstrapBzDensity({ fallback: 'industrial' as never }), TypeError)
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], undefined)
  })

  it('不给 fallback 直接抛（系统层不内置默认档）', () => {
    assert.throws(() => bootstrapBzDensity({} as never), TypeError)
    assert.throws(() => bootstrapBzDensity(undefined as never), TypeError)
  })
})

describe('持久化只发生在显式调用', () => {
  it('persistBzDensity 写成功返回 persisted:true', () => {
    const storage = memoryStorage()
    assert.deepEqual(persistBzDensity('compact', storage), { persisted: true, storageError: null })
    assert.equal(storage.map.get(BZ_DENSITY_STORAGE_KEY), 'compact')
  })

  it('setItem 抛错返回 persisted:false，不阻断后续', () => {
    const result = persistBzDensity('compact', memoryStorage({}, { throwOnSet: true }))
    assert.equal(result.persisted, false)
    assert.match(String(result.storageError), /QuotaExceededError/)
  })

  it('非法档位抛 TypeError（不写存储）', () => {
    const storage = memoryStorage()
    assert.throws(() => persistBzDensity('industrial' as never, storage), TypeError)
    assert.equal(storage.map.size, 0)
  })
})

describe('结构约束', () => {
  it('src 下写 data-bz-density 的代码路径只有 runtime/density.ts 一个', () => {
    const writers: string[] = []
    const walk = (dir: string): void => {
      for (const entry of readdirSync(dir)) {
        if (entry === 'node_modules' || entry.startsWith('.')) continue
        const full = join(dir, entry)
        if (statSync(full).isDirectory()) walk(full)
        else if (/\.(ts|tsx)$/.test(entry)) {
          const text = readFileSync(full, 'utf8')
          if (/setAttribute\(\s*BZ_DENSITY_ATTRIBUTE|setAttribute\(\s*'data-bz-density'/.test(text)) {
            writers.push(full.replace(BORY_UI_ROOT, ''))
          }
          if (/dataset\[BZ_DENSITY_DATASET_KEY\]\s*=\s*/.test(text)) {
            writers.push(full.replace(BORY_UI_ROOT, ''))
          }
        }
      }
    }
    walk(join(BORY_UI_ROOT, 'src'))
    assert.deepEqual(
      [...new Set(writers)].sort(),
      ['/src/design-system/runtime/density.ts'],
      `出现第二个密度写入方：${writers.join(', ')}`,
    )
  })
})
