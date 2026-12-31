/**
 * 05A-07 前置 · 应用运行时桥接契约
 * ---------------------------------------------------------------------------
 * 桥接层的职责边界只有两条，测试也只盯这两条：
 *  1. 初始化 = 读路径，**零写入**（存储有脏值也照样走 fallback，不覆写）；
 *  2. 用户改档 = 写路径，**只有真的变化才落盘**（unchanged / unsupported 都不写）。
 * 另有一条"接线边界"断言：main.ts / App.vue 现在**不得**引用桥接，
 * 这样等 05A-07 真接线时它会红，逼着同步更新证据，而不是悄悄接上。
 */
import { describe, it, beforeEach, afterEach } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { installFakeDocument, BORY_UI_ROOT } from './helpers.ts'
import { BZ_DENSITY_DATASET_KEY, BZ_DENSITY_STORAGE_KEY } from '../../src/design-system/types/design-system.ts'
import { initAppBzRuntime } from '../../src/design-system/runtime/app-bridge.ts'

function memoryStorage(
  initial: Record<string, string> = {},
  options: { throwOnSet?: boolean } = {},
) {
  const map = new Map(Object.entries(initial))
  const writes: string[] = []
  return {
    map,
    writes,
    getItem(key: string): string | null {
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

describe('初始化（读路径）', () => {
  it('存储有有效值：用存储值，且零写入', () => {
    const storage = memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'comfortable' })
    const runtime = initAppBzRuntime({ fallback: 'standard', storage })
    assert.equal(runtime.density, 'comfortable')
    assert.equal(runtime.source, 'storage')
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], 'comfortable')
    assert.deepEqual(storage.writes, [])
  })

  it('存储为空 / 脏值：走 fallback，零写入且脏值原样保留', () => {
    const empty = memoryStorage()
    assert.equal(initAppBzRuntime({ fallback: 'standard', storage: empty }).density, 'standard')
    assert.deepEqual(empty.writes, [])

    const dirty = memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'ultra-dense' })
    const runtime = initAppBzRuntime({ fallback: 'compact', storage: dirty })
    assert.equal(runtime.density, 'compact')
    assert.equal(runtime.bootstrap.raw, 'ultra-dense')
    assert.equal(dirty.map.get(BZ_DENSITY_STORAGE_KEY), 'ultra-dense')
    assert.deepEqual(dirty.writes, [])
  })

  it('非法 fallback 抛 TypeError，一个 DOM 都不写', () => {
    assert.throws(() => initAppBzRuntime({ fallback: 'industrial' as never }), TypeError)
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], undefined)
  })
})

describe('用户改档（写路径）', () => {
  it('真的变了：写 DOM + 落盘一次', () => {
    const storage = memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'standard' })
    const runtime = initAppBzRuntime({ fallback: 'standard', storage })
    const result = runtime.setDensity('compact')
    assert.deepEqual(result, { applied: 'changed', persisted: true, storageError: null })
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], 'compact')
    assert.deepEqual(storage.writes, [BZ_DENSITY_STORAGE_KEY])
    assert.equal(storage.map.get(BZ_DENSITY_STORAGE_KEY), 'compact')
  })

  it('同一档：unchanged，且**不写存储**（不做写放大）', () => {
    const storage = memoryStorage({ [BZ_DENSITY_STORAGE_KEY]: 'standard' })
    const runtime = initAppBzRuntime({ fallback: 'standard', storage })
    const result = runtime.setDensity('standard')
    assert.equal(result.applied, 'unchanged')
    assert.equal(result.persisted, false)
    assert.deepEqual(storage.writes, [])
  })

  it('非法档位抛 TypeError，DOM 与存储都不动', () => {
    const storage = memoryStorage()
    const runtime = initAppBzRuntime({ fallback: 'standard', storage })
    assert.throws(() => runtime.setDensity('industrial' as never), TypeError)
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], 'standard')
    assert.deepEqual(storage.writes, [])
  })

  it('setItem 抛错：DOM 照样改，persisted=false 不抛', () => {
    const runtime = initAppBzRuntime({ fallback: 'standard', storage: memoryStorage({}, { throwOnSet: true }) })
    const result = runtime.setDensity('compact')
    assert.equal(result.applied, 'changed')
    assert.equal(result.persisted, false)
    assert.match(String(result.storageError), /QuotaExceededError/)
    assert.equal(stub.dataset[BZ_DENSITY_DATASET_KEY], 'compact')
  })
})

describe('接线边界（05A-07 尚未开始）', () => {
  it('main.ts / App.vue 目前不得引用桥接层', () => {
    for (const rel of ['src/main.ts', 'src/App.vue']) {
      const text = readFileSync(join(BORY_UI_ROOT, rel), 'utf8')
      assert.equal(
        /app-bridge|initAppBzRuntime/.test(text),
        false,
        `${rel} 已引用桥接层：05A-07 接线开始了，本断言与证据包必须同步更新`,
      )
    }
  })

  it('桥接层自己不直接写 DOM / 存储（一切委托 density.ts）', () => {
    const text = readFileSync(join(BORY_UI_ROOT, 'src/design-system/runtime/app-bridge.ts'), 'utf8')
    const code = text.replace(/\/\*[\s\S]*?\*\//g, '').replace(/\/\/.*$/gm, '')
    assert.equal(/setAttribute/.test(code), false, '桥接层直接写了 DOM 属性')
    assert.equal(/localStorage/.test(code), false, '桥接层自己取了 localStorage')
    assert.equal(code.includes("'bz:density:v1'"), false, '桥接层出现存储键字面量')
  })
})

describe('SSR（无 document）', () => {
  it('初始化返回 unsupported，改档也不落盘', () => {
    stub.remove()
    const storage = memoryStorage()
    const runtime = initAppBzRuntime({ fallback: 'standard', storage })
    assert.equal(runtime.density, 'standard')
    assert.equal(runtime.bootstrap.applied, 'unsupported')
    const result = runtime.setDensity('compact')
    assert.equal(result.applied, 'unsupported')
    assert.equal(result.persisted, false)
    assert.deepEqual(storage.writes, [])
    stub = installFakeDocument()
  })
})
