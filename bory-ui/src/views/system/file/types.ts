import type { FileAdminQuery, FileLogQuery } from '@/api/common/file'

export type { FileAdminDetailVO, FileAdminQuery, FileAdminScope, FileAdminStatsVO, FileAdminVO, FileCleanupResult, FileDirectoryStatus, FileDirectoryType, FileDirectoryVO, FileLogQuery, FileOperationLogVO, FileRelationRecordVO } from '@/api/common/file'

/** 文件管理后台查询表单（含分页）。 */
export interface FileQueryForm extends FileAdminQuery {
  pageNum: number
  pageSize: number
}

/** 日志审计查询表单（含分页）。 */
export interface FileLogQueryForm extends FileLogQuery {
  pageNum: number
  pageSize: number
}
