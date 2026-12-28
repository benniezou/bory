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

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

test('请求追踪：复用合法 X-Trace-Id、拒绝不安全值并在响应头回读', async () => {
  const { TRACE_ID_HEADER, generateTraceId, resolveRequestTraceId, readTraceIdFromHeaders } = await import(
    new URL('../src/utils/requestTrace.ts', import.meta.url).href
  )

  assert.equal(TRACE_ID_HEADER, 'X-Trace-Id')
  const generated = generateTraceId()
  assert.match(generated, /^[A-Za-z0-9._-]{1,64}$/)
  assert.notEqual(generated, generateTraceId())

  assert.equal(resolveRequestTraceId({ 'X-Trace-Id': 'trace-abc_123' }), 'trace-abc_123')
  assert.equal(resolveRequestTraceId({ 'x-trace-id': 'nested-1' }), 'nested-1')
  const fromGetter = resolveRequestTraceId({ get: (name) => (String(name).toLowerCase() === 'x-trace-id' ? 'getter-1' : undefined) })
  assert.equal(fromGetter, 'getter-1')
  assert.notEqual(resolveRequestTraceId({ 'X-Trace-Id': 'bad\nvalue' }), 'bad\nvalue')

  assert.equal(readTraceIdFromHeaders({ 'x-trace-id': 'resp-1' }), 'resp-1')
  assert.equal(readTraceIdFromHeaders({ get: () => 'resp-getter' }), 'resp-getter')
  assert.equal(readTraceIdFromHeaders({ 'x-trace-id': 'bad value' }), undefined)
})

test('请求错误引导：403 明确无权限原因，状态冲突带当前状态与上游跳转动作', async () => {
  const { resolveRequestGuidance } = await import(
    new URL('../src/utils/requestGuidance.ts', import.meta.url).href
  )

  const forbidden = resolveRequestGuidance({
    code: 403,
    message: '没有权限，请联系管理员授权',
    traceId: 'trace-403'
  }, { docLabel: '调拨单' })
  assert.equal(forbidden.kind, 'FORBIDDEN')
  assert.match(forbidden.title, /权限/)
  assert.match(forbidden.reason, /无权|缺少|权限/)
  assert.equal(forbidden.traceId, 'trace-403')

  const conflict = resolveRequestGuidance({
    message: '仅草稿状态的调拨单允许过账，当前状态：COMPLETED',
    traceId: 'trace-conflict',
    responseData: { code: 500, msg: '仅草稿状态的调拨单允许过账，当前状态：COMPLETED' }
  }, {
    docLabel: '调拨单',
    canOpenDetail: true,
    upstream: { label: '查看上游入库单', path: '/purchase/order/receipt' }
  })
  assert.equal(conflict.kind, 'STATUS_CONFLICT')
  assert.equal(conflict.currentStatus, 'COMPLETED')
  assert.equal(conflict.currentStatusLabel, '已完成')
  assert.match(conflict.reason, /当前状态/)
  assert.match(conflict.reason, /已完成/)
  assert.ok(conflict.actions.some((item) => item.key === 'refresh'))
  assert.ok(conflict.actions.some((item) => item.key === 'detail'))
  const upstream = conflict.actions.find((item) => item.key === 'upstream')
  assert.ok(upstream)
  assert.equal(upstream.path, '/purchase/order/receipt')

  const lock = resolveRequestGuidance({
    bizCode: 'BIZ_CONFLICT',
    message: '数据正在被其他操作处理，请稍后刷新重试',
    traceId: 'trace-lock'
  })
  assert.equal(lock.kind, 'LOCK_CONFLICT')
  assert.ok(lock.actions.some((item) => item.key === 'refresh'))

  const processing = resolveRequestGuidance({
    code: 409,
    bizCode: 'BIZ_PROCESSING',
    message: '该请求正在处理中，请稍后重试',
    traceId: 'trace-processing'
  })
  assert.equal(processing.kind, 'LOCK_CONFLICT')
  assert.ok(processing.actions.some((item) => item.key === 'refresh'))
})

test('请求守卫：新请求自动取消旧请求并拒绝迟到回包', async () => {
  const { createRequestGuard, isRequestAborted } = await import(
    new URL('../src/utils/requestGuard.ts', import.meta.url).href
  )
  const guard = createRequestGuard()
  const first = guard.begin()
  assert.equal(guard.isCurrent(first), true)
  const second = guard.begin()
  assert.equal(first.signal.aborted, true)
  assert.equal(guard.isCurrent(first), false)
  assert.equal(guard.isCurrent(second), true)
  guard.cancel()
  assert.equal(second.signal.aborted, true)
  assert.equal(guard.isCurrent(second), false)
  const abortError = Object.assign(new Error('canceled'), { name: 'AbortError' })
  assert.equal(isRequestAborted(abortError), true)
  assert.equal(isRequestAborted(new Error('boom')), false)
})

test('调拨网格：多行物料编码解析、未知编码标注与 Enter/Tab 跳格边界', async () => {
  const {
    TRANSFER_GRID_FIELDS,
    parseMaterialCodes,
    matchMaterialCodes,
    moveGridCell
  } = await import(new URL('../src/utils/transferGrid.ts', import.meta.url).href)

  assert.deepEqual(Array.from(TRANSFER_GRID_FIELDS), [
    'material', 'transferQty', 'lotNo', 'stockStatus',
    'fromZone', 'fromLocation', 'toZone', 'toLocation'
  ])
  assert.deepEqual(parseMaterialCodes(' M001 \r\nM002\tM003,M004，M005\n\n'), ['M001', 'M002', 'M003', 'M004', 'M005'])

  const options = [
    { id: '1', materialCode: 'M001', materialName: '螺丝' },
    { id: '2', materialCode: 'm002', materialName: '垫片' }
  ]
  const matched = matchMaterialCodes(['M001', 'UNKNOWN', 'm002'], options)
  assert.equal(matched[0].option.id, '1')
  assert.equal(matched[1].option, null)
  assert.equal(matched[2].option.id, '2')

  assert.deepEqual(moveGridCell(0, 'material', 1, 2), { rowIndex: 0, field: 'transferQty', addRow: false })
  assert.deepEqual(moveGridCell(0, 'toLocation', 1, 2), { rowIndex: 1, field: 'material', addRow: false })
  assert.deepEqual(moveGridCell(1, 'toLocation', 1, 2), { rowIndex: 2, field: 'material', addRow: true })
  assert.deepEqual(moveGridCell(0, 'material', -1, 2), { rowIndex: 0, field: 'material', addRow: false })
  assert.deepEqual(moveGridCell(1, 'material', -1, 2), { rowIndex: 0, field: 'toLocation', addRow: false })
})

test('request.ts 贯穿 traceId、保存结构化错误码并保留取消分支', () => {
  const source = read('src/utils/request.ts')
  for (const token of [
    'resolveRequestTraceId',
    'readTraceIdFromHeaders',
    'TRACE_ID_HEADER',
    'traceId',
    'httpStatus',
    'bizCode',
    'isCanceledRequest'
  ]) {
    assert.ok(source.includes(token), `request.ts 缺少可观测性契约 ${token}`)
  }
  assert.ok(source.includes('Object.assign(new Error(message)'), '业务拒绝必须附带结构化错误元数据')
  assert.ok(source.includes('response: error.response'), 'HTTP 错误必须保留原始响应便于引导')
})

test('调拨列表与详情接入请求守卫、AbortSignal 与统一错误引导', () => {
  const api = read('src/api/erp/inv/operation/transfer.ts')
  assert.match(api, /listTransfer\([^)]*signal\?: AbortSignal/, 'listTransfer 必须接受 AbortSignal')
  assert.match(api, /getTransfer\([^)]*signal\?: AbortSignal/, 'getTransfer 必须接受 AbortSignal')
  for (const token of ['signal,', 'signal?: AbortSignal']) {
    assert.ok(api.includes(token), `transfer API 缺少 ${token}`)
  }

  const list = read('src/views/erp/inv/operation/transfer/index.vue')
  for (const token of [
    'createRequestGuard',
    'RequestErrorGuidance',
    'resolveRequestGuidance',
    'getList',
    '.signal',
    'isCurrent',
    'listError',
    'rowStatusGuide',
    'handleGuidanceAction'
  ]) {
    assert.ok(list.includes(token), `调拨列表页缺少竞态/门禁契约 ${token}`)
  }
  assert.ok(!/\.catch\(\(\) => \{\}\)\s*\n\s*\}\s*\n\s*\nfunction handleCancel/.test(list), '过账失败不得整体吞掉业务错误')

  const drawer = read('src/views/erp/inv/operation/transfer/TransferDetailDrawer.vue')
  for (const token of ['createRequestGuard', 'RequestErrorGuidance', 'resolveRequestGuidance', 'signal', 'detailError', 'onBeforeUnmount']) {
    assert.ok(drawer.includes(token), `调拨详情抽屉缺少竞态/门禁契约 ${token}`)
  }

  const reconcileApi = read('src/api/erp/inv/stock/reconcile.ts')
  const reconcile = read('src/views/erp/inv/stock/reconcile/index.vue')
  assert.ok(reconcileApi.includes('signal?: AbortSignal'), '对账查询 API 必须接受 AbortSignal')
  for (const token of ['createRequestGuard', 'RequestErrorGuidance', 'resolveRequestGuidance', 'traceId', 'batchId']) {
    assert.ok(reconcile.includes(token), `对账页缺少竞态/链路契约 ${token}`)
  }
})

test('调拨明细网格具备键盘跳格、多行粘贴、行内错误与滚动定位', () => {
  const dialog = read('src/views/erp/inv/operation/transfer/TransferFormDialog.vue')
  for (const token of [
    'createRequestGuard',
    'handleGridKeydown',
    'handleMaterialPaste',
    'pasteMaterialCodes',
    'rowErrors',
    'scrollToFirstError',
    'data-grid-row',
    'data-grid-field',
    'grid-invalid-cell',
    'grid-error-text',
    'materialOptions',
    'moveGridCell',
    'matchMaterialCodes',
    'parseMaterialCodes'
  ]) {
    assert.ok(dialog.includes(token), `调拨明细网格缺少编辑闭环契约 ${token}`)
  }
  assert.ok(dialog.includes(':before-close="handleBeforeClose"'), '必须保留 dirty 关闭确认')
  assert.ok(dialog.includes('modal-class="aerps-modal-mask"'), '必须保留统一遮罩层级')
  assert.ok(dialog.includes('setViewDirty'), '必须保留页签 dirty 同步')
})
