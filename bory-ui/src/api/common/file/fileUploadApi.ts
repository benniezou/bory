import request from '@/utils/request'

import { unwrapResponse } from '@/utils/gad/common/response'
import { FILE_API_BASE, fileIdPath } from './fileApi'
import type {
  ChunkInitRequest,
  ChunkSessionVO,
  FileBatchUploadFailure,
  FileBatchUploadResult,
  FileUploadResult
} from './fileTypes'
import {
  FILE_WRITE_HEADERS,
  fileErrorMessage,
  isRecord,
  normalizeUploadResult,
  toIdString,
  toPositiveNumber,
  toText,
  trimToNull
} from './fileUtils'

/**
 * 统一文件上传接口：单文件、批量上传与分片上传（`/api/common/v1/files/upload*`）。
 * 上传成功只代表文件进入 TEMPORARY / 待绑定状态，业务绑定需调用 `bindFiles` 或由业务保存契约完成。
 */

export interface FileUploadOptions {
  uploadPurpose?: string | null
  businessType?: string | null
  attachmentType?: string | null
  /** 目标目录ID；为空时后端进入公司默认目录。 */
  directoryId?: string | null
  /** 上传进度（0-100）。 */
  onProgress?: (percent: number) => void
  signal?: AbortSignal
  timeout?: number
}

const DEFAULT_UPLOAD_TIMEOUT = 5 * 60 * 1000

const UPLOAD_HEADERS = {
  'Content-Type': 'multipart/form-data',
  ...FILE_WRITE_HEADERS
}

function progressHandler(
  totalHint: number,
  onProgress?: (percent: number) => void
): ((event: { loaded?: number; total?: number }) => void) | undefined {
  if (!onProgress) return undefined
  return (event) => {
    const total = typeof event.total === 'number' && event.total > 0 ? event.total : totalHint
    if (!total || total <= 0) return
    const loaded = typeof event.loaded === 'number' ? event.loaded : 0
    const percent = Math.max(0, Math.min(100, Math.round((loaded * 100) / total)))
    onProgress(percent)
  }
}

function appendUploadParams(formData: FormData, options: FileUploadOptions): void {
  const uploadPurpose = trimToNull(options.uploadPurpose ?? '')
  if (uploadPurpose) formData.append('uploadPurpose', uploadPurpose)
  const businessType = trimToNull(options.businessType ?? '')
  if (businessType) formData.append('businessType', businessType)
  const attachmentType = trimToNull(options.attachmentType ?? '')
  if (attachmentType) formData.append('attachmentType', attachmentType)
  const directoryId = trimToNull(options.directoryId ?? '')
  if (directoryId) formData.append('directoryId', directoryId)
}

/** 单文件上传（支持进度回调与取消）。 */
export async function uploadFile(file: File, options: FileUploadOptions = {}): Promise<FileUploadResult> {
  if (!file) {
    throw new Error('请选择要上传的文件')
  }
  const formData = new FormData()
  formData.append('file', file)
  appendUploadParams(formData, options)
  const response = await request({
    url: `${FILE_API_BASE}/upload`,
    method: 'post',
    data: formData,
    headers: { ...UPLOAD_HEADERS },
    timeout: options.timeout ?? DEFAULT_UPLOAD_TIMEOUT,
    signal: options.signal,
    onUploadProgress: progressHandler(file.size, options.onProgress)
  })
  return normalizeUploadResult(unwrapResponse<unknown>(response))
}

/** 批量上传（单请求，部分成功时返回成功与失败列表）。 */
export async function batchUpload(
  files: File[],
  options: FileUploadOptions = {}
): Promise<FileBatchUploadResult> {
  const list = (files || []).filter((file): file is File => Boolean(file))
  if (list.length === 0) {
    return { successList: [], failureList: [] }
  }
  const totalSize = list.reduce((sum, file) => sum + (file.size || 0), 0)
  const formData = new FormData()
  for (const file of list) {
    formData.append('files', file)
  }
  appendUploadParams(formData, options)
  const response = await request({
    url: `${FILE_API_BASE}/batch-upload`,
    method: 'post',
    data: formData,
    headers: { ...UPLOAD_HEADERS },
    timeout: options.timeout ?? DEFAULT_UPLOAD_TIMEOUT,
    signal: options.signal,
    onUploadProgress: progressHandler(totalSize, options.onProgress)
  })
  const payload = unwrapResponse<unknown>(response)
  const source = isRecord(payload) ? payload : {}
  const successList: FileUploadResult[] = []
  if (Array.isArray(source.successList)) {
    for (const item of source.successList) {
      try {
        successList.push(normalizeUploadResult(item))
      } catch {
        // 响应项缺少 fileId 时跳过，避免整批失败
      }
    }
  }
  const failureList: FileBatchUploadFailure[] = []
  if (Array.isArray(source.failureList)) {
    for (const item of source.failureList) {
      if (!isRecord(item)) continue
      failureList.push({
        originalName: toText(item.originalName) || '未命名文件',
        errorCode: trimToNull(toText(item.errorCode)),
        errorMessage: trimToNull(toText(item.errorMessage)) ?? '上传失败'
      })
    }
  }
  return { successList, failureList }
}

// ---------------------------------------------------------------- 分片上传

function normalizeChunkSession(raw: unknown): ChunkSessionVO {
  if (!isRecord(raw)) {
    throw new Error('分片上传会话响应格式非法')
  }
  const sessionId = toIdString(raw.sessionId)
  if (!sessionId) {
    throw new Error('分片上传会话响应缺少 sessionId')
  }
  return {
    sessionId,
    originalName: toText(raw.originalName),
    totalSize: toPositiveNumber(raw.totalSize, 0),
    fileHash: trimToNull(toText(raw.fileHash)) ?? undefined,
    chunkSize: toPositiveNumber(raw.chunkSize, 0),
    totalChunks: toPositiveNumber(raw.totalChunks, 0),
    uploadedChunks: toPositiveNumber(raw.uploadedChunks, 0),
    status: toText(raw.status),
    expireTime: trimToNull(toText(raw.expireTime)),
    directoryId: trimToNull(toIdString(raw.directoryId)),
    directoryName: trimToNull(toText(raw.directoryName))
  }
}

/** 初始化分片上传会话（fileHash 必须是 SHA-256 十六进制）。 */
export async function initChunkUpload(payload: ChunkInitRequest): Promise<ChunkSessionVO> {
  const originalName = trimToNull(payload.originalName)
  if (!originalName) throw new Error('文件名不能为空')
  if (!payload.totalSize || payload.totalSize <= 0) throw new Error('文件大小不合法')
  const body: Record<string, unknown> = {
    originalName,
    totalSize: payload.totalSize
  }
  const fileHash = trimToNull(payload.fileHash ?? '')
  if (fileHash) body.fileHash = fileHash
  if (payload.chunkSize !== undefined && payload.chunkSize > 0) {
    body.chunkSize = Math.trunc(payload.chunkSize)
  }
  const directoryId = trimToNull(payload.directoryId ?? '')
  if (directoryId) body.directoryId = directoryId
  const response = await request({
    url: `${FILE_API_BASE}/upload/init`,
    method: 'post',
    data: body,
    headers: { ...FILE_WRITE_HEADERS }
  })
  return normalizeChunkSession(unwrapResponse<unknown>(response))
}

/** 上传单个分片（chunkIndex 从 0 开始）。 */
export async function uploadChunk(
  sessionId: string,
  chunkIndex: number,
  chunk: Blob,
  options: { onProgress?: (percent: number) => void; signal?: AbortSignal } = {}
): Promise<void> {
  const id = trimToNull(sessionId)
  if (!id) throw new Error('分片上传会话ID不能为空')
  const formData = new FormData()
  formData.append('chunk', chunk)
  await request({
    url: `${FILE_API_BASE}/upload/${fileIdPath(id)}/chunk`,
    method: 'post',
    params: { chunkIndex },
    data: formData,
    headers: { ...UPLOAD_HEADERS },
    timeout: DEFAULT_UPLOAD_TIMEOUT,
    signal: options.signal,
    onUploadProgress: progressHandler(chunk.size, options.onProgress)
  })
}

/** 查询分片上传会话状态（已上传分片数）。 */
export async function getChunkUploadStatus(sessionId: string): Promise<ChunkSessionVO> {
  const id = trimToNull(sessionId)
  if (!id) throw new Error('分片上传会话ID不能为空')
  const response = await request({
    url: `${FILE_API_BASE}/upload/${fileIdPath(id)}/status`,
    method: 'get',
    headers: { silentErrorMessage: true }
  })
  return normalizeChunkSession(unwrapResponse<unknown>(response))
}

/** 合并分片完成上传。 */
export async function completeChunkUpload(sessionId: string): Promise<FileUploadResult> {
  const id = trimToNull(sessionId)
  if (!id) throw new Error('分片上传会话ID不能为空')
  const response = await request({
    url: `${FILE_API_BASE}/upload/${fileIdPath(id)}/complete`,
    method: 'post',
    headers: { ...FILE_WRITE_HEADERS }
  })
  return normalizeUploadResult(unwrapResponse<unknown>(response))
}

/** 取消分片上传会话。 */
export async function cancelChunkUpload(sessionId: string): Promise<void> {
  const id = trimToNull(sessionId)
  if (!id) return
  await request({
    url: `${FILE_API_BASE}/upload/${fileIdPath(id)}`,
    method: 'delete',
    headers: { ...FILE_WRITE_HEADERS }
  })
}

async function sha256HexOfBlob(blob: Blob): Promise<string> {
  const cryptoObj = globalThis.crypto
  if (!cryptoObj || !cryptoObj.subtle) {
    throw new Error('当前环境不支持计算文件 SHA-256，无法使用分片上传')
  }
  const buffer = await blob.arrayBuffer()
  const digest = await cryptoObj.subtle.digest('SHA-256', buffer)
  return Array.from(new Uint8Array(digest))
    .map((byte) => byte.toString(16).padStart(2, '0'))
    .join('')
}

/**
 * 大文件分片上传编排：计算 SHA-256 → 初始化会话 → 顺序上传分片 → 合并。
 * 任一步骤失败会尝试取消会话，避免遗留过期会话。
 */
export async function uploadFileInChunks(
  file: File,
  options: FileUploadOptions & { chunkSize?: number } = {}
): Promise<FileUploadResult> {
  if (!file) {
    throw new Error('请选择要上传的文件')
  }
  const chunkSize = options.chunkSize && options.chunkSize > 0 ? Math.floor(options.chunkSize) : 4 * 1024 * 1024
  const fileHash = await sha256HexOfBlob(file)
  const session = await initChunkUpload({
    originalName: file.name,
    totalSize: file.size,
    fileHash,
    chunkSize,
    directoryId: trimToNull(options.directoryId ?? '')
  })
  const totalChunks = session.totalChunks > 0 ? session.totalChunks : Math.ceil(file.size / chunkSize)
  try {
    for (let index = 0; index < totalChunks; index++) {
      if (options.signal?.aborted) {
        throw new DOMException('上传已取消', 'AbortError')
      }
      const start = index * chunkSize
      const end = Math.min(file.size, start + chunkSize)
      const chunk = file.slice(start, end)
      await uploadChunk(session.sessionId, index, chunk, {
        signal: options.signal,
        onProgress: (percent) => {
          if (!options.onProgress) return
          const overall = ((index + percent / 100) / totalChunks) * 100
          options.onProgress(Math.max(0, Math.min(100, Math.round(overall))))
        }
      })
    }
    return await completeChunkUpload(session.sessionId)
  } catch (error) {
    cancelChunkUpload(session.sessionId).catch(() => undefined)
    throw new Error(fileErrorMessage(error, '分片上传失败'))
  }
}
