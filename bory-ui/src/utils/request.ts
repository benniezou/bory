import axios from 'axios'
import { ElNotification , ElMessageBox, ElMessage, ElLoading } from 'element-plus'
import { getToken } from '@/utils/auth'
import errorCode from '@/utils/errorCode'
import { tansParams, blobValidate } from '@/utils/bory'
import cache from '@/plugins/cache'
import { STORAGE_KEYS } from '@/utils/storage'
import { saveAs } from 'file-saver'
import useUserStore from '@/store/modules/user'
import {
  TRACE_ID_HEADER,
  readTraceIdFromHeaders,
  resolveRequestTraceId,
  withTraceSuffix
} from '@/utils/requestTrace'
import { isBackendUnreachable, maybeRedirectToLogin } from '@/utils/unreachableLogin'

function setHeader(config: any, name: string, value: string): void {
  if (!config.headers) config.headers = {}
  const headers = config.headers
  if (typeof headers.set === 'function') {
    headers.set(name, value)
    return
  }
  const lower = name.toLowerCase()
  Object.keys(headers)
    .filter((key) => key.toLowerCase() === lower && key !== name)
    .forEach((key) => delete headers[key])
  headers[name] = value
}

function resolveResponseTraceId(res: any, requestConfig?: any): string | undefined {
  return readTraceIdFromHeaders(res?.headers) ||
    readTraceIdFromHeaders(res?.request?.getResponseHeader?.(TRACE_ID_HEADER)) ||
    readTraceIdFromHeaders(requestConfig?.headers) ||
    requestConfig?.traceId
}

function buildResponseError(message: string, res: any, requestConfig: any, extra: Record<string, any> = {}): Error {
  const traceId = resolveResponseTraceId(res, requestConfig)
  return Object.assign(new Error(message), {
    code: res?.data?.code ?? 500,
    responseData: res?.data,
    bizCode: res?.data?.bizCode,
    httpStatus: res?.status,
    traceId,
    response: res,
    ...extra
  })
}

function isSilentAuth(config: any): boolean {
  return Boolean(config?.silentAuthDialog || config?.headers?.silentAuthDialog)
}

function isSilentError(config: any): boolean {
  return Boolean(config?.silentErrorMessage || config?.headers?.silentErrorMessage)
}

function isCanceledRequest(error: any): boolean {
  return axios.isCancel(error) ||
    error?.code === 'ERR_CANCELED' ||
    error?.name === 'CanceledError' ||
    error?.name === 'AbortError'
}

// 是否显示重新登录
export let isRelogin = { show: false }

// 业务 401 与 HTTP 401 共用单飞会话过期处理，避免并发请求重复弹窗
function handleSessionExpired(requestConfig?: any): void {
  if (isSilentAuth(requestConfig) || isRelogin.show) return
  isRelogin.show = true
  ElMessageBox.confirm('登录状态已过期，您可以继续留在该页面，或者重新登录', '系统提示', {
    confirmButtonText: '重新登录',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    try {
      await useUserStore().logOut()
    } finally {
      isRelogin.show = false
      location.href = import.meta.env.BASE_URL + 'index'
    }
  }).catch(() => {
    isRelogin.show = false
  })
}

// 创建axios实例
const service = axios.create({
  // axios中请求配置有baseURL选项，表示请求URL公共部分
  baseURL: import.meta.env.VITE_APP_BASE_API,
  // 超时。写操作（保存/提交）后端处理可能超过 10s，10s 会让请求被前端提前掐断，
  // 造成「前端报失败、后端已提交成功」并诱发用户重复提交；统一放宽到 60s，
  // 更慢的接口（打印渲染、图纸上传等）在各自 api 里单独设置更大值。
  timeout: 60000,
  headers: { 'Content-Type': 'application/json;charset=utf-8' }
})

// request拦截器
service.interceptors.request.use((config: any) => {
  if (!config.headers) config.headers = {}
  const traceId = resolveRequestTraceId(config.headers)
  setHeader(config, TRACE_ID_HEADER, traceId)
  config.traceId = traceId
  // 是否需要设置 token
  const isToken = (config.headers || {}).isToken === false
  // 是否需要防止数据重复提交
  const isRepeatSubmit = (config.headers || {}).repeatSubmit === false
  // 间隔时间(ms)，小于此时间视为重复提交
  const interval = (config.headers || {}).interval || 1000
  if (getToken() && !isToken) {
    config.headers['Authorization'] = 'Bearer ' + getToken() // 让每个请求携带自定义token 请根据实际情况自行修改
  }
  // get请求映射params参数
  if (config.method === 'get' && config.params) {
    let url = config.url + '?' + tansParams(config.params)
    url = url.slice(0, -1)
    config.params = {}
    config.url = url
  }
  // 防重复提交标记（DEF-006）：写请求默认带上 X-No-Duplicate-Submit，后端按
  // 「方法 + URL + 用户 + 请求体」做 5 秒窗口去重；@RepeatSubmit 注解与这个头是「或」的关系。
  // 需要连续触发的写请求（登录、下载/导出）用 noDuplicateSubmit: false 放行。
  const noDuplicateSubmit = (config.headers || {}).noDuplicateSubmit === false
  const method = String(config.method || '').toLowerCase()
  if (!noDuplicateSubmit && config.responseType !== 'blob' &&
    ['post', 'put', 'delete', 'patch'].indexOf(method) !== -1) {
    config.headers['X-No-Duplicate-Submit'] = 'true'
  }
  if (!isRepeatSubmit && (config.method === 'post' || config.method === 'put')) {
    const requestObj = {
      url: config.url,
      data: typeof config.data === 'object' ? JSON.stringify(config.data) : config.data,
      time: new Date().getTime()
    }
    const requestSize = Object.keys(JSON.stringify(requestObj)).length // 请求数据大小
    const limitSize = 5 * 1024 * 1024 // 限制存放数据5M
    if (requestSize >= limitSize) {
      console.warn(`[${config.url}]: ` + '请求数据大小超出允许的5M限制，无法进行防重复提交验证。')
      return config
    }
    const sessionObj = cache.session.getJSON(STORAGE_KEYS.SESSION_REQUEST)
    if (sessionObj === undefined || sessionObj === null || sessionObj === '') {
      cache.session.setJSON(STORAGE_KEYS.SESSION_REQUEST, requestObj)
    } else {
      const s_url = sessionObj.url                // 请求地址
      const s_data = sessionObj.data              // 请求数据
      const s_time = sessionObj.time              // 请求时间
      if (s_data === requestObj.data && requestObj.time - s_time < interval && s_url === requestObj.url) {
        const message = '数据正在处理，请勿重复提交'
        console.warn(`[${s_url}]: ` + message)
        return Promise.reject(new Error(message))
      } else {
        cache.session.setJSON(STORAGE_KEYS.SESSION_REQUEST, requestObj)
      }
    }
  }
  return config
}, (error: any) => {
    console.error(error)
    return Promise.reject(error)
})

// 响应拦截器
service.interceptors.response.use((res: any) => {
    // 未设置状态码则默认成功状态
    const code = res.data.code || 200
    // 获取错误信息
    const msg = errorCode[code] || res.data.msg || errorCode['default']
    const requestConfig = res.config || {}
    const responseTraceId = resolveResponseTraceId(res, requestConfig)
    // 二进制数据则直接返回
    if (res.request.responseType ===  'blob' || res.request.responseType ===  'arraybuffer') {
      return res.data
    }
    if (code === 401) {
      handleSessionExpired(requestConfig)
      const sessionError = buildResponseError('无效的会话，或者会话已过期，请重新登录。', res, requestConfig, {
        code: 401,
        isSessionInvalid: true
      })
      return Promise.reject(sessionError)
    } else if (code === 500) {
      if (!isSilentError(requestConfig)) {
        ElMessage({ message: withTraceSuffix(msg, responseTraceId), type: 'error' })
      }
      return Promise.reject(buildResponseError(msg, res, requestConfig, { code }))
    } else if (code === 601) {
      if (!isSilentError(requestConfig)) {
        ElMessage({ message: withTraceSuffix(msg, responseTraceId), type: 'warning' })
      }
      return Promise.reject(buildResponseError(msg, res, requestConfig, { code }))
    } else if (code !== 200) {
      if (!isSilentError(requestConfig)) {
        ElNotification.error({ title: withTraceSuffix(msg, responseTraceId) })
      }
      // 拒绝值带原始文案、业务码、HTTP 状态与 traceId：调用方可识别 403/409/状态冲突并串联日志。
      return Promise.reject(buildResponseError(msg, res, requestConfig, { code }))
    } else {
      return  Promise.resolve(res.data)
    }
  },
  (error: any) => {
    if (isCanceledRequest(error)) {
      return Promise.reject(error)
    }
    const requestConfig = error?.config || {}
    const traceId = readTraceIdFromHeaders(error?.response?.headers) ||
      readTraceIdFromHeaders(requestConfig.headers) ||
      requestConfig.traceId
    const traceMeta = {
      traceId,
      httpStatus: error?.response?.status,
      responseData: error?.response?.data,
      bizCode: error?.response?.data?.bizCode
    }
    if (error && typeof error === 'object') Object.assign(error, traceMeta)
    if (error?.response?.status === 401) {
      handleSessionExpired(requestConfig)
      return Promise.reject(Object.assign(new Error('无效的会话，或者会话已过期，请重新登录。'), {
        code: 401,
        isSessionInvalid: true,
        response: error.response,
        ...traceMeta
      }))
    }
    const silentError = isSilentError(requestConfig)
    // 后端不可达：GET 单飞跳登录；写请求只打标记（跳走会丢上下文、诱发重复提交）；
    // 超时与取消、业务 409 已在 isBackendUnreachable 中排除，不走这里。
    if (isBackendUnreachable(error)) {
      Object.assign(error, { isBackendUnreachable: true })
      console.warn('[request] backend unreachable', {
        url: requestConfig.url,
        method: requestConfig.method,
        code: error?.code,
        status: error?.response?.status,
        traceId
      })
      void maybeRedirectToLogin(requestConfig)
      return Promise.reject(error)
    }
    if (silentError) {
      console.warn('[request] request failed', {
        url: requestConfig.url,
        status: error?.response?.status,
        code: error?.code,
        traceId
      })
    } else {
      console.error(error)
    }
    let { message } = error
    if (message == "Network Error") {
      message = "后端接口连接异常"
    } else if (message.includes("timeout")) {
      // 超时只代表前端没等到响应，后端可能已处理成功：引导去列表确认，而不是重复提交
      message = "请求超时：服务器可能仍在处理，请稍后刷新列表确认是否已保存成功，请勿重复提交"
    } else if (message.includes("Request failed with status code")) {
      message = "系统接口" + message.slice(-3) + "异常"
    }
    if (!silentError) {
      ElMessage({ message: withTraceSuffix(message, traceId), type: 'error', duration: 5 * 1000 })
    }
    return Promise.reject(error)
  }
)

// 通用下载方法
export function download(url: string, params: any, filename: string, config?: any) {
  const loadingInstance = ElLoading.service({ text: "正在下载数据，请稍候", background: "rgba(0, 0, 0, 0.7)", })
  return service.post(url, params, {
    transformRequest: [(params: any) => { return tansParams(params) }],
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    responseType: 'blob',
    ...config
  }).then(async (data: any) => {
    const isBlob = blobValidate(data)
    if (isBlob) {
      const blob = new Blob([data])
      saveAs(blob, filename)
    } else {
      const resText = await data.text()
      const rspObj = JSON.parse(resText)
      const errMsg = errorCode[rspObj.code] || rspObj.msg || errorCode['default']
      ElMessage.error(errMsg)
    }
  }).catch((r: any) => {
    console.error(r)
    ElMessage.error('下载文件出现错误，请联系管理员！')
  }).finally(() => {
    loadingInstance.close()
  })
}

export default service
