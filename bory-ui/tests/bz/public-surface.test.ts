/**
 * BZ 公共出口一致性（Layer 1 · Bz / Layer 2 · BzErp）
 * ---------------------------------------------------------------
 * 为什么需要这条门禁：组件的「存在性」有三处可被误判为「可用性」——
 *   1. 目录在（`src/components/Bz/BzXxx/`）；
 *   2. 目录内有 index.ts 导出；
 *   3. **统一出口 `src/components/Bz/index.ts` 里有它**（业务层真正 import 的入口）。
 * 前两处绿、第三处漏，业务侧 `import { BzXxx } from '@/components/Bz'` 直接失败，
 * 而现有门禁（隔离扫描 / 令牌消费 / 选择器登记）都按目录遍历，**抓不到这个漏**。
 * 2026-12-31 实测：20 个组件目录 vs 18 条出口，BzPopover / BzTreeSelect 无出口。
 *
 * 判据（全部按真实文件系统与真实出口文本计算，不读任何快照清单）：
 *  A. 零遗漏：每个组件目录都在统一出口里出现；
 *  B. 零死出口：出口里每条 `./Xxx/` 都指向真实存在且带 index.ts 的目录；
 *  C. 导出名对齐：目录名 === 该目录 index.ts 的 `default as <Name>` 名；
 *  D. 下限防退化：基础层 ≥ 20、业务层 ≥ 6（删组件不能靠"顺手删出口"变绿）。
 */
import assert from 'node:assert/strict'
import { existsSync, readFileSync, readdirSync, statSync } from 'node:fs'
import { describe, it } from 'node:test'
import { fileURLToPath } from 'node:url'
import { join } from 'node:path'

const ROOT = fileURLToPath(new URL('../../', import.meta.url))
const COMPONENTS = join(ROOT, 'src/components')

interface Layer {
  name: string
  dir: string
  minCount: number
}

const LAYERS: Layer[] = [
  { name: 'Bz（Layer 1 · 基础件）', dir: join(COMPONENTS, 'Bz'), minCount: 20 },
  { name: 'BzErp（Layer 2 · 业务件）', dir: join(COMPONENTS, 'BzErp'), minCount: 6 },
]

/** 组件目录名（跳过 `_internal` 等非组件目录） */
function componentDirs(dir: string): string[] {
  return readdirSync(dir)
    .filter((name) => !name.startsWith('_') && !name.startsWith('.'))
    .filter((name) => statSync(join(dir, name)).isDirectory())
    .sort()
}

/** 统一出口文本里引用到的目录名（`export * from './Xxx/index.ts'` 与 `from './Xxx/index.ts'`） */
function exportedDirs(dir: string): string[] {
  const text = readFileSync(join(dir, 'index.ts'), 'utf8')
  const found = new Set<string>()
  for (const m of text.matchAll(/from '\.\/([A-Za-z0-9_]+)\/index\.ts'/g)) found.add(m[1])
  return [...found].sort()
}

/** 该目录 index.ts 的默认导出名（`export { default as BzXxx }`） */
function defaultExportName(dir: string, component: string): string | null {
  const file = join(dir, component, 'index.ts')
  if (!existsSync(file)) return null
  const m = readFileSync(file, 'utf8').match(/export \{ default as ([A-Za-z0-9_]+) \}/)
  return m ? m[1] : null
}

describe('BZ 公共出口 · 目录 ↔ 统一出口一致性', () => {
  it('A 零遗漏：每个组件目录都在统一出口里', () => {
    for (const layer of LAYERS) {
      const dirs = componentDirs(layer.dir)
      const exported = new Set(exportedDirs(layer.dir))
      const missing = dirs.filter((d) => !exported.has(d))
      assert.deepEqual(
        missing,
        [],
        `${layer.name} 有 ${missing.length} 个组件目录未进统一出口：${missing.join(', ')}`,
      )
    }
  })

  it('B 零死出口：出口里每条都指向真实目录', () => {
    for (const layer of LAYERS) {
      const dirs = new Set(componentDirs(layer.dir))
      const dangling = exportedDirs(layer.dir).filter((d) => !dirs.has(d) || !existsSync(join(layer.dir, d, 'index.ts')))
      assert.deepEqual(dangling, [], `${layer.name} 出口指向不存在的目录：${dangling.join(', ')}`)
    }
  })

  it('C 导出名对齐：目录名 === default as <Name>', () => {
    for (const layer of LAYERS) {
      for (const d of componentDirs(layer.dir)) {
        assert.equal(defaultExportName(layer.dir, d), d, `${layer.name}/${d} 的默认导出名与目录名不一致`)
      }
    }
  })

  it('D 下限防退化：组件数量不低于登记值', () => {
    for (const layer of LAYERS) {
      const dirs = componentDirs(layer.dir)
      assert.ok(
        dirs.length >= layer.minCount,
        `${layer.name} 组件目录只剩 ${dirs.length} 个（下限 ${layer.minCount}）——删组件不是修出口`,
      )
    }
  })
})

/**
 * E. Showcase 覆盖：每个基础件都要在演示页里以真实标签出现。
 * 为什么放这里：Showcase 是验收截图与人工评审的唯一入口，
 * 「组件有实现、有单测、但演示页看不见」会让评审凭空想象组件长什么样。
 * 2026-12-31 实测：补第 15 节之前是 12/20（缺 Switch/Textarea/InputNumber/Badge/Icon/IconButton/Popover/TreeSelect）。
 * 只查标签出现（`<Name` + 空白/`>`/`/`），不查展示次数——一次也算覆盖，避免把示例数量当契约。
 */
describe('BZ 公共出口 · Showcase 覆盖', () => {
  const SHOWCASE = join(ROOT, 'showcase/ShowcaseApp.vue')

  it('E 零缺展：每个基础件都在 Showcase 里出现', () => {
    const text = readFileSync(SHOWCASE, 'utf8')
    const missing = componentDirs(join(COMPONENTS, 'Bz')).filter(
      (name) => !new RegExp(`<${name}(?=[\\s>/])`).test(text),
    )
    assert.deepEqual(missing, [], `Showcase 未展示：${missing.join(', ')}`)
  })
})
