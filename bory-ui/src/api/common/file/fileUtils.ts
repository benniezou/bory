import type {
  BoryFileInfo,
  FileAttachmentVO,
  FileStatus,
  FileUploadResult
} from './fileTypes'

/**
 * 统一文件模块前端工具：ID 归一化、响应字段归一化、错误文案提取。
 * 所有 ID 对外一律为 string，禁止把后端 Long / bigint 文件 ID 暴露为 number。
 */

export function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

/** 将后端返回的 ID（string 或 number）统一转为 string；空值返回空串。 */
export function toIdString(value: unknown): string {
  if (typeof value === 'string') {
    return value.trim()
  }
  if (typeof value === 'number' && Number.isFinite(value)) {
    return String(value)
  }
  if (typeof value === 'bigint') {
    return value.toString()
  }
  return ''
}

export function toText(value: unknown): string {
  return typeof value === 'string' ? value : value === null || value === undefined ? '' : String(value)
}

export function toPositiveNumber(value: unknown, fallback = 0): number {
  if (typeof value === 'number' && Number.isFinite(value)) {
    return value < 0 ? 0 : value
  }
  if (typeof value === 'string' && value.trim() !== '') {
    const parsed = Number(value)
    return Number.isFinite(parsed) && parsed >= 0 ? parsed : fallback
  }
  return fallback
}

export function toOptionalNumber(value: unknown): number | null {
  if (typeof value === 'number' && Number.isFinite(value)) {
    return value
  }
  if (typeof value === 'string' && value.trim() !== '') {
    const parsed = Number(value)
    return Number.isFinite(parsed) ? parsed : null
  }
  return null
}

export function trimToNull(value?: string | null): string | null {
  if (value === null || value === undefined) return null
  const text = value.trim()
  return text === '' ? null : text
}

/** 从任意异常/resolve 值中提取可读错误文案。 */
export function fileErrorMessage(error: unknown, fallback = '文件操作失败'): string {
  if (error === null || error === undefined) return fallback
  if (typeof error === 'string') {
    return error.trim() === '' ? fallback : error
  }
  if (isRecord(error)) {
    const direct = [error.msg, error.message, error.errorMessage, error.error]
      .find((item): item is string => typeof item === 'string' && item.trim() !== '')
    if (direct) return direct
    const data = isRecord(error.data) ? error.data : undefined
    if (data) {
      const nested = [data.msg, data.message].find(
        (item): item is string => typeof item === 'string' && item.trim() !== ''
      )
      if (nested) return nested
    }
  }
  return fallback
}

/** 将上传结果或文件信息响应归一化为组件统一的 BoryFileInfo。 */
export function normalizeBoryFileInfo(raw: unknown): BoryFileInfo | null {
  if (!isRecord(raw)) return null
  const fileId = toIdString(raw.fileId)
  if (!fileId) return null
  const fileStatus = (typeof raw.fileStatus === 'string' && raw.fileStatus !== ''
    ? raw.fileStatus
    : 'TEMPORARY') as FileStatus
  return {
    fileId,
    originalName: toText(raw.originalName) || '未命名文件',
    fileExt: toText(raw.fileExt).toLowerCase(),
    contentType: toText(raw.contentType),
    fileSize: toPositiveNumber(raw.fileSize, 0),
    fileCategory: toText(raw.fileCategory),
    fileStatus,
    uploadTime: toText(raw.uploadTime),
    imageWidth: toOptionalNumber(raw.imageWidth),
    imageHeight: toOptionalNumber(raw.imageHeight),
    directoryId: trimToNull(toIdString(raw.directoryId)),
    directoryName: trimToNull(toText(raw.directoryName))
  }
}

/** 归一化上传结果：缺少 fileId 视为非法响应。 */
export function normalizeUploadResult(raw: unknown): FileUploadResult {
  const info = normalizeBoryFileInfo(raw)
  if (!info) {
    throw new Error('文件上传响应缺少 fileId')
  }
  return { ...info }
}

/** 归一化业务绑定附件项；缺少 relationId 或 fileId 的记录丢弃。 */
export function normalizeAttachment(raw: unknown): FileAttachmentVO | null {
  if (!isRecord(raw)) return null
  const relationId = toIdString(raw.relationId)
  const fileId = toIdString(raw.fileId)
  if (!relationId || !fileId) return null
  const sortOrder = toOptionalNumber(raw.sortOrder)
  return {
    relationId,
    fileId,
    originalName: toText(raw.originalName) || toText(raw.attachmentName) || '未命名文件',
    fileCategory: toText(raw.fileCategory),
    attachmentType: toText(raw.attachmentType),
    attachmentName: trimToNull(toText(raw.attachmentName)),
    sortOrder: sortOrder === null ? null : Math.trunc(sortOrder),
    isPrimary: typeof raw.isPrimary === 'boolean' ? raw.isPrimary : null,
    previewAvailable: typeof raw.previewAvailable === 'boolean' ? raw.previewAvailable : null,
    fileExt: trimToNull(toText(raw.fileExt)),
    contentType: trimToNull(toText(raw.contentType)),
    fileSize: toOptionalNumber(raw.fileSize),
    fileStatus: typeof raw.fileStatus === 'string' && raw.fileStatus !== ''
      ? (raw.fileStatus as FileStatus)
      : undefined,
    uploadTime: trimToNull(toText(raw.uploadTime)),
    uploadUserName: trimToNull(toText(raw.uploadUserName))
  }
}

export function normalizeAttachments(value: unknown): FileAttachmentVO[] {
  const list = Array.isArray(value)
    ? value
    : isRecord(value) && Array.isArray(value.attachments)
      ? value.attachments
      : isRecord(value) && Array.isArray(value.rows)
        ? value.rows
        : []
  return list
    .map((item) => normalizeAttachment(item))
    .filter((item): item is FileAttachmentVO => item !== null)
}

/** 统一文件接口请求头标记：错误由调用方统一提示，避免全局重复弹窗。 */
export const FILE_REQUEST_HEADERS = {
  silentErrorMessage: true
} as const

/** 写操作（上传 / 绑定 / 解绑）跳过前端防重与后端 5 秒去重窗口，幂等由后端保证。 */
export const FILE_WRITE_HEADERS = {
  repeatSubmit: true,
  noDuplicateSubmit: false,
  silentErrorMessage: true
} as const

/** 流式下载 / 预览。 */
export const FILE_STREAM_HEADERS = {
  noDuplicateSubmit: false,
  silentErrorMessage: true
} as const
