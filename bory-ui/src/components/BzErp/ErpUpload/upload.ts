import type { ErpUploadFile } from './ErpUpload.types.ts'

export function matchesErpAccept(
  fileName: string,
  fileType: string | undefined,
  accept?: string,
): boolean {
  if (!accept || !accept.trim()) return true
  const name = fileName.toLowerCase()
  const type = (fileType ?? '').toLowerCase()
  return accept
    .split(',')
    .map((token) => token.trim().toLowerCase())
    .filter(Boolean)
    .some((token) => {
      if (token.startsWith('.')) return name.endsWith(token)
      if (token.endsWith('/*')) return type.startsWith(token.slice(0, -1))
      if (token.includes('/')) return type === token
      return name.endsWith(`.${token}`)
    })
}

export function exceedsErpUploadSize(
  size: number | undefined,
  maxSizeMb?: number,
): boolean {
  if (maxSizeMb === undefined || !Number.isFinite(maxSizeMb) || maxSizeMb < 0) {
    return false
  }
  return (size ?? 0) > maxSizeMb * 1024 * 1024
}

export function clampErpProgress(percent: number): number {
  if (!Number.isFinite(percent)) return 0
  return Math.min(100, Math.max(0, percent))
}

export function createErpUploadFile(
  file: File,
  uid: string,
  status: ErpUploadFile['status'] = 'ready',
): ErpUploadFile {
  return {
    uid,
    name: file.name,
    size: file.size,
    type: file.type,
    status,
    progress: 0,
    raw: file,
  }
}

export function extractErpUploadUrl(response: unknown): string | undefined {
  if (typeof response === 'string') {
    const text = response.trim()
    return /^(https?:|blob:|data:|\/)/i.test(text) ? text : undefined
  }
  if (response && typeof response === 'object' && 'url' in response) {
    const url = (response as { url?: unknown }).url
    if (typeof url === 'string' && url.trim()) return url.trim()
  }
  return undefined
}
