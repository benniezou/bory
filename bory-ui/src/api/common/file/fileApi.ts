import request from '@/utils/request'

import { normalizePage, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type {
  BoryFileInfo,
  FileAdminDetailVO,
  FileAdminQuery,
  FileAdminStatsVO,
  FileAdminVO,
  FileAttachmentVO,
  FileBindCommand,
  FileBusinessQuery,
  FileCleanupResult,
  FileDirectoryCreateRequest,
  FileDirectoryMoveRequest,
  FileDirectoryStatusRequest,
  FileDirectoryType,
  FileDirectoryUpdateRequest,
  FileDirectoryVO,
  FileLogQuery,
  FileOperationLogVO,
  FileRelationRecordVO,
  FileRelationResult,
  FileRelationsVO,
  FileUnbindCommand
} from './fileTypes'
import {
  FILE_REQUEST_HEADERS,
  FILE_WRITE_HEADERS,
  fileErrorMessage,
  isRecord,
  normalizeAttachments,
  normalizeBoryFileInfo,
  toIdString,
  toOptionalNumber,
  toPositiveNumber,
  toText,
  trimToNull
} from './fileUtils'

/**
 * 统一文件管理核心接口（对应后端 `/api/common/v1/files` 与 `/api/common/v1/files/admin`）。
 *
 * 上传 / 分片接口见 `fileUploadApi.ts`，下载 / 预览见 `filePreviewApi.ts`，
 * 业务类型配置与业务绑定帮助方法见 `fileBusinessApi.ts`。
 */

export const FILE_API_BASE = '/api/common/v1/files'

export const FILE_ADMIN_API_BASE = '/api/common/v1/files/admin'

export const FILE_DIRECTORY_API_BASE = '/api/common/v1/files/directories'

export function fileIdPath(id: string): string {
  return encodeURIComponent(String(id ?? '').trim())
}

function requireText(value: string | null | undefined, label: string): string {
  const text = typeof value === 'string' ? value.trim() : ''
  if (!text) {
    throw new Error(`${label}不能为空`)
  }
  return text
}

function requireIds(ids: Array<string | number> | null | undefined, label: string): string[] {
  const normalized = (ids || []).map((id) => toIdString(id)).filter((id) => id !== '')
  if (normalized.length === 0) {
    throw new Error(`${label}不能为空`)
  }
  return Array.from(new Set(normalized))
}

function compactParams(source: Record<string, unknown>): Record<string, unknown> {
  const params: Record<string, unknown> = {}
  for (const key of Object.keys(source)) {
    const value = source[key]
    if (value === undefined || value === null) continue
    if (typeof value === 'string' && value.trim() === '') continue
    params[key] = typeof value === 'string' ? value.trim() : value
  }
  return params
}

function normalizeRelationResults(payload: unknown): FileRelationResult[] {
  const list = Array.isArray(payload)
    ? payload
    : isRecord(payload) && Array.isArray(payload.relations)
      ? payload.relations
      : isRecord(payload) && Array.isArray(payload.rows)
        ? payload.rows
        : []
  const results: FileRelationResult[] = []
  for (const item of list) {
    if (!isRecord(item)) continue
    const relationId = toIdString(item.relationId)
    const fileId = toIdString(item.fileId)
    if (!relationId || !fileId) continue
    results.push({
      relationId,
      fileId,
      idempotent: item.idempotent === true
    })
  }
  return results
}

// ---------------------------------------------------------------- 文件信息

/** 查询单个文件信息（服务端按访问规则授权）。 */
export async function getFileInfo(fileId: string): Promise<BoryFileInfo> {
  const id = requireText(fileId, '文件ID')
  const response = await request({
    url: `${FILE_API_BASE}/${fileIdPath(id)}`,
    method: 'get',
    headers: { ...FILE_REQUEST_HEADERS }
  })
  const info = normalizeBoryFileInfo(unwrapResponse<unknown>(response))
  if (!info) {
    throw new Error('文件信息响应格式非法')
  }
  return info
}

/** 批量查询文件信息。 */
export async function getBatchFileInfo(fileIds: Array<string | number>): Promise<BoryFileInfo[]> {
  const ids = (fileIds || []).map((id) => toIdString(id)).filter((id) => id !== '')
  if (ids.length === 0) return []
  const response = await request({
    url: `${FILE_API_BASE}/batch-info`,
    method: 'post',
    data: { fileIds: ids },
    headers: { ...FILE_REQUEST_HEADERS }
  })
  const payload = unwrapResponse<unknown>(response)
  const list = Array.isArray(payload) ? payload : []
  return list
    .map((item) => normalizeBoryFileInfo(item))
    .filter((item): item is BoryFileInfo => item !== null)
}

// ---------------------------------------------------------------- 绑定 / 解绑

function buildBindBody(command: FileBindCommand): Record<string, unknown> {
  const fileIds = requireIds(command.fileIds, '待绑定文件ID')
  const body: Record<string, unknown> = {
    fileIds,
    businessType: requireText(command.businessType, '业务类型'),
    businessId: requireText(command.businessId, '业务记录ID'),
    attachmentType: requireText(command.attachmentType, '附件用途')
  }
  const attachmentName = trimToNull(command.attachmentName)
  if (attachmentName) body.attachmentName = attachmentName
  if (command.sortOrder !== undefined && command.sortOrder !== null && Number.isFinite(Number(command.sortOrder))) {
    body.sortOrder = Math.trunc(Number(command.sortOrder))
  }
  if (typeof command.isPrimary === 'boolean') {
    body.isPrimary = command.isPrimary
  }
  return body
}

/** 绑定文件到业务记录（同一业务类型 / 业务 ID / 附件用途，幂等由后端保证）。 */
export async function bindFiles(command: FileBindCommand): Promise<FileRelationResult[]> {
  const response = await request({
    url: `${FILE_API_BASE}/bind`,
    method: 'post',
    data: buildBindBody(command),
    headers: { ...FILE_WRITE_HEADERS }
  })
  return normalizeRelationResults(unwrapResponse<unknown>(response))
}

/** 批量绑定文件（语义同绑定，单次请求）。 */
export async function batchBindFiles(command: FileBindCommand): Promise<FileRelationResult[]> {
  const response = await request({
    url: `${FILE_API_BASE}/batch-bind`,
    method: 'post',
    data: buildBindBody(command),
    headers: { ...FILE_WRITE_HEADERS }
  })
  return normalizeRelationResults(unwrapResponse<unknown>(response))
}

/** 解绑文件关系（逻辑解绑，不改物理文件）。 */
export async function unbindFiles(command: FileUnbindCommand): Promise<void> {
  const relationIds = (command.relationIds || [])
    .map((id) => toIdString(id))
    .filter((id) => id !== '')
  if (relationIds.length === 0) return
  await request({
    url: `${FILE_API_BASE}/unbind`,
    method: 'post',
    data: {
      relationIds: Array.from(new Set(relationIds)),
      reason: trimToNull(command.reason)
    },
    headers: { ...FILE_WRITE_HEADERS }
  })
}

// ---------------------------------------------------------------- 业务附件查询

/** 查询业务记录的绑定附件（仅 ACTIVE 关系）。 */
export async function getRelations(query: FileBusinessQuery): Promise<FileRelationsVO> {
  const businessType = requireText(query.businessType, '业务类型')
  const businessId = requireText(query.businessId, '业务记录ID')
  const params: Record<string, unknown> = { businessType, businessId }
  const attachmentType = trimToNull(query.attachmentType)
  if (attachmentType) params.attachmentType = attachmentType
  if (typeof query.includePreview === 'boolean') params.includePreview = query.includePreview
  const response = await request({
    url: `${FILE_API_BASE}/relations`,
    method: 'get',
    params,
    headers: { ...FILE_REQUEST_HEADERS }
  })
  const payload = unwrapResponse<unknown>(response)
  return {
    businessType,
    businessId,
    attachments: normalizeAttachments(payload)
  }
}

/** 查询业务记录的绑定附件列表（便捷方法）。 */
export async function getBusinessRelations(query: FileBusinessQuery): Promise<FileAttachmentVO[]> {
  const result = await getRelations(query)
  return result.attachments
}

// ---------------------------------------------------------------- 管理后台 - 归一化

function normalizeOperationLog(raw: unknown): FileOperationLogVO | null {
  if (!isRecord(raw)) return null
  const id = toIdString(raw.id)
  if (!id) return null
  return {
    id,
    fileId: trimToNull(toIdString(raw.fileId)),
    blobId: trimToNull(toIdString(raw.blobId)),
    relationId: trimToNull(toIdString(raw.relationId)),
    operationType: toText(raw.operationType),
    operationResult: trimToNull(toText(raw.operationResult)),
    operatorId: trimToNull(toIdString(raw.operatorId)),
    requestId: trimToNull(toText(raw.requestId)),
    sourceIp: trimToNull(toText(raw.sourceIp)),
    userAgent: trimToNull(toText(raw.userAgent)),
    failureReason: trimToNull(toText(raw.failureReason)),
    createTime: trimToNull(toText(raw.createTime))
  }
}

function normalizeOperationLogs(value: unknown): FileOperationLogVO[] {
  if (!Array.isArray(value)) return []
  return value
    .map((item) => normalizeOperationLog(item))
    .filter((item): item is FileOperationLogVO => item !== null)
}

function normalizeRelationRecord(raw: unknown): FileRelationRecordVO | null {
  if (!isRecord(raw)) return null
  const relationId = toIdString(raw.relationId)
  const fileId = toIdString(raw.fileId)
  if (!relationId || !fileId) return null
  const sortOrder = toOptionalNumber(raw.sortOrder)
  return {
    relationId,
    fileId,
    originalName: toText(raw.originalName) || '未命名文件',
    fileExt: trimToNull(toText(raw.fileExt)),
    contentType: trimToNull(toText(raw.contentType)),
    fileCategory: trimToNull(toText(raw.fileCategory)),
    fileStatus: trimToNull(toText(raw.fileStatus)),
    fileSize: toOptionalNumber(raw.fileSize),
    businessType: toText(raw.businessType),
    businessId: toIdString(raw.businessId),
    attachmentType: toText(raw.attachmentType),
    attachmentName: trimToNull(toText(raw.attachmentName)),
    sortOrder: sortOrder === null ? null : Math.trunc(sortOrder),
    isPrimary: typeof raw.isPrimary === 'boolean' ? raw.isPrimary : null,
    relationStatus: toText(raw.relationStatus),
    createBy: trimToNull(toIdString(raw.createBy)),
    createTime: trimToNull(toText(raw.createTime)),
    removeBy: trimToNull(toIdString(raw.removeBy)),
    removeTime: trimToNull(toText(raw.removeTime))
  }
}

function normalizeAdminFileBase(raw: Record<string, unknown>): FileAdminVO {
  const fileStatus = (toText(raw.fileStatus) || 'TEMPORARY') as FileAdminVO['fileStatus']
  return {
    fileId: toIdString(raw.fileId),
    originalName: toText(raw.originalName) || '未命名文件',
    fileExt: trimToNull(toText(raw.fileExt)),
    contentType: trimToNull(toText(raw.contentType)),
    fileSize: toOptionalNumber(raw.fileSize),
    fileCategory: trimToNull(toText(raw.fileCategory)),
    fileStatus,
    uploadUserId: trimToNull(toIdString(raw.uploadUserId)),
    uploadTime: trimToNull(toText(raw.uploadTime)),
    tempExpireTime: trimToNull(toText(raw.tempExpireTime)),
    storageType: trimToNull(toText(raw.storageType)),
    blobStatus: trimToNull(toText(raw.blobStatus)),
    referenceCount: toOptionalNumber(raw.referenceCount),
    directoryId: trimToNull(toIdString(raw.directoryId)),
    directoryName: trimToNull(toText(raw.directoryName))
  }
}

function normalizeAdminFile(raw: unknown): FileAdminVO | null {
  if (!isRecord(raw)) return null
  const base = normalizeAdminFileBase(raw)
  return base.fileId ? base : null
}

export function normalizeAdminDetail(raw: unknown): FileAdminDetailVO {
  if (!isRecord(raw)) {
    throw new Error('文件详情响应格式非法')
  }
  const base = normalizeAdminFileBase(raw)
  if (!base.fileId) {
    throw new Error('文件详情响应缺少 fileId')
  }
  const relations = Array.isArray(raw.relations)
    ? raw.relations
      .map((item) => normalizeRelationRecord(item))
      .filter((item): item is FileRelationRecordVO => item !== null)
    : []
  return {
    ...base,
    fileHash: trimToNull(toText(raw.fileHash)),
    blobId: trimToNull(toIdString(raw.blobId)),
    companyId: trimToNull(toIdString(raw.companyId)),
    imageWidth: toOptionalNumber(raw.imageWidth),
    imageHeight: toOptionalNumber(raw.imageHeight),
    createTime: trimToNull(toText(raw.createTime)),
    updateTime: trimToNull(toText(raw.updateTime)),
    relations,
    logs: normalizeOperationLogs(raw.logs)
  }
}

export function normalizeAdminStats(raw: unknown): FileAdminStatsVO {
  const source = isRecord(raw) ? raw : {}
  return {
    totalFiles: toPositiveNumber(source.totalFiles, 0),
    activeFiles: toPositiveNumber(source.activeFiles, 0),
    temporaryFiles: toPositiveNumber(source.temporaryFiles, 0),
    quarantinedFiles: toPositiveNumber(source.quarantinedFiles, 0),
    deletingFiles: toPositiveNumber(source.deletingFiles, 0),
    deletedFiles: toPositiveNumber(source.deletedFiles, 0),
    orphanFiles: toPositiveNumber(source.orphanFiles, 0),
    totalBlobs: toPositiveNumber(source.totalBlobs, 0),
    totalStorageBytes: toPositiveNumber(source.totalStorageBytes, 0)
  }
}

// ---------------------------------------------------------------- 管理后台 - 接口

/** 分页查询文件台账。 */
export async function adminPageFiles(query: FileAdminQuery): Promise<PageResult<FileAdminVO>> {
  const params = compactParams({
    originalName: query.originalName,
    fileCategory: query.fileCategory,
    fileStatus: query.fileStatus,
    uploadUserId: query.uploadUserId,
    businessType: query.businessType,
    beginTime: query.beginTime,
    endTime: query.endTime,
    scope: query.scope,
    directoryId: trimToNull(toIdString(query.directoryId ?? '')),
    includeSubdirectories: trimToNull(toIdString(query.directoryId ?? ''))
      ? Boolean(query.includeSubdirectories)
      : undefined,
    pageNum: query.pageNum ?? 1,
    pageSize: query.pageSize ?? 10
  })
  const response = await request({
    url: `${FILE_ADMIN_API_BASE}/files`,
    method: 'get',
    params,
    headers: { ...FILE_REQUEST_HEADERS }
  })
  const page = normalizePage<unknown>(unwrapResponse<unknown>(response))
  return {
    rows: page.rows
      .map((item) => normalizeAdminFile(item))
      .filter((item): item is FileAdminVO => item !== null),
    total: page.total
  }
}

/** 查询文件详情（含绑定关系与最近操作日志）。 */
export async function adminGetFileDetail(fileId: string): Promise<FileAdminDetailVO> {
  const id = requireText(fileId, '文件ID')
  const response = await request({
    url: `${FILE_ADMIN_API_BASE}/files/${fileIdPath(id)}`,
    method: 'get',
    headers: { ...FILE_REQUEST_HEADERS }
  })
  return normalizeAdminDetail(unwrapResponse<unknown>(response))
}

/** 查询文件统计卡片数据。 */
export async function adminGetStats(): Promise<FileAdminStatsVO> {
  const response = await request({
    url: `${FILE_ADMIN_API_BASE}/stats`,
    method: 'get',
    headers: { ...FILE_REQUEST_HEADERS }
  })
  return normalizeAdminStats(unwrapResponse<unknown>(response))
}

/** 分页查询操作审计日志。 */
export async function adminPageLogs(query: FileLogQuery = {}): Promise<PageResult<FileOperationLogVO>> {
  const params = compactParams({
    fileId: trimToNull(query.fileId ?? ''),
    operationType: query.operationType,
    operatorId: query.operatorId,
    beginTime: query.beginTime,
    endTime: query.endTime,
    pageNum: query.pageNum ?? 1,
    pageSize: query.pageSize ?? 10
  })
  const response = await request({
    url: `${FILE_ADMIN_API_BASE}/logs`,
    method: 'get',
    params,
    headers: { ...FILE_REQUEST_HEADERS }
  })
  const page = normalizePage<unknown>(unwrapResponse<unknown>(response))
  return {
    rows: page.rows
      .map((item) => normalizeOperationLog(item))
      .filter((item): item is FileOperationLogVO => item !== null),
    total: page.total
  }
}

/** 隔离文件。 */
export async function adminQuarantineFile(fileId: string): Promise<void> {
  const id = requireText(fileId, '文件ID')
  await request({
    url: `${FILE_ADMIN_API_BASE}/files/${fileIdPath(id)}/quarantine`,
    method: 'post',
    headers: { ...FILE_REQUEST_HEADERS }
  })
}

/** 恢复被隔离文件。 */
export async function adminRestoreFile(fileId: string): Promise<void> {
  const id = requireText(fileId, '文件ID')
  await request({
    url: `${FILE_ADMIN_API_BASE}/files/${fileIdPath(id)}/restore`,
    method: 'post',
    headers: { ...FILE_REQUEST_HEADERS }
  })
}

/** 逻辑删除文件。 */
export async function adminDeleteFile(fileId: string): Promise<void> {
  const id = requireText(fileId, '文件ID')
  await request({
    url: `${FILE_ADMIN_API_BASE}/files/${fileIdPath(id)}`,
    method: 'delete',
    headers: { ...FILE_REQUEST_HEADERS }
  })
}

/** 手动触发生命周期清理（临时文件 / 孤儿文件 / 待删除重试 / 无引用物理对象等）。 */
export async function adminCleanup(): Promise<FileCleanupResult> {
  const response = await request({
    url: `${FILE_ADMIN_API_BASE}/cleanup`,
    method: 'post',
    headers: { ...FILE_REQUEST_HEADERS }
  })
  const payload = unwrapResponse<unknown>(response)
  const source = isRecord(payload) ? payload : {}
  return {
    temporaryDeleted: toPositiveNumber(source.temporaryDeleted, 0),
    orphanDeleted: toPositiveNumber(source.orphanDeleted, 0),
    deletingRetried: toPositiveNumber(source.deletingRetried, 0),
    blobsCleaned: toPositiveNumber(source.blobsCleaned, 0),
    sessionsExpired: toPositiveNumber(source.sessionsExpired, 0),
    previewCacheCleaned: toPositiveNumber(source.previewCacheCleaned, 0)
  }
}

/** 统一解析文件接口异常的文案（供页面统一提示）。 */
export function describeFileError(error: unknown, fallback?: string): string {
  return fileErrorMessage(error, fallback)
}

// ---------------------------------------------------------------- 文件目录树

function normalizeDirectoryType(value: unknown): FileDirectoryType {
  const text = toText(value)
  return text === 'SYSTEM' || text === 'BUSINESS' || text === 'CUSTOM' ? text : 'CUSTOM'
}

/** 递归归一化目录树节点；缺少 id 的节点丢弃（子节点随父节点丢弃）。 */
export function normalizeDirectoryNode(raw: unknown): FileDirectoryVO | null {
  if (!isRecord(raw)) return null
  const id = toIdString(raw.id)
  if (!id) return null
  const children = Array.isArray(raw.children)
    ? raw.children
      .map((item) => normalizeDirectoryNode(item))
      .filter((item): item is FileDirectoryVO => item !== null)
    : []
  return {
    id,
    parentId: toIdString(raw.parentId) || '0',
    ancestors: toText(raw.ancestors),
    directoryCode: toText(raw.directoryCode),
    directoryName: toText(raw.directoryName) || '未命名目录',
    directoryType: normalizeDirectoryType(raw.directoryType),
    sortOrder: Math.trunc(toPositiveNumber(raw.sortOrder, 0)),
    status: toText(raw.status) === 'DISABLED' ? 'DISABLED' : 'ENABLED',
    remark: trimToNull(toText(raw.remark)),
    uploadable: raw.uploadable === true,
    defaultDirectory: raw.defaultDirectory === true,
    protectedDirectory: raw.protectedDirectory === true,
    fileCount: Math.trunc(toPositiveNumber(raw.fileCount, 0)),
    companyId: trimToNull(toIdString(raw.companyId)),
    createBy: trimToNull(toText(raw.createBy)),
    createTime: trimToNull(toText(raw.createTime)),
    updateBy: trimToNull(toText(raw.updateBy)),
    updateTime: trimToNull(toText(raw.updateTime)),
    children
  }
}

function normalizeDirectoryTree(payload: unknown): FileDirectoryVO[] {
  if (!Array.isArray(payload)) return []
  return payload
    .map((item) => normalizeDirectoryNode(item))
    .filter((item): item is FileDirectoryVO => item !== null)
}

function normalizeDirectoryResponse(payload: unknown): FileDirectoryVO {
  const node = normalizeDirectoryNode(payload)
  if (!node) {
    throw new Error('目录响应格式非法')
  }
  return node
}

/** 查询公司目录树（includeDisabled=false 时仅返回可上传分支）。 */
export async function listFileDirectories(
  options: { includeDisabled?: boolean } = {}
): Promise<FileDirectoryVO[]> {
  const params: Record<string, unknown> = {}
  if (typeof options.includeDisabled === 'boolean') {
    params.includeDisabled = options.includeDisabled
  }
  const response = await request({
    url: `${FILE_DIRECTORY_API_BASE}/tree`,
    method: 'get',
    params,
    headers: { ...FILE_REQUEST_HEADERS }
  })
  return normalizeDirectoryTree(unwrapResponse<unknown>(response))
}

/** 查询目录详情。 */
export async function getFileDirectory(directoryId: string): Promise<FileDirectoryVO> {
  const id = requireText(directoryId, '目录ID')
  const response = await request({
    url: `${FILE_DIRECTORY_API_BASE}/${fileIdPath(id)}`,
    method: 'get',
    headers: { ...FILE_REQUEST_HEADERS }
  })
  return normalizeDirectoryResponse(unwrapResponse<unknown>(response))
}

/** 新增目录。 */
export async function createFileDirectory(
  payload: FileDirectoryCreateRequest
): Promise<FileDirectoryVO> {
  const directoryName = requireText(payload.directoryName, '目录名称')
  const parentId = trimToNull(toIdString(payload.parentId)) ?? '0'
  const body: Record<string, unknown> = {
    parentId,
    directoryName
  }
  const directoryType = trimToNull(toText(payload.directoryType))
  if (directoryType) body.directoryType = directoryType
  if (payload.sortOrder !== undefined && payload.sortOrder !== null && Number.isFinite(Number(payload.sortOrder))) {
    body.sortOrder = Math.trunc(Number(payload.sortOrder))
  }
  const remark = trimToNull(payload.remark)
  if (remark) body.remark = remark
  const response = await request({
    url: FILE_DIRECTORY_API_BASE,
    method: 'post',
    data: body,
    headers: { ...FILE_WRITE_HEADERS }
  })
  return normalizeDirectoryResponse(unwrapResponse<unknown>(response))
}

/** 修改目录名称 / 排序 / 备注。 */
export async function updateFileDirectory(
  directoryId: string,
  payload: FileDirectoryUpdateRequest
): Promise<FileDirectoryVO> {
  const id = requireText(directoryId, '目录ID')
  const directoryName = requireText(payload.directoryName, '目录名称')
  // 备注传空串而不是 null：后端以 null 表示“不修改”，空串表示清空备注
  const body: Record<string, unknown> = {
    directoryName,
    remark: payload.remark === null || payload.remark === undefined ? '' : payload.remark.trim()
  }
  if (payload.sortOrder !== undefined && payload.sortOrder !== null && Number.isFinite(Number(payload.sortOrder))) {
    body.sortOrder = Math.trunc(Number(payload.sortOrder))
  }
  const response = await request({
    url: `${FILE_DIRECTORY_API_BASE}/${fileIdPath(id)}`,
    method: 'put',
    data: body,
    headers: { ...FILE_WRITE_HEADERS }
  })
  return normalizeDirectoryResponse(unwrapResponse<unknown>(response))
}

/** 移动目录到新的父目录下。 */
export async function moveFileDirectory(
  directoryId: string,
  payload: FileDirectoryMoveRequest
): Promise<void> {
  const id = requireText(directoryId, '目录ID')
  const parentId = trimToNull(toIdString(payload.parentId)) ?? '0'
  await request({
    url: `${FILE_DIRECTORY_API_BASE}/${fileIdPath(id)}/move`,
    method: 'post',
    data: { parentId },
    headers: { ...FILE_WRITE_HEADERS }
  })
}

/** 启用 / 禁用目录。 */
export async function changeFileDirectoryStatus(
  directoryId: string,
  payload: FileDirectoryStatusRequest
): Promise<FileDirectoryVO> {
  const id = requireText(directoryId, '目录ID')
  const status = payload.status === 'DISABLED' ? 'DISABLED' : 'ENABLED'
  const response = await request({
    url: `${FILE_DIRECTORY_API_BASE}/${fileIdPath(id)}/status`,
    method: 'post',
    data: { status },
    headers: { ...FILE_WRITE_HEADERS }
  })
  return normalizeDirectoryResponse(unwrapResponse<unknown>(response))
}

/** 删除目录（仅空目录可删；不删除文件与物理存储）。 */
export async function deleteFileDirectory(directoryId: string): Promise<void> {
  const id = requireText(directoryId, '目录ID')
  await request({
    url: `${FILE_DIRECTORY_API_BASE}/${fileIdPath(id)}`,
    method: 'delete',
    headers: { ...FILE_WRITE_HEADERS }
  })
}

/** 管理端调整文件所属目录（不改变业务绑定关系与物理存储）。 */
export async function adminMoveFile(fileId: string, directoryId: string): Promise<void> {
  const id = requireText(fileId, '文件ID')
  const targetDirectoryId = requireText(directoryId, '目标目录ID')
  await request({
    url: `${FILE_ADMIN_API_BASE}/files/${fileIdPath(id)}/move`,
    method: 'post',
    data: { directoryId: targetDirectoryId },
    headers: { ...FILE_WRITE_HEADERS }
  })
}
