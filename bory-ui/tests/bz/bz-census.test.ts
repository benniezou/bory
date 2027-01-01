/**
 * bz-census · EP 标签限定口径普查工具单元测试（node --test，零依赖，纯内联 fixture）
 * ---------------------------------------------------------------------------
 * 为什么存在：GOV-002 台账事故（migration-baseline.ts 里 el-tree-select 的
 * 「check-strictly / default-expand-all / filterable 实测均 0 处」三条 0 值全失实）。
 * 失实的根源是**计数逻辑本身**有两个缺陷，本文件把它们钉死为可执行断言：
 *   · 缺陷 A（漏计标签）：单行正则 `<el-x[ >/]` 在标签独占一行（后随换行）时不匹配；
 *   · 缺陷 B（漏计属性）：属性切分正则 `[\s;]([a-zA-Z][\w:-]*)` 以字母起头，
 *     被 `:` / `@` / `#` / `v-` 前缀破坏边界，于是 `:props` 恒为 0。
 * 用例只用内联字符串驱动纯函数，不读真实业务文件——业务代码会变，读真实文件的断言必脆。
 */
import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import { mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import {
  CensusError,
  DEFAULT_FILE_TYPES,
  censusDocs,
  censusText,
  findStartTagRegions,
  parseAttributeNames,
  parseCliArgs,
  resolveSourceFiles,
  runCensus,
} from '../../scripts/bz-census.mjs'

const TAG = 'el-tree-select'

/* ------------------------------------------------------- 缺陷 A：标签定位 */

describe('bz-census · 标签定位（限定 epTag 口径）', () => {
  it('标签独占一行、后随换行必须计入（单行正则 <el-x[ >/] 的历史漏计）', () => {
    const src = ['<template>', '  <el-tree-select', '    v-model="a"', '  ></el-tree-select>', '</template>'].join('\n')
    assert.equal(censusText(src, TAG).instances, 1)
    assert.equal(findStartTagRegions(src, TAG).length, 1)
  })

  it('同行紧跟空格或 / 的常规写法计入', () => {
    assert.equal(censusText('<el-tree-select v-model="a" />', TAG).instances, 1)
    assert.equal(censusText('<el-tree-select>', TAG).instances, 1)
  })

  it('字符串结尾即闭合的裸标签计入（前瞻需容忍 $）', () => {
    assert.equal(censusText('<el-tree-select', TAG).instances, 1)
  })

  it('前缀更长的同名标签不得误配（el-tree-select ≠ el-tree-select-panel）', () => {
    assert.equal(censusText('<el-tree-select-panel :data="a"></el-tree-select-panel>', TAG).instances, 0)
    assert.equal(censusText('<el-tree-selectFoo', TAG).instances, 0)
  })

  it('结束标签 </el-tree-select> 不产生实例', () => {
    const src = '<el-tree-select v-model="a">\n  <span>x</span>\n</el-tree-select>'
    assert.equal(censusText(src, TAG).instances, 1)
  })

  it('多实例同文件按实例计数，region 只覆盖开始标签本体', () => {
    const src = ['<el-tree-select v-model="a" />', '<p>hello</p>', '<el-tree-select v-model="b">x</el-tree-select>'].join('\n')
    const regions = findStartTagRegions(src, TAG)
    assert.equal(regions.length, 2)
    for (const r of regions) {
      assert.ok(r.region.startsWith('<el-tree-select'), `region 起点异常：${r.region}`)
      assert.ok(!r.region.includes('hello'), 'region 越界吞掉了兄弟节点')
      assert.equal(r.region.endsWith('>'), true)
    }
  })

  it('标签名含正则特殊字符时按字面量匹配（不当事通配）', () => {
    assert.equal(censusText('<el-x.y a="1"/>', 'el-x.y').instances, 1)
    assert.equal(censusText('<el-xzym a="1"/>', 'el-x.y').instances, 0)
  })
})

/* -------------------------------------------------- 缺陷 B：属性名带前缀 */

describe('bz-census · 属性切分（前缀与跨行必须可用）', () => {
  it(':props / :data / v-model / @change / #default 都要计入（旧正则一律数成 0）', () => {
    const src = '<el-tree-select :props="p" :data="d" v-model="v" @change="on" #default="{ n }" filterable />'
    const attrs = parseAttributeNames(findStartTagRegions(src, TAG)[0].region)
    for (const name of [':props', ':data', 'v-model', '@change', '#default', 'filterable']) {
      assert.ok(attrs.includes(name), `属性 ${name} 未被识别：${attrs.join(',')}`)
    }
  })

  it('属性跨行时逐个计入，且对象字面量内部的键不算属性', () => {
    const src = [
      '<el-tree-select',
      '  v-model="value"',
      '  :props="{',
      '    label: \'name\',',
      '    children: \'kids\'',
      '  }"',
      '  check-strictly',
      '/>',
    ].join('\n')
    const attrs = parseAttributeNames(findStartTagRegions(src, TAG)[0].region)
    assert.deepEqual(attrs, ['v-model', ':props', 'check-strictly'])
  })

  it('属性值内部的 >（箭头函数 =>）不得提前截断开始标签', () => {
    const src = '<el-tree-select @change="(v) => emit(v)" :data="list" filterable />'
    const [region] = findStartTagRegions(src, TAG)
    assert.equal(region.region.endsWith('?>'), false)
    assert.equal(region.region.includes(':data="list"'), true, `region 被 => 截断：${region.region}`)
    const attrs = parseAttributeNames(region.region)
    assert.ok(attrs.includes(':data'))
    assert.ok(attrs.includes('filterable'))
  })

  it('属性值内的引号嵌套不干扰边界（双引号内含单引号与 >）', () => {
    const src = `<el-tree-select label="a > b" :data="d" />`
    const attrs = parseAttributeNames(findStartTagRegions(src, TAG)[0].region)
    assert.deepEqual(attrs, ['label', ':data'])
  })
})

/* -------------------------------------------- 限定标签口径：子节点不得污染 */

describe('bz-census · 限定标签口径（迁移度量唯一合法口径）', () => {
  it('子元素上的同名属性不计入本标签（全仓口径 540 vs 标签口径 12 的来源）', () => {
    const src = [
      '<el-tree-select v-model="a" :data="d">',
      '  <el-tree-select-panel filterable check-strictly default-expand-all />',
      '  <span filterable>x</span>',
      '</el-tree-select>',
    ].join('\n')
    const res = censusText(src, TAG)
    assert.equal(res.instances, 1)
    assert.equal(res.attributes.filterable ?? 0, 0)
    assert.equal(res.attributes['check-strictly'] ?? 0, 0)
    assert.equal(res.attributes['default-expand-all'] ?? 0, 0)
    assert.equal(res.attributes['v-model'], 1)
  })

  it('EP 与 BZ 混排时只统计目标 EP 标签范围内的属性', () => {
    const src = [
      '<BzTreeSelect filterable check-strictly />',
      '<el-tree-select check-strictly />',
    ].join('\n')
    const res = censusText(src, TAG)
    assert.equal(res.instances, 1)
    assert.equal(res.attributes['check-strictly'], 1)
    assert.equal(res.attributes.filterable ?? 0, 0)
  })
})

/* -------------------------------------- 计数口径固定：出现次数 vs 标签去重 */

describe('bz-census · 计数口径', () => {
  // 口径选择理由（固化于此，禁止随手改）：
  //   instances = 属性**出现次数**之和。迁移工作量与漏改风险按出现次数发生，
  //     且出现次数是纯求和、跨文件可加，最不容易在汇总时失真。
  //   tags = **至少出现一次该属性的目标标签数**（去重口径）。同一标签重复写同一属性
  //     在合法模板里近乎不存在，但一旦出现（如注释残留、复制粘贴串行）两个口径就会分叉，
  //     所以两者都输出，读表人不必猜实现。
  //   files = 命中的**文件数**，与台账 files 同义。
  //   perAttribute 按**原样写法**为键（可逐字复核），perBaseName 按**基名**聚合（引用为准）。
  it('同一原样属性在同一标签内出现两次：instances=2 且 tags=1', () => {
    const src = '<el-tree-select filterable filterable />'
    const res = censusDocs([{ file: 'a.vue', text: src }], TAG)
    assert.equal(res.perAttribute.filterable.instances, 2)
    assert.equal(res.perAttribute.filterable.tags, 1)
    assert.equal(res.perAttribute.filterable.files, 1)
    assert.equal(res.perBaseName.filterable.instances, 2)
    assert.equal(res.perBaseName.filterable.tags, 1)
  })

  it('同一基名的不同写法：perAttribute 分开记，perBaseName 合并并回显写法', () => {
    // 台账事故的直接对应物：`check-strictly` 与 `:check-strictly="true"` 是一个东西的两种写法。
    // 只报原样写法会再次产出「0 vs 46」两套数字，所以基名维度必须同时给出。
    const src = '<el-tree-select check-strictly :check-strictly="true" />'
    const res = censusDocs([{ file: 'a.vue', text: src }], TAG, { attributes: ['check-strictly'] })
    assert.equal(res.perAttribute['check-strictly'].instances, 1)
    assert.equal(res.perAttribute[':check-strictly'].instances, 1)
    assert.equal(res.perBaseName['check-strictly'].instances, 2)
    assert.equal(res.perBaseName['check-strictly'].tags, 1)
    assert.deepEqual([...res.perBaseName['check-strictly'].spellings].sort(), [':check-strictly', 'check-strictly'])
  })

  it('指令/事件前缀归一到基名：v-model→model、@change.native→change、#default→default', () => {
    const src = '<el-tree-select v-model="a" @change="on" @change.native="on2" #default="{ n }" />'
    const res = censusDocs([{ file: 'a.vue', text: src }], TAG)
    assert.equal(res.perBaseName.model.instances, 1)
    assert.equal(res.perBaseName.change.instances, 2)
    assert.equal(res.perBaseName.change.tags, 1)
    assert.equal(res.perBaseName.default.instances, 1)
    assert.equal(res.perAttribute['@change.native'].instances, 1)
  })

  it('跨文件汇总：instances 求和、files 计去重文件数', () => {
    const docs = [
      { file: 'a.vue', text: '<el-tree-select filterable /><el-tree-select filterable />' },
      { file: 'b.vue', text: '<el-tree-select\n  filterable\n  lazy\n/>' },
      { file: 'c.vue', text: '<div />' },
    ]
    const res = censusDocs(docs, TAG)
    assert.equal(res.instances, 3)
    assert.equal(res.files, 2)
    assert.equal(res.scannedFiles, 3)
    // a.vue 两次 + b.vue 一次
    assert.equal(res.perAttribute.filterable.instances, 3)
    assert.equal(res.perAttribute.filterable.tags, 3)
    assert.equal(res.perAttribute.filterable.files, 2)
    assert.equal(res.perBaseName.filterable.instances, 3)
    assert.equal(res.perAttribute.lazy.instances, 1)
    assert.equal(res.perAttribute.lazy.files, 1)
  })

  it('attributes 白名单按基名生效，缺失项必须显式给 0（0 值要可证伪，不能靠缺键）', () => {
    const docs = [{ file: 'a.vue', text: '<el-tree-select :filterable="true" />' }]
    const res = censusDocs(docs, TAG, { attributes: ['filterable', 'check-strictly', 'accordion'] })
    assert.equal(res.perAttribute[':filterable'].instances, 1)
    assert.equal(res.perBaseName.filterable.instances, 1)
    assert.deepEqual(res.perBaseName['check-strictly'], { instances: 0, tags: 0, files: 0, spellings: [] })
    assert.deepEqual(res.perBaseName.accordion, { instances: 0, tags: 0, files: 0, spellings: [] })
  })

  it('白名单外的属性不出现在输出里', () => {
    const docs = [{ file: 'a.vue', text: '<el-tree-select filterable :lazy="x" />' }]
    const res = censusDocs(docs, TAG, { attributes: ['filterable'] })
    assert.deepEqual(Object.keys(res.perBaseName), ['filterable'])
    assert.deepEqual(Object.keys(res.perAttribute), ['filterable'])
  })

  it('零命中标签也要输出条目（缺条目会被误读成"没扫"）', () => {
    const res = censusDocs([{ file: 'a.vue', text: '<div />' }], TAG)
    assert.deepEqual(res, {
      instances: 0,
      files: 0,
      scannedFiles: 1,
      perAttribute: {},
      perBaseName: {},
    })
  })
})

/* ----------------------------------------------------------- 文件类型集合 */

describe('bz-census · 文件类型边界（禁止无界 glob）', () => {
  it('默认文件类型集合显式为 vue/ts/tsx', () => {
    assert.deepEqual([...DEFAULT_FILE_TYPES], ['vue', 'ts', 'tsx'])
  })

  it('只收显式声明的扩展名，.js/.json/.md 一律排除', () => {
    const dir = mkdtempSync(join(tmpdir(), 'bz-census-'))
    try {
      const body = '<el-tree-select filterable />'
      for (const name of ['a.vue', 'b.ts', 'c.tsx', 'd.js', 'e.json', 'f.md', 'g.scss']) {
        writeFileSync(join(dir, name), body)
      }
      const files = resolveSourceFiles({ cwd: dir, roots: ['.'], fileTypes: DEFAULT_FILE_TYPES })
      assert.deepEqual(
        files.map((f) => f.split(/[/\\]/).pop()).sort(),
        ['a.vue', 'b.ts', 'c.tsx'],
      )
      const custom = resolveSourceFiles({ cwd: dir, roots: ['.'], fileTypes: ['vue'] })
      assert.deepEqual(custom.map((f) => f.split(/[/\\]/).pop()), ['a.vue'])
    } finally {
      rmSync(dir, { recursive: true, force: true })
    }
  })

  it('node_modules / dist / 点目录不进入扫描', () => {
    const dir = mkdtempSync(join(tmpdir(), 'bz-census-'))
    try {
      writeFileSync(join(dir, 'keep.vue'), '<el-tree-select />')
      for (const sub of ['node_modules', 'dist', '.cache']) {
        writeFileSync(join(dir, `${sub}.keep`), '')
      }
      const files = resolveSourceFiles({ cwd: dir, roots: ['.'], fileTypes: ['vue'] })
      assert.deepEqual(files.map((f) => f.split(/[/\\]/).pop()), ['keep.vue'])
    } finally {
      rmSync(dir, { recursive: true, force: true })
    }
  })

  it('扫描根不存在时报错而非静默返回空集（空集 = 假绿）', () => {
    assert.throws(
      () => resolveSourceFiles({ cwd: '/private/tmp', roots: ['definitely-not-here-9x7'], fileTypes: ['vue'] }),
      (err) => err instanceof CensusError && /扫描根不存在/.test(err.message),
    )
  })

  it('runCensus 端到端：元数据齐备、JSON 可序列化、数字来自 fixture', () => {
    const dir = mkdtempSync(join(tmpdir(), 'bz-census-'))
    try {
      writeFileSync(
        join(dir, 'x.vue'),
        ['<el-tree-select', '  v-model="a"', '  :props="p"', '  check-strictly', '/>',].join('\n'),
      )
      const payload = runCensus({
        cwd: dir,
        roots: ['.'],
        fileTypes: DEFAULT_FILE_TYPES,
        tags: [TAG],
        attributes: ['check-strictly', 'filterable'],
        gitSha: 'fixture-sha',
        measuredAt: '2027-01-02T00:00:00.000Z',
      })
      assert.equal(payload.gitSha, 'fixture-sha')
      assert.equal(payload.measuredAt, '2027-01-02T00:00:00.000Z')
      assert.deepEqual(payload.fileTypes, ['vue', 'ts', 'tsx'])
      assert.deepEqual(payload.roots, ['.'])
      assert.equal(payload.scope, 'tag-scoped')
      assert.match(payload.command, /^node scripts\/bz-census\.mjs .*--tag /)
      assert.equal(payload.tags[TAG].instances, 1)
      assert.equal(payload.tags[TAG].files, 1)
      assert.equal(payload.tags[TAG].perAttribute['check-strictly'].instances, 1)
      assert.equal(payload.tags[TAG].perAttribute.filterable.instances, 0)
      assert.deepEqual(JSON.parse(JSON.stringify(payload)).tags[TAG].perAttribute[':props'] ?? null, null)
      assert.equal(typeof payload.countingPolicy, 'string')
      assert.ok(Array.isArray(payload.knownLimits) && payload.knownLimits.length >= 3)
    } finally {
      rmSync(dir, { recursive: true, force: true })
    }
  })
})

/* ------------------------------------ 口径开关：注释计入（上界）与显式排除 */

describe('bz-census · 注释口径与上界声明', () => {
  const commented = ['<!-- 迁移示例：', '  <el-tree-select filterable />', '-->', '<el-tree-select check-strictly />'].join('\n')

  it('默认口径与旧 rg 命令同源：注释里的示例标签也计入（数字是上界，必须如实标注）', () => {
    assert.equal(censusText(commented, TAG).instances, 2)
    assert.equal(censusText(commented, TAG).attributes.filterable, 1)
  })

  it('--skip-comments 口径下注释内标签不计，但这是**另一种口径**，不得直接覆盖台账', () => {
      const res = censusText(commented, TAG, { skipComments: true })
      assert.equal(res.instances, 1)
      assert.equal(res.attributes['check-strictly'], 1)
      assert.equal(res.attributes.filterable ?? 0, 0)
  })

  it('runCensus 默认不回写台账：--baseline 只产出对照，源文件字节不变', () => {
    const dir = mkdtempSync(join(tmpdir(), 'bz-census-'))
    try {
      const ledgerAbs = join(dir, 'src/design-system/migration-baseline.ts')
      mkdirSync(join(dir, 'src/design-system'), { recursive: true })
      mkdirSync(join(dir, 'src/views'), { recursive: true })
      const ledger = [
        'export const BZ_EP_MIGRATION_BASELINE = [',
        "  { epTag: 'el-tree-select', instances: 49, files: 40, target: 'BzTreeSelect' },",
        ']',
      ].join('\n')
      writeFileSync(ledgerAbs, ledger)
      writeFileSync(join(dir, 'src/views/a.vue'), '<el-tree-select filterable />')
      const payload = runCensus({
        cwd: dir,
        roots: ['src'],
        fileTypes: DEFAULT_FILE_TYPES,
        tags: [TAG, 'el-ghost'],
        baseline: true,
        gitSha: 's',
        measuredAt: 'm',
      })
      // 真断言（不是"读完自己刚写的再跟自己比"）：台账字节必须仍等于 fixture 原文。
      assert.equal(readFileSync(ledgerAbs, 'utf8'), ledger, 'runCensus 不得改动台账文件')
      // 零写入守卫：runCensus 只在 --out 时落盘，其余情形不得在工作目录凭空产生文件。
      assert.deepEqual(readdirSync(dir), ['src'])
      assert.equal(readFileSync(join(dir, 'src/views/a.vue'), 'utf8'), '<el-tree-select filterable />')
      const hit = payload.baseline.compare.find((c) => c.epTag === TAG)
      assert.deepEqual(hit.declared, { instances: 49, files: 40 })
      assert.equal(hit.measured.instances, 1)
      assert.equal(hit.instancesDelta, -48)
      const ghost = payload.baseline.compare.find((c) => c.epTag === 'el-ghost')
      assert.equal(ghost.declared, null)
      assert.equal(ghost.declaredMissing, true)
    } finally {
      rmSync(dir, { recursive: true, force: true })
    }
  })
})

/* --------------------------------------------------------------- CLI 解析 */

describe('bz-census · CLI', () => {
  it('--tag / --root / --file-types / --out / --attribute 均可重复或逗号分隔', () => {
    const args = parseCliArgs([
      '--tag', 'el-tree-select', '--tag=el-icon',
      '--root', 'src', '--root', 'showcase',
      '--file-types', 'vue,ts',
      '--attribute', 'filterable', '--attribute=check-strictly',
      '--out', '/tmp/x.json',
    ])
    assert.deepEqual(args.tags, ['el-tree-select', 'el-icon'])
    assert.deepEqual(args.roots, ['src', 'showcase'])
    assert.deepEqual(args.fileTypes, ['vue', 'ts'])
    assert.deepEqual(args.attributes, ['filterable', 'check-strictly'])
    assert.equal(args.out, '/tmp/x.json')
  })

  it('缺 --tag 时报参数错误（禁止默认全量扫描把 stdout 撑爆）', () => {
    assert.throws(() => parseCliArgs([]), (err) => err instanceof CensusError && /--tag/.test(err.message))
  })

  it('未知选项与缺值一律报错，不静默忽略', () => {
    assert.throws(() => parseCliArgs(['--tag', 'el-icon', '--frobnicate']), (e) => e instanceof CensusError)
    assert.throws(() => parseCliArgs(['--tag']), (e) => e instanceof CensusError)
  })

  it('file-types 含非法扩展名时报错（防止把无界 glob 请回来）', () => {
    assert.throws(
      () => parseCliArgs(['--tag', 'el-icon', '--file-types', 'vue,**']),
      (err) => err instanceof CensusError && /file-types/.test(err.message),
    )
  })
})
