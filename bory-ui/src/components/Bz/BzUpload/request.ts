/**
 * BzUpload · 默认传输适配器（内置 XMLHttpRequest 直传，零依赖）
 * ---------------------------------------------------------------------------
 * 为什么默认用 XMLHttpRequest 而不是 fetch：
 *  · 上传进度必须取 xhr.upload.onprogress（fetch 无请求体进度通道），EP 自身同款；
 *  · 保留 abort() 句柄，与「移除文件即取消在飞请求」的行为闭环。
 * 业务侧若要走统一 HTTP 层（鉴权/拦截器/响应包裹），注入 httpRequest 覆盖本实现即可，
 * 组件不 import 任何 HTTP 库，也不解包业务响应结构。
 *
 * 行为逐条对齐 EP ajax.ts：2xx 判据、JSON 优先解析响应体、UploadAjaxError 形状、
 * data 数组多值与 [Blob, filename] 二元组的 multipart 规则。
 */
import type { BzUploadRequestOptions, BzUploadRequestHandle } from './BzUpload.types.ts'

let idSeq = 1
/** uid 生成（EP genFileId 同款：Date.now() + 递增序号，单调且同刻不撞） */
export function genBzUploadFileId(): number {
  return Date.now() + idSeq++
}

/** 失败错误对象（EP UploadAjaxError 对齐：携带 status/method/url） */
export class BzUploadAjaxError extends Error {
  status: number
  method: string
  url: string
  constructor(message: string, status: number, method: string, url: string) {
    super(message)
    this.name = 'BzUploadAjaxError'
    this.status = status
    this.method = method
    this.url = url
  }
}

function getError(action: string, option: BzUploadRequestOptions, xhr: XMLHttpRequest): Error {
  let msg: string
  const response = xhr.response as { error?: string } | string | null
  if (xhr.response) {
    msg = typeof response === 'object' && response && 'error' in response
      ? String(response.error)
      : String(xhr.response)
  } else if (xhr.responseText) {
    msg = xhr.responseText
  } else {
    msg = `fail to ${option.method} ${action} ${xhr.status}`
  }
  return new BzUploadAjaxError(msg, xhr.status, option.method, action)
}

function getBody(xhr: XMLHttpRequest): unknown {
  const text = xhr.responseText || xhr.response
  if (!text) return text
  try {
    return JSON.parse(String(text))
  } catch {
    return text
  }
}

/** 默认适配器：multipart 直传 action，回传 XHR 句柄供 abort */
export function bzAjaxUpload(option: BzUploadRequestOptions): BzUploadRequestHandle {
  if (typeof XMLHttpRequest === 'undefined') {
    throw new Error('[BzUpload] 当前环境无 XMLHttpRequest，请注入 httpRequest 适配器')
  }
  const xhr = new XMLHttpRequest()
  const { action } = option

  xhr.upload.addEventListener('progress', (evt: ProgressEvent) => {
    option.onProgress({
      percent: evt.total > 0 ? (evt.loaded / evt.total) * 100 : 0,
      loaded: evt.loaded,
      total: evt.total,
    })
  })

  const formData = new FormData()
  if (option.data) {
    for (const [key, value] of Object.entries(option.data)) {
      if (Array.isArray(value)) {
        if (value.length === 2 && value[0] instanceof Blob && typeof value[1] === 'string') {
          formData.append(key, value[0], value[1])
        } else {
          value.forEach((item) => formData.append(key, item as string | Blob))
        }
      } else if (value !== undefined && value !== null) {
        formData.append(key, value as string | Blob)
      }
    }
  }
  formData.append(option.filename, option.file, option.file.name)

  xhr.addEventListener('error', () => {
    option.onError(getError(action, option, xhr))
  })
  xhr.addEventListener('load', () => {
    if (xhr.status < 200 || xhr.status >= 300) {
      option.onError(getError(action, option, xhr))
      return
    }
    option.onSuccess(getBody(xhr))
  })

  xhr.open(option.method, action, true)
  if (option.withCredentials && 'withCredentials' in xhr) {
    xhr.withCredentials = true
  }
  const headers = option.headers || {}
  for (const [key, value] of Object.entries(headers)) {
    if (value === undefined || value === null) continue
    xhr.setRequestHeader(key, String(value))
  }
  xhr.send(formData)
  return xhr
}
