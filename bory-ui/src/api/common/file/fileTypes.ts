/**
 * BORY ERP 统一文件管理模块 - 前端类型契约。
 *
 * 对应后端 `/api/common/v1/files` 与 `/api/common/v1/files/admin`。
 * 约定：所有文件 ID / 关系 ID / 业务 ID 一律使用 string，禁止把 bigint 文件 ID 转成 JavaScript number；
 * 前端不保存、不拼接任何文件物理存储 URL，下载与预览统一走受控接口。
 */

/** 文件生命周期状态。 */
export type FileStatus = 'TEMPORARY' | 'ACTIVE' | 'QUARANTINED' | 'DELETING' | 'DELETED'

/** 文件分类（与后端 FileTypeRegistry.categoryForExt 对齐，允许扩展）。 */
export type FileCategory =
  | 'IMAGE'
  | 'PDF'
  | 'SPREADSHEET'
  | 'DOCUMENT'
  | 'VIDEO'
  | 'AUDIO'
  | 'ARCHIVE'
  | 'OTHER'
  | string

/** 绑定关系状态。 */
export type RelationStatus = 'ACTIVE' | 'REMOVED'

/** 文件操作审计类型。 */
export type FileOperationType =
  | 'UPLOAD'
  | 'BIND'
  | 'UNBIND'
  | 'PREVIEW'
  | 'DOWNLOAD'
  | 'DELETE'
  | 'QUARANTINE'
  | 'CLEANUP'
  | string

/** 文件管理后台范围筛选。 */
export type FileAdminScope = '' | 'ABNORMAL' | 'ORPHAN' | 'TEMPORARY' | 'QUARANTINED' | 'DELETING'

/** 上传状态机。 */
export type UploadStatus =
  | 'WAITING'
  | 'UPLOADING'
  | 'UPLOADED'
  | 'BINDING'
  | 'BOUND'
  | 'FAILED'
  | 'REMOVED'

/** 目录类型：系统目录 / 业务专属目录 / 用户自定义目录。 */
export type FileDirectoryType = 'SYSTEM' | 'BUSINESS' | 'CUSTOM'

/** 目录状态：启用 / 禁用。 */
export type FileDirectoryStatus = 'ENABLED' | 'DISABLED'

/** 目录树节点（管理后台与上传目录选择共用）。 */
export interface FileDirectoryVO {
  id: string
  parentId: string
  ancestors: string
  directoryCode: string
  directoryName: string
  directoryType: FileDirectoryType | string
  sortOrder: number
  status: FileDirectoryStatus | string
  remark?: string | null
  uploadable: boolean
  defaultDirectory: boolean
  protectedDirectory: boolean
  fileCount: number
  companyId?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  children: FileDirectoryVO[]
}

export interface FileDirectoryCreateRequest {
  parentId: string
  directoryName: string
  directoryType?: FileDirectoryType | string
  sortOrder?: number | null
  remark?: string | null
}

export interface FileDirectoryUpdateRequest {
  directoryName: string
  sortOrder?: number | null
  remark?: string | null
}

export interface FileDirectoryMoveRequest {
  parentId: string
}

export interface FileDirectoryStatusRequest {
  status: FileDirectoryStatus
}

/** 统一文件信息（组件对外返回）。 */
export interface BoryFileInfo {
  fileId: string
  originalName: string
  fileExt: string
  contentType: string
  fileSize: number
  fileCategory: string
  fileStatus: FileStatus
  uploadTime: string
  imageWidth?: number | null
  imageHeight?: number | null
  directoryId?: string | null
  directoryName?: string | null
}

/** 统一组件公共 Props。 */
export interface BoryFileProps {
  businessType: string
  businessId?: string
  attachmentType: string
  disabled?: boolean
  readonly?: boolean
  maxCount?: number
  maxFileSize?: number
  accept?: string[]
  multiple?: boolean
  directoryId?: string | null
}

/** 统一组件事件（命名与模板事件一致）。 */
export interface BoryFileEvents {
  onUploadSuccess: (file: BoryFileInfo) => void
  onUploadError: (error: Error) => void
  onBindSuccess: (fileIds: string[]) => void
  onRemove: (fileId: string) => void
  onPreview: (file: BoryFileInfo) => void
  onChange: (files: BoryFileInfo[]) => void
}

/** 上传列表项（含进度与状态）。 */
export interface FileUploadItem {
  uid: string
  fileId?: string
  originalName: string
  fileSize: number
  progress: number
  status: UploadStatus
  errorMessage?: string
}

/** 后端上传返回（单文件）。 */
export interface FileUploadResult {
  fileId: string
  originalName: string
  fileSize: number
  fileExt: string
  contentType: string
  fileCategory: string
  fileStatus: FileStatus
  uploadTime: string
  directoryId?: string | null
  directoryName?: string | null
}

/** 后端批量上传失败项。 */
export interface FileBatchUploadFailure {
  originalName: string
  errorCode?: string | null
  errorMessage?: string | null
}

/** 后端批量上传返回。 */
export interface FileBatchUploadResult {
  successList: FileUploadResult[]
  failureList: FileBatchUploadFailure[]
}

export interface FileInfoBatchRequest {
  fileIds: string[]
}

/** 文件详情（非管理员可访问的受控字段集）。 */
export interface FileInfoVO {
  fileId: string
  originalName: string
  fileExt: string
  contentType: string
  fileSize: number
  fileCategory: string
  fileStatus: FileStatus
  uploadTime: string
  imageWidth?: number | null
  imageHeight?: number | null
  directoryId?: string | null
}

/** 业务绑定附件（列表项）。 */
export interface FileAttachmentVO {
  relationId: string
  fileId: string
  originalName: string
  fileCategory: string
  attachmentType: string
  attachmentName?: string | null
  sortOrder?: number | null
  isPrimary?: boolean | null
  previewAvailable?: boolean | null
  fileExt?: string | null
  contentType?: string | null
  fileSize?: number | null
  fileStatus?: FileStatus
  /** 可选展示字段：后端未返回时不展示，避免伪造。 */
  uploadTime?: string | null
  uploadUserName?: string | null
}

/** 业务附件查询结果。 */
export interface FileRelationsVO {
  businessType: string
  businessId: string
  attachments: FileAttachmentVO[]
}

export interface FileBusinessTypeVO {
  businessType: string
  businessName: string
  moduleCode?: string | null
  status: string
  maxFileCount?: number | null
  maxFileSize?: number | null
  allowFileCategories: string[]
}

export interface FileAttachmentTypeVO {
  businessType: string
  attachmentType: string
  attachmentName: string
  status: string
  maxCount?: number | null
  sortOrder?: number | null
}

/** 绑定命令（单业务类型 / 单业务 ID / 单附件用途）。 */
export interface FileBindCommand {
  fileIds: string[]
  businessType: string
  businessId: string
  attachmentType: string
  attachmentName?: string | null
  sortOrder?: number | null
  isPrimary?: boolean | null
}

export interface FileRelationResult {
  relationId: string
  fileId: string
  idempotent: boolean
}

export interface FileUnbindCommand {
  relationIds: string[]
  reason?: string | null
}

export interface FileBusinessQuery {
  businessType: string
  businessId: string
  attachmentType?: string
  includePreview?: boolean
}

/** 业务保存契约：新增绑定 + 解绑关系。 */
export interface FileRelationCommand {
  fileIds: string[]
  businessType: string
  businessId: string
  attachmentType: string
}

export interface FileSaveChanges {
  bind: FileRelationCommand[]
  unbindRelationIds: string[]
}

/** 文件绑定关系记录（后台详情使用，含已解绑记录）。 */
export interface FileRelationRecordVO {
  relationId: string
  fileId: string
  originalName: string
  fileExt?: string | null
  contentType?: string | null
  fileCategory?: string | null
  fileStatus?: FileStatus | string | null
  fileSize?: number | null
  businessType: string
  businessId: string
  attachmentType: string
  attachmentName?: string | null
  sortOrder?: number | null
  isPrimary?: boolean | null
  relationStatus: RelationStatus | string
  createBy?: string | null
  createTime?: string | null
  removeBy?: string | null
  removeTime?: string | null
}

export interface FileOperationLogVO {
  id: string
  fileId?: string | null
  blobId?: string | null
  relationId?: string | null
  operationType: FileOperationType
  operationResult?: string | null
  operatorId?: string | null
  requestId?: string | null
  sourceIp?: string | null
  userAgent?: string | null
  failureReason?: string | null
  createTime?: string | null
}

/** 文件管理后台台账行。 */
export interface FileAdminVO {
  fileId: string
  originalName: string
  fileExt?: string | null
  contentType?: string | null
  fileSize?: number | null
  fileCategory?: string | null
  fileStatus: FileStatus
  uploadUserId?: string | null
  uploadTime?: string | null
  tempExpireTime?: string | null
  storageType?: string | null
  blobStatus?: string | null
  referenceCount?: number | null
  directoryId?: string | null
  directoryName?: string | null
}

/** 文件管理后台详情。 */
export interface FileAdminDetailVO extends FileAdminVO {
  fileHash?: string | null
  blobId?: string | null
  companyId?: string | null
  imageWidth?: number | null
  imageHeight?: number | null
  createTime?: string | null
  updateTime?: string | null
  relations?: FileRelationRecordVO[] | null
  logs?: FileOperationLogVO[] | null
}

export interface FileAdminStatsVO {
  totalFiles: number
  activeFiles: number
  temporaryFiles: number
  quarantinedFiles: number
  deletingFiles: number
  deletedFiles: number
  orphanFiles: number
  totalBlobs: number
  totalStorageBytes: number
}

export interface FileAdminQuery {
  originalName?: string
  fileCategory?: string
  fileStatus?: string
  uploadUserId?: string
  businessType?: string
  beginTime?: string
  endTime?: string
  scope?: string
  directoryId?: string
  includeSubdirectories?: boolean
  pageNum?: number
  pageSize?: number
}

export interface FileLogQuery {
  fileId?: string
  operationType?: string
  operatorId?: string
  beginTime?: string
  endTime?: string
  pageNum?: number
  pageSize?: number
}

/** 手动清理返回的计数结果。 */
export interface FileCleanupResult {
  temporaryDeleted: number
  orphanDeleted: number
  deletingRetried: number
  blobsCleaned: number
  sessionsExpired: number
  previewCacheCleaned: number
}

/** 分片上传初始化请求。 */
export interface ChunkInitRequest {
  originalName: string
  totalSize: number
  fileHash?: string
  chunkSize?: number
  directoryId?: string | null
}

/** 分片上传会话。 */
export interface ChunkSessionVO {
  sessionId: string
  originalName: string
  totalSize: number
  fileHash?: string
  chunkSize: number
  totalChunks: number
  uploadedChunks: number
  status: string
  expireTime?: string | null
  directoryId?: string | null
  directoryName?: string | null
}

export const FILE_STATUS_OPTIONS: Array<{ value: FileStatus; label: string }> = [
  { value: 'ACTIVE', label: '正常' },
  { value: 'TEMPORARY', label: '临时' },
  { value: 'QUARANTINED', label: '已隔离' },
  { value: 'DELETING', label: '删除中' },
  { value: 'DELETED', label: '已删除' }
]

export const FILE_CATEGORY_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'IMAGE', label: '图片' },
  { value: 'PDF', label: 'PDF' },
  { value: 'SPREADSHEET', label: '表格' },
  { value: 'DOCUMENT', label: '文档' },
  { value: 'VIDEO', label: '视频' },
  { value: 'AUDIO', label: '音频' },
  { value: 'ARCHIVE', label: '压缩包' },
  { value: 'OTHER', label: '其他' }
]

export const FILE_OPERATION_TYPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'UPLOAD', label: '上传' },
  { value: 'BIND', label: '绑定' },
  { value: 'UNBIND', label: '解绑' },
  { value: 'PREVIEW', label: '预览' },
  { value: 'DOWNLOAD', label: '下载' },
  { value: 'DELETE', label: '删除' },
  { value: 'QUARANTINE', label: '隔离/恢复' },
  { value: 'CLEANUP', label: '清理' }
]

export const FILE_ADMIN_SCOPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: '', label: '全部文件' },
  { value: 'ABNORMAL', label: '异常文件（隔离/删除中）' },
  { value: 'ORPHAN', label: '孤儿文件（无有效引用）' },
  { value: 'TEMPORARY', label: '临时文件' },
  { value: 'QUARANTINED', label: '已隔离' },
  { value: 'DELETING', label: '删除中' }
]

export const FILE_DIRECTORY_TYPE_OPTIONS: Array<{ value: FileDirectoryType; label: string }> = [
  { value: 'SYSTEM', label: '系统目录' },
  { value: 'BUSINESS', label: '业务目录' },
  { value: 'CUSTOM', label: '自定义目录' }
]

export const FILE_DIRECTORY_STATUS_OPTIONS: Array<{ value: FileDirectoryStatus; label: string }> = [
  { value: 'ENABLED', label: '启用' },
  { value: 'DISABLED', label: '禁用' }
]
