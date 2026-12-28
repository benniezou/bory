import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')

function read(rel) {
  return fs.readFileSync(path.join(uiRoot, rel), 'utf8')
}

const PAGE_CONTRACTS = [
  {
    name: '入库操作',
    rel: 'src/views/erp/inv/operation/receipt/index.vue',
    listKey: 'INV_RECEIPT_LIST_KEY',
    leftLabel: '入库单号',
    apiRel: 'src/api/erp/inv/operation/receipt.ts',
    listFn: 'listReceipt',
    writable: true
  },
  {
    name: '出库操作',
    rel: 'src/views/erp/inv/operation/issue/index.vue',
    listKey: 'INV_ISSUE_LIST_KEY',
    leftLabel: '出库单号',
    apiRel: 'src/api/erp/inv/operation/issue.ts',
    listFn: 'listIssue',
    writable: true
  },
  {
    name: '库存调拨',
    rel: 'src/views/erp/inv/operation/transfer/index.vue',
    listKey: 'INV_TRANSFER_LIST_KEY',
    leftLabel: '调拨单号',
    apiRel: 'src/api/erp/inv/operation/transfer.ts',
    listFn: 'listTransfer',
    writable: true
  },
  {
    name: '库存盘点',
    rel: 'src/views/erp/inv/operation/count/index.vue',
    listKey: 'INV_COUNT_LIST_KEY',
    leftLabel: '盘点单号',
    apiRel: 'src/api/erp/inv/operation/count.ts',
    listFn: 'listCount',
    writable: true
  },
  {
    name: '库存查询',
    rel: 'src/views/erp/inv/stock/index.vue',
    listKey: 'INV_STOCK_LIST_KEY',
    leftLabel: '物料编码',
    apiRel: 'src/api/erp/inv/stock/stock.ts',
    listFn: 'pageStock',
    writable: false
  }
]

test('库存工作台共享样式与列宽令牌覆盖状态语义和幂等请求号', async () => {
  const scss = read('src/assets/styles/inventory-workbench.scss')
  for (const token of [
    '.inv-search-card',
    '.inv-table-card',
    '.inv-filter',
    '.inv-filter__actions',
    '.inv-filter__advanced',
    '.inv-workbench-bar',
    '.inv-action-group',
    '.inv-status',
    '.inv-empty',
    '.inv-pagination',
    '--inv-filter-cols',
    'minmax(0, 1fr)',
    'repeat(var(--inv-filter-cols, 4), minmax(0, 1fr)) auto',
    'align-self: end',
    'justify-content: flex-start',
    'var(--status-draft)',
    'var(--status-pending)',
    'var(--status-posted)',
    'var(--status-reversed)',
    '@media (max-width: 1080px)',
    '@media (max-width: 760px)'
  ]) {
    assert.ok(scss.includes(token), `inventory-workbench.scss 缺少共享规范 ${token}`)
  }
  assert.match(scss, /\.inv-filter\s*\{[\s\S]*?display:\s*grid/, '筛选区必须是 CSS Grid')
  assert.ok(!/#[0-9a-fA-F]{3,8}/.test(scss), '共享库存样式不得硬编码十六进制色值，只能引用设计令牌')
  assert.ok(read('src/assets/styles/index.scss').includes("@use './inventory-workbench.scss'"), 'index.scss 必须引入库存工作台共享样式')

  const workbench = await import(new URL('../src/views/erp/inv/inventoryWorkbench.ts', import.meta.url).href)
  assert.equal(workbench.formatInvQty(undefined), '0.000')
  assert.equal(workbench.formatInvQty(null), '0.000')
  assert.equal(workbench.formatInvQty('12.3'), '12.300')
  assert.equal(workbench.invStatusTone('DRAFT'), 'draft')
  assert.equal(workbench.invStatusTone('PENDING_AUDIT'), 'pending')
  assert.equal(workbench.invStatusTone('AUDITED'), 'info')
  assert.equal(workbench.invStatusTone('POSTED'), 'posted')
  assert.equal(workbench.invStatusTone('REVERSED'), 'reversed')
  assert.equal(workbench.invStatusTone('CANCELLED'), 'muted')
  assert.equal(workbench.invStatusLabel('DRAFT', []), '草稿')
  assert.equal(workbench.invStatusLabel('POSTED', [{ value: 'POSTED', label: '已记账' }]), '已记账')

  const widths = Object.values(workbench.INV_COLUMN_WIDTH)
  assert.ok(widths.length >= 10, '列宽 Token 必须覆盖单据编号/类型/仓库/日期/状态/数量/来源单号/过账时间/操作')
  assert.ok(widths.every((value) => Number.isInteger(value) && value > 0), '列宽 Token 必须为正整数')
  for (const key of ['docNo', 'type', 'warehouse', 'date', 'handler', 'status', 'qty', 'sourceDocNo', 'postedTime', 'operation']) {
    assert.ok(Number.isInteger(workbench.INV_COLUMN_WIDTH[key]), `列宽 Token 缺少 ${key}`)
  }

  const firstKey = 'bory:POST:STOCK_RECEIPT:3001:abcd1234ef567890:nonce:1'
  const secondKey = 'bory:POST:STOCK_RECEIPT:3001:abcd1234ef567890:nonce:2'
  const firstId = workbench.shortPostRequestId(firstKey)
  assert.ok(firstId.length > 0 && firstId.length <= 64, '过账 requestId 必须适配 inv_receipt.post_request_id varchar(64)')
  assert.equal(workbench.shortPostRequestId(firstKey), firstId, '同一幂等键重试必须得到稳定 requestId')
  assert.notEqual(workbench.shortPostRequestId(secondKey), firstId, '不同幂等键必须得到不同 requestId')
  assert.ok(firstId.length <= 64)
})

test('入库操作页：4 字段同行栅格、可折叠高级筛选与固定列契约', () => {
  const source = read('src/views/erp/inv/operation/receipt/index.vue')
  assert.ok(source.includes('class="inv-search-card"'), '入库查询区必须使用共享查询卡片')
  assert.ok(source.includes('class="inv-filter"'), '入库筛选必须使用共享栅格')
  assert.ok(source.includes('label-position="top"'), '筛选标签统一上置')
  assert.ok(source.includes('@submit.prevent="handleQuery"'), '表单回车必须统一走查询方法')
  assert.ok(!source.includes(':inline="true"'), '入库筛选不得继续使用 inline 错位布局')
  assert.ok(source.includes('class="inv-filter__actions"'), '查询/重置必须放在栅格贴边操作列')
  for (const label of ['入库单号', '入库类型', '单据状态', '仓库']) {
    assert.ok(source.includes(`label="${label}"`), `入库首行筛选缺少字段 ${label}`)
  }

  assert.ok(source.includes('showAdvanced'), '入库页必须提供高级筛选折叠状态')
  assert.ok(source.includes('高级筛选'), '入库页必须提供高级筛选入口')
  assert.ok(source.includes('v-show="showAdvanced"'), '高级筛选区必须可折叠')
  for (const label of ['入库日期范围', '来源单据号', '过账状态']) {
    assert.ok(source.includes(`label="${label}"`), `入库高级筛选缺少字段 ${label}`)
  }
  assert.ok(source.includes('type="daterange"'), '入库日期范围必须使用日期区间控件')
  assert.ok(source.includes('value-format="YYYY-MM-DD"'), '入库日期范围必须提交 YYYY-MM-DD')
  for (const token of ['beginDate', 'endDate', 'receiptDateRange', 'sourceDocNo', 'postStatus']) {
    assert.ok(source.includes(token), `入库高级筛选缺少查询参数字段 ${token}`)
  }

  assert.ok(source.includes('class="inv-table-card"'), '入库表格必须使用共享表格卡片')
  assert.ok(source.includes('class="inv-workbench-bar"'), '入库表头必须提供工作台状态条')
  assert.ok(source.includes('pagePostedCount'), '入库状态条必须展示本页汇总占位')
  assert.ok(source.includes('class="aerps-grid-table inv-grid"'), '入库表格必须复用工作台网格规范')
  assert.match(source, /label="入库单号"[^>]*fixed="left"/, '入库单号必须固定左侧')
  assert.ok(source.includes('erp-code cell-mono'), '入库单号必须使用等宽编号样式')
  assert.match(source, /label="总数量"[^>]*class-name="cell-num"/, '总数量列必须右对齐等宽数字')
  assert.ok(source.includes('cell-num'), '数值列必须复用等宽数字样式')
  assert.ok(source.includes('inv-status'), '单据状态必须使用低饱和语义状态标签')
  assert.ok(source.includes('invStatusTone'), '单据状态必须由统一 tone 映射驱动')
  assert.match(source, /label="操作"[^>]*fixed="right"/, '操作列必须固定右侧')
  assert.ok(source.includes('inv-action-group'), '操作列按钮必须聚合避免换行')
  assert.ok(source.includes('INV_COLUMN_WIDTH'), '入库表格列宽必须复用共享 Token')
  assert.ok(source.includes('#empty'), '入库表格必须提供空态插槽')
  assert.ok(source.includes('class="inv-empty"'), '入库空态必须使用共享轻量空态')
  assert.ok(source.includes('暂无入库单'), '入库空态必须有明确提示')
  assert.ok(source.includes('新建入库单'), '入库空态必须提供新建入库单快捷入口')

  // 请求竞态、错误引导与页签失效恢复
  for (const token of [
    'createRequestGuard',
    'isRequestAborted',
    'resolveRequestGuidance',
    'RequestErrorGuidanceView',
    'listError',
    'rowStatusGuide',
    'actionRow',
    'handleGuidanceAction',
    'listGuard',
    'onBeforeUnmount',
    'listReceipt(params, token.signal)',
    'INV_RECEIPT_LIST_KEY',
    'skipFirstActivate',
    'onActivated',
    'consumeInvalidated'
  ]) {
    assert.ok(source.includes(token), `入库列表页缺少竞态/恢复契约 ${token}`)
  }

  // 过账与红冲幂等、红冲入口、作废状态边界
  for (const token of [
    'useIdempotentSubmit',
    'postSubmit',
    'reverseSubmit',
    "action: 'POST'",
    "action: 'REVERSE'",
    'shortPostRequestId',
    'context.idempotencyKey',
    'context.headers',
    'reverseReceipt',
    'handleReverse',
    'isPosted',
    '红冲'
  ]) {
    assert.ok(source.includes(token), `入库页面缺少幂等/红冲契约 ${token}`)
  }
  assert.ok(source.includes("row.docStatus !== 'REVERSED'"), '已红冲单据不得再显示作废操作')
  assert.ok(source.includes('X-Idempotency-Key') || read('src/composables/useIdempotentSubmit.ts').includes('X-Idempotency-Key'), '幂等头必须由提交器注入')

  const receiptApi = read('src/api/erp/inv/operation/receipt.ts')
  assert.match(receiptApi, /listReceipt\([^)]*signal\?: AbortSignal/, 'listReceipt 必须接受 AbortSignal')
  assert.ok(receiptApi.includes('silentErrorMessage: true'), '入库列表请求必须关闭全局错误弹窗，由页面统一引导')
  assert.match(receiptApi, /postReceipt\([^)]*config[^)]*\)/, 'postReceipt 必须支持透传请求配置')
  assert.match(receiptApi, /reverseReceipt\([^)]*config[^)]*\)/, '必须新增入库红冲 API')
  const receiptTypes = read('src/types/api/erp/inv/operation/receipt.ts')
  for (const field of ['beginDate', 'endDate', 'sourceDocNo', 'postStatus']) {
    assert.ok(receiptTypes.includes(field), `入库查询参数类型缺少 ${field}`)
  }
})

test('库存查询 / 出库 / 调拨 / 盘点复用统一查询表单、表格列宽与错误引导', () => {
  for (const page of PAGE_CONTRACTS) {
    const source = read(page.rel)
    for (const token of [
      'class="inv-search-card"',
      'class="inv-filter"',
      'label-position="top"',
      '@submit.prevent="handleQuery"',
      'class="inv-filter__actions"',
      'class="inv-table-card"',
      'class="inv-workbench-bar"',
      'class="aerps-grid-table inv-grid"',
      'erp-code cell-mono',
      'inv-status',
      'invStatusTone',
      'inv-action-group',
      'class="inv-empty"',
      '#empty',
      'INV_COLUMN_WIDTH',
      'createRequestGuard',
      'isRequestAborted',
      'resolveRequestGuidance',
      'RequestErrorGuidanceView',
      'listError',
      'handleGuidanceAction',
      'onBeforeUnmount',
      page.listKey,
      'skipFirstActivate',
      'onActivated',
      'consumeInvalidated'
    ]) {
      assert.ok(source.includes(token), `${page.name}缺少统一工作台契约 ${token}`)
    }
    if (page.writable) {
      for (const token of ['useIdempotentSubmit', 'context.headers', 'rowStatusGuide']) {
        assert.ok(source.includes(token), `${page.name}缺少写操作幂等/错误引导契约 ${token}`)
      }
    }
    assert.ok(!source.includes(':inline="true"'), `${page.name}不得继续使用 inline 错位布局`)
    assert.match(source, new RegExp(`label="${page.leftLabel}"[^>]*fixed="left"`), `${page.name}${page.leftLabel}列必须固定左侧`)
    assert.match(source, /label="操作"[^>]*fixed="right"/, `${page.name}操作列必须固定右侧`)
    assert.ok(source.includes('cell-num'), `${page.name}数值列必须右对齐等宽`)
    assert.ok(source.includes('inv-pagination'), `${page.name}分页区必须右对齐收口`)

    const api = read(page.apiRel)
    assert.match(api, new RegExp(`${page.listFn}\\([^)]*signal\\?: AbortSignal`), `${page.name}列表 API 必须接受 AbortSignal`)
    assert.ok(api.includes('silentErrorMessage: true'), `${page.name}列表 API 必须关闭全局错误弹窗`)
  }

  const receipt = read('src/views/erp/inv/operation/receipt/index.vue')
  assert.ok(receipt.includes('class="inv-pagination"'), '入库分页区必须右对齐收口')
  const stock = read('src/views/erp/inv/stock/index.vue')
  assert.ok(stock.includes('showAdvanced'), '库存查询页必须支持折叠高级筛选')
  for (const label of ['库区', '库位', '批次号', '仅看有货']) {
    assert.ok(stock.includes(`label="${label}"`), `库存查询高级筛选缺少 ${label}`)
  }
  assert.ok(stock.includes('暂无库存余额'), '库存查询空态必须给出明确提示')
  for (const token of ['applyEmptyFilterReset', '刷新', '清空筛选']) {
    assert.ok(stock.includes(token), `库存查询空态缺少快捷入口 ${token}`)
  }

  const issueApi = read('src/api/erp/inv/operation/issue.ts')
  assert.match(issueApi, /reverseIssue\([^)]*config/, '出库 API 必须支持红冲请求配置')
  const issue = read('src/views/erp/inv/operation/issue/index.vue')
  assert.ok(issue.includes('reverseIssue'), '出库页必须接入已存在的红冲接口')
  assert.ok(issue.includes('handleReverse'), '出库页必须提供红冲操作')
})

test('页签栏右侧操作按钮保持不收缩且间距固定', () => {
  const tagsView = read('src/layout/components/TagsView/index.vue')
  const actionsClass = tagsView.match(/\.tags-actions\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(actionsClass, 'TagsView 必须定义 .tags-actions')
  assert.match(actionsClass[1], /flex:\s*0\s+0\s+auto/, '右侧操作区不得参与压缩')
  assert.match(actionsClass[1], /white-space:\s*nowrap/, '右侧操作区不得折行')
  const actionBtn = tagsView.match(/\.tags-action-btn\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(actionBtn, 'TagsView 必须定义 .tags-action-btn')
  assert.match(actionBtn[1], /flex-shrink:\s*0/, '刷新/菜单按钮必须标记 flex-shrink: 0')
  assert.match(actionBtn[1], /width:\s*26px/, '刷新/菜单按钮需使用固定 26px 宽度')
  assert.match(actionBtn[1], /height:\s*26px/, '刷新/菜单按钮需使用固定 26px 高度')
})
