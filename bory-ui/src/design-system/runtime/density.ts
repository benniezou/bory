/**
 * BZ Design System · Density Runtime
 * 职责：把密度落到根节点属性 `data-bz-density`，由 tokens/density.scss 提供三档刻度。
 * 约束：
 *  - **不提供默认密度**：不传参不写值，CSS 中也不存在无属性默认档；
 *    未初始化时 --bz-control-height 等令牌为空，属「必须先显式初始化」的刻意设计。
 *  - 无 document 环境安全（返回 'unsupported'）。
 *  - 非法档位抛 TypeError。
 *  - 重复设置同一档不写 DOM（幂等）。
 */
import {
  BZ_DENSITIES,
  BZ_DENSITY_ATTRIBUTE,
  BZ_DENSITY_DATASET_KEY,
  BZ_DENSITY_STORAGE_KEY,
  type BzDensity,
  type BzDensityBootstrapOptions,
  type BzDensityBootstrapResult,
  type BzDensityPersistResult,
  type BzDensityScale,
  type BzDensityStorage,
  type BzDensityStorageRead,
  type BzRuntimeResult,
} from '../types/design-system.ts'

/**
 * 三档密度的权威刻度表（TS 侧）。
 * 必须与 src/design-system/tokens/density.scss 逐值一致，tests/bz/density-tokens.test.ts 会做交叉校验。
 */
export const BZ_DENSITY_SCALE: Readonly<Record<BzDensity, BzDensityScale>> = {
  compact: {
    controlHeight: '28px',
    tableRowHeight: '32px',
    tableFontSize: '12px',
    densityGap: '8px',
    layoutGap: '8px',
  },
  standard: {
    controlHeight: '32px',
    tableRowHeight: '40px',
    tableFontSize: '13px',
    densityGap: '12px',
    layoutGap: '12px',
  },
  comfortable: {
    controlHeight: '36px',
    tableRowHeight: '48px',
    tableFontSize: '14px',
    densityGap: '16px',
    layoutGap: '16px',
  },
}

function getRootElement(): HTMLElement | null {
  if (typeof document === 'undefined' || !document) return null
  const root = document.documentElement
  return root ?? null
}

export function isBzDensityRuntimeAvailable(): boolean {
  return getRootElement() !== null
}

export function assertBzDensity(value: unknown): asserts value is BzDensity {
  if (typeof value !== 'string' || !BZ_DENSITIES.includes(value as BzDensity)) {
    throw new TypeError(
      `[BZ] 非法密度档 ${String(value)}，允许值：${BZ_DENSITIES.join(' | ')}`,
    )
  }
}

export function getBzDensity(): BzDensity | null {
  const root = getRootElement()
  if (!root) return null
  const current = root.dataset[BZ_DENSITY_DATASET_KEY]
  return BZ_DENSITIES.includes(current as BzDensity) ? (current as BzDensity) : null
}

/** 读取当前档位的刻度表；未初始化返回 null */
export function getBzDensityScale(): BzDensityScale | null {
  const density = getBzDensity()
  return density ? BZ_DENSITY_SCALE[density] : null
}

/**
 * 从某个元素向上解析「最近的有效密度」，用于诊断与调试。
 * 为什么需要它：`getBzDensity()` 只读根节点，而 BZ 允许在局部容器上声明密度
 * （`:root[data-bz-density]` 已改为容器无关 `[data-bz-density='x']`）。
 * 若组件身处局部容器、根节点又未声明，只看根就会把「已初始化」误报成未初始化。
 * 规则：从元素自身开始向上逐级读 `data-bz-density`，非法值跳过（不视为已初始化），
 * 一级都没有才回落到根节点。
 */
export function resolveBzDensityFromElement(element: Element | null): BzDensity | null {
  let cursor: Element | null = element
  while (cursor) {
    const raw = typeof cursor.getAttribute === 'function'
      ? cursor.getAttribute(BZ_DENSITY_ATTRIBUTE)
      : null
    if (raw && BZ_DENSITIES.includes(raw as BzDensity)) return raw as BzDensity
    cursor = cursor.parentElement
  }
  return getBzDensity()
}

/**
 * 设置密度档位。返回 changed / unchanged / unsupported。
 */
export function setBzDensity(density: BzDensity): BzRuntimeResult {
  assertBzDensity(density)
  const root = getRootElement()
  if (!root) return 'unsupported'
  if (root.dataset[BZ_DENSITY_DATASET_KEY] === density) return 'unchanged'
  root.dataset[BZ_DENSITY_DATASET_KEY] = density
  return 'changed'
}

/** 清除密度属性（回到「未初始化」状态，令牌为空） */
export function clearBzDensity(): BzRuntimeResult {
  const root = getRootElement()
  if (!root) return 'unsupported'
  if (root.dataset[BZ_DENSITY_DATASET_KEY] === undefined) return 'unchanged'
  delete root.dataset[BZ_DENSITY_DATASET_KEY]
  return 'changed'
}

/* ------------------------------------------------------------------------------------------------
 * 持久化与首屏初始化（05A-07 Runtime 接线的服务层；本文件是密度属性的**唯一写入方**）
 *
 * 六条口径（与审计页骨架的差异都写在这里，别在别处再实现一遍）：
 *  1. **读路径零写入**：bootstrap/read 都不写存储。写入只发生在显式 persistBzDensity()。
 *     （骨架的 applyBzDensity 每次调用都 setItem，且 persistDefault 会在非法值上覆写成 standard，
 *      把「存储里有脏数据」这个证据直接销毁。）
 *  2. **非法存储值不覆写**：解析不出合法档位就用 fallback，并把 raw 原样回传供诊断。
 *  3. **存储抛错不影响首屏**：Safari 私密模式 / quota 超限时 getItem、setItem 都可能抛，
 *     这里全部 try/catch，DOM 该写还写 —— 首屏绝不能停在「未初始化」（那会走 40px 诊断兜底 + 描红）。
 *  4. **fallback 必须由调用方给**：系统层不内置 'standard'（冻结规则：BZ 不提供默认密度）。
 *  5. **幂等**：已初始化成同一档时 applied='unchanged'（沿用 setBzDensity 语义）。
 *  6. **SSR 安全**：无 document 时 applied='unsupported'，但仍然返回解析结果，调用方可自行决定。
 * ---------------------------------------------------------------------------------------------- */

/** 取全局 localStorage；访问 getter 本身可能抛（私密模式），所以连取都包在 try 里 */
export function getBzDensityStorage(): BzDensityStorage | null {
  try {
    return (globalThis as { localStorage?: BzDensityStorage }).localStorage ?? null
  } catch {
    return null
  }
}

function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : String(error)
}

/** 只读：返回解析结果 + 原始值 + 错误，不抛、不写 */
export function readPersistedBzDensity(
  storage: BzDensityStorage | null = getBzDensityStorage(),
): BzDensityStorageRead {
  if (!storage) return { density: null, raw: null, storageError: 'storage-unavailable' }
  try {
    const raw = storage.getItem(BZ_DENSITY_STORAGE_KEY)
    const normalized = typeof raw === 'string' ? raw.trim() : raw
    const density = (BZ_DENSITIES as readonly string[]).includes(normalized as string)
      ? (normalized as BzDensity)
      : null
    return { density, raw, storageError: null }
  } catch (error) {
    return { density: null, raw: null, storageError: errorMessage(error) }
  }
}

/** 显式写入：调用方明确要持久化时才用（用户改档、或确认要落默认档） */
export function persistBzDensity(
  density: BzDensity,
  storage: BzDensityStorage | null = getBzDensityStorage(),
): BzDensityPersistResult {
  assertBzDensity(density)
  if (!storage) return { persisted: false, storageError: 'storage-unavailable' }
  try {
    storage.setItem(BZ_DENSITY_STORAGE_KEY, density)
    return { persisted: true, storageError: null }
  } catch (error) {
    return { persisted: false, storageError: errorMessage(error) }
  }
}

/**
 * 首屏初始化：读存储 → 有效则用它 → 否则用调用方给的 fallback → 写 DOM。
 * 时序约束：必须在 createApp().mount() **之前**调用，否则首帧会落在「未初始化」态。
 */
export function bootstrapBzDensity(options: BzDensityBootstrapOptions): BzDensityBootstrapResult {
  if (!options || typeof options !== 'object' || options.fallback === undefined) {
    throw new TypeError('[BZ] bootstrapBzDensity 需要显式 fallback（BZ 不提供默认密度）')
  }
  // 先校验全部入参，保证非法 fallback 时一个 DOM 都不写
  assertBzDensity(options.fallback)

  const read = 'storage' in options ? readPersistedBzDensity(options.storage ?? null) : readPersistedBzDensity()
  const density = read.density ?? options.fallback
  const applied = setBzDensity(density)

  return {
    density,
    source: read.density ? 'storage' : 'fallback',
    applied,
    raw: read.raw,
    storageError: read.storageError,
  }
}
