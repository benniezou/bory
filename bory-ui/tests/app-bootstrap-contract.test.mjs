import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')
const composablePath = new URL('../src/composables/useAppBootstrap.ts', import.meta.url).href

function read(rel) {
  return fs.readFileSync(path.join(uiRoot, rel), 'utf8')
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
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

test('useAppBootstrap 默认 5 秒超时只切换 timed_out 提示，不中止进行中的请求', async () => {
  const { useAppBootstrap, APP_BOOTSTRAP_TIMEOUT_MS } = await import(composablePath)
  assert.equal(APP_BOOTSTRAP_TIMEOUT_MS, 5000)

  const pending = deferred()
  let receivedSignal = null
  const bootstrap = useAppBootstrap({
    timeoutMs: 30,
    loader: (signal) => {
      receivedSignal = signal
      return pending.promise
    }
  })

  bootstrap.start()
  assert.equal(bootstrap.phase.value, 'loading')
  assert.equal(bootstrap.attempt.value, 1)
  await sleep(80)

  assert.equal(bootstrap.phase.value, 'timed_out')
  assert.ok(receivedSignal, 'loader 必须收到 AbortSignal')
  assert.equal(receivedSignal.aborted, false, '5 秒超时不得自动中止仍在进行的请求')
  assert.match(bootstrap.errorMessage.value, /网关响应慢/)
  assert.match(bootstrap.errorMessage.value, /鉴权服务挂起/)

  pending.resolve()
  await sleep(10)
  assert.equal(bootstrap.phase.value, 'ready', '超时后原请求成功仍应恢复到 ready')
  assert.equal(bootstrap.errorMessage.value, '')
})

test('重试递增 attempt、中止上一次请求，并忽略迟到回包', async () => {
  const { useAppBootstrap } = await import(composablePath)
  const first = deferred()
  const second = deferred()
  const signals = []
  const bootstrap = useAppBootstrap({
    timeoutMs: 1000,
    loader: (signal) => {
      signals.push(signal)
      return signals.length === 1 ? first.promise : second.promise
    }
  })

  bootstrap.start()
  await sleep(0)
  assert.equal(signals.length, 1)

  bootstrap.retry()
  await sleep(0)
  assert.equal(bootstrap.attempt.value, 2)
  assert.equal(signals.length, 2)
  assert.equal(signals[0].aborted, true, '真正发起新请求前必须 abort 上一次请求')
  assert.equal(signals[1].aborted, false)

  first.resolve()
  await sleep(10)
  assert.equal(bootstrap.phase.value, 'loading', '旧请求迟到成功不得覆盖当前状态')

  second.resolve()
  await sleep(10)
  assert.equal(bootstrap.phase.value, 'ready')
})

test('初始化失败进入 failed 并展示错误信息，重试可恢复 ready', async () => {
  const { useAppBootstrap } = await import(composablePath)
  let calls = 0
  const bootstrap = useAppBootstrap({
    timeoutMs: 1000,
    loader: async () => {
      calls += 1
      if (calls === 1) throw new Error('后端服务不可用')
    }
  })

  bootstrap.start()
  await sleep(10)
  assert.equal(bootstrap.phase.value, 'failed')
  assert.equal(bootstrap.attempt.value, 1)
  assert.equal(bootstrap.errorMessage.value, '后端服务不可用')

  bootstrap.retry()
  await sleep(10)
  assert.equal(bootstrap.phase.value, 'ready')
  assert.equal(bootstrap.attempt.value, 2)
  assert.equal(bootstrap.errorMessage.value, '')
})

test('cancel 清理定时器、中止当前请求，且不会再被迟到失败改回 failed', async () => {
  const { useAppBootstrap } = await import(composablePath)
  const pending = deferred()
  let signal = null
  const bootstrap = useAppBootstrap({
    timeoutMs: 30,
    loader: (input) => {
      signal = input
      return pending.promise
    }
  })

  bootstrap.start()
  await sleep(0)
  bootstrap.cancel()
  assert.equal(signal.aborted, true)
  pending.reject(new Error('aborted late'))
  await sleep(60)
  assert.notEqual(bootstrap.phase.value, 'failed')
  assert.notEqual(bootstrap.phase.value, 'timed_out')
})

test('AppBootstrapOverlay 提供三段式工作台骨架、超时/失败卡片与真实 token 样式', () => {
  const source = read('src/components/AppBootstrapOverlay.vue')
  for (const token of [
    '<script setup lang="ts">',
    'BootstrapPhase',
    "emit('retry')",
    "emit('reset-cache')",
    'aerps-bootstrap__topbar',
    'aerps-bootstrap__rail',
    'aerps-bootstrap__main',
    'aerps-bootstrap__tabs',
    'aerps-bootstrap__card',
    'aerps-bootstrap__status',
    'skel--brand',
    'skel--nav',
    'skel--actions',
    'skel--rail-item',
    'skel--tab',
    'skel--toolbar',
    'skel--row',
    '系统初始化中…',
    '初始化超时',
    '初始化异常',
    '正在连接 arems 业务服务',
    '已等待',
    '立即重试',
    '清缓存并重载',
    'prefers-reduced-motion',
    'var(--bg-canvas',
    'var(--bg-topbar',
    'var(--bg-surface',
    'var(--z-boot-overlay'
  ]) {
    assert.ok(source.includes(token), `AppBootstrapOverlay 缺少契约 ${token}`)
  }
  const styleBlocks = source.match(/<style[\s\S]*?<\/style>/g) || []
  assert.ok(styleBlocks.length > 0, 'AppBootstrapOverlay 必须包含样式块')
  for (const block of styleBlocks) {
    assert.ok(!/#[0-9a-fA-F]{3,8}\b/.test(block), '页面 scoped 样式不得直接写十六进制色值')
  }

  const tokens = read('src/assets/styles/tokens.scss')
  const zValue = (name) => {
    const match = tokens.match(new RegExp(`${name}:\\s*(\\d+)`))
    assert.ok(match, `tokens.scss 缺少 ${name}`)
    return Number(match[1])
  }
  assert.ok(zValue('--z-boot-overlay') > zValue('--z-shell-topbar'), '启动骨架层级必须高于顶栏')
})

test('App.vue 接入启动状态机并驱动真实初始化、页签恢复与缓存清理', () => {
  const source = read('src/App.vue')
  for (const token of [
    '<AppBootstrapOverlay',
    "v-if=\"phase !== 'ready'\"",
    ':phase="phase"',
    ':elapsed-seconds="elapsedSeconds"',
    ':error-message="errorMessage"',
    ':attempt="attempt"',
    '@retry="retry"',
    '@reset-cache="handleResetCache"',
    'useAppBootstrap',
    'timeoutMs: 5000',
    'router.isReady()',
    'initRoutes({ signal })',
    'router.replace',
    'loadPersistedViews',
    'tagsViewPersist',
    'clearRouteCache()',
    'clearDictCache()',
    'STORAGE_KEYS.TAGS_VIEW_VISITED',
    'window.location.reload()',
    'beforeunload'
  ]) {
    assert.ok(source.includes(token), `App.vue 缺少启动接入契约 ${token}`)
  }
  for (const forbidden of [
    '/api/auth/session',
    '/api/system/bootstrap',
    'aerps_tab_state',
    'aerps_dict_cache'
  ]) {
    assert.ok(!source.includes(forbidden), `App.vue 不得使用示例占位 ${forbidden}`)
  }
})

test('路由守卫在启动未 ready 时放行当前路径，完成后仍保留原有失败兜底', () => {
  const source = read('src/permission.ts')
  assert.ok(source.includes('isAppBootstrapPending'), 'permission.ts 必须接入启动状态门')
  const pendingIndex = source.indexOf('isAppBootstrapPending()')
  const initIndex = source.indexOf('await initRoutes()')
  assert.ok(pendingIndex > -1 && initIndex > -1, '必须保留 initRoutes 路由初始化入口')
  assert.ok(pendingIndex < initIndex, '启动未 ready 的放行判断必须早于 await initRoutes()')
  assert.match(source, /isAppBootstrapPending\(\)[\s\S]{0,120}return true/, '启动阶段应直接放行当前路径')
  assert.ok(source.includes("path: '/route-init-error'"), '必须保留非鉴权失败的 route-init-error 兜底')
  assert.ok(source.includes("path: '/login'"), '必须保留鉴权失败跳转登录')
})

test('initRoutes 支持外部 AbortSignal 取消旧请求并阻止陈旧响应写入', () => {
  const source = read('src/store/modules/permission.ts')
  for (const token of [
    'signal?: AbortSignal',
    'ROUTE_INIT_ABORTED',
    "addEventListener('abort'",
    'removeEventListener',
    'isAuthFailure(error) || signal?.aborted || !isActive()'
  ]) {
    assert.ok(source.includes(token), `permission store 缺少 AbortSignal 契约 ${token}`)
  }
  const getInfoMatches = source.match(/userStore\.getInfo\(\{[^}]*signal[^}]*\}\)/g) || []
  const getRoutersMatches = source.match(/getRouters\(\{[^}]*signal[^}]*\}\)/g) || []
  assert.ok(getInfoMatches.length >= 1, 'getInfo 必须透传 signal')
  assert.ok(getRoutersMatches.length >= 1, 'getRouters 必须透传 signal')
})

test('公共路由与初始化失败页在启动阶段不被阻塞', () => {
  const source = read('src/utils/routeAccess.ts')
  assert.ok(source.includes('/login'))
  assert.ok(source.includes('/register'))
  assert.ok(source.includes('/route-init-error'))
  assert.ok(source.includes('isPublicPath'))
  assert.ok(source.includes('isBootstrapBypassPath'))
})
