/**
 * BZ-06-02 单元测试（node 内置 test runner，零新增依赖）
 * 运行：cd bory-ui && npm run test:unit
 *
 * 说明：本文件放在 tests/ 下，不在 tsconfig include 范围，故不参与 vue-tsc 类型检查；
 * 由 node --experimental-strip-types 直接执行（Node 22.23）。
 */
import test from 'node:test'
import assert from 'node:assert/strict'

import {
  COOLDOWN_MS,
  LOGIN_HINT_KEY,
  isBackendUnreachable,
  isOnLoginPage,
  isProxyHtmlError,
  looksLikeHtml,
  maybeRedirectToLogin,
  normalizePathname,
  resetUnreachableLoginState,
  resolveLoginPath,
  setHintNotifier,
  setRouteReadyProvider
} from '../../src/utils/unreachableLogin.ts'

// ---------- 浏览器环境打桩 ----------
let replacedUrls: string[] = []
const storeMap = new Map<string, string>()
const timers: Array<{ fn: () => void; ms: number }> = []

const win: any = {
  location: {
    pathname: '/purchase/requisition',
    search: '?pageNum=1',
    hash: '#top',
    replace: (url: string) => { replacedUrls.push(url) }
  },
  setTimeout: (fn: () => void, ms: number) => { timers.push({ fn, ms }); return timers.length }
}

;(globalThis as any).window = win
;(globalThis as any).sessionStorage = {
  getItem: (k: string) => (storeMap.has(k) ? storeMap.get(k)! : null),
  setItem: (k: string, v: string) => { storeMap.set(k, String(v)) },
  removeItem: (k: string) => { storeMap.delete(k) },
  clear: () => { storeMap.clear() }
}

/** 触发短延时回调（跳转用的 150ms），保留长延时（提示冷却 30s） */
function flushRedirectTimers(): void {
  const due = timers.filter((t) => t.ms <= 200)
  timers.length = 0
  due.forEach((t) => t.fn())
}

let hintCalls = 0

function resetAll(): void {
  resetUnreachableLoginState()
  setRouteReadyProvider(() => true)
  setHintNotifier(() => { hintCalls += 1 })
  replacedUrls = []
  storeMap.clear()
  timers.length = 0
  hintCalls = 0
  win.location.pathname = '/purchase/requisition'
  win.location.search = '?pageNum=1'
  win.location.hash = '#top'
}

// ---------- R01 不可达判定 ----------
test('R01-01 500 + text/html 代理错误页 → 判定不可达', () => {
  const err = {
    config: { method: 'get', url: '/purchase/requisition/list' },
    response: { status: 500, headers: { 'content-type': 'text/html; charset=utf-8' }, data: '<!DOCTYPE html><html><body>proxy error</body></html>' }
  }
  assert.equal(isProxyHtmlError(err.response), true)
  assert.equal(isBackendUnreachable(err), true)
})

test('R01-02 500 + 普通文本 → 不判不可达', () => {
  const err = {
    config: { method: 'get' },
    response: { status: 500, headers: { 'content-type': 'text/plain; charset=utf-8' }, data: '库存不足，请调整数量' }
  }
  assert.equal(isProxyHtmlError(err.response), false)
  assert.equal(isBackendUnreachable(err), false)
})

test('R01-03 500 + JSON 业务错误 → 不判不可达', () => {
  const err = {
    config: { method: 'get' },
    response: { status: 500, headers: { 'content-type': 'application/json;charset=utf-8' }, data: { code: 500, msg: '系统内部错误' } }
  }
  assert.equal(isProxyHtmlError(err.response), false)
  assert.equal(isBackendUnreachable(err), false)
})

test('R01-04 500 无 content-type 但响应体是 HTML → 仍判不可达（嗅探）', () => {
  const err = { response: { status: 500, headers: {}, data: '\n  <html><body>bad gateway</body></html>' } }
  assert.equal(looksLikeHtml(err.response.data), true)
  assert.equal(isBackendUnreachable(err), true)
})

test('R01-05 500 + 无 content-type 且响应体是普通文本 → 不判不可达', () => {
  const err = { response: { status: 500, headers: {}, data: '操作失败：单据状态已变更' } }
  assert.equal(isBackendUnreachable(err), false)
})

test('R01-06 AxiosHeaders（带 get 方法）同样可识别', () => {
  const headers = { get: (k: string) => (k.toLowerCase() === 'content-type' ? 'text/html' : undefined) }
  assert.equal(isProxyHtmlError({ status: 500, headers, data: '' }), true)
})

test('R01-07 502 / 503 / 504 → 判定不可达', () => {
  for (const status of [502, 503, 504]) {
    assert.equal(isBackendUnreachable({ response: { status, headers: {}, data: '' } }), true, `status ${status}`)
  }
})

test('R01-08 401 / 409 / 403 等有状态码的业务错误 → 不判不可达', () => {
  for (const status of [400, 401, 403, 404, 409]) {
    assert.equal(
      isBackendUnreachable({ response: { status, headers: { 'content-type': 'application/json' }, data: { msg: 'x' } } }),
      false,
      `status ${status}`
    )
  }
})

test('R01-09 主动取消（ERR_CANCELED / CanceledError / AbortError）→ 不判不可达', () => {
  assert.equal(isBackendUnreachable({ code: 'ERR_CANCELED', message: 'canceled' }), false)
  assert.equal(isBackendUnreachable({ name: 'CanceledError', message: 'canceled' }), false)
  assert.equal(isBackendUnreachable({ name: 'AbortError', message: 'The operation was aborted' }), false)
  // 即便同时带了 503 状态，取消依然优先
  assert.equal(isBackendUnreachable({ name: 'CanceledError', response: { status: 503 } }), false)
})

test('R01-10 超时（ECONNABORTED / ETIMEDOUT）→ 不判不可达（避免重复提交）', () => {
  assert.equal(isBackendUnreachable({ code: 'ECONNABORTED', message: 'timeout of 15000ms exceeded' }), false)
  assert.equal(isBackendUnreachable({ code: 'ETIMEDOUT', message: 'timeout' }), false)
})

test('R01-11 无 response 的连接级失败 → 判定不可达', () => {
  assert.equal(isBackendUnreachable({ code: 'ERR_NETWORK', message: 'Network Error' }), true)
  assert.equal(isBackendUnreachable({ code: 'ERR_CONNECTION_REFUSED', message: 'connect ECONNREFUSED' }), true)
})

// ---------- R02 路径与 BASE_URL ----------
test('R02-01 登录路径按 BASE_URL 拼接', () => {
  assert.equal(resolveLoginPath('/'), '/login')
  assert.equal(resolveLoginPath('/bory/'), '/bory/login')
  assert.equal(resolveLoginPath('/bory'), '/bory/login')
})

test('R02-02 /bory/ 子路径部署下正确识别登录页', () => {
  assert.equal(isOnLoginPage('/bory/login', '/bory/'), true)
  assert.equal(isOnLoginPage('/bory/login/', '/bory/'), true)
  assert.equal(isOnLoginPage('/login', '/bory/'), false, '根路径登录页在子路径部署下不应命中')
  assert.equal(isOnLoginPage('/bory/loginx', '/bory/'), false)
})

test('R02-03 根路径部署下识别登录页', () => {
  assert.equal(isOnLoginPage('/login', '/'), true)
  assert.equal(isOnLoginPage('/login/', '/'), true)
  assert.equal(isOnLoginPage('/purchase/order', '/'), false)
})

test('R02-04 normalizePathname 去尾斜杠且保底为根', () => {
  assert.equal(normalizePathname('/a/b///'), '/a/b')
  assert.equal(normalizePathname('/'), '/')
  assert.equal(normalizePathname(''), '/')
})

// ---------- R02 跳转行为 ----------
test('R02-05 GET + 路由就绪 → 跳登录一次，URL 只带 redirect', async () => {
  resetAll()
  await maybeRedirectToLogin({ method: 'get', url: '/purchase/order/list' })
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 1)
  const url = replacedUrls[0]
  assert.ok(url.startsWith('/login?redirect='), url)
  const redirect = decodeURIComponent(url.split('redirect=')[1])
  assert.equal(redirect, '/purchase/requisition?pageNum=1#top')
  assert.ok(!url.includes('reason='), 'reason 不得进 URL')
  assert.equal(storeMap.get(LOGIN_HINT_KEY), 'backend_unreachable')
})

test('R02-06 写请求（POST/PUT/DELETE）不跳转', async () => {
  resetAll()
  for (const method of ['post', 'put', 'delete', 'PATCH']) {
    await maybeRedirectToLogin({ method })
    flushRedirectTimers()
  }
  assert.equal(replacedUrls.length, 0)
  assert.equal(hintCalls, 0)
})

test('R02-07 method 缺省按 GET 处理（axios 会补默认值前的兜底）', async () => {
  resetAll()
  await maybeRedirectToLogin({})
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 1)
})

test('R02-08 路由初始化未成功（非 SUCCESS）→ 不跳转，且锁被释放', async () => {
  resetAll()
  setRouteReadyProvider(() => false)
  await maybeRedirectToLogin({ method: 'get' })
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 0)
  assert.equal(hintCalls, 0)
  // 锁已释放：就绪后同一会话仍可跳
  setRouteReadyProvider(() => true)
  await maybeRedirectToLogin({ method: 'get' })
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 1)
})

test('R02-09 已在登录页 → 不跳转', async () => {
  resetAll()
  win.location.pathname = '/login'
  await maybeRedirectToLogin({ method: 'get' })
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 0)
})

test('R02-10 多个并发不可达请求 → 只跳一次、只提示一次', async () => {
  resetAll()
  await Promise.all([
    maybeRedirectToLogin({ method: 'get', url: '/a' }),
    maybeRedirectToLogin({ method: 'get', url: '/b' }),
    maybeRedirectToLogin({ method: 'get', url: '/c' })
  ])
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 1)
  assert.equal(hintCalls, 1)
})

test('R02-11 冷却窗口内再次失败不再跳转', async () => {
  resetAll()
  await maybeRedirectToLogin({ method: 'get' })
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 1)
  // 模拟已在登录页外的第二波（不重置状态，走冷却）
  win.location.pathname = '/purchase/order'
  await maybeRedirectToLogin({ method: 'get' })
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 1, `冷却 ${COOLDOWN_MS}ms 内不得二次跳转`)
  assert.equal(hintCalls, 1)
})

test('R02-12 redirectOnUnreachable:false 显式豁免', async () => {
  resetAll()
  await maybeRedirectToLogin({ method: 'get', redirectOnUnreachable: false })
  flushRedirectTimers()
  assert.equal(replacedUrls.length, 0)
})

test('R02-13 提示通道与跳转解耦：提示一次后不再重复', async () => {
  resetAll()
  await maybeRedirectToLogin({ method: 'get' })
  flushRedirectTimers()
  assert.equal(hintCalls, 1)
  resetUnreachableLoginState() // 只重置跳转去重，不改 sessionStorage
  await maybeRedirectToLogin({ method: 'get' })
  flushRedirectTimers()
  // 重置后第二次：跳转发生（新会话），提示也再次发生——仅用于证明两者各自独立计数
  assert.equal(replacedUrls.length, 2)
  assert.equal(hintCalls, 2)
})
