/**
 * FE-05 证据登记接口封装（对应后端 MesEsopEvidenceController，/mes/esop/evidence）
 *
 * 纪律：
 * - 文件本体唯一走 DMS：前端先经统一上传接口拿到 fileId，再调本模块 register 完成业务绑定，
 *   绝不自建文件存储、不绕开 DMS 直写文件表（V07/铁律）。
 * - 登记载荷含五要素（employeeId/moId/operationSeq/sopVersionId/takenAt 由服务端从执行链补全，
 *   前端必传 takenAt——拍摄时间≠上传时间，断网补传时两者可相差数小时，V06）。
 * - 绑定失败置 FAILED 并提示重采，绝不遗留"已上传未绑定"孤儿（A03-30 / FE-G45）。
 * - 上传权限 evidence:upload 与复核权限 evidence:review 分权。
 */
import type { AjaxResult } from '@/types'
import request from '@/utils/request'

// ---------------- 类型 ----------------

/** 证据登记载荷（EsopEvidenceRegisterDTO） */
export interface EsopEvidenceRegister {
  /** mes_esop_execution.id（必填，冗余链完整） */
  executionId: string
  /** 步骤级证据必填；作业级可空 */
  executionStepId?: string
  /** DMS 文件引用（跨域无 FK） */
  fileId: string
  fileVersionId?: string
  fileHash?: string
  /** 采集时刻（五要素之一，必填）yyyy-MM-dd HH:mm:ss */
  takenAt: string
  /** SITE_PHOTO 现场照片 / CHECK_IMAGE 检查图片 / MEASURE_REPORT 测量报告 / VIDEO 视频证据 */
  evidenceSource: string
  description?: string
}

/** 证据行（mes_esop_evidence 回显） */
export interface MesEsopEvidence {
  id?: string
  executionId?: string
  executionStepId?: string
  matchItemId?: string
  employeeId?: string
  moId?: string
  operationSeq?: number
  sopVersionId?: string
  takenAt?: string
  uploadedBy?: string
  uploadedAt?: string
  fileId?: string
  fileVersionId?: string
  fileHash?: string
  evidenceSource?: string
  /** PENDING/CONFIRMED/REJECTED（主管复核） */
  reviewStatus?: string
  /** 绑定态：BOUND 已闭环 / FAILED 需重采（字典 mes_esop_evidence_bind_status，FE-G45 不遗留孤儿） */
  bindStatus?: string
  voidedFlag?: number
  voidedBy?: string
  voidedTime?: string
  voidReason?: string
  description?: string
  version?: number
  createTime?: string
}

// ---------------- 接口 ----------------

/** 登记证据（file_id 引用 DMS；返回证据行，bindStatus=FAILED 时提示重采） */
export function registerEvidence(data: EsopEvidenceRegister): Promise<AjaxResult<MesEsopEvidence>> {
  return request({ url: '/mes/esop/evidence', method: 'post', data })
}

/** 证据复核（主管；reviewStatus 取 CONFIRMED/REJECTED，comment 可空） */
export function reviewEvidence(evidenceId: string, reviewStatus: string, comment?: string): Promise<AjaxResult> {
  return request({ url: '/mes/esop/evidence/' + evidenceId + '/review', method: 'post', params: { reviewStatus, comment } })
}

/** 证据作废（reason 必填；作废后关联步骤须重采证据） */
export function voidEvidence(evidenceId: string, reason: string): Promise<AjaxResult> {
  return request({ url: '/mes/esop/evidence/' + evidenceId + '/void', method: 'post', params: { reason } })
}

/** 按执行单列证据（权限复用 mes:esop:execution:list） */
export function listEvidenceByExecution(executionId: string): Promise<AjaxResult<MesEsopEvidence[]>> {
  return request({ url: '/mes/esop/evidence/execution/' + executionId, method: 'get' })
}
