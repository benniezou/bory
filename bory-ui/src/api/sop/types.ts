/**
 * SOP 标准中心（FE-01）接口类型定义
 *
 * 口径说明（对齐后端 bory-sop 实际实现，非文档建议稿）：
 * - 后端所有 Long 主键/外键均带 @JsonSerialize(ToStringSerializer)，JSON 中是字符串 → 前端一律 string；
 * - 日期统一 yyyy-MM-dd HH:mm:ss（application.yml jackson date-format）；
 * - 枚举值一律后端下发（版本七态/主档三态/审核结论等），前端只渲染不推导；
 * - 字典类型：sop_version_status / sop_master_status / sop_category_status / sop_risk_level /
 *   sop_step_type / sop_media_kind / sop_media_role / sop_review_result / sop_review_stage_code /
 *   sop_policy_status / sop_release_type / sop_release_status / sop_read_channel / sop_ack_status /
 *   sop_ack_expire_reason / sop_training_type / sop_train_source / sop_training_result / sop_print_status。
 */

/** SOP 主档（GET /sop/standard/{id} 返回，含 BaseEntity 审计列） */
export interface SopMaster {
  id?: string
  /** 编号：编码中心 SOP_MASTER 生成，创建后不可改（X08） */
  sopCode?: string
  sopName?: string
  categoryId?: string
  ownerDeptId?: string
  ownerUserId?: string
  /** HIGH/MEDIUM/LOW/NORMAL */
  riskLevel?: string
  /** 安全类指导标记 0/1 */
  safetyFlag?: number
  /** 关键工序标记 0/1 */
  keyProcessFlag?: number
  /** ACTIVE/DISABLED/ARCHIVED，不表达版本状态（X09） */
  status?: string
  currentEffectiveVersionId?: string
  version?: number
  remark?: string
  createBy?: string
  gmtCreate?: string
  updateBy?: string
  gmtModified?: string
}

/** 标准列表行（GET /sop/standard/list → SopStandardVO） */
export interface SopStandardRow {
  id?: string
  sopCode?: string
  sopName?: string
  categoryId?: string
  categoryName?: string
  ownerDeptId?: string
  ownerUserId?: string
  riskLevel?: string
  safetyFlag?: number
  keyProcessFlag?: number
  status?: string
  currentEffectiveVersionId?: string
  currentVersionNo?: string
  currentVersionStatus?: string
  draftVersionId?: string
  gmtCreate?: string
  createBy?: string
  /** 更新人（SopStandardVO 审计列） */
  updateBy?: string
  /** 更新时间（SopStandardVO 审计列） */
  updateTime?: string
}

/** SOP 版本（七态；含内容寻址快照引用列） */
export interface SopVersion {
  id?: string
  sopId?: string
  versionSeq?: number
  /** 人读编号 V1.0/V2.0 */
  versionNo?: string
  /** DRAFT/REVIEWING/SCHEDULED/EFFECTIVE/SUSPENDED/SUPERSEDED/RETIRED */
  versionStatus?: string
  effectiveTime?: string
  expireTime?: string
  sourceVersionId?: string
  rollbackFromVersionId?: string
  supersededByVersionId?: string
  changeReason?: string
  submittedBy?: string
  submittedTime?: string
  approvedTime?: string
  publishedTime?: string
  suspendedBy?: string
  suspendedTime?: string
  suspendReason?: string
  /** 内容寻址快照ID → sop_content_snapshot（引用非内联） */
  snapshotId?: string
  /** canonical 内容哈希（发布时点断言） */
  contentHash?: string
  snapshotSchemaVersion?: string
  snapshotHash?: string
  snapshotTime?: string
  version?: number
  remark?: string
  createBy?: string
  gmtCreate?: string
  updateBy?: string
  gmtModified?: string
}

/** 步骤（编制侧 8 类型 + 三属性 + 参数组 + QMS 引用） */
export interface SopStep {
  id?: string
  versionId?: string
  stepGroup?: string
  /** uk(version_id, step_no)，建议 10 步进 */
  stepNo?: number
  stepTitle?: string
  /** TEXT/IMAGE/VIDEO/PARAMETER/CHECKLIST/WARNING/CONFIRM/QMS_REFERENCE */
  stepType?: string
  contentText?: string
  warningText?: string
  /** 必读 0/1 */
  mustRead?: number
  /** 需员工确认 0/1 */
  confirmRequired?: number
  /** 需证据 0/1 */
  evidenceRequired?: number
  /** 安全关键 0/1（不得配纯 READ、不可跳过） */
  safetyCriticalFlag?: number
  paramCode?: string
  paramName?: string
  lowerLimit?: number | string
  upperLimit?: number | string
  unit?: string
  precisionScale?: number
  tolerance?: string
  qmsPlanId?: string
  qmsPlanVersion?: string
  version?: number
}

/** 资料（媒体只存 DMS 引用，X06） */
export interface SopMedia {
  id?: string
  versionId?: string
  /** DMS 唯一文件本体（必填） */
  fileId?: string
  /** DMS 文件版本断言（发布时点） */
  fileVersionId?: string
  /** 发布时点文件哈希断言 */
  fileHash?: string
  /** IMAGE/VIDEO/PDF */
  mediaKind?: string
  /** COVER/STEP/VIDEO/REFERENCE */
  mediaRole?: string
  sortNo?: number
  title?: string
  relatedStepId?: string
  uploadedBy?: string
  version?: number
}

/** 审核记录（全程追加，不可改） */
export interface SopReview {
  id?: string
  versionId?: string
  reviewRound?: number
  reviewStage?: string
  reviewOrder?: number
  reviewerId?: string
  reviewerRole?: string
  /** APPROVED/REJECTED/RETURNED（SUBMITTED 为提交占位行）；结论非版本状态（X01） */
  reviewResult?: string
  reviewComment?: string
  reviewTime?: string
  snapshotId?: string
  reviewSnapshotHash?: string
  policyId?: string
  /** 提交时固化的策略快照 JSON 串 */
  policySnapshot?: string
}

/** 分类（多级树，前端按 parentId 组装） */
export interface SopCategory {
  id?: string
  categoryCode?: string
  categoryName?: string
  parentId?: string
  treePath?: string
  sortNo?: number
  /** ENABLED/DISABLED */
  status?: string
  version?: number
}

/** 审核策略（三层解析：分类+风险精确 → 分类通配 → DEFAULT） */
export interface SopReviewPolicy {
  id?: string
  policyCode?: string
  policyName?: string
  categoryId?: string
  riskLevel?: string
  stageCount?: number
  /** ENABLED/DISABLED */
  status?: string
  effectiveTime?: string
  version?: number
  remark?: string
}

/** 策略阶段 */
export interface SopReviewPolicyStage {
  id?: string
  policyId?: string
  stageNo?: number
  stageCode?: string
  stageName?: string
  reviewerRole?: string
  reviewerUserId?: string
  mustAllPass?: number
  allowSkip?: number
  version?: number
}

/** 策略+阶段复合表单（POST/PUT /sop/policy 请求体） */
export interface SopPolicyForm {
  policy: SopReviewPolicy
  stages: SopReviewPolicyStage[]
}

/** 版本详情 VO（GET /sop/standard/version/{versionId}） */
export interface SopVersionDetailVO {
  version?: SopVersion
  steps?: SopStep[]
  media?: SopMedia[]
  reviews?: SopReview[]
  /** 当前待审阶段 stage_code */
  currentStage?: string
  reviewRound?: number
  /** 提交时冻结的策略快照（JSON 串） */
  policySnapshot?: string
}

/** 内容快照（GET /sop/standard/version/{versionId}/content，按 contentHash 内容寻址） */
export interface SopContentSnapshot {
  id?: string
  contentHash?: string
  /** 四段式快照 JSON 串：{schema, base, steps[], media[]}（雪花ID存字符串） */
  content?: string
  snapshotSchemaVersion?: string
  byteSize?: number
  /** SUBMIT/REVIEW/PUBLISH */
  generatedBy?: string
}

/** 发布结果 VO（POST /sop/standard/{versionId}/publish） */
export interface SopPublishResultVO {
  releaseId?: string
  releaseCode?: string
  /** EFFECTIVE/SCHEDULED，由后端判定（I3），前端不推导 */
  versionStatus?: string
  alreadyReleased?: boolean
  message?: string
}

/** 阅读记录 */
export interface SopReadRecord {
  id?: string
  employeeId?: string
  sopId?: string
  sopVersionId?: string
  readDate?: string
  firstViewAt?: string
  lastViewAt?: string
  viewCount?: number
  /** WORKSTATION/APP/PC */
  channel?: string
  workstationSiteId?: string
  moId?: string
  operationSeq?: number
}

/** 签收记录（永不删除只置过期） */
export interface SopReadAck {
  id?: string
  employeeId?: string
  sopId?: string
  sopVersionId?: string
  /** PENDING/ACKED/EXPIRED */
  ackStatus?: string
  ackedTime?: string
  expiredAt?: string
  expireReason?: string
  channel?: string
}

/** 受控打印发放台账 */
export interface SopPrintIssue {
  id?: string
  printNo?: string
  sopVersionId?: string
  copyNo?: string
  watermarkText?: string
  issuedTo?: string
  issuedAt?: string
  issuedBy?: string
  recoveredBy?: string
  recoveredAt?: string
  /** ISSUED/RECOVERED/LOST */
  recoverStatus?: string
  printJobId?: string
}

/** 培训记录 */
export interface SopTrainingRecord {
  id?: string
  trainingRecordCode?: string
  employeeId?: string
  sopVersionId?: string
  trainRound?: number
  /** INTERNAL/EXTERNAL */
  trainSource?: string
  trainerId?: string
  /** INITIAL/CHANGE/REFRESH/ON_JOB/RECERT/TRANSFER/OTHER */
  trainingType?: string
  sourceBusinessType?: string
  sourceBusinessId?: string
  trainingTime?: string
  validUntil?: string
  assessmentScore?: number
  /** PASS/FAIL */
  trainingResult?: string
  conclusion?: string
  evidenceType?: string
  evidenceRef?: string
  evidenceHash?: string
  recordedBy?: string
  recordedTime?: string
  sopContentHash?: string
}

// ---------------- 请求 DTO ----------------

/** 基于历史版本创建新草稿（POST /sop/standard/{id}/version） */
export interface SopNewVersionRequest {
  sourceVersionId?: string
  rollbackFromVersionId?: string
  changeReason?: string
  copyContent?: boolean
}

/** 草稿版本属性写入口（PUT /sop/standard/version/{versionId}，仅 DRAFT；后端 SopVersionUpdateRequest 无 version 字段） */
export interface SopVersionMetaRequest {
  /** 计划生效时间（送审必填，可先留空后补）yyyy-MM-dd HH:mm:ss */
  effectiveTime?: string
  /** 计划失效时间（空=长期有效）yyyy-MM-dd HH:mm:ss */
  expireTime?: string
  /** 变更说明 */
  changeReason?: string
}

/** 审核决策（POST /sop/standard/{versionId}/review；驳回/退回意见必填） */
export interface SopReviewDecision {
  /** APPROVED / REJECTED / RETURNED */
  result: string
  comment?: string
}

/** 发布（POST /sop/standard/{versionId}/publish；requestKey 幂等键） */
export interface SopPublishRequest {
  requestKey?: string
  /** NORMAL/EMERGENCY/ROLLBACK */
  releaseType?: string
}

export interface SopSuspendRequest {
  /** 必填；内容错误类前缀将禁止恢复（G07） */
  reason: string
}

export interface SopResumeRequest {
  /** 必须 true：恢复进入新一轮审核（G07） */
  newReviewRoundConfirmed: boolean
  remark?: string
}

export interface SopRetireRequest {
  reason: string
}

export interface SopViewRequest {
  versionId: string
  channel?: string
  workstationSiteId?: string
  moId?: string
  operationSeq?: number
}

export interface SopAckRequest {
  versionId: string
  channel?: string
}

export interface SopPrintIssueRequest {
  versionId: string
  copyNo: string
  issuedTo: string
  watermarkText?: string
  printJobId?: string
}

export interface SopPrintRecoverRequest {
  markLost?: boolean
  /** 遗失必填 */
  reason?: string
}

// ---------------- 查询参数 ----------------

/** 列表查询（SopMaster 查询字段 + @TableField(exist=false) 扩展过滤）：
 *  versionStatus=当前最新版本状态过滤（与主档 status 分列 X10）；
 *  effectiveFrom/effectiveTo=生效时间区间过滤（区间为"存在版本的 [effective, expire) 与 [from, to) 相交"语义，I2 左闭右开） */
export interface SopStandardQuery {
  pageNum?: number
  pageSize?: number
  sopCode?: string
  sopName?: string
  categoryId?: string
  ownerUserId?: string
  riskLevel?: string
  status?: string
  versionStatus?: string
  effectiveFrom?: string
  effectiveTo?: string
}
