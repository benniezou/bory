import request from '@/utils/request'

import { unwrapResponse } from '@/utils/gad/common/response'
import { FILE_API_BASE } from './fileApi'
import type {
  FileAttachmentTypeVO,
  FileAttachmentVO,
  FileBindCommand,
  FileBusinessTypeVO,
  FileRelationCommand,
  FileRelationResult,
  FileSaveChanges,
  FileUnbindCommand
} from './fileTypes'
import { bindFiles, getBusinessRelations, unbindFiles } from './fileApi'
import {
  FILE_REQUEST_HEADERS,
  isRecord,
  toIdString,
  toOptionalNumber,
  toText,
  trimToNull
} from './fileUtils'

/**
 * 统一文件业务配置与业务绑定帮助接口。
 * 业务模块通过业务类型 + 附件用途 + 业务保存契约协作，不直接管理文件生命周期。
 */

function normalizeBusinessTypes(payload: unknown): FileBusinessTypeVO[] {
  const list = Array.isArray(payload)
    ? payload
    : isRecord(payload) && Array.isArray(payload.rows)
      ? payload.rows
      : []
  const result: FileBusinessTypeVO[] = []
  for (const item of list) {
    if (!isRecord(item)) continue
    const businessType = toText(item.businessType)
    if (!businessType) continue
    result.push({
      businessType,
      businessName: toText(item.businessName) || businessType,
      moduleCode: trimToNull(toText(item.moduleCode)),
      status: toText(item.status) || 'ENABLED',
      maxFileCount: toOptionalNumber(item.maxFileCount),
      maxFileSize: toOptionalNumber(item.maxFileSize),
      allowFileCategories: Array.isArray(item.allowFileCategories)
        ? item.allowFileCategories.filter((entry): entry is string => typeof entry === 'string')
        : []
    })
  }
  return result
}

function normalizeAttachmentTypes(payload: unknown): FileAttachmentTypeVO[] {
  const list = Array.isArray(payload)
    ? payload
    : isRecord(payload) && Array.isArray(payload.rows)
      ? payload.rows
      : []
  const result: FileAttachmentTypeVO[] = []
  for (const item of list) {
    if (!isRecord(item)) continue
    const attachmentType = toText(item.attachmentType)
    if (!attachmentType) continue
    result.push({
      businessType: toText(item.businessType),
      attachmentType,
      attachmentName: toText(item.attachmentName) || attachmentType,
      status: toText(item.status) || 'ENABLED',
      maxCount: toOptionalNumber(item.maxCount),
      sortOrder: toOptionalNumber(item.sortOrder)
    })
  }
  return result
}

/** 查询已注册的业务类型配置。 */
export async function getBusinessTypes(): Promise<FileBusinessTypeVO[]> {
  const response = await request({
    url: `${FILE_API_BASE}/business-types`,
    method: 'get',
    headers: { ...FILE_REQUEST_HEADERS }
  })
  return normalizeBusinessTypes(unwrapResponse<unknown>(response))
}

/** 查询业务类型下已注册的附件用途配置。 */
export async function getAttachmentTypes(businessType: string): Promise<FileAttachmentTypeVO[]> {
  const type = trimToNull(businessType)
  if (!type) return []
  const response = await request({
    url: `${FILE_API_BASE}/attachment-types`,
    method: 'get',
    params: { businessType: type },
    headers: { ...FILE_REQUEST_HEADERS }
  })
  return normalizeAttachmentTypes(unwrapResponse<unknown>(response))
}

/** 查询业务记录当前绑定附件。 */
export async function getBusinessAttachments(
  businessType: string,
  businessId: string,
  attachmentType?: string
): Promise<FileAttachmentVO[]> {
  const type = trimToNull(businessType)
  const id = trimToNull(businessId)
  if (!type || !id) return []
  return getBusinessRelations({
    businessType: type,
    businessId: id,
    attachmentType: trimToNull(attachmentType ?? '') ?? undefined,
    includePreview: true
  })
}

/** 绑定一批文件到业务记录。 */
export async function bindBusinessFiles(command: FileBindCommand): Promise<FileRelationResult[]> {
  return bindFiles(command)
}

/** 解绑业务关系。 */
export async function unbindBusinessRelations(relationIds: string[], reason?: string): Promise<void> {
  await unbindFiles({ relationIds: relationIds.map((id) => toIdString(id)).filter(Boolean), reason })
}

/**
 * 业务保存契约执行器：按 `FileSaveChanges` 先解绑后绑定。
 * 由业务保存接口的同一事务语义优先承担时，前端仅在需要独立提交附件变更时调用。
 */
export async function commitFileSaveChanges(changes: FileSaveChanges): Promise<FileRelationResult[]> {
  const unbindIds = (changes.unbindRelationIds || []).map((id) => toIdString(id)).filter(Boolean)
  if (unbindIds.length > 0) {
    await unbindFiles({ relationIds: unbindIds, reason: '业务保存变更' })
  }
  const results: FileRelationResult[] = []
  for (const command of changes.bind || []) {
    if (!command.fileIds || command.fileIds.length === 0) continue
    const bound = await bindFiles({
      fileIds: command.fileIds,
      businessType: command.businessType,
      businessId: command.businessId,
      attachmentType: command.attachmentType
    })
    results.push(...bound)
  }
  return results
}

/** 生成标准化业务绑定命令（供保存契约复用）。 */
export function buildRelationCommand(
  businessType: string,
  businessId: string,
  attachmentType: string,
  fileIds: string[]
): FileRelationCommand {
  return {
    fileIds: fileIds.map((id) => toIdString(id)).filter(Boolean),
    businessType,
    businessId,
    attachmentType
  }
}

export type { FileUnbindCommand }
