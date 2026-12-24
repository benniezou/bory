/**
 * CRM-05 应收与回款类型（应收计划 / 计划调整 / 付款申报 / 催收跟进 / 逾期 / ERP 到账 / 到账分配）。
 *
 * 字段严格对齐后端真实契约：
 * - CrmReceivableDtos.java（查询与请求 DTO）
 * - 20261222_crm_05_receivable.sql（DDL）
 * - com.bory.crm.receivable.vo.*（VO）
 * Long 主键与业务 ID 统一 string（后端 Jackson 将包装 Long 序列化为字符串，前端不做 Number() 转换）；
 * 金额 DECIMAL 允许后端以 number 或 string 下发，前端仅做展示格式化，不参与最终金额裁决。
 */

/** 雪花 ID / 后端 Long 字段统一字符串 */
export type CrmRecordId = string

/** 分页查询公共参数 */
export interface ReceivablePageQuery {
  pageNum: number
  pageSize: number
}

/* ==================== 选项（客户/合同/应收计划） ==================== */

export interface CrmCustomerOption {
  id: CrmRecordId
  label: string
  customerCode?: string | null
  customerName: string
  customerStatus?: string | null
  taxpayerNo?: string | null
  mainPhone?: string | null
  mainEmail?: string | null
  currencyCode?: string | null
}

export interface CrmContractOption {
  id: CrmRecordId
  label: string
  contractNo?: string | null
  contractName?: string | null
  customerId?: CrmRecordId | null
  customerName?: string | null
  currencyCode?: string | null
  currentAmount?: string | number | null
  contractStatus?: string | null
}

export interface CrmReceivablePlanOption {
  id: CrmRecordId
  label: string
  planNo?: string | null
  customerId?: CrmRecordId | null
  contractId?: CrmRecordId | null
  installmentNo?: number | null
  installmentName?: string | null
  planAmount?: string | number | null
  planDate?: string | null
  currencyCode?: string | null
  planStatus?: string | null
  erpReceivableId?: string | null
}

/* ==================== 应收计划（CrmReceivablePlanVO） ==================== */

export interface ReceivablePlanVO {
  id: CrmRecordId
  planNo: string
  companyId?: CrmRecordId | null
  customerId: CrmRecordId
  customerName?: string | null
  contractId: CrmRecordId
  contractNo?: string | null
  contractName?: string | null
  contractChangeId?: CrmRecordId | null
  installmentNo: number
  installmentName: string
  paymentCondition?: string | null
  planRatio?: string | number | null
  currencyCode: string
  planAmount: string | number
  planDate: string
  planStatus: string
  erpReceivableId?: string | null
  erpReceivableCode?: string | null
  /** 是否已同步 ERP（服务端判定，已同步计划不可编辑） */
  erpSynced: boolean
  /** 是否逾期（服务端判定） */
  overdue: boolean
  remarks?: string | null
  createBy?: CrmRecordId | null
  createTime?: string | null
  updateBy?: CrmRecordId | null
  updateTime?: string | null
  version: number
}

/** 对应 CrmReceivableDtos.PlanQuery */
export interface ReceivablePlanQuery extends ReceivablePageQuery {
  keyword?: string
  planNo?: string
  customerId?: CrmRecordId
  contractId?: CrmRecordId
  planStatus?: string
  /** 是否已同步 ERP：1 已同步，0 未同步 */
  erpSynced?: number
  planDateFrom?: string
  planDateTo?: string
}

/** 对应 CrmReceivableDtos.PlanSaveRequest */
export interface ReceivablePlanSavePayload {
  customerId: CrmRecordId
  contractId: CrmRecordId
  contractChangeId?: CrmRecordId | null
  installmentNo: number
  installmentName: string
  paymentCondition?: string
  planRatio?: number | null
  currencyCode: string
  planAmount: number
  planDate: string
  remarks?: string
  /** 编辑时回传乐观锁版本 */
  version?: number
}

/* ==================== 应收计划调整（CrmReceivableAdjustmentVO） ==================== */

export interface ReceivableAdjustmentVO {
  id: CrmRecordId
  adjustmentNo: string
  companyId?: CrmRecordId | null
  receivablePlanId: CrmRecordId
  planNo?: string | null
  contractId: CrmRecordId
  contractNo?: string | null
  contractName?: string | null
  customerId?: CrmRecordId | null
  customerName?: string | null
  contractChangeId?: CrmRecordId | null
  beforeAmount: string | number
  afterAmount: string | number
  beforeDate: string
  afterDate: string
  adjustReason: string
  adjustStatus: string
  approvedBy?: CrmRecordId | null
  approvedAt?: string | null
  appliedBy?: CrmRecordId | null
  appliedAt?: string | null
  createBy?: CrmRecordId | null
  createTime?: string | null
  updateBy?: CrmRecordId | null
  updateTime?: string | null
  version: number
}

/** 对应 CrmReceivableDtos.AdjustmentQuery */
export interface ReceivableAdjustmentQuery extends ReceivablePageQuery {
  keyword?: string
  adjustmentNo?: string
  receivablePlanId?: CrmRecordId
  contractId?: CrmRecordId
  adjustStatus?: string
}

/** 对应 CrmReceivableDtos.AdjustmentCreateRequest（调整前值由服务端快照） */
export interface ReceivableAdjustmentCreatePayload {
  afterAmount: number
  afterDate: string
  adjustReason: string
  contractChangeId?: CrmRecordId | null
}

/** 对应 CrmReceivableDtos.AdjustmentApproveRequest（approved 为空视为同意，false 为驳回） */
export interface ReceivableAdjustmentApprovePayload {
  approved: boolean
  version?: number
}

/* ==================== 付款申报（CrmPaymentRecordVO） ==================== */

export interface PaymentRecordVO {
  id: CrmRecordId
  paymentNo: string
  companyId?: CrmRecordId | null
  customerId: CrmRecordId
  customerName?: string | null
  contractId: CrmRecordId
  contractNo?: string | null
  contractName?: string | null
  receivablePlanId?: CrmRecordId | null
  planNo?: string | null
  paymentDate: string
  paymentAmount: string | number
  currencyCode: string
  payerName?: string | null
  paymentReference?: string | null
  paymentMethod?: string | null
  paymentStatus: string
  erpReceiptId?: string | null
  verificationRemark?: string | null
  submittedBy?: CrmRecordId | null
  submittedAt?: string | null
  verifiedBy?: CrmRecordId | null
  verifiedAt?: string | null
  remarks?: string | null
  createBy?: CrmRecordId | null
  createTime?: string | null
  updateBy?: CrmRecordId | null
  updateTime?: string | null
  version?: number
}

/** 对应 CrmReceivableDtos.PaymentQuery */
export interface PaymentRecordQuery extends ReceivablePageQuery {
  keyword?: string
  paymentNo?: string
  customerId?: CrmRecordId
  contractId?: CrmRecordId
  receivablePlanId?: CrmRecordId
  paymentStatus?: string
  paymentMethod?: string
  paymentDateFrom?: string
  paymentDateTo?: string
}

/** 对应 CrmReceivableDtos.PaymentRecordRequest */
export interface PaymentRecordSavePayload {
  customerId: CrmRecordId
  contractId: CrmRecordId
  receivablePlanId?: CrmRecordId | null
  paymentDate: string
  paymentAmount: number
  currencyCode: string
  payerName?: string
  paymentReference?: string
  paymentMethod?: string
  remarks?: string
}

/* ==================== 催收跟进（CrmCollectionFollowupVO） ==================== */

export interface CollectionFollowupVO {
  id: CrmRecordId
  followupNo: string
  companyId?: CrmRecordId | null
  customerId: CrmRecordId
  customerName?: string | null
  contractId: CrmRecordId
  contractNo?: string | null
  contractName?: string | null
  receivablePlanId?: CrmRecordId | null
  planNo?: string | null
  erpReceivableId?: string | null
  ownerEmployeeId: CrmRecordId
  followupType: string
  followupAt: string
  contactPerson?: string | null
  followupResult: string
  nextFollowupAt?: string | null
  followupStatus: string
  remarks?: string | null
  createBy?: CrmRecordId | null
  createTime?: string | null
  updateBy?: CrmRecordId | null
  updateTime?: string | null
  version?: number
}

/** 对应 CrmReceivableDtos.CollectionFollowupQuery */
export interface CollectionFollowupQuery extends ReceivablePageQuery {
  keyword?: string
  followupNo?: string
  customerId?: CrmRecordId
  contractId?: CrmRecordId
  receivablePlanId?: CrmRecordId
  ownerEmployeeId?: CrmRecordId
  followupType?: string
  followupStatus?: string
  followupAtFrom?: string
  followupAtTo?: string
}

/** 对应 CrmReceivableDtos.CollectionFollowupCreateRequest */
export interface CollectionFollowupSavePayload {
  customerId: CrmRecordId
  contractId: CrmRecordId
  receivablePlanId?: CrmRecordId | null
  ownerEmployeeId: CrmRecordId
  followupType: string
  /** yyyy-MM-dd HH:mm:ss */
  followupAt: string
  contactPerson?: string
  followupResult: string
  /** yyyy-MM-dd HH:mm:ss */
  nextFollowupAt?: string | null
  remarks?: string
}

/* ==================== 逾期账款（CrmOverdueReceivableVO，只读） ==================== */

export interface OverdueReceivableVO {
  id: CrmRecordId
  planNo: string
  companyId?: CrmRecordId | null
  customerId: CrmRecordId
  customerName?: string | null
  contractId: CrmRecordId
  contractNo?: string | null
  contractName?: string | null
  installmentNo?: number | null
  installmentName?: string | null
  paymentCondition?: string | null
  planRatio?: string | number | null
  currencyCode: string
  planAmount: string | number
  planDate: string
  planStatus: string
  erpReceivableId?: string | null
  erpReceivableCode?: string | null
  /** 逾期天数（服务端按当前日期计算） */
  overdueDays: number
  remarks?: string | null
  createBy?: CrmRecordId | null
  createTime?: string | null
  updateBy?: CrmRecordId | null
  updateTime?: string | null
  version?: number
}

/** 对应 CrmReceivableDtos.OverdueQuery */
export interface OverdueReceivableQuery extends ReceivablePageQuery {
  keyword?: string
  planNo?: string
  customerId?: CrmRecordId
  contractId?: CrmRecordId
}

/* ==================== ERP 到账同步（CrmReceiptSyncVO，只读） ==================== */

export interface ErpReceiptSyncVO {
  id: CrmRecordId
  sourceSystem?: string | null
  sourceCompanyId?: CrmRecordId | null
  erpDocumentId: string
  erpDocumentCode: string
  companyId?: CrmRecordId | null
  customerId: CrmRecordId
  customerName?: string | null
  contractId?: CrmRecordId | null
  contractNo?: string | null
  contractName?: string | null
  currencyCode: string
  receiptDate: string
  receiptAmount: string | number
  allocatedAmount: string | number
  unallocatedAmount: string | number
  erpStatus?: string | null
  writeoffStatus?: string | null
  syncStatus: string
  lastSyncTime?: string | null
  sourceUpdatedAt?: string | null
  createBy?: CrmRecordId | null
  createTime?: string | null
  updateBy?: CrmRecordId | null
  updateTime?: string | null
  version?: number
}

/** 对应 CrmReceivableDtos.ReceiptSyncQuery */
export interface ErpReceiptQuery extends ReceivablePageQuery {
  keyword?: string
  customerId?: CrmRecordId
  contractId?: CrmRecordId
  syncStatus?: string
  erpStatus?: string
  writeoffStatus?: string
  receiptDateFrom?: string
  receiptDateTo?: string
}

/* ==================== ERP 到账分配同步（CrmReceiptAllocationSyncVO，只读） ==================== */

export interface ReceiptAllocationSyncVO {
  id: CrmRecordId
  sourceSystem?: string | null
  sourceCompanyId?: CrmRecordId | null
  erpDocumentId: string
  erpReceiptId: string
  erpReceiptItemId?: string | null
  erpReceivableId: string
  erpReceivableItemId?: string | null
  receiptSyncId?: CrmRecordId | null
  receivableSyncId?: CrmRecordId | null
  companyId?: CrmRecordId | null
  customerId: CrmRecordId
  customerName?: string | null
  currencyCode: string
  allocatedAmount: string | number
  allocationDate?: string | null
  erpStatus?: string | null
  syncStatus: string
  lastSyncTime?: string | null
  sourceUpdatedAt?: string | null
  createBy?: CrmRecordId | null
  createTime?: string | null
  updateBy?: CrmRecordId | null
  updateTime?: string | null
  version?: number
}

/** 对应 CrmReceivableDtos.ReceiptAllocationSyncQuery */
export interface ReceiptAllocationQuery extends ReceivablePageQuery {
  keyword?: string
  customerId?: CrmRecordId
  erpReceiptId?: string
  erpReceivableId?: string
  receiptSyncId?: CrmRecordId
  receivableSyncId?: CrmRecordId
  syncStatus?: string
  allocationDateFrom?: string
  allocationDateTo?: string
}
