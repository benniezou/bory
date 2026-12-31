/**
 * BZ 隔离面 · 源码级禁用符号扫描（组件层 / Showcase / 组件测试）
 * -------------------------------------------------------------------------
 * `token-graph.test.ts` 的同类断言只覆盖 `src/design-system/**`。而真正容易“顺手
 * import 一下”的地方恰恰在另外三块：
 *  · `src/components/Bz/**`   —— 弹层提示想用 ElMessage、按钮想做 loading 指令；
 *  · `showcase/**`            —— 演示页为了“看起来像真系统”引入 EP 样式或 $modal；
 *  · `tests/component/**`     —— 测试辅助为了省事挂 EP 的全局组件。
 * 这三块一旦混入 EP，硬隔离就在“产品代码干净、展示与测试脏”的状态下失去意义
 * （Showcase 是验收截图来源，测试是回归基线）。
 *
 * 口径：先剥注释再匹配，因此注释里写“.el-* 禁止”不算违规；字符串字面值照常拦截
 * （`from 'element-plus'`、`.el-button` 这类真实引用都会命中）。
 * 不扫 `tests/bz/**`：契约测试本身就要写出这些禁用词来断言“不得出现”。
 */

import { readFileSync, readdirSync, statSync } from 'node:fs'
import { join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'
import assert from 'node:assert/strict'
import { describe, it } from 'node:test'

const ROOT = fileURLToPath(new URL('../../', import.meta.url))
const SCAN_ROOTS = [
  'src/components/Bz',
  'src/components/BzErp',
  'src/design-system',
  'showcase',
  'tests/component',
]
const SCAN_EXT = ['.ts', '.vue', '.scss', '.html']

/**
 * 精确豁免清单（逐路径列举，禁止目录级通配；SCAN_ROOTS 不缩小、其他规则不放宽）
 * 仅豁免主仓存量的三个孤立 spec：它们断言的是主仓既有令牌体系与既有分页/标签实现，
 * 天然含 `--el-` / `.el-` / `--bory-` 等存量命名，不属于 BZ 隔离面资产，按 D1 决策
 * 保留原文件、不删不覆盖。
 *
 * 三条护栏（见下方断言）：
 *  ① 清单内容必须与这里的字面量完全一致 —— 想多豁免一个文件必须先改这条断言，无法悄悄扩张；
 *  ② 清单里每个路径都必须位于 `tests/component/` 下 —— 结构上不可能豁免 BZ 自身资产；
 *  ③ 实际跳过集合必须是清单的子集 —— 不产生清单之外的豁免。
 * 这三个孤立 spec 是主仓未跟踪的 WIP，在干净检出（CI / 全新 clone）里并不存在，
 * 因此「清单必须逐条命中」不做硬性要求：文件不存在即无需豁免，门禁照常全量扫描。
 */
const EXEMPT_EXACT = [
  'tests/component/bz-pagination.spec.ts',
  'tests/component/bz-tag.spec.ts',
  'tests/component/tokens.spec.ts',
]

/** 被禁符号 → 为什么禁（报错信息里直接给出，省去查文档） */
const FORBIDDEN: Array<{ pattern: string; why: string }> = [
  { pattern: 'element-plus', why: 'Element Plus 运行时依赖（含 import 与 CSS 入口）' },
  { pattern: '--el-', why: 'Element Plus CSS 变量命名空间' },
  { pattern: '.el-', why: 'Element Plus 类选择器' },
  { pattern: '--bory-', why: '已作废的旧令牌命名空间（BZ 不得建兼容层）' },
  { pattern: 'Bory', why: '替代前缀（Bory*/.bory-*/data-bory-*）：命名已冻结为 BZ，双前缀并存会做出两套契约' },
  { pattern: '.bory-', why: '替代类名前缀（冻结为 .bz-*，与登记表 selector-registry 不一致即门禁失效）' },
  { pattern: 'data-bory-', why: '替代属性前缀：属性契约与导出名必须整体切换，禁止长期双轨（半改名最危险）' },
  { pattern: 'components/Erp', why: '业务组件层（Erp*）只能组合基础层；基础层反向依赖业务组件会让分层塌陷（2026-12-30 规则）' },
  { pattern: '--erp-', why: '存量 ERP 命名空间：BZ 只许 --bz-*，桥接层必须放应用侧（src/assets/styles），不得进 BZ 包' },
  { pattern: '@layer', why: 'CSS 分层会反转优先级：未分层样式胜过分层，BZ 若被包进 layer 会被存量 .el-* 压住' },
  { pattern: '$modal', why: '存量 ERP 的 EP 弹层封装（BZ 用自己的 BzDialog）' },
  { pattern: 'v-loading', why: 'Element Plus 指令（BZ 用 loading 属性）' },
  { pattern: 'ElMessage', why: 'Element Plus 全局反馈 API（BZ 尚未建 Message，不得借用）' },
  { pattern: 'ElMessageBox', why: 'Element Plus 全局确认框（BZ 尚未建 Confirm，不得借用）' },
  { pattern: 'ElLoading', why: 'Element Plus 加载服务（BZ 用组件 loading 态）' },
  { pattern: 'ElNotification', why: 'Element Plus 全局通知（BZ 尚未建）' },
]

function walk(dir: string, out: string[]): void {
  let entries: string[]
  try {
    entries = readdirSync(dir)
  } catch {
    return
  }
  for (const name of entries) {
    const abs = join(dir, name)
    if (statSync(abs).isDirectory()) walk(abs, out)
    else if (SCAN_EXT.some((ext) => name.endsWith(ext))) out.push(abs)
  }
}

/** 剥掉行注释与块注释，保留字符串字面值（注释里的示例不算违规） */
function stripComments(text: string): string {
  return text
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/^[ \t]*<!--[\s\S]*?-->/gm, '')
    .replace(/^[ \t]*\/\/.*$/gm, '')
    .replace(/\/\/.*$/gm, '')
}

describe('BZ 隔离面 · 组件层/Showcase/测试不得引用 EP 或旧命名', () => {
  it('扫描范围内零命中', () => {
    const files: string[] = []
    for (const rel of SCAN_ROOTS) walk(join(ROOT, rel), files)

    const offenders: string[] = []
    const exempt = new Set<string>(EXEMPT_EXACT)
    const skipped = new Set<string>()
    for (const abs of files) {
      const rel = relative(ROOT, abs)
      if (exempt.has(rel)) {
        skipped.add(rel)
        continue
      }
      const text = stripComments(readFileSync(abs, 'utf8'))
      for (const { pattern, why } of FORBIDDEN) {
        if (text.includes(pattern)) {
          offenders.push(`${rel} 命中「${pattern}」→ ${why}`)
        }
      }
    }
    assert.deepEqual(
      [...skipped].sort(),
      EXEMPT_EXACT.filter((rel) => skipped.has(rel)).sort(),
      '出现清单之外的豁免：豁免集合必须是 EXEMPT_EXACT 的子集',
    )
    assert.deepEqual(offenders, [], `\n${offenders.join('\n')}`)
  })

  it('豁免清单本身受护栏约束（不可悄悄扩张）', () => {
    // ① 清单内容必须与字面量一致：想多豁免一个文件，必须先改这条断言，改动会留在 diff 里
    assert.deepEqual(
      EXEMPT_EXACT,
      [
        'tests/component/bz-pagination.spec.ts',
        'tests/component/bz-tag.spec.ts',
        'tests/component/tokens.spec.ts',
      ],
      '豁免清单被改动：扩豁免必须同时修改本断言并说明理由',
    )
    // ② 结构上不可能豁免 BZ 自身资产
    for (const rel of EXEMPT_EXACT) {
      assert.ok(rel.startsWith('tests/component/'), `豁免路径 ${rel} 不在 tests/component/ 下，禁止豁免 BZ 资产`)
      assert.ok(!rel.includes('Bz') || rel.endsWith('.spec.ts'), `豁免路径 ${rel} 指向 BZ 资产`)
    }
  })

  it('扫描范围非空（防止目录改名后静默通过）', () => {
    const files: string[] = []
    for (const rel of SCAN_ROOTS) walk(join(ROOT, rel), files)
    assert.ok(files.length >= 30, `只扫到 ${files.length} 个文件，疑似目录结构已变`)
    for (const rel of SCAN_ROOTS) {
      const own: string[] = []
      walk(join(ROOT, rel), own)
      assert.ok(own.length > 0, `扫描根 ${rel} 不存在或为空`)
    }
  })
})
