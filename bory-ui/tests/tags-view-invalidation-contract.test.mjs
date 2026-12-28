import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')
const source = fs.readFileSync(path.join(uiRoot, 'src/store/modules/tagsView.ts'), 'utf8')

test('tagsView 单机页签失效仅保留进程内状态，不创建 BroadcastChannel 通道', () => {
  for (const forbidden of [
    'BroadcastChannel',
    'DOC_INVALIDATION_CHANNEL',
    'bory_erp_tags',
    'ensureInvalidationChannel',
    'postInvalidationEvent',
    'postMessage',
    'onmessage'
  ]) {
    assert.ok(!source.includes(forbidden), `tagsView 不应再包含跨窗口通道标识 ${forbidden}`)
  }
})

test('tagsView 保留本地失效标记与冲突记录状态及兼容入口', () => {
  for (const token of [
    'invalidatedKeys',
    'invalidatedDocs',
    'conflictEvents',
    'lastEvent',
    'refreshTokens',
    'applyInvalidationState',
    'markInvalidated',
    'broadcastInvalidation',
    'applyInvalidation',
    'consumeConflict',
    'consumeInvalidated'
  ]) {
    assert.ok(source.includes(token), `tagsView 必须保留本地失效状态/入口 ${token}`)
  }
})

test('markInvalidated 只落地当前 Pinia 状态，broadcastInvalidation 保持兼容入口', () => {
  const markMatch = source.match(/markInvalidated\([^)]*\)[^{]*\{([\s\S]*?)\n\s*\},/)
  assert.ok(markMatch, 'tagsView 必须定义 markInvalidated 方法')
  assert.ok(markMatch[1].includes('applyInvalidationState(this, event)'), 'markInvalidated 必须写入本地失效状态')
  assert.doesNotMatch(markMatch[1], /channel|postMessage|broadcast/i, 'markInvalidated 不得再向跨窗口通道投递')

  const broadcastMatch = source.match(/broadcastInvalidation\([^)]*\)[^{]*\{([\s\S]*?)\n\s*\},/)
  assert.ok(broadcastMatch, 'tagsView 必须保留 broadcastInvalidation 兼容入口')
  assert.ok(broadcastMatch[1].includes('this.markInvalidated(rawEvent)'), 'broadcastInvalidation 应委托本地 markInvalidated')
})
