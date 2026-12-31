/**
 * BZ Design System · 应用运行时桥接（05A-07 接线的唯一入口）
 * ---------------------------------------------------------------------------
 * 定位：给 `main.ts` 一个**很薄**的把手，不承载任何设计系统逻辑。
 *
 * 为什么要有这一层：
 *  1. `main.ts` 不该直接拼 `bootstrapBzDensity` + `persistBzDensity` + `setBzDensity` 三段，
 *     否则「什么时候持久化、什么时候不持久化」这条规则会散落在业务入口里；
 *  2. 用户改档与首屏初始化是**两种不同语义**：初始化读路径**零写入**（脏数据要留证据），
 *     用户改档才持久化。把这条差异收在桥接里，入口只剩一行调用。
 *
 * 边界（05A-07 阶段才接）：本文件目前**没有被 main.ts / App.vue 引用**，
 * `tests/bz/app-runtime-bridge.test.ts` 里有一条断言守着"还没接线"这个状态；
 * 等 05A-07 真接线时那条断言会红，强制同步更新证据，不会悄悄接上。
 */
import {
  assertBzDensity,
  bootstrapBzDensity,
  getBzDensityStorage,
  persistBzDensity,
  setBzDensity,
} from './density.ts'
import type {
  BzDensity,
  BzDensityBootstrapOptions,
  BzDensityBootstrapResult,
  BzDensityStorage,
  BzRuntimeResult,
} from '../types/design-system.ts'

/** 一次显式改档的结果：DOM 是否变化 + 是否落盘 */
export interface BzAppRuntimeSetResult {
  readonly applied: BzRuntimeResult
  readonly persisted: boolean
  readonly storageError: string | null
}

export interface BzAppRuntimeHandle {
  /** 首屏解析出的档位（storage 命中则为存储值，否则为 fallback） */
  readonly density: BzDensity
  readonly source: 'storage' | 'fallback'
  /** 完整初始化结果，供诊断/日志使用 */
  readonly bootstrap: BzDensityBootstrapResult
  /** 用户显式改档：写 DOM，且**仅当真的变化**时才落盘 */
  setDensity(next: BzDensity): BzAppRuntimeSetResult
}

/**
 * 首屏初始化。必须在 `createApp().mount()` 之前调用。
 * @param options.fallback 没有存储值/存储值非法时用的档位，**必须显式给出**（BZ 不提供默认密度）
 */
export function initAppBzRuntime(options: BzDensityBootstrapOptions): BzAppRuntimeHandle {
  const bootstrapOptions: BzDensityBootstrapOptions = 'storage' in options
    ? { fallback: options.fallback, storage: options.storage ?? null }
    : { fallback: options.fallback }
  const bootstrap = bootstrapBzDensity(bootstrapOptions)

  return {
    density: bootstrap.density,
    source: bootstrap.source,
    bootstrap,
    setDensity(next: BzDensity): BzAppRuntimeSetResult {
      assertBzDensity(next)
      const applied = setBzDensity(next)
      // unchanged：没变化就不写存储（写放大）；unsupported：无 DOM（SSR）也不写
      if (applied !== 'changed') return { applied, persisted: false, storageError: null }
      const persist = 'storage' in options
        ? persistBzDensity(next, options.storage ?? null)
        : persistBzDensity(next, getBzDensityStorage())
      return { applied, persisted: persist.persisted, storageError: persist.storageError }
    },
  }
}
