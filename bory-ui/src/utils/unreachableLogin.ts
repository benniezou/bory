/**
 * BZ-06 请求不可达自动登录保护（单飞 + 冷却 + 提示闭环）
 *
 * 设计约束（来自 BZ-06-01 复核）：
 * 1. 只认基础设施级故障：502/503/504，以及 500 且响应是代理 HTML 错误页；普通文本/业务 JSON 一律不认。
 * 2. 排除主动取消与超时：超时意味着后端可能已提交成功，跳走会诱发重复提交。
 * 3. 只有 GET 触发跳转；写请求只带 `isBackendUnreachable` 标记由调用方决定。
 * 4. 路由初始化未成功（permission store 非 SUCCESS）不跳，交既有 /route-init-error。
 * 5. 登录路径按 BASE_URL 拼接，子路径部署（/bory/）下与原路径规则一致。
 * 6. 本模块不静态依赖 element-plus / store，所有外部依赖走懒加载或可注入，便于无 DOM 环境单测。
 */

const LOGIN_PATH = '/login'
/** 冷却窗口：窗口内重复失败不再跳转，避免网关抖动来回跳 */
export const COOLDOWN_MS = 30_000
/** 登录页提示的会话标记键 */
export const LOGIN_HINT_KEY = 'bory:login-hint'
/** 传输层错误码（连接被拒 / DNS / CORS / 代理失败 / 断网） */
const NETWORK_CODES = ['ERR_NETWORK', 'ERR_CONNECTION_REFUSED', 'ERR_NAME_NOT_RESOLVED']

let redirecting = false
let lastRedirectAt = 0
let hintShown = false

/** 路由就绪探针：默认动态读取 permission store；单测/宿主可注入 */
export type RouteReadyProvider = () => boolean | Promise<boolean>

/** BASE_URL 形如 "/" 或 "/bory/"；node 环境下 import.meta.env 不存在，按根路径处理 */
function currentBaseUrl(): string {
  try {
    return String((import.meta as any)?.env?.BASE_URL || '/')
  } catch {
    return '/'
  }
}

export function normalizePathname(pathname: string): string {
  return pathname.replace(/\/+$/, '') || '/'
}

/** 登录页的部署内绝对路径：base "/" → "/login"；base "/bory/" → "/bory/login" */
export function resolveLoginPath(baseUrl: string = currentBaseUrl()): string {
  return `${baseUrl.replace(/\/+$/, '')}${LOGIN_PATH}`
}

/**
 * 当前是否已在登录页——必须与部署 BASE_URL 同一规则，子路径部署下不能硬编码 '/login'。
 * @param pathname 默认取 window.location.pathname
 * @param baseUrl  默认取 import.meta.env.BASE_URL
 */
export function isOnLoginPage(pathname?: string, baseUrl?: string): boolean {
  const current = normalizePathname(pathname ?? window.location.pathname)
  return current === normalizePathname(resolveLoginPath(baseUrl))
}

function isCanceled(error: any): boolean {
  return (
    error?.code === 'ERR_CANCELED' ||
    error?.name === 'CanceledError' ||
    error?.name === 'AbortError'
  )
}

function readContentType(res: any): string {
  const headers = res?.headers
  const value = headers?.['content-type'] || (typeof headers?.get === 'function' ? headers.get('content-type') : '')
  return String(value || '').toLowerCase()
}

/** 只认 HTML 形态（代理错误页）：<!doctype html / <html / <body 开头 */
export function looksLikeHtml(text: string): boolean {
  const head = String(text).trimStart().slice(0, 200).toLowerCase()
  return head.startsWith('<!doctype html') || head.startsWith('<html') || head.includes('<body')
}

/**
 * 是否为"dev 代理把后端连不上转成 500 + HTML 错误页"。
 * 收紧要则：仅 content-type 为 text/html，或响应体确实是 HTML；
 * 普通文本（text/plain）、业务字符串、正常 JSON 都不判为后端不可达。
 */
export function isProxyHtmlError(res: any): boolean {
  const contentType = readContentType(res)
  if (contentType.includes('application/json')) return false
  if (contentType.includes('text/html')) return true
  return typeof res?.data === 'string' && looksLikeHtml(res.data)
}

/**
 * 是否为"后端不可达"。
 * 明确排除：主动取消、超时（写操作可能已成功）、有状态码的业务错误（含 401/409）。
 */
export function isBackendUnreachable(error: any): boolean {
  if (isCanceled(error)) return false
  const status = error?.response?.status
  if (status === 502 || status === 503 || status === 504) return true
  if (status === 500 && isProxyHtmlError(error.response)) return true
  if (status) return false
  if (error?.code === 'ECONNABORTED' || error?.code === 'ETIMEDOUT') return false
  return NETWORK_CODES.includes(error?.code) || /Network Error/i.test(error?.message || '')
}

/**
 * 路由初始化是否已完成。用动态 import 取 store，避免 request → store → api → request 的静态循环依赖。
 * 取不到状态时按"未就绪"处理：宁可不跳，交既有 /route-init-error 重试页。
 */
async function isRouteReadyFromStore(): Promise<boolean> {
  try {
    const mod = await import('@/store/modules/permission')
    return mod.default().routeInitStatus === 'SUCCESS'
  } catch {
    return false
  }
}

let routeReady: RouteReadyProvider = isRouteReadyFromStore

/** 注入路由就绪探针（单测用；不传则恢复默认实现） */
export function setRouteReadyProvider(provider?: RouteReadyProvider): void {
  routeReady = provider || isRouteReadyFromStore
}

/** 重置内部状态（单测用；同一会话内多次调用只影响跳转去重，不影响既有会话逻辑） */
export function resetUnreachableLoginState(): void {
  redirecting = false
  lastRedirectAt = 0
  hintShown = false
}

export type HintNotifier = (message: string) => void

/** 默认提示：懒加载 UI 库，本模块不静态依赖 element-plus，便于无 DOM 环境单测 */
const defaultHintNotifier: HintNotifier = (message) => {
  void import('element-plus')
    .then(({ ElMessage }) => ElMessage({ message, type: 'warning', duration: 3000 }))
    .catch(() => { /* UI 库不可用时只影响提示，不影响跳转 */ })
}

let hintNotifier: HintNotifier = defaultHintNotifier

/** 注入提示通道（单测用；不传则恢复默认 ElMessage 实现） */
export function setHintNotifier(notifier?: HintNotifier): void {
  hintNotifier = notifier || defaultHintNotifier
}

function showHintOnce(): void {
  if (hintShown) return
  hintShown = true
  window.setTimeout(() => { hintShown = false }, COOLDOWN_MS)
  hintNotifier('后端服务暂不可用，正在跳转登录页…')
}

/**
 * 单飞跳登录：仅页面数据 GET 触发；写请求、初始化未完成、登录页自身一律不跳。
 * URL 只带 redirect（登录页会把其它 query 带到目标业务路由，故 reason 走 sessionStorage）。
 * @param requestConfig axios 请求配置；`redirectOnUnreachable === false` 可显式豁免
 */
export async function maybeRedirectToLogin(requestConfig?: any, reason = 'backend_unreachable'): Promise<void> {
  if (requestConfig?.redirectOnUnreachable === false) return
  if (String(requestConfig?.method || 'get').toLowerCase() !== 'get') return
  if (isOnLoginPage()) return

  const now = Date.now()
  if (redirecting || now - lastRedirectAt < COOLDOWN_MS) return

  // 占位加锁，避免 await 期间并发请求重复进入
  redirecting = true
  if (!(await routeReady())) {
    redirecting = false
    return
  }
  // await 之后二次判定，防止期间已跳到登录页或状态变化
  if (isOnLoginPage()) {
    redirecting = false
    return
  }

  lastRedirectAt = Date.now()
  redirecting = false
  showHintOnce()
  try {
    sessionStorage.setItem(LOGIN_HINT_KEY, reason)
  } catch { /* 隐私模式下忽略 */ }

  const here = `${window.location.pathname}${window.location.search}${window.location.hash}`
  const url = `${resolveLoginPath()}?redirect=${encodeURIComponent(here)}`
  window.setTimeout(() => {
    window.location.replace(url)
  }, 150) // 留一帧让 toast 渲染
}
