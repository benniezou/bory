import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')
const source = fs.readFileSync(
  path.join(uiRoot, 'src/views/hrm/person/change/index.vue'),
  'utf8'
)

test('人事异动查询区收为单行栅格并把搜索/重置放入末列', () => {
  for (const token of [
    'class="hrm-change-filter"',
    'label="员工"',
    'label="异动类型"',
    'label="审批状态"',
    'label="执行状态"',
    'class="hrm-change-filter__actions"',
    '>搜索</el-button>',
    '>重置</el-button>'
  ]) {
    assert.ok(source.includes(token), `人事异动查询区缺少契约 ${token}`)
  }

  const filterMarkup = source.slice(
    source.indexOf('class="hrm-change-filter"'),
    source.indexOf('</el-form>')
  )
  assert.ok(!filterMarkup.includes('style="width: 220px"'), '员工查询控件不得再用固定宽度撑破栅格')
  assert.ok(!filterMarkup.includes('style="width: 120px"'), '状态下拉不得再用固定宽度撑破栅格')

  const style = source.match(/<style scoped lang="scss">([\s\S]*?)<\/style>/)?.[1] || ''
  assert.ok(style.includes("@use '@/assets/styles/tokens.scss' as t;"), 'scoped 样式必须引用设计令牌')
  const filterStyle = style.match(/\.hrm-change-filter\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(filterStyle, '人事异动页必须定义 .hrm-change-filter 样式')
  assert.match(filterStyle[1], /display:\s*grid/, '查询区必须为 CSS Grid')
  assert.match(
    filterStyle[1],
    /grid-template-columns:\s*repeat\(4,\s*minmax\(0,\s*1fr\)\)\s*auto/,
    '查询区必须为 4 字段 + 操作列单行栅格'
  )
  assert.match(filterStyle[1], /align-items:\s*center/, '查询区字段需垂直居中')
  assert.match(filterStyle[1], /gap:\s*8px\s+12px/, '查询区栅格间距需固定为 8px 12px')

  const actionStyle = style.match(/\.hrm-change-filter__actions\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(actionStyle, '必须定义 .hrm-change-filter__actions 样式')
  assert.match(actionStyle[1], /justify-content:\s*flex-end/, '搜索/重置需贴右对齐')
  assert.match(actionStyle[1], /white-space:\s*nowrap/, '搜索/重置不得折行')
  assert.match(style, /@media\s*\(max-width:\s*1080px\)/, '窄屏需提供回退栅格')
  assert.ok(!/#[0-9a-fA-F]{3,8}/.test(style), '人事异动 scoped 样式不得硬编码十六进制色值')
  assert.ok(
    source.includes('<el-table-column prop="changeNo" label="异动编号" width="160" show-overflow-tooltip />'),
    '本轮只调整查询区，不得改动表格列契约'
  )
})
