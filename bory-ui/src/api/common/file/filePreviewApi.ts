import request from '@/utils/request'
import { saveAs } from 'file-saver'

import { FILE_API_BASE, fileIdPath } from './fileApi'
import { FILE_STREAM_HEADERS, isRecord, trimToNull } from './fileUtils'

/**
 * 统一文件受控内容接口：预览 / 下载均通过 `/api/common/v1/files/{fileId}/preview|download`
 * 获取二进制流，前端不拼接任何物理存储 URL。
 */

const ERROR_BLOB_MAX_SIZE = 64 * 1024

async function assertNotErrorBlob(blob: Blob): Promise<void> {
  const type = (blob.type || '').toLowerCase()
  if (!type.includes('json') || blob.size > ERROR_BLOB_MAX_SIZE) {
    return
  }
  try {
    const parsed: unknown = JSON.parse(await blob.text())
    if (isRecord(parsed) && typeof parsed.code === 'number' && parsed.code !== 200) {
      const message = typeof parsed.msg === 'string' && parsed.msg.trim() !== ''
        ? parsed.msg
        : typeof parsed.message === 'string' && parsed.message.trim() !== ''
          ? parsed.message
          : '文件内容获取失败'
      throw new Error(message)
    }
  } catch (error) {
    if (error instanceof Error && !(error instanceof SyntaxError)) {
      throw error
    }
  }
}

async function fetchFileBlob(fileId: string, mode: 'preview' | 'download'): Promise<Blob> {
  const id = trimToNull(fileId)
  if (!id) {
    throw new Error('文件ID不能为空')
  }
  const response = await request({
    url: `${FILE_API_BASE}/${fileIdPath(id)}/${mode}`,
    method: 'get',
    responseType: 'blob',
    headers: { ...FILE_STREAM_HEADERS }
  })
  if (!(response instanceof Blob)) {
    throw new Error('文件内容响应格式非法')
  }
  await assertNotErrorBlob(response)
  return response
}

/** 获取在线预览流（服务端校验预览权限与可预览类型）。 */
export async function fetchPreviewBlob(fileId: string): Promise<Blob> {
  return fetchFileBlob(fileId, 'preview')
}

/** 获取下载流（服务端校验下载权限）。 */
export async function fetchDownloadBlob(fileId: string): Promise<Blob> {
  return fetchFileBlob(fileId, 'download')
}

/** 下载并保存文件（文件名缺省时使用 downloadFileName）。 */
export async function downloadFileContent(fileId: string, fileName?: string | null): Promise<void> {
  const blob = await fetchDownloadBlob(fileId)
  const name = trimToNull(fileName ?? '') ?? 'file'
  saveAs(blob, name)
}
