import { ElMessage } from 'element-plus'

/** 登录路由（不含部署基础路径，实际路径由 BASE_URL 拼接） */
const LOGIN_PATH = '/login'
/** 冷却窗口：窗口内重复失败不再跳转，避免网关抖动来回跳 */
const COOLDOWN_MS = 30_000
/** 登录页提示的会话标记键 */
export const LOGIN_HINT_KEY = 'bory:login-hint'
/** 传输层错误码（连接被拒 / DNS / CORS / 代理失败 / 断网） */
const NETWORK_CODES = ['ERR_NETWORK', 'ERR_CONNECTION_REFUSED', 'ERR_NAME_NOT_RESOLVED']

let redirecting = false
let lastRedirectAt = 0
let hintShown = false

/** BASE_URL 形如 "/" 或 "/bory/"；统一去掉尾部斜杠后再拼接 */
function withBase(path: string): string {
  const base = (import.meta.env.BASE_URL || '/').replace(/\/+$/, '')
  return `${base}${path}`
}

function normalizePathname(pathname: string): string {
  return pathname.replace(/\/+$/, '') || '/'
}

/** 当前是否已在登录页——必须与部署 BASE_URL 同一规则，子路径部署下不能硬编码 '/login' */
export function isOnLoginPage(): boolean {
  return normalizePathname(window.location.pathname) === normalizePathname(withBase(LOGIN_PATH))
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
function looksLikeHtml(text: string): boolean {
  const head = text.trimStart().slice(0, 200).toLowerCase()
  return head.startsWith('<!doctype html') || head.startsWith('<html') || head.includes('<body')
}

/**
 * 是否为"dev 代理把后端连不上转成 500 + HTML 错误页"。
 * 收紧要则：仅 content-type 为 text/html，或响应体确实是 HTML；
 * 普通文本/纯字符串业务错误不判为后端不可达。
 */
function isProxyHtmlError(res: any): boolean {
  if (readContentType(res).includes('application/json')) return false
  if (readContentType(res).includes('text/html')) return true
  return typeof res?.data === 'string' && looksLikeHtml(res.data)
}

/**
 * 是否为"后端不可达"。
 * 明确排除：主动取消、超时（写操作可能已成功）、有 JSON 响应的业务错误（含 409）。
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
async function isRouteReady(): Promise<boolean> {
  try {
    const mod = await import('@/store/modules/permission')
    return mod.default().routeInitStatus === 'SUCCESS'
  } catch {
    return false
  }
}

function showHintOnce(): void {
  if (hintShown) return
  hintShown = true
  window.setTimeout(() => { hintShown = false }, COOLDOWN_MS)
  ElMessage({ message: '后端服务暂不可用，正在跳转登录页…', type: 'warning', duration: 3000 })
}

/**
 * 单飞跳登录：仅页面数据 GET 触发；写请求、初始化未完成、登录页自身一律不跳。
 * URL 只带 redirect（登录页会把其它 query 带到目标业务路由，故 reason 走 sessionStorage）。
 */
export async function maybeRedirectToLogin(requestConfig?: any, reason = 'backend_unreachable'): Promise<void> {
  if (requestConfig?.redirectOnUnreachable === false) return
  if (String(requestConfig?.method || 'get').toLowerCase() !== 'get') return
  if (isOnLoginPage()) return

  const now = Date.now()
  if (redirecting || now - lastRedirectAt < COOLDOWN_MS) return

  // 占位加锁，避免 await 期间并发请求重复进入
  redirecting = true
  if (!(await isRouteReady())) {
    redirecting = false
    return
  }
  // await 之后二次判定，防止期间已跳到登录页或状态变化
  if (isOnLoginPage()) {
    redirecting = false
    return
  }

  lastRedirectAt = Date.now()
  showHintOnce()
  try {
    sessionStorage.setItem(LOGIN_HINT_KEY, reason)
  } catch { /* 隐私模式下忽略 */ }

  const here = `${window.location.pathname}${window.location.search}${window.location.hash}`
  const url = `${withBase(LOGIN_PATH)}?redirect=${encodeURIComponent(here)}`
  window.setTimeout(() => {
    window.location.replace(url)
  }, 150) // 留一帧让 toast 渲染
}
