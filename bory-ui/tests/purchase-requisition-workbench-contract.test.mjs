import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')
const pageSource = fs.readFileSync(
  path.join(uiRoot, 'src/views/erp/purchase/order/requisition/index.vue'),
  'utf8'
)

test('采购申请查询区单行栅格对齐且操作列贴右', () => {
  for (const token of [
    'class="requisition-filter"',
    'label="申请单号"',
    'label="来源类型"',
    'label="审批状态"',
    'label="单据状态"',
    'class="requisition-filter__actions"',
    '>搜索</el-button>',
    '>重置</el-button>'
  ]) {
    assert.ok(pageSource.includes(token), `采购申请查询区缺少契约 ${token}`)
  }

  const styleBlock = pageSource.match(/<style scoped lang="scss">([\s\S]*?)<\/style>/)
  assert.ok(styleBlock, '采购申请页必须补充 scoped 样式块')
  const style = styleBlock[1]
  assert.ok(style.includes("@use '@/assets/styles/tokens.scss' as t;"), 'scoped 样式必须引用设计令牌')
  assert.match(style, /\.app-container\s*>\s*\.requisition-filter\.el-form--inline\s*\{/, '查询区覆盖必须限定在本页 requisition-filter，避免影响其他存量页面')
  assert.match(style, /grid-template-columns:\s*repeat\(4,\s*minmax\(160px,\s*1fr\)\)\s*auto/, '查询区必须为 4 字段 + 操作列单行栅格')
  assert.match(style, /gap:\s*8px\s+12px/, '查询区栅格间距需固定为 8px 12px')
  assert.match(style, /align-items:\s*center/, '查询区栅格需垂直居中')
  assert.match(style, /grid-column:\s*auto/, '操作项不得再独占整行')
  assert.match(style, /justify-self:\s*end/, '操作项需贴右对齐')
  assert.match(style, /flex-shrink:\s*0/, '操作项不得收缩')
  assert.match(style, /margin-top:\s*0/, '操作项不得保留独立行顶部外边距')
  assert.match(style, /@media\s*\(max-width:\s*1080px\)/, '窄屏需提供 3 列回退')
  assert.match(style, /@media\s*\(max-width:\s*760px\)/, '更窄屏需提供 2 列回退')
  assert.ok(!/#[0-9a-fA-F]{3,8}/.test(style), '采购申请 scoped 样式不得硬编码十六进制色值')
})

test('采购申请表格列宽收紧且操作列固定单行', () => {
  for (const token of [
    '<el-table-column label="申请单号" prop="prNo" width="150" class-name="requisition-col-no" />',
    '<el-table-column label="申请日期" prop="applyDate" width="110" align="center" />',
    '<el-table-column label="期望到货" prop="requiredDate" width="110" align="center" />',
    '<el-table-column label="来源类型" width="105" align="center">',
    '<el-table-column label="来源单据号" prop="sourceRefNo" width="150" show-overflow-tooltip>',
    '<el-table-column label="审批状态" width="96" align="center">',
    '<el-table-column label="单据状态" width="96" align="center">',
    '<el-table-column label="备注" prop="remark" min-width="180" show-overflow-tooltip>',
    '<el-table-column label="操作" align="center" width="220" fixed="right" class-name="small-padding fixed-width requisition-col-actions">',
    '@row-dblclick="handleDetail"'
  ]) {
    assert.ok(pageSource.includes(token), `采购申请表格列宽/操作契约缺失: ${token}`)
  }
  for (const label of ['详情', '修改', '审批', '转订单', '删除']) {
    assert.match(pageSource, new RegExp(`>\\s*${label}\\s*</el-button>`), `采购申请操作按钮不得被改动: ${label}`)
  }

  const style = pageSource.match(/<style scoped lang="scss">([\s\S]*?)<\/style>/)?.[1] || ''
  assert.match(style, /:deep\(\.requisition-col-no \.cell\)\s*\{[^}]*font-variant-numeric:\s*tabular-nums;/, '申请单号需使用等宽数字')
  assert.match(style, /:deep\(\.requisition-col-actions \.cell\)\s*\{[^}]*white-space:\s*nowrap;/, '操作列需强制单行不折行')
  assert.match(style, /:deep\(\.requisition-col-actions \.cell \.el-button \+ \.el-button\)\s*\{[^}]*margin-left:\s*10px;/, '操作列 220px 下按钮间距需收到 10px，避免 4 个按钮溢出裁剪“删除”文案')
})
