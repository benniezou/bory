import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')
const repoRoot = path.resolve(uiRoot, '..')

function read(rel) {
  return fs.readFileSync(path.join(uiRoot, rel), 'utf8')
}

function readRepo(rel) {
  return fs.readFileSync(path.join(repoRoot, rel), 'utf8')
}

test('对账复核 API 提供最新审计、按日审计与单仓重算只读端点', () => {
  const source = read('src/api/erp/inv/stock/reconcile.ts')
  for (const token of [
    'getLatestReconcileAudit',
    'getReconcileAuditByDate',
    'recheckReconcileWarehouse',
    '/inv/reconcile/latest',
    '/inv/reconcile/audit',
    '/inv/reconcile/recheck',
    'reconcileDate',
    'warehouseId'
  ]) {
    assert.ok(source.includes(token), `reconcile API 缺少契约 ${token}`)
  }
  assert.ok(!/method:\s*'post'/i.test(source), '对账复核只读，不应使用 POST/写请求')
})

test('对账复核类型覆盖审计详情、报告 items/errors 与单仓重算结果', () => {
  const types = read('src/types/api/erp/inv/stock/reconcile.ts')
  for (const token of [
    'ReconcileAuditDetail',
    'ReconcileReport',
    'ReconcileDiffItem',
    'WarehouseReconcileError',
    'WarehouseRecheckResult',
    'items',
    'errors',
    'warehouseId'
  ]) {
    assert.ok(types.includes(token), `reconcile 类型缺少契约 ${token}`)
  }
  const index = read('src/types/api/index.ts')
  assert.ok(index.includes('export * from "./erp/inv/stock/reconcile"'), 'types/api/index.ts 需导出 reconcile 类型')
})

test('只读对账复核页展示 items/errors 并支持按 warehouseId 单仓重算', () => {
  const page = read('src/views/erp/inv/stock/reconcile/index.vue')
  for (const token of [
    'name="InvReconcile"',
    'getLatestReconcileAudit',
    'getReconcileAuditByDate',
    'recheckReconcileWarehouse',
    'items',
    'errors',
    'warehouseId',
    '单仓重算',
    '只读',
    "v-hasPermi=\"['inventory:reconcile:view']\"",
    'skipFirstActivate',
    'onActivated',
    'consumeInvalidated',
    'useTagsViewStore',
    'makeListKey'
  ]) {
    assert.ok(page.includes(token), `对账复核页缺少契约 ${token}`)
  }
})

test('对账复核菜单 seed 幂等挂载到仓库管理且不写角色授权', () => {
  const sql = readRepo('sql/migration/20261228_inv_reconcile_menu.sql')
  for (const token of [
    '仓库管理',
    '3100',
    "'erp/inv/stock/reconcile/index'",
    "'inventory:reconcile:view'",
    "'reconcile'",
    "'C'",
    'NOT EXISTS'
  ]) {
    assert.ok(sql.includes(token), `菜单 seed 缺少契约 ${token}`)
  }
  assert.ok(!/INSERT\s+INTO\s+`?sys_role_menu`?/i.test(sql), '菜单 seed 不得写入 sys_role_menu（授权由业务方决定）')
})
